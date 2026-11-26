package helium314.keyboard.latin.transform

import helium314.keyboard.latin.RichInputConnection
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings

/** [SegmentEditor] backed by the keyboard's real input connection and input logic. */
class RichInputConnectionSegmentEditor(
    private val connection: RichInputConnection,
    private val inputLogic: InputLogic,
) : SegmentEditor {

    override val isPasswordField: Boolean
        get() = Settings.getValues()?.mInputAttributes?.mIsPasswordField == true

    override val selectionStart: Int get() = connection.expectedSelectionStart
    override val selectionEnd: Int get() = connection.expectedSelectionEnd

    override fun finishComposing() = inputLogic.finishComposingForReplacement()

    override fun cachedTextBeforeCursor(length: Int): CharSequence? = connection.getTextBeforeCursor(length, 0)

    override fun editorTextBeforeCursor(length: Int): CharSequence? = connection.getTextBeforeCursorFromEditor(length)

    override fun replaceBeforeCursor(length: Int, replacement: String) {
        connection.beginBatchEdit()
        try {
            connection.deleteTextBeforeCursor(length)
            connection.commitText(replacement, 1)
        } finally {
            connection.endBatchEdit()
        }
    }
}
