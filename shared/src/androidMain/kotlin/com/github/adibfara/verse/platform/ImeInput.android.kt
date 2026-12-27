package com.github.adibfara.verse.core.platform

import android.content.Context
import android.text.InputType
import android.text.TextUtils
import android.view.KeyEvent
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.TextAttribute
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import com.github.adibfara.verse.core.markdown.ImeKey
import com.github.adibfara.verse.core.markdown.TextEdit
import com.github.adibfara.verse.core.markdown.imeBatchFixup
import com.github.adibfara.verse.core.markdown.imeKeyEdit
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAt
import com.github.adibfara.verse.core.markdown.textChangeBetween

@Composable
actual fun ListAwareImeInput(
    mirror: ImeBufferMirror,
    enabled: Boolean,
    shouldCapitalize: Boolean,
    isFocused: Boolean,
    capitalizePrefixKey: Any?,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val view = LocalView.current
    val context = LocalContext.current
    val inputMethodManager = remember(context) {
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    }
    val currentIsFocused by rememberUpdatedState(isFocused)
    val currentShouldCapitalize by rememberUpdatedState(shouldCapitalize)
    var previousShouldCapitalize by remember { mutableStateOf<Boolean?>(null) }
    var previousPrefixKey by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(isFocused, shouldCapitalize, capitalizePrefixKey) {
        val previous = previousShouldCapitalize
        val previousPrefix = previousPrefixKey
        previousShouldCapitalize = shouldCapitalize
        previousPrefixKey = capitalizePrefixKey
        if (!isFocused || !shouldCapitalize) return@LaunchedEffect
        val transitionedToCaps = previous == false
        val prefixChanged = capitalizePrefixKey != null && capitalizePrefixKey != previousPrefix
        if (transitionedToCaps || prefixChanged) {
            view.post {
                if (currentIsFocused && currentShouldCapitalize) {
                    inputMethodManager?.restartInput(view)
                }
            }
        }
    }
    val interceptor = remember(mirror) {
        PlatformTextInputInterceptor { request, nextHandler ->
            nextHandler.startInputMethod(
                PlatformTextInputMethodRequest { outAttributes ->
                    val connection = request.createInputConnection(outAttributes)
                    if ((outAttributes.inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0 &&
                        mirror.selection.start == mirror.selection.end &&
                        shouldCapitalizeAt(mirror.text, mirror.selection.start)
                    ) {
                        outAttributes.initialCapsMode = outAttributes.initialCapsMode or TextUtils.CAP_MODE_SENTENCES
                    }
                    ListAwareInputConnection(connection, mirror)
                },
            )
        }
    }
    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

private class ListAwareInputConnection(
    target: InputConnection,
    private val mirror: ImeBufferMirror,
) : InputConnectionWrapper(target, true) {

    private var depth = 0
    private var textBeforeBatch: String? = null
    private var fixing = false
    private var swallowedKeyUp: Int? = null

    private fun opened() {
        if (fixing) return
        if (depth == 0) textBeforeBatch = mirror.text
        depth++
    }

    private fun closed() {
        if (fixing || depth == 0) return
        depth--
        if (depth > 0) return
        mirror.applyingFixup = false
        val before = textBeforeBatch ?: return
        textBeforeBatch = null
        val after = mirror.text
        val fixup = imeBatchFixup(before, after, mirror.selection)
        fixup?.let(::applyEdit)
    }

    private inline fun tracked(block: () -> Boolean): Boolean {
        opened()
        try {
            return block()
        } finally {
            closed()
        }
    }

    private fun applyEdit(edit: TextEdit) {
        val change = textChangeBetween(mirror.text, edit.text)
        fixing = true
        mirror.applyingFixup = true
        try {
            super.beginBatchEdit()
            super.finishComposingText()
            if (change.start != change.end || change.inserted.isNotEmpty()) {
                super.setSelection(change.start, change.end)
                super.commitText(change.inserted, 1)
            }
            super.setSelection(edit.selection.start, edit.selection.end)
            super.endBatchEdit()
        } finally {
            fixing = false
            if (depth == 0) mirror.applyingFixup = false
            mirror.update(edit.text, edit.selection.start, edit.selection.end)
        }
    }

    override fun beginBatchEdit(): Boolean {
        opened()
        return super.beginBatchEdit()
    }

    override fun endBatchEdit(): Boolean {
        val result = super.endBatchEdit()
        closed()
        return result
    }

    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
        tracked { super.commitText(text, newCursorPosition) }

    @RequiresApi(33)
    override fun commitText(text: CharSequence, newCursorPosition: Int, textAttribute: TextAttribute?): Boolean =
        tracked { super.commitText(text, newCursorPosition, textAttribute) }

    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean =
        tracked { super.setComposingText(text, newCursorPosition) }

    @RequiresApi(33)
    override fun setComposingText(text: CharSequence, newCursorPosition: Int, textAttribute: TextAttribute?): Boolean =
        tracked { super.setComposingText(text, newCursorPosition, textAttribute) }

    override fun setComposingRegion(start: Int, end: Int): Boolean =
        tracked { super.setComposingRegion(start, end) }

    @RequiresApi(33)
    override fun setComposingRegion(start: Int, end: Int, textAttribute: TextAttribute?): Boolean =
        tracked { super.setComposingRegion(start, end, textAttribute) }

    @RequiresApi(34)
    override fun replaceText(
        start: Int,
        end: Int,
        text: CharSequence,
        newCursorPosition: Int,
        textAttribute: TextAttribute?,
    ): Boolean = tracked {
        super.replaceText(start, end, text, newCursorPosition, textAttribute)
    }

    override fun finishComposingText(): Boolean =
        tracked { super.finishComposingText() }

    override fun commitCompletion(text: CompletionInfo?): Boolean =
        tracked { super.commitCompletion(text) }

    override fun commitCorrection(correctionInfo: CorrectionInfo?): Boolean =
        tracked { super.commitCorrection(correctionInfo) }

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
        tracked { super.deleteSurroundingText(beforeLength, afterLength) }

    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
        tracked { super.deleteSurroundingTextInCodePoints(beforeLength, afterLength) }

    override fun setSelection(start: Int, end: Int): Boolean =
        tracked { super.setSelection(start, end) }

    override fun getCursorCapsMode(reqModes: Int): Int {
        val base = super.getCursorCapsMode(reqModes)
        val wantsSentences = (reqModes and TextUtils.CAP_MODE_SENTENCES) != 0
        val wantsWords = (reqModes and TextUtils.CAP_MODE_WORDS) != 0
        if (!wantsSentences && !wantsWords) return base
        if (mirror.selection.start != mirror.selection.end) return base
        if (!shouldCapitalizeAt(mirror.text, mirror.selection.start)) return base
        return if (wantsSentences) {
            base or TextUtils.CAP_MODE_SENTENCES
        } else {
            base or TextUtils.CAP_MODE_WORDS
        }
    }

    override fun sendKeyEvent(event: KeyEvent?): Boolean {
        if (event == null || fixing) return super.sendKeyEvent(event)
        val key = imeKeyOf(event) ?: return super.sendKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP) {
            if (swallowedKeyUp != event.keyCode) return super.sendKeyEvent(event)
            swallowedKeyUp = null
            return true
        }
        if (event.action != KeyEvent.ACTION_DOWN) return super.sendKeyEvent(event)
        val edit = imeKeyEdit(mirror.text, mirror.selection, key)
        if (edit == null) return super.sendKeyEvent(event)
        applyEdit(edit)
        if (depth > 0) textBeforeBatch = null
        swallowedKeyUp = event.keyCode
        return true
    }

    override fun closeConnection() {
        depth = 0
        textBeforeBatch = null
        mirror.applyingFixup = false
        swallowedKeyUp = null
        super.closeConnection()
    }
}

private fun imeKeyOf(event: KeyEvent): ImeKey? {
    val modified = event.isShiftPressed || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
    if (modified) return null
    return when (event.keyCode) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> ImeKey.Enter
        KeyEvent.KEYCODE_DEL -> ImeKey.Backspace
        else -> null
    }
}
