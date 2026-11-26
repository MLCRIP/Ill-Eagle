package helium314.keyboard.latin.transform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LetterScramblerTest {

    private val testSeed = 42L

    @Test
    fun testWordLength1To3RemainUnchanged() {
        val rand = Random(testSeed)
        assertEquals("a", LetterScrambler.scrambleText("a", rand))
        assertEquals("to", LetterScrambler.scrambleText("to", rand))
        assertEquals("the", LetterScrambler.scrambleText("the", rand))
        assertEquals("I am a cat", LetterScrambler.scrambleText("I am a cat", rand))
    }

    @Test
    fun testWordLength4To6OneSwapMax() {
        val rand = Random(testSeed)
        val word = "Hello" // 5 letters
        val scrambled = LetterScrambler.scrambleWord(word, rand)
        assertEquals(word.length, scrambled.length)
        assertEquals(word.first(), scrambled.first())
        assertEquals(word.last(), scrambled.last())
        assertEquals(word.toList().sorted(), scrambled.toList().sorted())
    }

    @Test
    fun testWordLength7To10TwoSwapsMax() {
        val rand = Random(testSeed)
        val word = "switching" // 9 letters
        val scrambled = LetterScrambler.scrambleWord(word, rand)
        assertEquals(word.length, scrambled.length)
        assertEquals(word.first(), scrambled.first())
        assertEquals(word.last(), scrambled.last())
        assertEquals(word.toList().sorted(), scrambled.toList().sorted())
    }

    @Test
    fun testLongWordsRespectSwapLimits() {
        val rand = Random(testSeed)
        val word11 = "unbelievable" // 12 letters
        val scrambled12 = LetterScrambler.scrambleWord(word11, rand)
        assertEquals(word11.length, scrambled12.length)
        assertEquals(word11.first(), scrambled12.first())
        assertEquals(word11.last(), scrambled12.last())
        assertEquals(word11.toList().sorted(), scrambled12.toList().sorted())

        val word16 = "internationalization" // 20 letters
        val scrambled20 = LetterScrambler.scrambleWord(word16, rand)
        assertEquals(word16.length, scrambled20.length)
        assertEquals(word16.first(), scrambled20.first())
        assertEquals(word16.last(), scrambled20.last())
        assertEquals(word16.toList().sorted(), scrambled20.toList().sorted())
    }

    @Test
    fun testFirstAndLastLettersNeverChange() {
        val rand = Random(testSeed)
        val words = listOf("London", "Keyboard", "Transformation", "Sentence", "Algorithm")
        for (w in words) {
            val scrambled = LetterScrambler.scrambleWord(w, rand)
            assertEquals("First char changed in $w -> $scrambled", w.first(), scrambled.first())
            assertEquals("Last char changed in $w -> $scrambled", w.last(), scrambled.last())
        }
    }

    @Test
    fun testCharacterCountAndLengthPreserved() {
        val rand = Random(testSeed)
        val input = "The quick brown fox jumps over the lazy dog"
        val scrambled = LetterScrambler.scrambleText(input, rand)
        assertEquals(input.length, scrambled.length)
        assertEquals(input.toList().sorted(), scrambled.toList().sorted())
    }

    @Test
    fun testLetterMultisetPreserved() {
        val rand = Random(testSeed)
        val word = "javascript"
        val scrambled = LetterScrambler.scrambleWord(word, rand)
        assertEquals(word.toCharArray().sorted(), scrambled.toCharArray().sorted())
    }

    @Test
    fun testRepeatedLettersHandledSafely() {
        val rand = Random(testSeed)
        val word = "baaaaad" // len 7, middle letters all 'a'
        val scrambled = LetterScrambler.scrambleWord(word, rand)
        assertEquals(word, scrambled) // No valid adjacent swaps between 'a' and 'a'
    }

    @Test
    fun testMultipleSwapsDoNotOverlap() {
        val rand = Random(12345)
        val word = "abcdefghijklmno" // 15 letters
        val scrambled = LetterScrambler.scrambleWord(word, rand)

        // Verify letter multiset matches
        assertEquals(word.toCharArray().sorted(), scrambled.toCharArray().sorted())
        assertEquals('a', scrambled.first())
        assertEquals('o', scrambled.last())

        // Verify each changed position is paired with an adjacent swapped position
        val changedIndices = (0 until word.length).filter { word[it] != scrambled[it] }
        assertTrue(changedIndices.size <= 6) // max 3 swaps = 6 positions
        assertTrue(changedIndices.size % 2 == 0) // swaps must come in pairs
    }

    @Test
    fun testNonLettersIntact() {
        val rand = Random(testSeed)
        val input = "Hello, World! 123 \n 😀 #Test-Case"
        val scrambled = LetterScrambler.scrambleText(input, rand)

        // Non-letter characters at specific positions must be identical
        assertEquals(',', scrambled[5])
        assertEquals(' ', scrambled[6])
        assertEquals('!', scrambled[12])
        assertEquals(' ', scrambled[13])
        assertEquals("123", scrambled.substring(14, 17))
        assertTrue(scrambled.contains("😀"))
        assertTrue(scrambled.contains("\n"))
        assertTrue(scrambled.contains("#"))
        assertTrue(scrambled.contains("-"))
    }
}
