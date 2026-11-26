package helium314.keyboard.latin.transform

import kotlin.math.abs
import kotlin.random.Random

/**
 * Implements letter scrambling for selected text in NORMAL mode.
 *
 * Rules:
 * - Operates only on letter sequences (\p{L}+). Non-letters (punctuation, spaces, numbers, emojis, newlines) pass through unchanged.
 * - First and last letters of every word stay fixed.
 * - Only adjacent letters in the middle (indices 1 to len - 2) can be swapped.
 * - Swap counts by word length: 1-3 letters -> 0; 4-6 letters -> 1; 7-10 letters -> 2; 11-15 letters -> 3; 16+ -> up to 4.
 * - No overlapping swap positions.
 * - Same character count and length preserved.
 */
object LetterScrambler {

    private val letterWordRegex = Regex("""\p{L}+""")

    fun scrambleText(text: String, random: Random = Random): String {
        if (text.isEmpty()) return text
        return letterWordRegex.replace(text) { match ->
            scrambleWord(match.value, random)
        }
    }

    fun scrambleWord(word: String, random: Random = Random): String {
        val len = word.length
        if (len <= 3) return word

        // Safety: if word contains surrogate pairs or combining marks, bypass
        if (word.codePointCount(0, len) != len) return word

        val targetSwaps = when (len) {
            in 4..6 -> 1
            in 7..10 -> 2
            in 11..15 -> 3
            else -> 4
        }

        val maxLeftIndex = len - 3
        val chars = word.toCharArray()

        // Find candidate left indices for adjacent swaps where chars[i] != chars[i+1]
        val candidateIndices = (1..maxLeftIndex).filter { i -> chars[i] != chars[i + 1] }.toMutableList()
        if (candidateIndices.isEmpty()) return word

        candidateIndices.shuffle(random)

        val selectedSwaps = mutableListOf<Int>()
        val usedIndices = BooleanArray(len)

        // First pass: try to pick non-overlapping swaps with a gap (distance >= 2 between swap lefts)
        for (candidate in candidateIndices) {
            if (selectedSwaps.size >= targetSwaps) break
            val left = candidate
            val right = candidate + 1
            if (!usedIndices[left] && !usedIndices[right]) {
                val isFarEnough = selectedSwaps.all { abs(it - left) >= 2 }
                if (isFarEnough || selectedSwaps.isEmpty()) {
                    selectedSwaps.add(left)
                    usedIndices[left] = true
                    usedIndices[right] = true
                }
            }
        }

        // Second pass: if target not reached, allow adjacent non-overlapping pairs
        if (selectedSwaps.size < targetSwaps) {
            for (candidate in candidateIndices) {
                if (selectedSwaps.size >= targetSwaps) break
                val left = candidate
                val right = candidate + 1
                if (!usedIndices[left] && !usedIndices[right]) {
                    selectedSwaps.add(left)
                    usedIndices[left] = true
                    usedIndices[right] = true
                }
            }
        }

        // Perform the swaps
        for (left in selectedSwaps) {
            val temp = chars[left]
            chars[left] = chars[left + 1]
            chars[left + 1] = temp
        }

        return String(chars)
    }
}
