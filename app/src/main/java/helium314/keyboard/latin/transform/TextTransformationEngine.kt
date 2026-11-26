package helium314.keyboard.latin.transform

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.BreakIterator

/**
 * Output modes supported by the text transformation engine.
 */
enum class OutputMode {
    NORMAL,
    BRAILLE,
    UPSIDE_DOWN,
    CUSTOM
}

/**
 * Data structure representing a custom character mapping ruleset.
 * Designed to support JSON import/export in Phase 6.
 */
@Serializable
data class CustomMappingRuleset(
    val name: String = "Custom",
    val description: String = "",
    val charMappings: Map<String, String> = emptyMap(),
    val reverseOrder: Boolean = false
)

/**
 * Reusable character mapping and text transformation engine.
 * Fully isolated from [helium314.keyboard.latin.emigrant.EmigrantEngine].
 */
object TextTransformationEngine {

    var activeMode: OutputMode = OutputMode.NORMAL
    var upsideDownReversalMode: UpsideDownReversalMode = UpsideDownReversalMode.SENTENCE
    private var customRuleset: CustomMappingRuleset? = null

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Sets the active output transformation mode.
     */
    fun setMode(mode: OutputMode) {
        // a segment start recorded under another mode must not survive a mode change (toolbar, settings, restore)
        if (mode != activeMode) UpsideDownSegmentTracker.invalidate()
        activeMode = mode
    }

    /**
     * Sets a custom mapping ruleset.
     */
    fun setCustomRuleset(ruleset: CustomMappingRuleset?) {
        customRuleset = ruleset
    }

    /**
     * Loads a custom mapping ruleset from a JSON string.
     */
    fun loadCustomRulesetFromJson(jsonString: String): Result<CustomMappingRuleset> {
        return runCatching {
            val ruleset = jsonParser.decodeFromString<CustomMappingRuleset>(jsonString)
            customRuleset = ruleset
            ruleset
        }
    }

    /**
     * Transforms the given input text according to the current active output mode.
     *
     * @param input The text sequence to transform.
     * @param isPassword If true, transformation is bypassed for security.
     * @param textBeforeCursor Optional text preceding the cursor to maintain context (e.g. Braille number continuation).
     * @return Transformed string or original text if bypassed or mode is NORMAL.
     */
    fun transform(input: CharSequence?, isPassword: Boolean = false, textBeforeCursor: CharSequence? = null): String {
        if (input.isNullOrEmpty()) return ""
        val text = input.toString()

        // Bypassed in password or sensitive fields
        if (isPassword) return text

        return when (activeMode) {
            OutputMode.NORMAL -> text
            OutputMode.BRAILLE -> {
                // Delayed Braille mode: typing stays readable English, converted on long-press
                text
            }
            OutputMode.UPSIDE_DOWN -> {
                if (upsideDownReversalMode == UpsideDownReversalMode.SENTENCE) {
                    // Sentence mode: typing stays readable, the segment is flipped later by Finish & Flip.
                    // transform() is also called for composing text and re-commits, so it must stay free of side effects.
                    text
                } else {
                    transformUpsideDown(text)
                }
            }
            OutputMode.CUSTOM -> transformCustom(text)
        }
    }

    private fun transformBraille(text: String, textBeforeCursor: CharSequence?): String {
        val isAfterBrailleNum = BrailleConverter.isBrailleNumberSequence(textBeforeCursor)
        return BrailleConverter.convertToBraille(text, isAfterBrailleNum)
    }

    private fun transformUpsideDown(text: String): String {
        return UpsideDownConverter.convertToUpsideDown(text, upsideDownReversalMode)
    }

    private fun transformCustom(text: String): String {
        val rules = customRuleset ?: return text
        val mappings = rules.charMappings

        val builder = StringBuilder()
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            val charCount = Character.charCount(codePoint)
            val segment = text.substring(i, i + charCount)

            builder.append(mappings[segment] ?: segment)
            i += charCount
        }

        val result = builder.toString()
        return if (rules.reverseOrder) reverseGraphemes(result) else result
    }

    /**
     * Reverses a string while preserving Unicode surrogate pairs, combining marks,
     * skin-tone modifiers, flags, and extended grapheme clusters.
     */
    fun reverseCodePoints(input: String): String = reverseGraphemes(input)

    fun reverseGraphemes(input: String): String {
        if (input.length <= 1) return input
        val clusters = mutableListOf<String>()
        try {
            val icuClass = Class.forName("android.icu.text.BreakIterator")
            val getCharMethod = icuClass.getMethod("getCharacterInstance")
            val boundary = getCharMethod.invoke(null)
            val setTextMethod = icuClass.getMethod("setText", String::class.java)
            val firstMethod = icuClass.getMethod("first")
            val nextMethod = icuClass.getMethod("next")
            val doneVal = icuClass.getField("DONE").getInt(null)

            setTextMethod.invoke(boundary, input)
            var start = firstMethod.invoke(boundary) as Int
            var end = nextMethod.invoke(boundary) as Int
            while (end != doneVal) {
                clusters.add(input.substring(start, end))
                start = end
                end = nextMethod.invoke(boundary) as Int
            }
        } catch (_: Throwable) {
            val boundary = BreakIterator.getCharacterInstance()
            boundary.setText(input)
            var start = boundary.first()
            var end = boundary.next()
            while (end != BreakIterator.DONE) {
                clusters.add(input.substring(start, end))
                start = end
                end = boundary.next()
            }
        }
        clusters.reverse()
        return clusters.joinToString("")
    }
}
