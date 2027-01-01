package com.rexx.agent.feature.commands

import com.rexx.agent.core.privacy.PrivacyBlocklist

/**
 * Explicit allowlist of popular Indian & global apps declared in <queries>
 * (no QUERY_ALL_PACKAGES permission). Never includes banking, UPI, password,
 * authenticator, or installer packages.
 */
object AppAllowlist {
    data class KnownApp(val aliases: List<String>, val packageName: String, val label: String)

    val apps: List<KnownApp> = listOf(
        KnownApp(listOf("youtube", "యూట్యూబ్", "yt"), "com.google.android.youtube", "YouTube"),
        KnownApp(listOf("youtube music", "yt music"), "com.google.android.apps.youtube.music", "YouTube Music"),
        KnownApp(listOf("whatsapp", "వాట్సాప్"), "com.whatsapp", "WhatsApp"),
        KnownApp(listOf("whatsapp business"), "com.whatsapp.w4b", "WhatsApp Business"),
        KnownApp(listOf("maps", "google maps", "మ్యాప్స్"), "com.google.android.apps.maps", "Google Maps"),
        KnownApp(listOf("chrome", "browser", "క్రోమ్"), "com.android.chrome", "Chrome"),
        KnownApp(listOf("spotify", "స్పాటిఫై"), "com.spotify.music", "Spotify"),
        KnownApp(listOf("gmail", "mail", "email", "జీమెయిల్"), "com.google.android.gm", "Gmail"),
        KnownApp(listOf("calendar", "క్యాలెండర్"), "com.google.android.calendar", "Calendar"),
        KnownApp(listOf("clock", "alarm", "క్లాక్", "అలారం"), "com.google.android.deskclock", "Clock"),
        KnownApp(listOf("calculator", "క్యాలిక్యులేటర్"), "com.google.android.calculator", "Calculator"),
        KnownApp(listOf("photos", "gallery", "గ్యాలరీ", "ఫోటోస్"), "com.google.android.apps.photos", "Photos"),
        KnownApp(listOf("telegram", "టెలిగ్రామ్"), "org.telegram.messenger", "Telegram"),
        KnownApp(listOf("instagram", "insta", "ఇన్‌స్టాగ్రామ్"), "com.instagram.android", "Instagram"),
        KnownApp(listOf("settings", "సెట్టింగ్స్"), "com.android.settings", "Settings"),
        KnownApp(listOf("files", "file manager"), "com.google.android.apps.nbu.files", "Files"),
        KnownApp(listOf("drive", "google drive"), "com.google.android.apps.docs", "Google Drive"),
        KnownApp(listOf("meet", "google meet"), "com.google.android.apps.meetings", "Google Meet"),
        KnownApp(listOf("contacts", "కాంటాక్ట్స్"), "com.google.android.contacts", "Contacts"),
        KnownApp(listOf("messages", "sms", "మెసేజెస్"), "com.google.android.apps.messaging", "Messages"),
        KnownApp(listOf("phone", "dialer", "ఫోన్"), "com.google.android.dialer", "Phone"),
        KnownApp(listOf("jiosaavn", "saavn"), "com.jio.media.jiobeats", "JioSaavn"),
        KnownApp(listOf("gaana"), "com.gaana", "Gaana"),
        KnownApp(listOf("wynk"), "com.bsbportal.music", "Wynk Music"),
        KnownApp(listOf("swiggy"), "in.swiggy.android", "Swiggy"),
        KnownApp(listOf("zomato"), "com.application.zomato", "Zomato"),
        KnownApp(listOf("uber"), "com.ubercab", "Uber"),
        KnownApp(listOf("ola"), "com.olacabs.customer", "Ola"),
        KnownApp(listOf("rapido"), "com.rapido.passenger", "Rapido"),
        KnownApp(listOf("flipkart"), "com.flipkart.android", "Flipkart"),
        KnownApp(listOf("amazon"), "in.amazon.mShop.android.shopping", "Amazon"),
        KnownApp(listOf("netflix"), "com.netflix.mediaclient", "Netflix"),
        KnownApp(listOf("hotstar", "jiohotstar"), "in.startv.hotstar", "JioHotstar")
    )

    fun resolvePackage(query: String): KnownApp? {
        val lower = query.trim().lowercase()
        if (lower.isEmpty() || PrivacyBlocklist.isAppQueryBlocked(lower)) return null
        // 1. Exact alias match wins (e.g., "youtube music" over "youtube").
        apps.firstOrNull { app -> app.aliases.any { it == lower } }?.let { return it }
        // 2. Longest word-boundary alias match wins (avoids "ola" in "chocolate" or "yt" in "python").
        val candidates = apps.flatMap { app -> app.aliases.map { alias -> alias to app } }
            .sortedByDescending { it.first.length }
        return candidates.firstOrNull { (alias, _) ->
            Regex("(?<![\\p{L}\\p{N}])${Regex.escape(alias)}(?![\\p{L}\\p{N}])").containsMatchIn(lower)
        }?.second
    }
}
