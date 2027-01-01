package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HistoryCommandRuleTest {

    @Test
    fun parsesEnglishHistoryCommands() {
        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("Open history", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("show my command history", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("history", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("clear history", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("delete all my history", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("repeat last command", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("run previous command", AppLanguage.ENGLISH))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("do that again", AppLanguage.ENGLISH))
    }

    @Test
    fun parsesIndicHistoryCommands() {
        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("చరిత్ర చూపించు", AppLanguage.TELUGU))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("చరిత్ర క్లియర్ చేయి", AppLanguage.TELUGU))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("చివరి కమాండ్ మళ్ళీ చేయి", AppLanguage.TELUGU))

        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("इतिहास दिखाओ", AppLanguage.HINDI))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("इतिहास साफ करो", AppLanguage.HINDI))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("पिछला कमांड दोहराओ", AppLanguage.HINDI))

        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("ಇತಿಹಾಸ ತೋರಿಸಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("ಇತಿಹಾಸ ಅಳಿಸಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("ಕೊನೆಯ ಕಮಾಂಡ್", AppLanguage.KANNADA))

        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("ചരിത്രം കാണിക്കൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("ചരിത്രം മായ്ക്കൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("അവസാന കമാൻഡ്", AppLanguage.MALAYALAM))

        assertEquals(RexxCommand.OpenHistory, RuleEngine.parse("வரலாறு காட்டு", AppLanguage.TAMIL))
        assertEquals(RexxCommand.ClearHistory, RuleEngine.parse("வரலாறு அழி", AppLanguage.TAMIL))
        assertEquals(RexxCommand.RepeatLastCommand, RuleEngine.parse("கடைசி கட்டளை", AppLanguage.TAMIL))
    }

    @Test
    fun rainSubstringDoesNotFalselyTriggerWeather() {
        assertFalse(RuleEngine.parse("search brain training", AppLanguage.ENGLISH) is RexxCommand.GetWeather)
        assertFalse(RuleEngine.parse("show me trains to delhi", AppLanguage.ENGLISH) is RexxCommand.GetWeather)
        assertEquals(RexxCommand.GetWeather("Hyderabad"), RuleEngine.parse("will it rain in Hyderabad?", AppLanguage.ENGLISH))
    }
}
