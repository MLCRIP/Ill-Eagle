package helium314.keyboard.latin.transform

enum class UpsideDownReversalMode {
    SENTENCE,
    WORD
}

/**
 * Converter for ordinary English text to Unicode upside-down character substitution and order reversal.
 *
 * Supports:
 * - Lowercase a-z & Uppercase A-Z
 * - Digits 0-9
 * - Punctuation and brackets
 * - Preserves unsupported characters, emoji graphemes, and flags
 * - Supports Sentence-level (180-degree rotation) and Word-level reversal modes
 */
object UpsideDownConverter {

    private val charMap: Map<Char, String> = mapOf(
        // Lowercase
        'a' to "\u0250", // ɐ
        'b' to "q",
        'c' to "\u0254", // ɔ
        'd' to "p",
        'e' to "\u01DD", // ǝ
        'f' to "\u025F", // ɟ
        'g' to "\u0183", // ƃ
        'h' to "\u0265", // ɥ
        'i' to "\u0131", // ı
        'j' to "\u027E", // ɾ
        'k' to "\u029E", // ʞ
        'l' to "l",
        'm' to "\u026F", // ɯ
        'n' to "u",
        'o' to "o",
        'p' to "d",
        'q' to "b",
        'r' to "\u0279", // ɹ
        's' to "s",
        't' to "\u0287", // ʇ
        'u' to "n",
        'v' to "\u028C", // ʌ
        'w' to "\u028D", // ʍ
        'x' to "x",
        'y' to "\u028E", // ʎ
        'z' to "z",

        // Uppercase
        'A' to "\u2200", // ∀
        'B' to "\uA4EF", // ꓯ
        'C' to "\u0186", // Ɔ
        'D' to "\uA4ED", // ꓷ
        'E' to "\u018E", // Ǝ
        'F' to "\u2132", // Ⅎ
        'G' to "\u2141", // ⅁
        'H' to "H",
        'I' to "I",
        'J' to "\u017F", // ſ
        'K' to "\uA4D8", // ꓘ
        'L' to "\uA780", // Ꞁ
        'M' to "W",
        'N' to "N",
        'O' to "O",
        'P' to "\u0500", // Ԁ
        'Q' to "\u03D8", // Ϙ
        'R' to "\uA4E4", // ꓤ
        'S' to "S",
        'T' to "\u22A5", // ⊥
        'U' to "\u2229", // ∩
        'V' to "\u039B", // Λ
        'W' to "M",
        'X' to "X",
        'Y' to "\u2144", // ⅄
        'Z' to "Z",

        // Digits
        '0' to "0",
        '1' to "\u21C2", // ⇂
        '2' to "\u4E59", // 乙
        '3' to "\u0190", // Ɛ
        '4' to "h",
        '5' to "\u03DA", // ϛ
        '6' to "9",
        '7' to "\u3127", // ㄥ
        '8' to "8",
        '9' to "6",

        // Punctuation & Brackets
        '.' to "\u02D9", // ˙
        ',' to "\u2018", // ‘
        '\'' to ",",
        '"' to "\u201E", // „
        '?' to "\u00BF", // ¿
        '!' to "\u00A1", // ¡
        '(' to ")",
        ')' to "(",
        '[' to "]",
        ']' to "[",
        '{' to "}",
        '}' to "{",
        '<' to ">",
        '>' to "<",
        '_' to "\u203E", // ‾
        '&' to "\u214B"  // ⅋
    )

    /**
     * Glyphs the converter produces for letters and digits that are not plain ASCII (ɐ, ǝ, ʇ, ⊥, ∀ ...).
     * Ordinary punctuation substitutes (¿ ¡ ‘ „ ...) are left out because people type those normally.
     */
    private val distinctiveFlippedGlyphs: Set<Char> = charMap
        .filterKeys { it.isLetterOrDigit() }
        .values
        .flatMap { it.toList() }
        .filter { it.code > 127 }
        .toSet()

    /**
     * True if [text] already contains upside-down output. The conversion is not reversible (some letters map to
     * other ordinary letters), so already-flipped text must never be passed through the converter again.
     */
    fun containsFlippedGlyphs(text: CharSequence): Boolean = text.any { it in distinctiveFlippedGlyphs }

    private fun substituteChars(text: String): String {
        val substituted = StringBuilder()
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            val charCount = Character.charCount(codePoint)

            if (charCount == 1) {
                val ch = text[i]
                substituted.append(charMap[ch] ?: ch.toString())
            } else {
                // Multi-byte Unicode code point / emoji / surrogate
                substituted.append(text.substring(i, i + charCount))
            }

            i += charCount
        }
        return substituted.toString()
    }

    /**
     * Converts text to upside-down characters.
     *
     * In [UpsideDownReversalMode.SENTENCE] mode (default), performs true 180-degree sentence rotation.
     * In [UpsideDownReversalMode.WORD] mode, reverses each word individually.
     */
    fun convertToUpsideDown(input: String, mode: UpsideDownReversalMode = UpsideDownReversalMode.SENTENCE): String {
        if (input.isEmpty()) return ""

        return when (mode) {
            UpsideDownReversalMode.SENTENCE -> {
                val substituted = substituteChars(input)
                TextTransformationEngine.reverseCodePoints(substituted)
            }
            UpsideDownReversalMode.WORD -> {
                val parts = input.split(Regex("(?<=\\s)|(?=\\s)"))
                parts.joinToString("") { part ->
                    val substituted = substituteChars(part)
                    TextTransformationEngine.reverseCodePoints(substituted)
                }
            }
        }
    }
}
