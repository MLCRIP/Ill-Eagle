package helium314.keyboard.latin.transform

import helium314.keyboard.latin.utils.Log

/**
 * What the tracker needs from the text field. Implemented on top of RichInputConnection in
 * [RichInputConnectionSegmentEditor]; kept as an interface so the logic can be unit-tested with a fake editor.
 */
interface SegmentEditor {
    val isPasswordField: Boolean

    /** The keyboard's expected cursor position (selection start / end); negative if unknown. */
    val selectionStart: Int
    val selectionEnd: Int

    /** Ends any composing state (editor span and the keyboard's word composer) without changing the text. */
    fun finishComposing()

    /** Text before the cursor as the keyboard believes it to be (its own cache). */
    fun cachedTextBeforeCursor(length: Int): CharSequence?

    /** Text before the cursor as the app reports it right now. */
    fun editorTextBeforeCursor(length: Int): CharSequence?

    /** Replaces the [length] chars before the cursor with [replacement] as one batch edit. */
    fun replaceBeforeCursor(length: Int, replacement: String)
}

enum class FlipOutcome {
    /** Segment was replaced and the result read back from the editor matches. */
    FLIPPED,
    /** The replacement was issued but the editor did not read back the expected text. */
    REPLACE_UNVERIFIED,
    /** The replacement threw; the text may be unchanged or partly changed. */
    REPLACE_FAILED,
    /** Not in UPSIDE_DOWN (sentence) or BRAILLE mode. */
    NOT_ACTIVE,
    NO_CONNECTION,
    PASSWORD_FIELD,
    /** No verified, unflipped segment (nothing typed since the last flip / cursor move / field change). */
    NO_SEGMENT,
    SELECTION_ACTIVE,
    CURSOR_OUTSIDE_SEGMENT,
    SEGMENT_TOO_LONG,
    /** Keyboard cache and editor disagree about the text, so ownership cannot be established. */
    VERIFY_FAILED,
    /** Segment already contains upside-down or Braille glyphs; refusing to run the converter a second time. */
    ALREADY_FLIPPED,
}

/**
 * Tracks WHERE the current unflipped/unconverted segment starts, not what it says.
 *
 * The segment is the editor text between [anchor] (the offset where typing began after the last conversion,
 * cursor move or field change) and the cursor. Its content is always read from the editor at conversion time, so
 * backspace, autocorrect, suggestions and pastes need no bookkeeping here.
 *
 * Rules:
 * - [noteEditStart] is called by RichInputConnection for every keyboard-originated edit; it only sets the
 *   anchor when none exists, and drops it if an edit starts before it (typing into already-converted text).
 * - [onUnexpectedSelectionUpdate] is called from InputLogic only for selection updates that are NOT the echo
 *   of the keyboard's own edits (cursor moved, text replaced by the app, ...).
 * - [finishAndFlip] never falls back to "whatever is before the cursor". No verified segment means do nothing.
 */
object UpsideDownSegmentTracker {

    private const val TAG = "UpsideDownTracker"
    private const val UNSET = -1
    private const val MAX_SEGMENT_LENGTH = 20_000

    private var anchor = UNSET
    private var flipping = false

    /** Finish & Convert makes sense when text is typed normally and converted on demand in UPSIDE_DOWN or BRAILLE mode. */
    fun isActive(): Boolean =
        (TextTransformationEngine.activeMode == OutputMode.UPSIDE_DOWN &&
            TextTransformationEngine.upsideDownReversalMode == UpsideDownReversalMode.SENTENCE) ||
            TextTransformationEngine.activeMode == OutputMode.BRAILLE

    @Synchronized
    fun noteEditStart(editStart: Int) {
        if (flipping || editStart < 0 || !isActive()) return
        if (anchor == UNSET) {
            anchor = editStart
        } else if (editStart < anchor) {
            // typing began inside text we don't own (e.g. after backspacing into a converted segment)
            anchor = UNSET
        }
    }

    @Synchronized
    fun onUnexpectedSelectionUpdate(newSelStart: Int, newSelEnd: Int, expectedSelStart: Int) {
        if (anchor == UNSET) return
        if (newSelStart != newSelEnd || newSelStart < anchor || newSelStart != expectedSelStart) anchor = UNSET
    }

    /** Field change, mode change, or anything else that makes the old anchor meaningless. */
    @Synchronized
    fun invalidate() {
        anchor = UNSET
    }

    @Synchronized
    fun hasSegmentStart(): Boolean = anchor != UNSET

    @Synchronized
    fun segmentStartForTesting(): Int = anchor

    @Synchronized
    fun finishAndFlip(editor: SegmentEditor?): FlipOutcome {
        if (editor == null) return skip(FlipOutcome.NO_CONNECTION)
        if (!isActive()) return skip(FlipOutcome.NOT_ACTIVE)
        if (editor.isPasswordField) {
            anchor = UNSET
            return skip(FlipOutcome.PASSWORD_FIELD)
        }
        val start = anchor
        if (start == UNSET) return skip(FlipOutcome.NO_SEGMENT)

        editor.finishComposing()

        val selStart = editor.selectionStart
        val selEnd = editor.selectionEnd
        if (selStart < 0 || selEnd < 0 || selStart != selEnd) {
            anchor = UNSET
            return skip(FlipOutcome.SELECTION_ACTIVE)
        }
        if (selStart < start) {
            anchor = UNSET
            return skip(FlipOutcome.CURSOR_OUTSIDE_SEGMENT)
        }
        val length = selStart - start
        if (length == 0) return skip(FlipOutcome.NO_SEGMENT)
        if (length > MAX_SEGMENT_LENGTH) return skip(FlipOutcome.SEGMENT_TOO_LONG)

        // Ownership check: the app and the keyboard's cache must agree on exactly this text.
        val fromEditor = editor.editorTextBeforeCursor(length)?.toString()
        val fromCache = editor.cachedTextBeforeCursor(length)?.toString()
        if (fromEditor == null || fromCache == null || fromEditor.length != length || fromEditor != fromCache) {
            anchor = UNSET
            return skip(FlipOutcome.VERIFY_FAILED)
        }
        val text = fromEditor
        if (text.isBlank()) return skip(FlipOutcome.NO_SEGMENT)

        val activeMode = TextTransformationEngine.activeMode
        val converted = when (activeMode) {
            OutputMode.UPSIDE_DOWN -> {
                if (UpsideDownConverter.containsFlippedGlyphs(text)) {
                    anchor = UNSET
                    return skip(FlipOutcome.ALREADY_FLIPPED)
                }
                UpsideDownConverter.convertToUpsideDown(text, UpsideDownReversalMode.SENTENCE)
            }
            OutputMode.BRAILLE -> {
                if (BrailleConverter.containsBrailleGlyphs(text)) {
                    anchor = UNSET
                    return skip(FlipOutcome.ALREADY_FLIPPED)
                }
                BrailleConverter.convertToBraille(text)
            }
            else -> return skip(FlipOutcome.NOT_ACTIVE)
        }

        flipping = true
        try {
            editor.replaceBeforeCursor(length, converted)
        } catch (t: Throwable) {
            anchor = UNSET
            runCatching { Log.w(TAG, "Replacement threw: ${t.javaClass.simpleName}") }
            return FlipOutcome.REPLACE_FAILED
        } finally {
            flipping = false
        }
        // The cursor now sits after the converted text; the next typed edit starts a new segment there.
        anchor = UNSET

        val readBack = editor.editorTextBeforeCursor(converted.length)?.toString()
        return if (readBack == converted) {
            FlipOutcome.FLIPPED
        } else {
            runCatching { Log.w(TAG, "Replacement could not be confirmed by reading back from the editor") }
            FlipOutcome.REPLACE_UNVERIFIED
        }
    }

    private fun skip(outcome: FlipOutcome): FlipOutcome {
        runCatching { Log.d(TAG, "Finish & Flip skipped: $outcome") }
        return outcome
    }
}
