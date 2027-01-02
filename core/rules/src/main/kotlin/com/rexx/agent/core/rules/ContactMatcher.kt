package com.rexx.agent.core.rules

import kotlin.math.min

data class ContactCandidate(
    val displayName: String,
    val phoneNumber: String
)

sealed interface ContactMatchResult {
    data class Exact(val candidate: ContactCandidate) : ContactMatchResult
    data class Ambiguous(val candidates: List<ContactCandidate>) : ContactMatchResult
    data object NotFound : ContactMatchResult
}

/**
 * Matches spoken names across native Indic scripts (Telugu, Hindi, Kannada, Malayalam, Tamil)
 * and English transliterations. Returns Ambiguous instead of guessing whenever confidence
 * is low or multiple contacts match closely.
 */
object ContactMatcher {

    private val scriptAliasGroups: List<Set<String>> = listOf(
        setOf("amma", "mom", "mother", "అమ్మ", "अम्मा", "माँ", "ಅಮ್ಮ", "അമ്മ", "அம்மா"),
        setOf("nanna", "dad", "father", "appa", "papa", "నాన్న", "पापा", "ಅಪ್ಪ", "അച്ഛൻ", "அப்பா"),
        setOf("anna", "brother", "bhaiya", "అన్న", "भैया", "ಅಣ್ಣ", "ചേട്ടൻ", "அண்ணா"),
        setOf("akka", "sister", "didi", "అక్క", "दीदी", "ಅಕ್ಕ", "ചേച്ചി", "அக்கா"),
        setOf("ravi", "రవి", "रवि", "ರವಿ", "രവി", "ரவி"),
        setOf("suresh", "సురేష్", "सुरेश", "ಸುರೇಶ್", "സുരേഷ്", "சுரேஷ்"),
        setOf("priya", "ప్రియ", "प्रिया", "ಪ್ರಿಯಾ", "പ്രിയ", "பிரியா"),
        setOf("ramu", "రాము", "रामू", "ರಾಮು", "രാമു", "ராமு"),
        setOf("lakshmi", "లక్ష్మి", "लक्ष्मी", "ಲಕ್ಷ್ಮಿ", "ലക്ഷ്മി", "லக்ஷ்மி"),
        setOf("kiran", "కిరణ్", "किरण", "ಕಿರಣ್", "കിരൺ", "கிரண்"),
        setOf("arjun", "అర్జున్", "अर्जुन", "ಅರ್ಜುನ್", "അർജുൻ", "அர்ஜுன்")
    )

    // Telugu/Hindi/Kannada/Malayalam/Tamil dative/possessive suffixes (longest first).
    private val trailingSuffixes = listOf(
        "வுக்கு", "க்கு", "ನಿಗೆ", "ಕ್ಕೆ", "ക്ക്", "కు", "కి", "ని", "తో", "को", "से", "ಗೆ", "യെ", "നെ", "ஐ"
    )

    fun normalizeQuery(raw: String): String = normalizeText(raw, stripSuffix = true)

    private fun normalizeText(raw: String, stripSuffix: Boolean): String {
        var cleaned = raw.replace("\u200C", "").replace("\u200D", "")
            .trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (stripSuffix) {
            for (suffix in trailingSuffixes) {
                if (cleaned.length > suffix.length + 1 && cleaned.endsWith(suffix)) {
                    cleaned = cleaned.removeSuffix(suffix).trim()
                    break
                }
            }
        }
        return cleaned
    }

    private fun canonicalForms(norm: String): Set<String> {
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        val forms = mutableSetOf(norm)
        for (group in scriptAliasGroups) {
            if (norm in group || tokens.any { it in group }) {
                forms.addAll(group)
            }
        }
        return forms
    }

    fun match(query: String, contacts: List<ContactCandidate>): ContactMatchResult {
        val qNorm = normalizeQuery(query)
        if (qNorm.isBlank() || contacts.isEmpty()) return ContactMatchResult.NotFound
        val qForms = canonicalForms(qNorm)

        val scored = contacts.map { candidate ->
            val cNorm = normalizeText(candidate.displayName, stripSuffix = false)
            val cTokens = cNorm.split(" ").filter { it.isNotBlank() }
            val cForms = canonicalForms(cNorm)
            val sharedAlias = qForms.intersect(cForms).isNotEmpty()
            val score = when {
                cNorm == qNorm -> 1.0
                sharedAlias && (cNorm.length <= qNorm.length + 4 || scriptAliasGroups.any { cNorm in it && qNorm in it }) -> 0.94
                cNorm.startsWith(qNorm) || cTokens.any { it == qNorm } -> 0.85
                sharedAlias -> 0.82
                cTokens.any { it.startsWith(qNorm) } && qNorm.length >= 3 -> 0.72
                else -> similarity(qNorm, cNorm)
            }
            candidate to score
        }.filter { it.second >= 0.62 }
            .sortedByDescending { it.second }

        if (scored.isEmpty()) return ContactMatchResult.NotFound
        val best = scored.first()
        val closeCompetitors = scored.filter { best.second - it.second <= 0.12 }

        return when {
            closeCompetitors.size > 1 -> ContactMatchResult.Ambiguous(closeCompetitors.take(4).map { it.first })
            best.second >= 0.80 -> ContactMatchResult.Exact(best.first)
            else -> ContactMatchResult.Ambiguous(closeCompetitors.take(4).map { it.first })
        }
    }

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val dist = levenshtein(a, b)
        val maxLen = maxOf(a.length, b.length)
        return 1.0 - dist.toDouble() / maxLen.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
