package helium314.keyboard.latin.transform

/**
 * Converter for ordinary English text to 6-dot Unicode Braille (U+2800–U+28FF).
 *
 * Supports:
 * - English alphabet a-z, A-Z (using Braille capital indicator ⠠ U+2820)
 * - Digits 0-9 (using Braille number sign ⠼ U+283C)
 * - Standard English Braille punctuation
 * - Preserves spaces and unsupported characters
 */
object BrailleConverter {

    const val CAPITAL_INDICATOR = "\u2820" // ⠠ (Dot 6)
    const val NUMBER_SIGN = "\u283C"       // ⠼ (Dots 3-4-5-6)

    // Standard 6-dot Braille alphabet mappings (a-z)
    private val letterMap: Map<Char, String> = mapOf(
        'a' to "\u2801", // ⠁
        'b' to "\u2803", // ⠃
        'c' to "\u2809", // ⠉
        'd' to "\u2819", // ⠙
        'e' to "\u2811", // ⠑
        'f' to "\u280B", // ⠋
        'g' to "\u281B", // ⠛
        'h' to "\u2813", // ⠓
        'i' to "\u280A", // ⠊
        'j' to "\u281A", // ⠚
        'k' to "\u2805", // ⠅
        'l' to "\u2807", // ⠇
        'm' to "\u280D", // ⠍
        'n' to "\u281D", // ⠝
        'o' to "\u2815", // ⠕
        'p' to "\u280F", // ⠏
        'q' to "\u281F", // ⠿
        'r' to "\u2817", // ⠗
        's' to "\u280E", // ⠎
        't' to "\u281E", // ⠞
        'u' to "\u2825", // ⠥
        'v' to "\u2827", // ⠧
        'w' to "\u283A", // ⠺
        'x' to "\u282D", // ⠭
        'y' to "\u283D", // ⠽
        'z' to "\u2835"  // ⠵
    )

    // Digits 1-9, 0 mapped to Braille letters a-j
    private val digitMap: Map<Char, String> = mapOf(
        '1' to "\u2801", // a
        '2' to "\u2803", // b
        '3' to "\u2809", // c
        '4' to "\u2819", // d
        '5' to "\u2811", // e
        '6' to "\u280B", // f
        '7' to "\u281B", // g
        '8' to "\u2813", // h
        '9' to "\u280A", // i
        '0' to "\u281A"  // j
    )

    // Common punctuation mappings
    private val punctuationMap: Map<Char, String> = mapOf(
        ',' to "\u2802",  // ⠂ (Dot 2)
        ';' to "\u2806",  // ⠆ (Dots 2-3)
        ':' to "\u2812",  // ⠒ (Dots 2-5)
        '.' to "\u2832",  // ⠲ (Dots 2-5-6)
        '?' to "\u2826",  // ⠦ (Dots 2-3-6)
        '!' to "\u2816",  // ⠔ (Dots 2-3-5)
        '\'' to "\u2804", // ⠄ (Dot 3)
        '"' to "\u2826",  // ⠦ (Dots 2-3-6)
        '-' to "\u2824",  // ⠤ (Dots 3-6)
        '/' to "\u280C",  // ⠌ (Dots 3-4)
        '(' to "\u2836",  // ⠶ (Dots 2-3-5-6)
        ')' to "\u2836"   // ⠶ (Dots 2-3-5-6)
    )

    /**
     * Checks if a character is a Braille number indicator or digit.
     */
    fun isBrailleNumberSequence(textBeforeCursor: CharSequence?): Boolean {
        if (textBeforeCursor.isNullOrEmpty()) return false
        val lastChar = textBeforeCursor.last()
        return lastChar == '\u283C' || digitMap.containsValue(lastChar.toString())
    }

    /**
     * Returns true if [text] contains any Unicode Braille characters (U+2800 to U+28FF).
     */
    fun containsBrailleGlyphs(text: CharSequence): Boolean = text.any { it.code in 0x2800..0x28FF }

    /**
     * Converts an input text string into Unicode 6-dot Braille.
     *
     * @param input The text to convert.
     * @param isAfterBrailleNumber If true, suppresses adding a duplicate number sign for the first digit.
     */
    fun convertToBraille(input: String, isAfterBrailleNumber: Boolean = false): String {
        if (input.isEmpty()) return ""

        val result = StringBuilder()
        var inNumberSequence = isAfterBrailleNumber

        var i = 0
        while (i < input.length) {
            val codePoint = input.codePointAt(i)
            val charCount = Character.charCount(codePoint)

            if (charCount == 1) {
                val ch = input[i]
                when {
                    ch.isLowerCase() -> {
                        inNumberSequence = false
                        result.append(letterMap[ch] ?: ch.toString())
                    }
                    ch.isUpperCase() -> {
                        inNumberSequence = false
                        val lower = ch.lowercaseChar()
                        val brailleChar = letterMap[lower]
                        if (brailleChar != null) {
                            result.append(CAPITAL_INDICATOR).append(brailleChar)
                        } else {
                            result.append(ch)
                        }
                    }
                    ch in '0'..'9' -> {
                        if (!inNumberSequence) {
                            result.append(NUMBER_SIGN)
                            inNumberSequence = true
                        }
                        result.append(digitMap[ch] ?: ch.toString())
                    }
                    punctuationMap.containsKey(ch) -> {
                        inNumberSequence = false
                        result.append(punctuationMap[ch])
                    }
                    else -> {
                        inNumberSequence = false
                        result.append(ch)
                    }
                }
            } else {
                // Multi-byte Unicode code point (e.g. emoji or surrogate pair)
                inNumberSequence = false
                result.append(input.substring(i, i + charCount))
            }

            i += charCount
        }

        return result.toString()
    }
}
