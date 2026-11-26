package helium314.keyboard.latin.transform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TextTransformationEngineTest {

    @Before
    fun setUp() {
        TextTransformationEngine.setMode(OutputMode.NORMAL)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.SENTENCE
        TextTransformationEngine.setCustomRuleset(null)
    }

    @Test
    fun testNormalModeReturnsUnchangedText() {
        val input = "Hello World! 123"
        val result = TextTransformationEngine.transform(input, isPassword = false)
        assertEquals(input, result)
    }

    @Test
    fun testPasswordFieldBypassesTransformation() {
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        val input = "SecretPassword123"
        val result = TextTransformationEngine.transform(input, isPassword = true)
        assertEquals(input, result)
    }

    @Test
    fun testNullOrEmptyInputReturnsEmptyString() {
        assertEquals("", TextTransformationEngine.transform(null))
        assertEquals("", TextTransformationEngine.transform(""))
    }

    @Test
    fun testReverseCodePointsPreservesEmojiAndSurrogates() {
        val input = "abc 😀 test"
        val reversed = TextTransformationEngine.reverseCodePoints(input)
        assertEquals("tset 😀 cba", reversed)
    }

    @Test
    fun testCustomRulesetFromJson() {
        val json = """
            {
                "name": "LeetSpeak",
                "description": "Simple custom mapping",
                "charMappings": {
                    "e": "3",
                    "a": "4",
                    "o": "0"
                },
                "reverseOrder": false
            }
        """.trimIndent()

        val parseResult = TextTransformationEngine.loadCustomRulesetFromJson(json)
        assertTrue(parseResult.isSuccess)

        TextTransformationEngine.setMode(OutputMode.CUSTOM)
        val transformed = TextTransformationEngine.transform("hello team")
        assertEquals("h3ll0 t34m", transformed)
    }

    @Test
    fun testCustomRulesetWithReversal() {
        val ruleset = CustomMappingRuleset(
            name = "TestReverse",
            charMappings = mapOf("a" to "X", "b" to "Y"),
            reverseOrder = true
        )
        TextTransformationEngine.setCustomRuleset(ruleset)
        TextTransformationEngine.setMode(OutputMode.CUSTOM)

        val transformed = TextTransformationEngine.transform("abc")
        assertEquals("cYX", transformed)
    }

    @Test
    fun testBrailleDelayedTypingReturnsReadableText() {
        TextTransformationEngine.setMode(OutputMode.BRAILLE)
        val input = "hello"
        assertEquals("hello", TextTransformationEngine.transform(input))
    }

    @Test
    fun testBrailleConverterLowercaseAlphabet() {
        val input = "hello"
        val expected = "\u2813\u2811\u2807\u2807\u2815" // ⠓⠑⠇⠇⠕
        assertEquals(expected, BrailleConverter.convertToBraille(input))
    }

    @Test
    fun testBrailleConverterUppercaseAlphabet() {
        val input = "Hello"
        val expected = "\u2820\u2813\u2811\u2807\u2807\u2815" // ⠠⠓⠑⠇⠇⠕
        assertEquals(expected, BrailleConverter.convertToBraille(input))
    }

    @Test
    fun testBrailleConverterDigitsWithNumberSign() {
        val input = "123"
        val expected = "\u283C\u2801\u2803\u2809" // ⠼⠁⠃⠉
        assertEquals(expected, BrailleConverter.convertToBraille(input))
    }

    @Test
    fun testBrailleConverterPunctuationSpacesAndUnsupportedChars() {
        val input = "hi, 😀 42!"
        // "h" -> \u2813, "i" -> \u280A, "," -> \u2802, " " -> " ", "😀" -> "😀", " " -> " ", "42" -> \u283C\u2819\u2803, "!" -> \u2816
        val expected = "\u2813\u280A\u2802 😀 \u283C\u2819\u2803\u2816"
        assertEquals(expected, BrailleConverter.convertToBraille(input))
    }

    @Test
    fun testBrailleConverterRestrictedToAsciiDigits() {
        val input = "１" // Fullwidth digit '1' (U+FF11) - non-ASCII
        val result = BrailleConverter.convertToBraille(input)
        assertEquals("１", result) // Preserved without Braille number indicator \u283C
    }

    @Test
    fun testReverseGraphemesComplexClusters() {
        val zwjEmoji = "👨\u200D👩\u200D👧" // Family emoji
        val skinToneEmoji = "👍🏽" // Thumbs up + medium skin tone
        val combiningMark = "e\u0301" // e + combining acute accent
        val flagEmoji = "🇺🇸" // US flag

        val input = "A $zwjEmoji B $skinToneEmoji C $combiningMark D $flagEmoji E"
        val reversed = TextTransformationEngine.reverseGraphemes(input)
        val expected = "E $flagEmoji D $combiningMark C $skinToneEmoji B $zwjEmoji A"
        assertEquals(expected, reversed)
    }

    @Test
    fun testUpsideDownLowercase() {
        val input = "hello"
        // 'h'->'ɥ', 'e'->'ǝ', 'l'->'l', 'l'->'l', 'o'->'o' => 'ɥǝllo' reversed => 'ollǝɥ'
        assertEquals("oll\u01DD\u0265", UpsideDownConverter.convertToUpsideDown(input))
    }

    @Test
    fun testUpsideDownUppercase() {
        val input = "Hello!"
        // 'H'->'H', 'e'->'ǝ', 'l'->'l', 'l'->'l', 'o'->'o', '!'->'¡' => 'Hǝllo¡' reversed => '¡ollǝH'
        assertEquals("\u00A1oll\u01DDH", UpsideDownConverter.convertToUpsideDown(input))
    }

    @Test
    fun testUpsideDownDigitsAndPunctuation() {
        val input = "123?"
        // '1'->'⇂', '2'->'乙', '3'->'Ɛ', '?'->'¿' => '⇂乙Ɛ¿' reversed => '¿Ɛ乙⇂'
        assertEquals("\u00BF\u0190\u4E59\u21C2", UpsideDownConverter.convertToUpsideDown(input))
    }

    @Test
    fun testUpsideDownWithEmojiAndGraphemes() {
        val zwjEmoji = "👨\u200D👩\u200D👧"
        val input = "hi 😀 $zwjEmoji"
        val expected = "$zwjEmoji 😀 \u0131\u0265"
        assertEquals(expected, UpsideDownConverter.convertToUpsideDown(input))
    }

    @Test
    fun testUpsideDownCapitalP() {
        val input = "P"
        val result = UpsideDownConverter.convertToUpsideDown(input)
        assertEquals("\u0500", result) // Ԁ (Cyrillic Komi De)
    }

    @Test
    fun testUpsideDownLiveTypingReturnsReadableText() {
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.SENTENCE
        val liveTyped = TextTransformationEngine.transform("hello")
        assertEquals("hello", liveTyped)
    }

    @Test
    fun testUpsideDownSentenceLevel180DegreeRotation() {
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.SENTENCE
        val input = "upside down intended effect"
        val liveTyped = TextTransformationEngine.transform(input)
        assertEquals(input, liveTyped)

        val flipped = UpsideDownConverter.convertToUpsideDown(input, UpsideDownReversalMode.SENTENCE)
        assertEquals("ʇɔǝɟɟǝ pǝpuǝʇuı uʍop ǝpısdn", flipped)
    }

    @Test
    fun testUpsideDownWordLevelReversal() {
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.WORD
        val input = "upside down intended effect"
        val result = TextTransformationEngine.transform(input)
        val expected = UpsideDownConverter.convertToUpsideDown(input, UpsideDownReversalMode.WORD)
        assertEquals(expected, result)
        assertEquals("ǝpısdn uʍop pǝpuǝʇuı ʇɔǝɟɟǝ", result)
    }
}
