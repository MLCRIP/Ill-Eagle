package helium314.keyboard.latin.transform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests for the position-anchor based Finish & Flip / Convert logic.
 *
 * [FakeEditor] emulates what the real keyboard does around the tracker:
 * - every keyboard-originated edit calls noteEditStart(start of the edit), like RichInputConnection does
 * - backspace and our own edits produce "expected" selection updates, which never reach the tracker
 * - cursor moves / selections made by the user reach onUnexpectedSelectionUpdate, like InputLogic does
 *
 * These are logic tests with a fake editor. They do not prove behaviour inside a real app's text field.
 */
class UpsideDownSegmentTrackerTest {

    private class FakeEditor(initial: String = "") : SegmentEditor {
        val text = StringBuilder(initial)
        var cursor = initial.length
        var selEnd = cursor
        override var isPasswordField = false
        var composingStart = -1
        var cacheOverride: String? = null
        var ignoreReplace = false
        var throwOnReplace = false
        var finishComposingCalls = 0

        override val selectionStart: Int get() = cursor
        override val selectionEnd: Int get() = selEnd
        override fun finishComposing() { finishComposingCalls++; composingStart = -1 }
        override fun cachedTextBeforeCursor(length: Int): CharSequence = cacheOverride ?: before(length)
        override fun editorTextBeforeCursor(length: Int): CharSequence = before(length)
        private fun before(length: Int) = text.substring(maxOf(0, cursor - length), cursor)

        override fun replaceBeforeCursor(length: Int, replacement: String) {
            if (throwOnReplace) throw RuntimeException("simulated failure")
            if (ignoreReplace) return
            // RichInputConnection.commitText notes the edit start for the flip's own commit too
            UpsideDownSegmentTracker.noteEditStart(cursor - length)
            text.delete(cursor - length, cursor)
            cursor -= length
            text.insert(cursor, replacement)
            cursor += replacement.length
            selEnd = cursor
        }

        private fun edit(word: String, composing: Boolean) {
            val start = if (composingStart >= 0) composingStart else cursor
            UpsideDownSegmentTracker.noteEditStart(start)
            text.replace(start, cursor, word)
            cursor = start + word.length
            selEnd = cursor
            composingStart = if (composing) start else -1
        }

        fun type(s: String) { composingStart = -1; edit(s, false) }
        fun composing(s: String) = edit(s, true)
        fun commit(s: String) = edit(s, false)

        fun backspace(count: Int = 1) {
            repeat(count) { if (cursor > 0) { text.deleteCharAt(cursor - 1); cursor-- } }
            selEnd = cursor
            if (composingStart > cursor) composingStart = -1
        }

        fun userMovesCursor(pos: Int) {
            val expected = cursor
            cursor = pos; selEnd = pos; composingStart = -1
            UpsideDownSegmentTracker.onUnexpectedSelectionUpdate(pos, pos, expected)
        }

        fun userSelects(start: Int, end: Int) {
            val expected = cursor
            cursor = start; selEnd = end; composingStart = -1
            UpsideDownSegmentTracker.onUnexpectedSelectionUpdate(start, end, expected)
        }

        override fun toString() = text.toString()
    }

    private fun flip(s: String) = UpsideDownConverter.convertToUpsideDown(s, UpsideDownReversalMode.SENTENCE)

    @Before
    fun setUp() {
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.SENTENCE
        UpsideDownSegmentTracker.invalidate()
    }

    @After
    fun tearDown() {
        UpsideDownSegmentTracker.invalidate()
        TextTransformationEngine.setMode(OutputMode.NORMAL)
        TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.SENTENCE
    }

    // ---- converter facts the design relies on ----

    @Test
    fun testSentenceLevel180DegreeRotation() {
        val expected = UpsideDownConverter.convertToUpsideDown("upside down intended effect", UpsideDownReversalMode.SENTENCE)
        assertEquals("ʇɔǝɟɟǝ pǝpuǝʇuı uʍop ǝpısdn", expected)
    }

    @Test
    fun testWordLevelReversal() {
        val expected = UpsideDownConverter.convertToUpsideDown("upside down intended effect", UpsideDownReversalMode.WORD)
        assertEquals("ǝpısdn uʍop pǝpuǝʇuı ʇɔǝɟɟǝ", expected)
    }

    @Test
    fun testConverterIsNotReversible() {
        // This is why a repeated Finish & Flip must never be an accidental toggle: passing flipped text through the
        // converter again does not restore the original, it produces a half-flipped hybrid.
        val once = flip("Hello world")
        assertEquals("plɹoʍ ollǝH", once)
        val twice = flip(once)
        assertNotEquals("Hello world", twice)
        assertNotEquals(once, twice)
    }

    @Test
    fun testFlippedGlyphGuard() {
        assertTrue(UpsideDownConverter.containsFlippedGlyphs(flip("Hello world")))
        assertFalse(UpsideDownConverter.containsFlippedGlyphs("Hello world, ¿qué? ¡hola!"))
    }

    // ---- transform() must stay free of typing-state side effects ----

    @Test
    fun testTransformHasNoTrackerSideEffects() {
        repeat(5) { assertEquals("hello", TextTransformationEngine.transform("hello")) }
        assertFalse(UpsideDownSegmentTracker.hasSegmentStart())

        UpsideDownSegmentTracker.noteEditStart(3)
        repeat(5) { TextTransformationEngine.transform("more text") }
        assertEquals(3, UpsideDownSegmentTracker.segmentStartForTesting())
    }

    // ---- the intended-behaviour table ----

    @Test
    fun testRepeatedFlipsAndSeparateSegments() {
        val ed = FakeEditor()
        ed.type("Hello world")
        assertEquals("Hello world", ed.toString())

        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("plɹoʍ ollǝH", ed.toString())
        assertFalse("our own commit must not start a segment", UpsideDownSegmentTracker.hasSegmentStart())

        repeat(3) {
            assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
            assertEquals("plɹoʍ ollǝH", ed.toString())
        }

        ed.type(" again")
        assertEquals("plɹoʍ ollǝH again", ed.toString())
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("plɹoʍ ollǝH" + "uıɐƃɐ ", ed.toString())

        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("plɹoʍ ollǝH" + "uıɐƃɐ ", ed.toString())
    }

    @Test
    fun testNothingTypedDoesNothing() {
        val ed = FakeEditor("existing text")
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("existing text", ed.toString())
    }

    @Test
    fun testTextBeforeSegmentIsPreserved() {
        val ed = FakeEditor("Hi there. ")
        ed.type("Hello")
        UpsideDownSegmentTracker.finishAndFlip(ed)
        assertEquals("Hi there. " + flip("Hello"), ed.toString())
    }

    // ---- backspace, autocorrect, composing ----

    @Test
    fun testBackspaceInsideSegment() {
        val ed = FakeEditor()
        ed.type("Hellox")
        ed.backspace()
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(flip("Hello"), ed.toString())
    }

    @Test
    fun testAutocorrectReplacingComposingWord() {
        val ed = FakeEditor()
        ed.type("say ")
        ed.composing("t"); ed.composing("te"); ed.composing("teh")
        ed.commit("the ") // autocorrect replaces the composing word
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(flip("say the "), ed.toString())
    }

    @Test
    fun testComposingWordIsFinishedBeforeFlip() {
        val ed = FakeEditor()
        ed.type("hello ")
        ed.composing("wor")
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(1, ed.finishComposingCalls)
        assertEquals(flip("hello wor"), ed.toString())
    }

    @Test
    fun testBackspacingIntoFlippedTextNeverFlipsOldText() {
        val ed = FakeEditor()
        ed.type("Hello world")
        UpsideDownSegmentTracker.finishAndFlip(ed)
        ed.type(" again")
        ed.backspace(8) // removes " again" plus the last two flipped characters
        ed.type("xy")   // typing began inside flipped text
        val before = ed.toString()
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(before, ed.toString())

        ed.type("z") // fresh segment
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(before + "z", ed.toString())
    }

    @Test
    fun testFlipAfterBackspacingBelowSegmentStartIsRefused() {
        val ed = FakeEditor()
        ed.type("Hello world")
        UpsideDownSegmentTracker.finishAndFlip(ed)
        ed.type(" again")
        ed.backspace(8)
        val before = ed.toString()
        assertEquals(FlipOutcome.CURSOR_OUTSIDE_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(before, ed.toString())
    }

    // ---- cursor, selection, field changes ----

    @Test
    fun testCursorMoveInvalidatesAndTypingReestablishes() {
        val ed = FakeEditor()
        ed.type("Hello world")
        ed.userMovesCursor(0)
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("Hello world", ed.toString())

        ed.userMovesCursor(11)
        ed.type(" more")
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("Hello world" + flip(" more"), ed.toString())
    }

    @Test
    fun testSelectionInvalidates() {
        val ed = FakeEditor()
        ed.type("abc")
        ed.userSelects(0, 3)
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("abc", ed.toString())
    }

    @Test
    fun testSelectionPresentAtFlipTimeIsRefused() {
        val ed = FakeEditor()
        ed.type("abc")
        ed.selEnd = ed.cursor + 1 // selection appeared without a callback reaching the tracker
        assertEquals(FlipOutcome.SELECTION_ACTIVE, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("abc", ed.toString())
        assertFalse(UpsideDownSegmentTracker.hasSegmentStart())
    }

    @Test
    fun testFieldChangeInvalidates() {
        val ed = FakeEditor()
        ed.type("abc")
        UpsideDownSegmentTracker.invalidate() // LatinIME.onStartInputViewInternal / mode switch
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("abc", ed.toString())
    }

    // ---- safety refusals ----

    @Test
    fun testPasswordFieldIsNeverModified() {
        val ed = FakeEditor()
        ed.type("secret")
        ed.isPasswordField = true
        assertEquals(FlipOutcome.PASSWORD_FIELD, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("secret", ed.toString())
    }

    @Test
    fun testCacheAndEditorDisagreementRefusesToModifyText() {
        val ed = FakeEditor()
        ed.type("abc")
        ed.cacheOverride = "zzz"
        assertEquals(FlipOutcome.VERIFY_FAILED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("abc", ed.toString())
        assertFalse(UpsideDownSegmentTracker.hasSegmentStart())
    }

    @Test
    fun testAlreadyFlippedTextIsNeverRunThroughConverterAgain() {
        val ed = FakeEditor()
        ed.type(flip("Hello world"))
        val before = ed.toString()
        assertEquals(FlipOutcome.ALREADY_FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(before, ed.toString())
    }

    @Test
    fun testWhitespaceOnlySegmentIsIgnored() {
        val ed = FakeEditor()
        ed.type("   ")
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("   ", ed.toString())
    }

    @Test
    fun testReplacementFailureIsReportedAndTrackerRecovers() {
        val ed = FakeEditor()
        ed.type("abc")
        ed.throwOnReplace = true
        assertEquals(FlipOutcome.REPLACE_FAILED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("abc", ed.toString())

        ed.throwOnReplace = false
        ed.type("x") // flip guard must not be stuck after the failure
        assertTrue(UpsideDownSegmentTracker.hasSegmentStart())
    }

    @Test
    fun testUnconfirmedReplacementIsReportedNotClaimedAsSuccess() {
        val ed = FakeEditor()
        ed.type("abc")
        ed.ignoreReplace = true
        assertEquals(FlipOutcome.REPLACE_UNVERIFIED, UpsideDownSegmentTracker.finishAndFlip(ed))
    }

    @Test
    fun testNullEditorAbortsSafely() {
        UpsideDownSegmentTracker.noteEditStart(0)
        assertEquals(FlipOutcome.NO_CONNECTION, UpsideDownSegmentTracker.finishAndFlip(null))
    }

    // ---- Stage 2 Braille Delayed Conversion Tests ----

    @Test
    fun testSingleAndRepeatedBrailleConversions() {
        TextTransformationEngine.setMode(OutputMode.BRAILLE)
        val ed = FakeEditor()
        ed.type("Hello world")
        assertEquals("Hello world", ed.toString())

        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        val expectedBraille = BrailleConverter.convertToBraille("Hello world")
        assertEquals(expectedBraille, ed.toString())

        // Repeated convert does nothing
        assertEquals(FlipOutcome.NO_SEGMENT, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(expectedBraille, ed.toString())

        // Typing new text starts a new session
        ed.type(" again")
        assertEquals(expectedBraille + " again", ed.toString())
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        val expectedSecondBraille = expectedBraille + BrailleConverter.convertToBraille(" again")
        assertEquals(expectedSecondBraille, ed.toString())
    }

    @Test
    fun testModeSwitchingDiscardsPendingSession() {
        // Enter UPSIDE_DOWN -> Type "Hello"
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        val ed = FakeEditor()
        ed.type("Hello")

        // Switch to NORMAL -> Type " world"
        TextTransformationEngine.setMode(OutputMode.NORMAL)
        ed.type(" world")

        // Return to UPSIDE_DOWN -> Type " again"
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        ed.type(" again")

        // Long press to flip -> Only " again" is flipped!
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("Hello world" + flip(" again"), ed.toString())
    }

    @Test
    fun testSwitchingBetweenUpsideDownAndBraille() {
        // Enter BRAILLE -> Type "Hello"
        TextTransformationEngine.setMode(OutputMode.BRAILLE)
        val ed = FakeEditor()
        ed.type("Hello")

        // Switch to UPSIDE_DOWN -> Type " world"
        TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN)
        ed.type(" world")

        // Long press to flip -> Only " world" is flipped
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("Hello" + flip(" world"), ed.toString())

        // Switch back to BRAILLE -> Type " again"
        TextTransformationEngine.setMode(OutputMode.BRAILLE)
        ed.type(" again")

        // Long press to convert -> Only " again" becomes Braille
        assertEquals(FlipOutcome.FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals("Hello" + flip(" world") + BrailleConverter.convertToBraille(" again"), ed.toString())
    }

    @Test
    fun testAlreadyConvertedBrailleIsNotConvertedAgain() {
        TextTransformationEngine.setMode(OutputMode.BRAILLE)
        val ed = FakeEditor()
        val brailleText = BrailleConverter.convertToBraille("Hello")
        ed.type(brailleText)

        assertEquals(FlipOutcome.ALREADY_FLIPPED, UpsideDownSegmentTracker.finishAndFlip(ed))
        assertEquals(brailleText, ed.toString())
    }

    // ---- modes ----

    @Test
    fun testFlipDoesNothingOutsideUpsideDownSentenceOrBrailleMode() {
        for (setup in listOf<() -> Unit>(
            { TextTransformationEngine.setMode(OutputMode.NORMAL) },
            { TextTransformationEngine.setMode(OutputMode.CUSTOM) },
            { TextTransformationEngine.setMode(OutputMode.UPSIDE_DOWN); TextTransformationEngine.upsideDownReversalMode = UpsideDownReversalMode.WORD },
        )) {
            UpsideDownSegmentTracker.invalidate()
            setup()
            val ed = FakeEditor()
            ed.type("abc")
            assertFalse(UpsideDownSegmentTracker.hasSegmentStart())
            assertEquals(FlipOutcome.NOT_ACTIVE, UpsideDownSegmentTracker.finishAndFlip(ed))
            assertEquals("abc", ed.toString())
        }
    }
}
