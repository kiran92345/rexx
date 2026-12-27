package com.rexx.agent.core.rules

import com.rexx.agent.core.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllSixLanguagesRuleTest {

    @Test
    fun hindiParserHandlesCoreAndMixedCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("रेक्स रुको", AppLanguage.HINDI))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("YouTube खोलो", AppLanguage.HINDI))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("फ्लैशलाइट चालू करो", AppLanguage.HINDI))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("सुबह 6:30 का अलार्म लगाओ", AppLanguage.HINDI))
        assertEquals(RexxCommand.SetTimer(300), RuleEngine.parse("5 मिनट का टाइमर लगाओ", AppLanguage.HINDI))
        assertEquals(RexxCommand.GetWeather("हैदराबाद"), RuleEngine.parse("हैदराबाद में मौसम कैसा है?", AppLanguage.HINDI))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("फोटो खींचो", AppLanguage.HINDI))
        assertEquals(RexxCommand.CallContact("अम्मा"), RuleEngine.parse("अम्मा को कॉल करो", AppLanguage.HINDI))
        assertEquals(RexxCommand.OpenPanel(SettingsPanelKind.WIFI), RuleEngine.parse("वाईफाई खोलो", AppLanguage.HINDI))
    }

    @Test
    fun kannadaParserHandlesCoreAndMixedCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("ರೆಕ್ಸ್ ನಿಲ್ಲಿಸಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("YouTube ತೆರೆ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("ಫ್ಲ್ಯಾಶ್‌ಲೈಟ್ ಆನ್ ಮಾಡಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("ಬೆಳಿಗ್ಗೆ 6:30 ಕ್ಕೆ ಅಲಾರಂ ಇಡಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.SetTimer(600), RuleEngine.parse("10 ನಿಮಿಷ ಟೈಮರ್", AppLanguage.KANNADA))
        assertEquals(RexxCommand.GetWeather("ಹೈದರಾಬಾದ್"), RuleEngine.parse("ಹೈದರಾಬಾದ್‌ನಲ್ಲಿ ಹವಾಮಾನ ಹೇಗಿದೆ?", AppLanguage.KANNADA))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("ಫೋಟೋ ತೆಗೆಯಿರಿ", AppLanguage.KANNADA))
        assertEquals(RexxCommand.CallContact("ಅಮ್ಮನಿಗೆ"), RuleEngine.parse("ಅಮ್ಮನಿಗೆ ಕರೆ ಮಾಡಿ", AppLanguage.KANNADA))
    }

    @Test
    fun malayalamParserHandlesCoreAndMixedCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("റെക്സ് നിർത്തൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("YouTube തുറക്കൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("ഫ്ലാഷ്‌ലൈറ്റ് ഓൺ ചെയ്യൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("രാവിലെ 6:30-ന് അലാറം വെക്കൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.SetTimer(180), RuleEngine.parse("3 മിനിറ്റ് ടൈമർ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.GetWeather("ഹൈദരാബാദി"), RuleEngine.parse("ഹൈദരാബാദിലെ കാലാവസ്ഥ എങ്ങനെയാണ്?", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("ഫോട്ടോ എടുക്കൂ", AppLanguage.MALAYALAM))
        assertEquals(RexxCommand.CallContact("അമ്മയെ"), RuleEngine.parse("അമ്മയെ വിളിക്കൂ", AppLanguage.MALAYALAM))
    }

    @Test
    fun tamilParserHandlesCoreAndMixedCommands() {
        assertEquals(RexxCommand.RexStop, RuleEngine.parse("ரெக்ஸ் நிறுத்து", AppLanguage.TAMIL))
        assertEquals(RexxCommand.OpenApp("YouTube"), RuleEngine.parse("YouTube திற", AppLanguage.TAMIL))
        assertEquals(RexxCommand.SetFlashlight(true), RuleEngine.parse("டார்ச்சை ஆன் செய்", AppLanguage.TAMIL))
        assertEquals(RexxCommand.SetAlarm(6, 30), RuleEngine.parse("காலை 6:30 மணிக்கு அலாரம் வை", AppLanguage.TAMIL))
        assertEquals(RexxCommand.SetTimer(120), RuleEngine.parse("2 நிமிடம் டைமர்", AppLanguage.TAMIL))
        assertEquals(RexxCommand.GetWeather("ஹைதராபா"), RuleEngine.parse("ஹைதராபாத்தில் வானிலை எப்படி உள்ளது?", AppLanguage.TAMIL))
        assertEquals(RexxCommand.TakePhoto, RuleEngine.parse("புகைப்படம் எடு", AppLanguage.TAMIL))
        assertEquals(RexxCommand.CallContact("அம்மாவுக்கு"), RuleEngine.parse("அம்மாவுக்கு அழை", AppLanguage.TAMIL))
    }

    @Test
    fun blockedAppsStillRefusedAcrossAllLanguages() {
        assertTrue(RuleEngine.parse("PhonePe खोलो", AppLanguage.HINDI) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("PhonePe ತೆರೆ", AppLanguage.KANNADA) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("PhonePe തുറക്കൂ", AppLanguage.MALAYALAM) is RexxCommand.Blocked)
        assertTrue(RuleEngine.parse("PhonePe திற", AppLanguage.TAMIL) is RexxCommand.Blocked)
    }
}
