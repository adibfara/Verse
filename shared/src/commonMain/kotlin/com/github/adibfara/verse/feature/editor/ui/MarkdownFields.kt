package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSegment
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.FormatAction
import com.github.adibfara.verse.core.markdown.LineMarkerKind
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.MdCodeBlock
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.MdImage
import com.github.adibfara.verse.core.markdown.MdLink
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.MdTableGrid
import com.github.adibfara.verse.core.markdown.MdTask
import com.github.adibfara.verse.core.markdown.QuoteIndentSpaces
import com.github.adibfara.verse.core.markdown.SlashCommandId
import com.github.adibfara.verse.core.markdown.SlashCommandItem
import com.github.adibfara.verse.core.markdown.SpecialSpanKind
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TaskBoxPlaceholder
import com.github.adibfara.verse.core.markdown.alignmentAt
import com.github.adibfara.verse.core.markdown.applySlashCommandEdit
import com.github.adibfara.verse.core.markdown.caretAfterTaskMarker
import com.github.adibfara.verse.core.markdown.caretTargetForTaskRange
import com.github.adibfara.verse.core.markdown.detectSlashQuery
import com.github.adibfara.verse.core.markdown.filterSlashCommands
import com.github.adibfara.verse.core.markdown.headingLevelAt
import com.github.adibfara.verse.core.markdown.htmlToMarkdown
import com.github.adibfara.verse.core.markdown.inlineFormatsCovering
import com.github.adibfara.verse.core.markdown.inlineLinkAt
import com.github.adibfara.verse.core.markdown.isRtlLine
import com.github.adibfara.verse.core.markdown.lineMarkerKindAt
import com.github.adibfara.verse.core.markdown.lineRangeAt
import com.github.adibfara.verse.core.markdown.listMarkerCaretRange
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.markdown.parseLinkParts
import com.github.adibfara.verse.core.markdown.selectionToHtml
import com.github.adibfara.verse.core.markdown.selectionToMarkdown
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAfterPrefix
import com.github.adibfara.verse.core.markdown.shouldCapitalizeAt
import com.github.adibfara.verse.core.markdown.specialSpanAt
import com.github.adibfara.verse.core.markdown.stripSlashQuery
import com.github.adibfara.verse.core.persistence.LinkPasteStyle
import com.github.adibfara.verse.core.platform.ImeBufferMirror
import com.github.adibfara.verse.core.platform.ListAwareImeInput
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.core.platform.rememberImeBottomPx
import com.github.adibfara.verse.core.vim.VimMode
import com.github.adibfara.verse.core.vim.VimState
import com.github.adibfara.verse.core.vim.VimStepResult
import com.github.adibfara.verse.feature.editor.PastedLinkPrompt
import com.github.adibfara.verse.feature.editor.RevealRequest
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TapPadding = 3f
private const val TaskTapPadding = 9f
private const val TypingQuietMillis = 650L
private const val CopiedFeedbackMillis = 1200L
private const val ViewportOverscanPx = 48f
private const val ActiveMatchHighlightAlpha = 0.35f
private const val SearchMatchCornerPx = 3f

private fun handleRichSelectionKey(
    event: KeyEvent,
    text: String,
    selection: TextRange,
    readOnly: Boolean,
    parser: MarkdownParser,
    onWriteRichClipboard: ((String, String?, String?) -> Unit)?,
    onFormat: (FormatAction) -> Unit,
): Boolean {
    if (onWriteRichClipboard == null || event.type != KeyEventType.KeyDown) return false
    if (!(event.isCtrlPressed || event.isMetaPressed) || event.isAltPressed || event.isShiftPressed) return false
    val isCopy = event.key == Key.C
    val isCut = event.key == Key.X && !readOnly
    if (!isCopy && !isCut) return false
    if (!writeRichSelection(text, selection, parser, onWriteRichClipboard)) return false
    if (isCut) onFormat(FormatAction.InsertText(""))
    return true
}

private fun handlePlainCopyKey(
    event: KeyEvent,
    text: String,
    selection: TextRange,
    readOnly: Boolean,
    onCopySelection: ((String) -> Unit)?,
    onFormat: (FormatAction) -> Unit,
): Boolean {
    if (onCopySelection == null || event.type != KeyEventType.KeyDown) return false
    if (!(event.isCtrlPressed || event.isMetaPressed) || event.isAltPressed || event.isShiftPressed) return false
    val isCopy = event.key == Key.C
    val isCut = event.key == Key.X && !readOnly
    if (!isCopy && !isCut) return false
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(start, text.length)
    if (end <= start) return false
    onCopySelection(text.substring(start, end))
    if (isCut) onFormat(FormatAction.InsertText(""))
    return true
}

private fun writeRichSelection(
    text: String,
    selection: TextRange,
    parser: MarkdownParser,
    onWriteRichClipboard: ((String, String?, String?) -> Unit)?,
): Boolean {
    val writer = onWriteRichClipboard ?: return false
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(start, text.length)
    if (end <= start) return false
    val segments = listOf(DocumentSegment.Text(MdRange(0, text.length), null, null))
    val documentSelection = DocumentSelection(DocPosition.Text(0, start), DocPosition.Text(0, end))
    val html = selectionToHtml(text, segments, documentSelection, parser)
    val markdown = selectionToMarkdown(text, segments, documentSelection)
    val plain = htmlToMarkdown(html).ifBlank { markdown.ifBlank { text.substring(start, end) } }
    writer(plain, html, markdown)
    return true
}

@Composable
fun RenderedMarkdownField(
    value: TextFieldValue,
    document: MdDocument,
    onValueChange: (TextFieldValue) -> Unit,
    onImeFixup: (TextFieldValue) -> Unit = onValueChange,
    onToggleTask: (MdRange, Boolean) -> Unit,
    onOpenLink: (String) -> Unit,
    onFormat: (FormatAction) -> Unit,
    onBackspaceAtStart: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    showFormatPopup: Boolean = true,
    readOnly: Boolean = false,
    continueLists: Boolean = true,
    revealRequest: RevealRequest? = null,
    viewportHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    findMatches: List<IntRange> = emptyList(),
    activeFindMatchIndex: Int = -1,
    viewportTopPx: () -> Float = { 0f },
    onPaste: (() -> Unit)? = null,
    pastedLinkPrompt: PastedLinkPrompt? = null,
    onChangePastedLinkStyle: ((LinkPasteStyle) -> Unit)? = null,
    onDismissPastedLinkPrompt: (() -> Unit)? = null,
    dragPointerInRoot: Offset? = null,
    onUpdateDropOffset: ((Int?) -> Unit)? = null,
    scrollState: ScrollState? = null,
    fieldTopPx: () -> Float = { 0f },
    onInsertLink: (() -> Unit)? = null,
    onLongPressLink: ((String) -> Unit)? = null,
    externalSelection: MdRange? = null,
    onSelectionLayoutReady: ((LayoutCoordinates?, TextLayoutResult?, MaskedDocument, Int) -> Unit)? = null,
    onFocusedCaretChanged: ((Int) -> Unit)? = null,
    onWriteRichClipboard: ((String, String?, String?) -> Unit)? = null,
    attachActions: AttachActions? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    moreHighlighting: Boolean = false,
    vimEnabled: Boolean = false,
    vimState: VimState? = null,
    onVimResult: ((VimStepResult) -> Unit)? = null,
    onVimInsertTextDiff: ((before: String, after: String, caretBefore: Int, caretAfter: Int) -> Unit)? = null,
    vimStateProvider: (() -> VimState)? = null,
    vimValueProvider: (() -> TextFieldValue)? = null,
) {
    MaskedMarkdownField(
        value = value,
        document = document,
        onValueChange = onValueChange,
        onImeFixup = onImeFixup,
        onToggleTask = onToggleTask,
        onOpenLink = onOpenLink,
        onFormat = onFormat,
        onBackspaceAtStart = onBackspaceAtStart,
        focusRequester = focusRequester,
        showFormatPopup = showFormatPopup,
        readOnly = readOnly,
        continueLists = continueLists,
        revealRequest = revealRequest,
        viewportHeight = viewportHeight,
        modifier = modifier,
        onUndo = onUndo,
        onRedo = onRedo,
        findMatches = findMatches,
        activeFindMatchIndex = activeFindMatchIndex,
        viewportTopPx = viewportTopPx,
        onPaste = onPaste,
        pastedLinkPrompt = pastedLinkPrompt,
        onChangePastedLinkStyle = onChangePastedLinkStyle,
        onDismissPastedLinkPrompt = onDismissPastedLinkPrompt,
        dragPointerInRoot = dragPointerInRoot,
        onUpdateDropOffset = onUpdateDropOffset,
        scrollState = scrollState,
        fieldTopPx = fieldTopPx,
        onInsertLink = onInsertLink,
        onLongPressLink = onLongPressLink,
        externalSelection = externalSelection,
        onSelectionLayoutReady = onSelectionLayoutReady,
        onFocusedCaretChanged = onFocusedCaretChanged,
        onWriteRichClipboard = onWriteRichClipboard,
        attachActions = attachActions,
        onCreateFileOfSelection = onCreateFileOfSelection,
        canUndo = canUndo,
        canRedo = canRedo,
        moreHighlighting = moreHighlighting,
        vimEnabled = vimEnabled,
        vimState = vimState,
        onVimResult = onVimResult,
        onVimInsertTextDiff = onVimInsertTextDiff,
        vimStateProvider = vimStateProvider,
        vimValueProvider = vimValueProvider,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MaskedMarkdownField(
    value: TextFieldValue,
    document: MdDocument,
    onValueChange: (TextFieldValue) -> Unit,
    onImeFixup: (TextFieldValue) -> Unit,
    onToggleTask: (MdRange, Boolean) -> Unit,
    onOpenLink: (String) -> Unit,
    onFormat: (FormatAction) -> Unit,
    onBackspaceAtStart: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    showFormatPopup: Boolean = true,
    readOnly: Boolean = false,
    continueLists: Boolean = true,
    revealRequest: RevealRequest? = null,
    viewportHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    findMatches: List<IntRange> = emptyList(),
    activeFindMatchIndex: Int = -1,
    viewportTopPx: () -> Float = { 0f },
    onPaste: (() -> Unit)? = null,
    pastedLinkPrompt: PastedLinkPrompt? = null,
    onChangePastedLinkStyle: ((LinkPasteStyle) -> Unit)? = null,
    onDismissPastedLinkPrompt: (() -> Unit)? = null,
    dragPointerInRoot: Offset? = null,
    onUpdateDropOffset: ((Int?) -> Unit)? = null,
    scrollState: ScrollState? = null,
    fieldTopPx: () -> Float = { 0f },
    onInsertLink: (() -> Unit)? = null,
    onLongPressLink: ((String) -> Unit)? = null,
    externalSelection: MdRange? = null,
    onSelectionLayoutReady: ((LayoutCoordinates?, TextLayoutResult?, MaskedDocument, Int) -> Unit)? = null,
    onFocusedCaretChanged: ((Int) -> Unit)? = null,
    onWriteRichClipboard: ((String, String?, String?) -> Unit)? = null,
    attachActions: AttachActions? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    moreHighlighting: Boolean = false,
    vimEnabled: Boolean = false,
    vimState: VimState? = null,
    onVimResult: ((VimStepResult) -> Unit)? = null,
    onVimInsertTextDiff: ((before: String, after: String, caretBefore: Int, caretAfter: Int) -> Unit)? = null,
    vimStateProvider: (() -> VimState)? = null,
    vimValueProvider: (() -> TextFieldValue)? = null,
) {
    val styles = rememberMarkdownStyles(moreHighlighting)
    val copyParser = remember { MarkdownParser() }
    val colors = VerseTheme.colors
    val editorBody = VerseTheme.typography.editorBody
    val codeBlockCornerRadius = VerseTheme.sizes.codeBlockCornerRadius
    val clipboard = LocalClipboardManager.current
    val imageLoader = LocalSpaceImageLoader.current
    val edits = remember(document) {
        maskEditsFor(document)
    }
    val masked = remember(document, edits, value.text) {
        maskDocument(document, edits, value.text)
    }
    val imageTargets = remember(masked.images) {
        masked.images.map { it.target }.distinct()
    }
    var loadedInlineImages by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
    LaunchedEffect(imageTargets, imageLoader) {
        if (imageTargets.isEmpty()) {
            loadedInlineImages = emptyMap()
        } else {
            val loaded = mutableMapOf<String, ImageBitmap?>()
            imageTargets.forEach { target ->
                loaded[target] = imageLoader.load(target)
            }
            loadedInlineImages = loaded
        }
    }
    val transformation = remember(masked, styles) {
        MarkdownVisualTransformation(
            masked = masked,
            styles = styles,
        )
    }

    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val column = remember { CaretColumn() }
    val lastCaret = remember { mutableStateOf(value.selection.start) }
    val tapCaret = remember { mutableStateOf<Int?>(null) }
    val lastPointerTap = remember { mutableStateOf(false) }
    val isPrimaryPointerDown = remember { mutableStateOf(false) }
    val copiedBlockStart = remember { mutableStateOf<Int?>(null) }
    var contextMenu by remember { mutableStateOf<FormatPopupState?>(null) }
    LaunchedEffect(copiedBlockStart.value) {
        if (copiedBlockStart.value != null) {
            delay(CopiedFeedbackMillis)
            copiedBlockStart.value = null
        }
    }

    val currentMasked = rememberUpdatedState(masked)
    val currentValue = rememberUpdatedState(value)
    val currentValueChange = rememberUpdatedState(onValueChange)
    val currentToggleTask = rememberUpdatedState(onToggleTask)
    val currentOpenLink = rememberUpdatedState(onOpenLink)
    val currentLongPressLink = rememberUpdatedState(onLongPressLink)
    val currentBackspaceAtStart = rememberUpdatedState(onBackspaceAtStart)
    val currentFormat = rememberUpdatedState(onFormat)
    val currentUndo = rememberUpdatedState(onUndo)
    val currentRedo = rememberUpdatedState(onRedo)
    val currentPaste = rememberUpdatedState(onPaste)
    val currentMatches = rememberUpdatedState(findMatches)
    val currentActiveMatch = rememberUpdatedState(activeFindMatchIndex)
    val currentViewportTop = rememberUpdatedState(viewportTopPx)
    val currentInlineImages = rememberUpdatedState(loadedInlineImages)
    val currentVimState = rememberUpdatedState(vimState)
    val currentVimResult = rememberUpdatedState(onVimResult)
    val currentVimInsertTextDiff = rememberUpdatedState(onVimInsertTextDiff)
    val currentVimStateProvider = rememberUpdatedState(vimStateProvider)
    val currentVimValueProvider = rememberUpdatedState(vimValueProvider)

    val overTarget = remember { mutableStateOf(false) }
    var hoveredTaskStart by remember { mutableStateOf<Int?>(null) }
    var lastHoveredTaskStart by remember { mutableStateOf<Int?>(null) }
    if (hoveredTaskStart != null) {
        lastHoveredTaskStart = hoveredTaskStart
    }
    val taskHoverProgress by animateFloatAsState(
        targetValue = if (hoveredTaskStart != null) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "taskHover",
    )
    val currentHoveredTaskStart = rememberUpdatedState(lastHoveredTaskStart)
    val currentTaskHoverProgress = rememberUpdatedState(taskHoverProgress)
    val contextTaps = remember {
        Modifier.markdownContextMenu(
            layoutOf = { layout.value },
            onRequest = request@{ position ->
                val result = layout.value ?: return@request
                val maskedNow = currentMasked.value
                val valueNow = currentValue.value
                if (maskedNow.mask.originalText != valueNow.text) return@request
                val transformedOffset = result.getOffsetForPosition(position)
                    .coerceIn(0, result.layoutInput.text.length)
                val originalOffset = maskedNow.mask.transformedToOriginal(transformedOffset)
                    .coerceIn(0, valueNow.text.length)
                val selection = valueNow.selection
                val insideSelection = !selection.collapsed && originalOffset in selection.min..selection.max
                val effectiveValue = if (insideSelection) {
                    valueNow
                } else {
                    val moved = valueNow.copy(selection = TextRange(originalOffset))
                    lastCaret.value = originalOffset
                    currentValueChange.value(moved)
                    moved
                }
                contextMenu = contextMenuStateFor(maskedNow, effectiveValue, position)
            },
        )
    }
    val taps = remember(column, readOnly) {
        Modifier
            .markdownTaps(
                maskedOf = { currentMasked.value },
                layoutOf = { layout.value },
                column = column,
                toggleOnText = readOnly,
                onTapOffset = {
                    tapCaret.value = it
                    lastPointerTap.value = true
                },
                onToggleTask = { range, checked -> currentToggleTask.value(range, checked) },
                onOpenLink = { target -> currentOpenLink.value(target) },
                onLongPressLink = onLongPressLink?.let {
                    { target -> currentLongPressLink.value?.invoke(target) }
                },
                onCopyCode = { block ->
                    clipboard.setText(AnnotatedString(block.code))
                    copiedBlockStart.value = block.range.start
                },
            )
            .markdownHover(
                maskedOf = { currentMasked.value },
                layoutOf = { layout.value },
                toggleOnText = readOnly,
                onOverTarget = { overTarget.value = it },
                onHoveredTaskChange = { hoveredTaskStart = it },
            )
    }

    val density = LocalDensity.current
    val typography = VerseTheme.typography
    val bodyFontSizePx = with(density) { editorBody.fontSize.toPx() }
    val codeFontSizePx = with(density) { typography.editorCode.fontSize.toPx() }
    val headingFontSizesPx = remember(typography, density) {
        (1..6).map { level -> with(density) { typography.headingFor(level).fontSize.toPx() } }
    }
    val viewportPx = if (viewportHeight == Dp.Unspecified) 0f else with(density) { viewportHeight.toPx() }
    val currentViewportPx = rememberUpdatedState(viewportPx)

    val measurer = rememberTextMeasurer()
    val copyPainter = rememberVectorPainter(VerseIcons.Copy)
    val checkPainter = rememberVectorPainter(VerseIcons.Check)
    val labelStyle = VerseTheme.typography.uiSmall
    val checkPath = remember { Path() }
    val labelCache = remember(measurer, labelStyle) { mutableMapOf<String, TextLayoutResult>() }
    val listMarkerCache = remember(measurer, editorBody) { mutableMapOf<String, TextLayoutResult>() }
    val decorations = remember(
        colors,
        styles,
        moreHighlighting,
        measurer,
        copyPainter,
        checkPainter,
        labelStyle,
        editorBody,
        checkPath,
        labelCache,
        listMarkerCache,
        codeBlockCornerRadius,
        bodyFontSizePx,
        codeFontSizePx,
        headingFontSizesPx,
    ) {
        Modifier.drawBlockDecorations(
            maskedOf = { currentMasked.value },
            layoutOf = { layout.value },
            viewportTopPx = { currentViewportTop.value() },
            viewportHeightPx = { currentViewportPx.value },
            measurer = measurer,
            labelCache = labelCache,
            listMarkerCache = listMarkerCache,
            checkPath = checkPath,
            copyPainter = copyPainter,
            checkPainter = checkPainter,
            copiedBlockStartOf = { copiedBlockStart.value },
            inlineImagesOf = { currentInlineImages.value },
            labelStyle = labelStyle,
            listMarkerStyle = editorBody,
            codeBlockCornerRadius = codeBlockCornerRadius,
            bodyFontSizePx = bodyFontSizePx,
            codeFontSizePx = codeFontSizePx,
            headingFontSizesPx = headingFontSizesPx,
            codeBackground = colors.codeBackground,
            keyBackground = colors.surfaceHover,
            codeBorder = colors.border,
            labelColor = colors.textMuted,
            copiedColor = colors.statusSaved,
            outline = if (moreHighlighting) colors.heading else colors.textSecondary,
            fill = if (moreHighlighting) colors.heading else colors.accent,
            check = colors.textOnAccent,
            hoverOutline = if (moreHighlighting) colors.heading else colors.accent,
            hoverFill = if (moreHighlighting) colors.heading.copy(alpha = 0.85f) else colors.accent.copy(alpha = 0.85f),
            hoverSurface = colors.accentSubtle,
            hoveredTaskStartOf = { currentHoveredTaskStart.value },
            taskHoverProgressOf = { currentTaskHoverProgress.value },
            bullet = if (moreHighlighting) colors.heading else colors.listMarker,
            bulletNested = if (moreHighlighting) colors.heading else colors.listMarkerNested,
            bulletDeep = if (moreHighlighting) colors.heading else colors.listMarkerDeep,
            rule = colors.borderStrong,
            quoteBar = colors.quoteBar,
            headingDivider = colors.border.copy(alpha = 0.4f),
            calloutBackground = colors.calloutBackground,
            calloutAccentOf = styles::calloutAccentFor,
            tableLine = colors.border,
            tableHeader = colors.surfaceHover,
        )
    }
    val searchHighlights = remember(colors) {
        Modifier.drawSearchMatches(
            matchesOf = { currentMatches.value },
            activeMatchIndexOf = { currentActiveMatch.value },
            layoutOf = { layout.value },
            toTransformed = { currentMasked.value.mask.originalToTransformed(it) },
            viewportTopPx = { currentViewportTop.value() },
            viewportHeightPx = { currentViewportPx.value },
            matchColor = colors.selectionBackground,
            activeMatchColor = colors.accent.copy(alpha = ActiveMatchHighlightAlpha),
        )
    }
    val externalSelectionModifier = remember(externalSelection, colors.selectionBackground) {
        if (externalSelection != null) {
            Modifier.drawExternalSelection(
                rangeOf = { externalSelection },
                layoutOf = { layout.value },
                maskedOf = { currentMasked.value },
                color = colors.selectionBackground,
            )
        } else {
            Modifier
        }
    }
    val caretKeys = remember(column) {
        Modifier.verticalCaretKeys(
            valueOf = { currentValue.value },
            maskedOf = { currentMasked.value },
            layoutOf = { layout.value },
            column = column,
            onValueChange = { moved -> currentValueChange.value(moved) },
        )
    }
    val editingKeys = remember(readOnly) {
        if (readOnly) {
            Modifier
        } else {
            Modifier
                .editorHistoryKeys(
                    onUndoOf = { currentUndo.value },
                    onRedoOf = { currentRedo.value },
                )
                .pasteKeys(
                    onPasteOf = { currentPaste.value },
                )
                .tabIndentKeys(
                    onFormat = { action -> currentFormat.value(action) },
                )
                .selectionWrapKeys(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
                .deletePreviousWordKey(
                    onDeletePreviousWord = { currentFormat.value(FormatAction.DeletePreviousWord) },
                )
        }
    }
    val topKeys = remember {
        Modifier.backspaceAtStart(
            valueOf = { currentValue.value },
            handlerOf = { currentBackspaceAtStart.value },
        )
    }
    val listKeys = remember(continueLists) {
        if (continueLists) {
            Modifier
                .enterContinuesList(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
                .backspaceRemovesTaskMarker(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
        } else {
            Modifier
        }
    }
    val textStyle = remember(colors, editorBody) {
        editorBody.copy(color = colors.textPrimary)
    }
    val cursorBrush = remember(colors) { SolidColor(colors.caret) }
    val invisibleCursorBrush = remember(colors) { SolidColor(colors.caret.copy(alpha = 0f)) }
    val vimActive = vimEnabled && vimState != null
    val vimBlocksDirectTyping = vimActive && vimState.mode != VimMode.Insert
    val vimKeysModifier = remember(vimEnabled, readOnly, continueLists) {
        Modifier.vimKeys(
            enabled = vimEnabled,
            readOnly = readOnly,
            continueLists = continueLists,
            vimStateOf = { currentVimStateProvider.value?.invoke() ?: currentVimState.value ?: VimState() },
            valueOf = { currentVimValueProvider.value?.invoke() ?: currentValue.value },
            onVimResult = { result -> currentVimResult.value?.invoke(result) },
        )
    }

    val caretMargin = with(density) { VerseTheme.spacing.xl.toPx() }
    val bodyLineHeightPx = editorBody.lineHeightPx(density)
    val keyboardInset = rememberImeBottomPx()
    val bringCaretIntoView = remember { BringIntoViewRequester() }
    val caretScrollState = remember { CaretScrollState() }
    val highlight = remember { RevealHighlight() }
    val highlightScope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }
    val currentMaskedForScroll = rememberUpdatedState(masked)
    val currentViewportPxForScroll = rememberUpdatedState(viewportPx)
    val currentKeyboardInsetForScroll = rememberUpdatedState(keyboardInset)
    val currentRevealRequestForScroll = rememberUpdatedState(revealRequest)
    val currentIsFocusedForScroll = rememberUpdatedState(isFocused)
    val currentFieldTopForScroll = rememberUpdatedState(fieldTopPx)
    val textToolbar = LocalTextToolbar.current
    DisposableEffect(textToolbar, isFocused, readOnly, onPaste) {
        val popupToolbar = textToolbar as? PopupTextToolbar
        val pasteHandler = onPaste
        if (popupToolbar != null && isFocused && !readOnly && pasteHandler != null) {
            popupToolbar.activeEditorPasteHandler = { currentPaste.value?.invoke() }
            onDispose { popupToolbar.activeEditorPasteHandler = null }
        } else {
            onDispose { }
        }
    }
    val activeCaret = value.selection.end
    val hasSelection = value.selection.start != value.selection.end
    CaretScrollTracker(
        activeCaret = activeCaret,
        transformedCaret = masked.mask.originalToTransformed(activeCaret),
        expectedText = masked.mask.transformedText,
        originalText = value.text,
        layout = layout.value,
        viewportPx = viewportPx,
        keyboardInset = keyboardInset,
        revealRequest = revealRequest,
        isFocused = isFocused,
        scrollState = scrollState,
        fieldTopPx = fieldTopPx,
        caretMargin = caretMargin,
        bodyLineHeightPx = bodyLineHeightPx,
        lastPointerTap = lastPointerTap,
        caretScrollState = caretScrollState,
        bringCaretIntoView = bringCaretIntoView,
        highlight = highlight,
        highlightScope = highlightScope,
        hasSelection = hasSelection,
        isPointerDown = isPrimaryPointerDown.value,
    )

    val imeMirror = remember { ImeBufferMirror() }
    val dragGuard = remember { PointerDragSelectionGuard() }
    val displayedValue = if (externalSelection != null) {
        value.copy(selection = TextRange(value.selection.start.coerceIn(0, value.text.length)))
    } else {
        value
    }
    SideEffect {
        imeMirror.update(displayedValue.text, displayedValue.selection.start, displayedValue.selection.end)
        dragGuard.onComposed(displayedValue.selection)
    }

    var fieldCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentExternalSelection = rememberUpdatedState(externalSelection)
    val currentSelectionLayoutReady = rememberUpdatedState(onSelectionLayoutReady)
    val currentFocusedCaretChanged = rememberUpdatedState(onFocusedCaretChanged)
    SideEffect {
        currentSelectionLayoutReady.value?.invoke(fieldCoords, layout.value, masked, value.text.length)
        if (isFocused) {
            currentFocusedCaretChanged.value?.invoke(value.selection.start)
        }
    }

    var fieldOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val dropCursorTransformedOffset = remember(dragPointerInRoot, fieldOriginInRoot, layout.value) {
        val pointer = dragPointerInRoot ?: return@remember null
        val result = layout.value ?: return@remember null
        val local = pointer - fieldOriginInRoot
        if (local.y < -12f || local.y > result.size.height + 12f) return@remember null
        val clamped = Offset(
            x = local.x.coerceIn(0f, result.size.width.toFloat().coerceAtLeast(1f)),
            y = local.y.coerceIn(0f, result.size.height.toFloat().coerceAtLeast(1f)),
        )
        result.getOffsetForPosition(clamped).coerceIn(0, result.layoutInput.text.length)
    }
    LaunchedEffect(dropCursorTransformedOffset, masked) {
        val tOffset = dropCursorTransformedOffset
        if (tOffset != null) {
            onUpdateDropOffset?.invoke(masked.mask.transformedToOriginal(tOffset))
        }
    }

    val shouldCapitalize = displayedValue.selection.collapsed &&
        shouldCapitalizeAt(displayedValue.text, displayedValue.selection.start)
    val capitalizePrefixKey = if (
        displayedValue.selection.collapsed &&
        shouldCapitalizeAfterPrefix(displayedValue.text, displayedValue.selection.start)
    ) {
        displayedValue.text to displayedValue.selection.start
    } else {
        null
    }
    val slashQuery = remember(value.text, value.selection, readOnly) {
        if (!readOnly && value.selection.collapsed) {
            detectSlashQuery(value.text, value.selection.start)
        } else {
            null
        }
    }
    var dismissedSlashOffset by remember { mutableStateOf<Int?>(null) }
    if (dismissedSlashOffset != null && (slashQuery == null || slashQuery.slashOffset != dismissedSlashOffset)) {
        dismissedSlashOffset = null
    }
    val slashItems = remember(slashQuery?.query) {
        slashQuery?.let { filterSlashCommands(it.query) }.orEmpty()
    }
    val slashPopupOpen = slashQuery != null &&
        slashQuery.slashOffset != dismissedSlashOffset &&
        slashItems.isNotEmpty()
    var slashSelectedIndex by remember(slashQuery?.slashOffset, slashQuery?.query) {
        mutableStateOf(0)
    }
    val applySlashItem: (SlashCommandItem) -> Unit = { item ->
        val query = slashQuery
        if (query != null) {
            when {
                item.id == SlashCommandId.Image && attachActions != null -> {
                    val stripped = stripSlashQuery(value.text, query)
                    onImeFixup(TextFieldValue(stripped.text, TextRange(stripped.selection.start, stripped.selection.end)))
                    attachActions.onPickImage()
                }

                (item.id == SlashCommandId.BasicLink || item.id == SlashCommandId.CommonLink) && onInsertLink != null -> {
                    val stripped = stripSlashQuery(value.text, query)
                    onImeFixup(TextFieldValue(stripped.text, TextRange(stripped.selection.start, stripped.selection.end)))
                    onInsertLink()
                }

                item.id == SlashCommandId.Image -> {
                    val stripped = stripSlashQuery(value.text, query)
                    val pos = stripped.selection.start.coerceIn(0, stripped.text.length)
                    val placeholder = "![](image.png)"
                    val updated = stripped.text.replaceRange(pos, pos, placeholder)
                    val nextCaret = pos + placeholder.length
                    onImeFixup(TextFieldValue(updated, TextRange(nextCaret)))
                }

                else -> {
                    val edit = applySlashCommandEdit(value.text, query, item.id)
                    if (edit != null) {
                        onImeFixup(TextFieldValue(edit.text, TextRange(edit.selection.start, edit.selection.end)))
                    }
                }
            }
            dismissedSlashOffset = null
        }
    }
    Box(modifier = modifier) {
        ListAwareImeInput(
            mirror = imeMirror,
            enabled = continueLists && !readOnly,
            shouldCapitalize = shouldCapitalize,
            isFocused = isFocused,
            capitalizePrefixKey = capitalizePrefixKey,
        ) {
            BasicTextField(
                value = displayedValue,
                onValueChange = { next ->
                    val currentVim = currentVimStateProvider.value?.invoke() ?: currentVimState.value
                    if (vimEnabled && currentVim != null && currentVim.mode != VimMode.Insert && next.text != value.text) {
                        return@BasicTextField
                    }
                    val guarded = dragGuard.reconcile(value.text, next)
                    imeMirror.update(guarded.text, guarded.selection.start, guarded.selection.end)
                    if (guarded.text != value.text) {
                        column.x = null
                        tapCaret.value = null
                        lastPointerTap.value = false
                        contextMenu = null
                    }
                    val snapped = snapListMarkerCaret(
                        next = guarded,
                        previousCaret = lastCaret.value,
                        tapOffset = tapCaret.value,
                        masked = currentMasked.value,
                    )
                    imeMirror.update(snapped.text, snapped.selection.start, snapped.selection.end)
                    dragGuard.updateAnchorIfChanged(guarded.selection, snapped.selection)
                    tapCaret.value = null
                    lastCaret.value = snapped.selection.start
                    val activeVim = currentVimState.value
                    if (vimEnabled && activeVim != null && activeVim.mode == VimMode.Insert && activeVim.recordingChange && snapped.text != value.text) {
                        currentVimInsertTextDiff.value?.invoke(value.text, snapped.text, value.selection.end, snapped.selection.end)
                    }
                    if (imeMirror.applyingFixup) onImeFixup(snapped) else onValueChange(snapped)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        fieldOriginInRoot = it.positionInRoot()
                        fieldCoords = it
                        currentSelectionLayoutReady.value?.invoke(it, layout.value, masked, value.text.length)
                    }
                    .drawWithContent {
                        drawContent()
                        val tOffset = dropCursorTransformedOffset
                        val result = layout.value
                        if (tOffset != null && result != null) {
                            val rect = result.getCursorRect(tOffset.coerceIn(0, result.layoutInput.text.length))
                            val strokePx = 2.dp.toPx()
                            drawLine(
                                color = colors.accent,
                                start = Offset(rect.left, rect.top),
                                end = Offset(rect.left, rect.bottom),
                                strokeWidth = strokePx,
                            )
                        }
                    }
                    .testTag(VerseTestTags.EditorBody)
                    .bringIntoViewRequester(bringCaretIntoView)
                    .swallowChildBringIntoView()
                    .onFocusChanged { isFocused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        handleRichSelectionKey(
                            event = event,
                            text = value.text,
                            selection = value.selection,
                            readOnly = readOnly,
                            parser = copyParser,
                            onWriteRichClipboard = onWriteRichClipboard,
                            onFormat = onFormat,
                        )
                    }
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .trackPointerSelectionDrag(dragGuard, isPrimaryPointerDown)
                    .then(contextTaps)
                    .then(taps)
                    .pointerHoverIcon(
                        icon = if (overTarget.value) PointerIcon.Hand else PointerIcon.Default,
                        overrideDescendants = overTarget.value,
                    )
                    .then(decorations)
                    .then(searchHighlights)
                    .then(externalSelectionModifier)
                    .drawRevealHighlight(
                        highlight = highlight,
                        layoutOf = { layout.value },
                        toTransformed = { currentMasked.value.mask.originalToTransformed(it) },
                        color = colors.accent,
                    )
                    .drawVimBlockCursor(
                        enabled = vimActive,
                        isFocused = isFocused,
                        mode = vimState?.mode ?: VimMode.Normal,
                        caretOf = { currentValue.value.selection.end },
                        layoutOf = { layout.value },
                        toTransformed = { currentMasked.value.mask.originalToTransformed(it) },
                        color = colors.caret,
                    )
                    .onPreviewKeyEvent { event ->
                        if (slashPopupOpen && event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionDown -> {
                                    slashSelectedIndex = (slashSelectedIndex + 1) % slashItems.size
                                    return@onPreviewKeyEvent true
                                }

                                Key.DirectionUp -> {
                                    slashSelectedIndex = (slashSelectedIndex - 1 + slashItems.size) % slashItems.size
                                    return@onPreviewKeyEvent true
                                }

                                Key.Enter, Key.NumPadEnter -> {
                                    applySlashItem(slashItems[slashSelectedIndex.coerceIn(slashItems.indices)])
                                    return@onPreviewKeyEvent true
                                }

                                Key.Escape -> {
                                    dismissedSlashOffset = slashQuery?.slashOffset
                                    return@onPreviewKeyEvent true
                                }

                                else -> Unit
                            }
                        }
                        false
                    }
                    .then(vimKeysModifier)
                    .then(editingKeys)
                    .then(caretKeys)
                    .then(listKeys)
                    .then(topKeys)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            lastPointerTap.value = false
                        }
                        false
                    },
                textStyle = textStyle,
                cursorBrush = if (vimBlocksDirectTyping) invisibleCursorBrush else cursorBrush,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                visualTransformation = transformation,
                onTextLayout = { result ->
                    layout.value = result
                    currentSelectionLayoutReady.value?.invoke(fieldCoords, result, masked, value.text.length)
                    val latestValue = currentValue.value
                    val latestMasked = currentMaskedForScroll.value
                    val caret = latestValue.selection.end
                    applyCaretScrollSync(
                        activeCaret = caret,
                        transformedCaret = latestMasked.mask.originalToTransformed(caret),
                        expectedText = latestMasked.mask.transformedText,
                        result = result,
                        viewportPx = currentViewportPxForScroll.value,
                        keyboardInset = currentKeyboardInsetForScroll.value,
                        revealRequest = currentRevealRequestForScroll.value,
                        isFocused = currentIsFocusedForScroll.value,
                        scrollState = scrollState,
                        fieldTopPx = currentFieldTopForScroll.value(),
                        caretMargin = caretMargin,
                        bodyLineHeightPx = bodyLineHeightPx,
                        lastPointerTap = lastPointerTap,
                        caretScrollState = caretScrollState,
                        hasSelection = latestValue.selection.start != latestValue.selection.end,
                        isPointerDown = isPrimaryPointerDown.value,
                    )
                },
                readOnly = readOnly,
            )
        }

        MarkdownOverlays(
            masked = masked,
            value = value,
            layout = layout,
            showFormatPopup = showFormatPopup && externalSelection == null && contextMenu == null,
            isFocused = isFocused,
            suppressLineBadge = slashPopupOpen,
            readOnly = readOnly,
            viewportTopPx = viewportTopPx,
            viewportPx = viewportPx,
            onFormat = onFormat,
            onOpenLink = onOpenLink,
            onInsertLink = onInsertLink,
            attachActions = attachActions,
            pastedLinkPrompt = pastedLinkPrompt,
            onChangePastedLinkStyle = onChangePastedLinkStyle,
            onDismissPastedLinkPrompt = onDismissPastedLinkPrompt,
        )
        if (slashPopupOpen) {
            val activeSlash = slashQuery
            val result = layout.value
            if (activeSlash != null && result != null && masked.mask.originalText == value.text) {
                val stableAnchor = remember(activeSlash.slashOffset) { mutableStateOf<Rect?>(null) }
                if (result.layoutInput.text.text == masked.mask.transformedText) {
                    val transformedLen = result.layoutInput.text.length
                    val slashT = masked.mask.originalToTransformed(activeSlash.slashOffset)
                        .coerceIn(0, transformedLen)
                    val rect = result.getCursorRect(slashT)
                    if (stableAnchor.value == null) {
                        stableAnchor.value = rect
                    }
                }
                val resolvedAnchor = stableAnchor.value ?: run {
                    val transformedLen = result.layoutInput.text.length
                    val slashT = masked.mask.originalToTransformed(activeSlash.slashOffset)
                        .coerceIn(0, transformedLen)
                    result.getCursorRect(slashT)
                }
                SlashCommandPopup(
                    items = slashItems,
                    selectedIndex = slashSelectedIndex.coerceIn(slashItems.indices),
                    anchor = resolvedAnchor,
                    sessionKey = activeSlash.slashOffset,
                    onSelect = applySlashItem,
                    onHoverIndex = { slashSelectedIndex = it },
                    onDismiss = { dismissedSlashOffset = activeSlash.slashOffset },
                )
            }
        }
        contextMenu?.let { menuState ->
            val copiedSelection: () -> Unit = {
                val writer = onWriteRichClipboard
                val wrote = writer != null && writeRichSelection(
                    text = value.text,
                    selection = value.selection,
                    parser = copyParser,
                    onWriteRichClipboard = writer,
                )
                if (!wrote) {
                    val start = value.selection.min.coerceIn(0, value.text.length)
                    val end = value.selection.max.coerceIn(start, value.text.length)
                    if (end > start) clipboard.setText(AnnotatedString(value.text.substring(start, end)))
                }
            }
            val refocus: () -> Unit = {
                runCatching { focusRequester?.requestFocus() }
            }
            EditorContextMenu(
                state = menuState,
                readOnly = readOnly,
                canUndo = canUndo,
                canRedo = canRedo,
                onAction = { action ->
                    onFormat(action)
                    refocus()
                },
                onCut = {
                    copiedSelection()
                    onFormat(FormatAction.InsertText(""))
                    refocus()
                },
                onCopy = {
                    copiedSelection()
                    refocus()
                },
                onPaste = onPaste?.let { pasteAction ->
                    {
                        pasteAction()
                        refocus()
                    }
                },
                onInsertLink = onInsertLink,
                attachActions = attachActions,
                onCreateFileOfSelection = onCreateFileOfSelection,
                onUndo = onUndo,
                onRedo = onRedo,
                onDismiss = {
                    contextMenu = null
                },
            )
        }
    }
}

@Composable
private fun MarkdownOverlays(
    masked: MaskedDocument,
    value: TextFieldValue,
    layout: State<TextLayoutResult?>,
    showFormatPopup: Boolean,
    isFocused: Boolean,
    suppressLineBadge: Boolean = false,
    readOnly: Boolean,
    viewportTopPx: (() -> Float)? = null,
    viewportPx: Float = 0f,
    onFormat: (FormatAction) -> Unit,
    onOpenLink: (String) -> Unit,
    onInsertLink: (() -> Unit)? = null,
    attachActions: AttachActions? = null,
    pastedLinkPrompt: PastedLinkPrompt? = null,
    onChangePastedLinkStyle: ((LinkPasteStyle) -> Unit)? = null,
    onDismissPastedLinkPrompt: (() -> Unit)? = null,
) {
    val result = layout.value
    if (pastedLinkPrompt != null && result != null && onChangePastedLinkStyle != null && onDismissPastedLinkPrompt != null) {
        val anchorRect = remember(pastedLinkPrompt, masked, result) {
            val originalLen = masked.mask.originalText.length
            val transformedLen = result.layoutInput.text.length
            val startT = masked.mask.originalToTransformed(pastedLinkPrompt.range.start.coerceIn(0, originalLen))
                .coerceIn(0, transformedLen)
            val endT = masked.mask.originalToTransformed(pastedLinkPrompt.range.end.coerceIn(0, originalLen))
                .coerceIn(0, transformedLen)
            val startBox = result.getCursorRect(startT)
            val endBox = result.getCursorRect(endT)
            Rect(
                left = minOf(startBox.left, endBox.left),
                top = minOf(startBox.top, endBox.top),
                right = maxOf(startBox.right, endBox.right),
                bottom = maxOf(startBox.bottom, endBox.bottom),
            )
        }
        PasteLinkPopup(
            prompt = pastedLinkPrompt,
            anchor = anchorRect,
            onSelectStyle = onChangePastedLinkStyle,
            onDismiss = onDismissPastedLinkPrompt,
        )
        return
    }
    val popup = remember(masked, value.selection, result, showFormatPopup) {
        if (showFormatPopup) popupStateFor(masked, value, result) else null
    }
    popup?.let { state ->
        FormatPopup(
            state = state,
            onAction = onFormat,
            onOpenLink = onOpenLink,
            onInsertLink = onInsertLink,
            attachActions = attachActions,
        )
    }
    if (showFormatPopup && isFocused && !suppressLineBadge && !readOnly && value.selection.collapsed && result != null && masked.mask.originalText == value.text) {
        val text = value.text
        val caret = value.selection.start.coerceIn(0, text.length)
        val caretLine = lineRangeAt(text, caret)
        val headingLevel = headingLevelAt(masked.styles, caretLine.start)
        val lineMarker = lineMarkerKindAt(text, caretLine.start)
        if (headingLevel in 1..6 || lineMarker != LineMarkerKind.None) {
            val firstNonSpace = firstNonWhitespaceInLine(text, caretLine.start, caretLine.end)
            val transformedAnchor = masked.mask.originalToTransformed(firstNonSpace)
                .coerceIn(0, result.layoutInput.text.length)
            val lineIndex = result.getLineForOffset(transformedAnchor)
            val lineLeftPx = lineBlockLeftPx(
                masked = masked,
                line = caretLine,
                lineMarker = lineMarker,
                firstNonSpace = firstNonSpace,
                transformedAnchor = transformedAnchor,
                lineIndex = lineIndex,
                layout = result,
            )
            val lineTopPx = result.getLineTop(lineIndex)
            val lineBottomPx = result.getLineBottom(lineIndex)
            val visibleTop = viewportTopPx?.invoke()
            val isLineVisible = visibleTop == null ||
                (lineTopPx >= visibleTop && (viewportPx <= 0f || lineBottomPx <= visibleTop + viewportPx))
            if (isLineVisible) {
                LineBlockBadge(
                    headingLevel = headingLevel,
                    lineMarker = lineMarker,
                    lineLeftPx = lineLeftPx,
                    lineTopPx = lineTopPx,
                    lineBottomPx = lineBottomPx,
                    offsetForAction = caretLine.start,
                    onAction = onFormat,
                )
            }
        }
        val linkEntry = masked.links.firstOrNull { caret in it.range.start..it.range.end }
        val linkRange = inlineLinkAt(text, caret) ?: linkEntry?.range
        val parsedLink = linkRange?.let { parseLinkParts(text, it) }
        val linkTarget = parsedLink?.second ?: linkEntry?.target
        if (linkRange != null && !linkTarget.isNullOrBlank()) {
            val linkBox = boundingBoxOf(
                result,
                masked.transformedRangeOf(linkRange),
                result.layoutInput.text.length,
            )
            val visibleTop = viewportTopPx?.invoke()
            val isLinkVisible = linkBox != null && (
                visibleTop == null ||
                    (linkBox.top >= visibleTop && (viewportPx <= 0f || linkBox.bottom <= visibleTop + viewportPx))
                )
            if (isLinkVisible && linkBox != null) {
                LinkCaretBadge(
                    linkRange = linkRange,
                    linkLabel = parsedLink?.first.orEmpty(),
                    linkTarget = linkTarget,
                    anchor = linkBox,
                    onAction = onFormat,
                    onOpenLink = onOpenLink,
                )
            }
        }
    }
}

private fun lineBlockLeftPx(
    masked: MaskedDocument,
    line: MdRange,
    lineMarker: LineMarkerKind,
    firstNonSpace: Int,
    transformedAnchor: Int,
    lineIndex: Int,
    layout: TextLayoutResult,
): Float {
    val transformed = layout.layoutInput.text.text
    val limit = transformed.length
    if (lineMarker == LineMarkerKind.Task) {
        val task = masked.tasks.firstOrNull { it.range.start >= line.start && it.range.end <= line.end }
        if (task != null) {
            val range = masked.transformedRangeOf(task.range)
            val boxOffset = range.start + range.length / 2
            if (transformed.getOrNull(boxOffset) == TaskBoxPlaceholder) {
                val glyph = boundingBoxOf(layout, MdRange(boxOffset, boxOffset + 1), limit)
                if (glyph != null) return glyph.left
            }
        }
    } else if (lineMarker == LineMarkerKind.Bullet || lineMarker == LineMarkerKind.Ordered) {
        val marker = masked.styles.firstOrNull {
            it.kind == StyleKind.ListMarker && it.range.start >= line.start && it.range.end <= line.end
        }
        if (marker != null) {
            val range = masked.transformedRangeOf(marker.range)
            val placeholderIndex = listMarkerPlaceholderIndexIn(transformed, range.start, range.end)
            if (placeholderIndex >= 0) {
                val glyph = boundingBoxOf(layout, MdRange(placeholderIndex, placeholderIndex + 1), limit)
                if (glyph != null) {
                    return if (lineMarker == LineMarkerKind.Bullet) {
                        (glyph.left + glyph.right) / 2f - glyph.width * 0.18f
                    } else {
                        glyph.left
                    }
                }
            }
        }
    }
    return if (firstNonSpace > line.start) {
        layout.getHorizontalPosition(transformedAnchor, usePrimaryDirection = true)
    } else {
        layout.getLineLeft(lineIndex)
    }
}

private fun firstNonWhitespaceInLine(text: String, lineStart: Int, lineEnd: Int): Int {
    val start = lineStart.coerceIn(0, text.length)
    val end = lineEnd.coerceIn(start, text.length)
    var index = start
    while (index < end && (text[index] == ' ' || text[index] == '\t')) {
        index++
    }
    return if (index < end) index else start
}

private fun popupStateFor(
    masked: MaskedDocument,
    value: TextFieldValue,
    layout: TextLayoutResult?,
): FormatPopupState? {
    if (layout == null) return null
    val text = masked.mask.originalText
    if (text != value.text) return null
    return selectionPopupState(masked, value, layout)
}

private fun selectionPopupState(
    masked: MaskedDocument,
    value: TextFieldValue,
    layout: TextLayoutResult,
): FormatPopupState? {
    val selection = value.selection
    if (selection.collapsed) return null
    return inlinePopupState(masked, MdRange(selection.min, selection.max), layout)
}

private fun inlinePopupState(
    masked: MaskedDocument,
    range: MdRange,
    layout: TextLayoutResult,
): FormatPopupState? {
    val length = layout.layoutInput.text.length
    val box = boundingBoxOf(layout, masked.transformedRangeOf(range), length) ?: return null
    val text = masked.mask.originalText
    val start = range.start.coerceIn(0, text.length)
    val end = range.end.coerceIn(start, text.length)
    val linkEntry = masked.links.firstOrNull { start in it.range.start..it.range.end && end <= it.range.end }
    val linkRange = inlineLinkAt(text, start) ?: linkEntry?.range
    val parsedParts = linkRange?.let { parseLinkParts(text, it) }
    return FormatPopupState(
        range = range,
        anchor = box,
        formats = inlineFormatsCovering(masked.styles, range),
        headingLevel = headingLevelAt(masked.styles, range.start),
        lineMarker = lineMarkerKindAt(text, range.start),
        alignment = alignmentAt(text, range.start),
        sourceText = text.substring(start, end),
        isLink = linkRange != null,
        linkRange = linkRange,
        linkLabel = parsedParts?.first ?: "",
        linkTarget = parsedParts?.second ?: linkEntry?.target,
    )
}

private fun markerGlyphRange(masked: MaskedDocument, line: MdRange): MdRange? {
    masked.tasks
        .firstOrNull { it.range.start >= line.start && it.range.end <= line.end }
        ?.let { return it.range }
    return masked.styles
        .firstOrNull {
            it.kind == StyleKind.ListMarker &&
                it.range.start >= line.start &&
                it.range.end <= line.end
        }
        ?.range
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RawMarkdownField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onImeFixup: (TextFieldValue) -> Unit = onValueChange,
    onFormat: (FormatAction) -> Unit,
    onBackspaceAtStart: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    readOnly: Boolean = false,
    continueLists: Boolean = true,
    revealRequest: RevealRequest? = null,
    viewportHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    findMatches: List<IntRange> = emptyList(),
    activeFindMatchIndex: Int = -1,
    viewportTopPx: () -> Float = { 0f },
    onPaste: (() -> Unit)? = null,
    dragPointerInRoot: Offset? = null,
    onUpdateDropOffset: ((Int?) -> Unit)? = null,
    scrollState: ScrollState? = null,
    fieldTopPx: () -> Float = { 0f },
    onCopySelection: ((String) -> Unit)? = null,
    document: MdDocument = MdDocument.Empty,
    onInsertLink: (() -> Unit)? = null,
    attachActions: AttachActions? = null,
    onCreateFileOfSelection: (() -> Unit)? = null,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    vimEnabled: Boolean = false,
    vimState: VimState? = null,
    onVimResult: ((VimStepResult) -> Unit)? = null,
    onVimInsertTextDiff: ((before: String, after: String, caretBefore: Int, caretAfter: Int) -> Unit)? = null,
    vimStateProvider: (() -> VimState)? = null,
    vimValueProvider: (() -> TextFieldValue)? = null,
) {
    val colors = VerseTheme.colors
    val copyParser = remember { MarkdownParser() }
    val clipboard = LocalClipboardManager.current
    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val caretMargin = with(density) { VerseTheme.spacing.xl.toPx() }
    val bodyLineHeightPx = VerseTheme.typography.editorRaw.lineHeightPx(density)
    val keyboardInset = rememberImeBottomPx()
    val bringCaretIntoView = remember { BringIntoViewRequester() }
    val lastPointerTap = remember { mutableStateOf(false) }
    val currentValue = rememberUpdatedState(value)
    val currentValueChange = rememberUpdatedState(onValueChange)
    val currentBackspaceAtStart = rememberUpdatedState(onBackspaceAtStart)
    val currentFormat = rememberUpdatedState(onFormat)
    val currentUndo = rememberUpdatedState(onUndo)
    val currentRedo = rememberUpdatedState(onRedo)
    val currentPaste = rememberUpdatedState(onPaste)
    val currentMatches = rememberUpdatedState(findMatches)
    val currentActiveMatch = rememberUpdatedState(activeFindMatchIndex)
    val currentViewportTop = rememberUpdatedState(viewportTopPx)
    val viewportPx = if (viewportHeight == Dp.Unspecified) 0f else with(density) { viewportHeight.toPx() }
    val currentVimState = rememberUpdatedState(vimState)
    val currentVimResult = rememberUpdatedState(onVimResult)
    val currentVimInsertTextDiff = rememberUpdatedState(onVimInsertTextDiff)
    val currentVimStateProvider = rememberUpdatedState(vimStateProvider)
    val currentVimValueProvider = rememberUpdatedState(vimValueProvider)
    val cursorBrush = remember(colors) { SolidColor(colors.caret) }
    val invisibleCursorBrush = remember(colors) { SolidColor(colors.caret.copy(alpha = 0f)) }
    val vimActive = vimEnabled && vimState != null
    val vimBlocksDirectTyping = vimActive && vimState.mode != VimMode.Insert
    val vimKeysModifier = remember(vimEnabled, readOnly, continueLists) {
        Modifier.vimKeys(
            enabled = vimEnabled,
            readOnly = readOnly,
            continueLists = continueLists,
            vimStateOf = { currentVimStateProvider.value?.invoke() ?: currentVimState.value ?: VimState() },
            valueOf = { currentVimValueProvider.value?.invoke() ?: currentValue.value },
            onVimResult = { result -> currentVimResult.value?.invoke(result) },
        )
    }
    val currentViewportPx = rememberUpdatedState(viewportPx)

    val editingKeys = remember(readOnly) {
        if (readOnly) {
            Modifier
        } else {
            Modifier
                .editorHistoryKeys(
                    onUndoOf = { currentUndo.value },
                    onRedoOf = { currentRedo.value },
                )
                .pasteKeys(
                    onPasteOf = { currentPaste.value },
                )
                .tabIndentKeys(
                    onFormat = { action -> currentFormat.value(action) },
                )
                .selectionWrapKeys(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
                .deletePreviousWordKey(
                    onDeletePreviousWord = { currentFormat.value(FormatAction.DeletePreviousWord) },
                )
        }
    }
    val listKeys = remember(continueLists) {
        if (continueLists) {
            Modifier
                .enterContinuesList(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
                .backspaceRemovesTaskMarker(
                    valueOf = { currentValue.value },
                    onFormat = { action -> currentFormat.value(action) },
                )
        } else {
            Modifier
        }
    }
    val topKeys = remember {
        Modifier.backspaceAtStart(
            valueOf = { currentValue.value },
            handlerOf = { currentBackspaceAtStart.value },
        )
    }
    val searchHighlights = remember(colors) {
        Modifier.drawSearchMatches(
            matchesOf = { currentMatches.value },
            activeMatchIndexOf = { currentActiveMatch.value },
            layoutOf = { layout.value },
            toTransformed = { it },
            viewportTopPx = { currentViewportTop.value() },
            viewportHeightPx = { currentViewportPx.value },
            matchColor = colors.selectionBackground,
            activeMatchColor = colors.accent.copy(alpha = ActiveMatchHighlightAlpha),
        )
    }
    var contextMenu by remember { mutableStateOf<FormatPopupState?>(null) }
    val contextTaps = remember {
        Modifier.markdownContextMenu(
            layoutOf = { layout.value },
            onRequest = request@{ position ->
                val result = layout.value ?: return@request
                val valueNow = currentValue.value
                val offset = result.getOffsetForPosition(position)
                    .coerceIn(0, result.layoutInput.text.length)
                val selection = valueNow.selection
                val insideSelection = !selection.collapsed && offset in selection.min..selection.max
                val effectiveValue = if (insideSelection) {
                    valueNow
                } else {
                    val moved = valueNow.copy(selection = TextRange(offset))
                    currentValueChange.value(moved)
                    moved
                }
                val doc = if (document.text == valueNow.text) {
                    document
                } else {
                    copyParser.parse(valueNow.text, includeBlocks = false)
                }
                contextMenu = rawContextMenuStateFor(doc, effectiveValue, position)
            },
        )
    }
    val highlight = remember { RevealHighlight() }
    val highlightScope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }
    val caretScrollState = remember { CaretScrollState() }
    val currentKeyboardInsetForScroll = rememberUpdatedState(keyboardInset)
    val currentRevealRequestForScroll = rememberUpdatedState(revealRequest)
    val currentIsFocusedForScroll = rememberUpdatedState(isFocused)
    val currentFieldTopForScroll = rememberUpdatedState(fieldTopPx)
    val textToolbar = LocalTextToolbar.current
    DisposableEffect(textToolbar, isFocused, readOnly, onPaste) {
        val popupToolbar = textToolbar as? PopupTextToolbar
        val pasteHandler = onPaste
        if (popupToolbar != null && isFocused && !readOnly && pasteHandler != null) {
            popupToolbar.activeEditorPasteHandler = { currentPaste.value?.invoke() }
            onDispose { popupToolbar.activeEditorPasteHandler = null }
        } else {
            onDispose { }
        }
    }
    val activeCaret = value.selection.end
    val hasSelection = value.selection.start != value.selection.end
    val isPrimaryPointerDown = remember { mutableStateOf(false) }
    CaretScrollTracker(
        activeCaret = activeCaret,
        transformedCaret = activeCaret,
        expectedText = value.text,
        originalText = value.text,
        layout = layout.value,
        viewportPx = viewportPx,
        keyboardInset = keyboardInset,
        revealRequest = revealRequest,
        isFocused = isFocused,
        scrollState = scrollState,
        fieldTopPx = fieldTopPx,
        caretMargin = caretMargin,
        bodyLineHeightPx = bodyLineHeightPx,
        lastPointerTap = lastPointerTap,
        caretScrollState = caretScrollState,
        bringCaretIntoView = bringCaretIntoView,
        highlight = highlight,
        highlightScope = highlightScope,
        hasSelection = hasSelection,
        isPointerDown = isPrimaryPointerDown.value,
    )
    val imeMirror = remember { ImeBufferMirror() }
    SideEffect { imeMirror.update(value.text, value.selection.start, value.selection.end) }
    val rawTransformation = remember(value.text) { RtlOnlyVisualTransformation(value.text) }
    var rawOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val rawDropOffset = remember(dragPointerInRoot, rawOriginInRoot, layout.value) {
        val pointer = dragPointerInRoot ?: return@remember null
        val result = layout.value ?: return@remember null
        val local = pointer - rawOriginInRoot
        if (local.y < -12f || local.y > result.size.height + 12f) return@remember null
        val clamped = Offset(
            x = local.x.coerceIn(0f, result.size.width.toFloat().coerceAtLeast(1f)),
            y = local.y.coerceIn(0f, result.size.height.toFloat().coerceAtLeast(1f)),
        )
        result.getOffsetForPosition(clamped).coerceIn(0, result.layoutInput.text.length)
    }
    LaunchedEffect(rawDropOffset) {
        if (rawDropOffset != null) {
            onUpdateDropOffset?.invoke(rawDropOffset)
        }
    }
    val shouldCapitalize = value.selection.collapsed &&
        shouldCapitalizeAt(value.text, value.selection.start)
    val capitalizePrefixKey = if (
        value.selection.collapsed &&
        shouldCapitalizeAfterPrefix(value.text, value.selection.start)
    ) {
        value.text to value.selection.start
    } else {
        null
    }
    val dragGuard = remember { PointerDragSelectionGuard() }
    SideEffect { dragGuard.onComposed(value.selection) }
    Box(modifier = modifier) {
        ListAwareImeInput(
            mirror = imeMirror,
            enabled = continueLists && !readOnly,
            shouldCapitalize = shouldCapitalize,
            isFocused = isFocused,
            capitalizePrefixKey = capitalizePrefixKey,
        ) {
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    val currentVim = currentVimStateProvider.value?.invoke() ?: currentVimState.value
                    if (vimEnabled && currentVim != null && currentVim.mode != VimMode.Insert && next.text != value.text) {
                        return@BasicTextField
                    }
                    val guarded = dragGuard.reconcile(value.text, next)
                    imeMirror.update(guarded.text, guarded.selection.start, guarded.selection.end)
                    if (guarded.text != value.text) {
                        lastPointerTap.value = false
                        contextMenu = null
                    }
                    val activeVim = currentVimState.value
                    if (vimEnabled && activeVim != null && activeVim.mode == VimMode.Insert && activeVim.recordingChange && guarded.text != value.text) {
                        currentVimInsertTextDiff.value?.invoke(value.text, guarded.text, value.selection.end, guarded.selection.end)
                    }
                    if (imeMirror.applyingFixup) onImeFixup(guarded) else onValueChange(guarded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { rawOriginInRoot = it.positionInRoot() }
                    .drawWithContent {
                        drawContent()
                        val offset = rawDropOffset
                        val result = layout.value
                        if (offset != null && result != null) {
                            val rect = result.getCursorRect(offset.coerceIn(0, result.layoutInput.text.length))
                            val strokePx = 2.dp.toPx()
                            drawLine(
                                color = colors.accent,
                                start = Offset(rect.left, rect.top),
                                end = Offset(rect.left, rect.bottom),
                                strokeWidth = strokePx,
                            )
                        }
                    }
                    .testTag(VerseTestTags.EditorBody)
                    .bringIntoViewRequester(bringCaretIntoView)
                    .swallowChildBringIntoView()
                    .onFocusChanged { isFocused = it.isFocused }
                    .trackPointerSelectionDrag(dragGuard, isPrimaryPointerDown)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                            lastPointerTap.value = true
                        }
                    }
                    .then(contextTaps)
                    .then(searchHighlights)
                .drawRevealHighlight(
                    highlight = highlight,
                    layoutOf = { layout.value },
                    toTransformed = { it },
                    color = colors.accent,
                )
                .drawVimBlockCursor(
                    enabled = vimActive,
                    isFocused = isFocused,
                    mode = vimState?.mode ?: VimMode.Normal,
                    caretOf = { currentValue.value.selection.end },
                    layoutOf = { layout.value },
                    toTransformed = { it },
                    color = colors.caret,
                )
                .onPreviewKeyEvent { event ->
                    handlePlainCopyKey(
                        event = event,
                        text = value.text,
                        selection = value.selection,
                        readOnly = readOnly,
                        onCopySelection = onCopySelection,
                        onFormat = onFormat,
                    )
                }
                .then(vimKeysModifier)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(editingKeys)
                .then(listKeys)
                .then(topKeys)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        lastPointerTap.value = false
                    }
                    false
                },
            textStyle = VerseTheme.typography.editorRaw.copy(color = colors.textPrimary),
            cursorBrush = if (vimBlocksDirectTyping) invisibleCursorBrush else cursorBrush,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            visualTransformation = rawTransformation,
            onTextLayout = { result ->
                layout.value = result
                val latestValue = currentValue.value
                val caret = latestValue.selection.end
                applyCaretScrollSync(
                    activeCaret = caret,
                    transformedCaret = caret,
                    expectedText = latestValue.text,
                    result = result,
                    viewportPx = currentViewportPx.value,
                    keyboardInset = currentKeyboardInsetForScroll.value,
                    revealRequest = currentRevealRequestForScroll.value,
                    isFocused = currentIsFocusedForScroll.value,
                    scrollState = scrollState,
                    fieldTopPx = currentFieldTopForScroll.value(),
                    caretMargin = caretMargin,
                    bodyLineHeightPx = bodyLineHeightPx,
                    lastPointerTap = lastPointerTap,
                    caretScrollState = caretScrollState,
                    hasSelection = latestValue.selection.start != latestValue.selection.end,
                    isPointerDown = isPrimaryPointerDown.value,
                )
            },
            readOnly = readOnly,
        )
        }
        contextMenu?.let { menuState ->
            val copiedSelection: () -> Unit = {
                val start = value.selection.min.coerceIn(0, value.text.length)
                val end = value.selection.max.coerceIn(start, value.text.length)
                if (end > start) {
                    val selected = value.text.substring(start, end)
                    val copier = onCopySelection
                    if (copier != null) {
                        copier(selected)
                    } else {
                        clipboard.setText(AnnotatedString(selected))
                    }
                }
            }
            val refocus: () -> Unit = {
                runCatching { focusRequester?.requestFocus() }
            }
            EditorContextMenu(
                state = menuState,
                readOnly = readOnly,
                canUndo = canUndo,
                canRedo = canRedo,
                onAction = { action ->
                    onFormat(action)
                    refocus()
                },
                onCut = {
                    copiedSelection()
                    onFormat(FormatAction.InsertText(""))
                    refocus()
                },
                onCopy = {
                    copiedSelection()
                    refocus()
                },
                onPaste = onPaste?.let { pasteAction ->
                    {
                        pasteAction()
                        refocus()
                    }
                },
                onInsertLink = onInsertLink,
                attachActions = attachActions,
                onCreateFileOfSelection = onCreateFileOfSelection,
                onUndo = onUndo,
                onRedo = onRedo,
                onDismiss = {
                    contextMenu = null
                },
            )
        }
    }
}

private fun Modifier.swallowChildBringIntoView(): Modifier = this then SwallowChildBringIntoViewElement

private object SwallowChildBringIntoViewElement : ModifierNodeElement<SwallowChildBringIntoViewNode>() {
    override fun create(): SwallowChildBringIntoViewNode = SwallowChildBringIntoViewNode()

    override fun update(node: SwallowChildBringIntoViewNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "swallowChildBringIntoView"
    }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = 0
}

private class SwallowChildBringIntoViewNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) = Unit
}

private class CaretColumn {
    var x: Float? = null
}

private sealed interface TapTarget {
    data class Task(val task: MdTask) : TapTarget
    data class Link(val link: MdLink) : TapTarget
    data class Image(val image: MdImage) : TapTarget
    data class CopyCode(val block: MdCodeBlock) : TapTarget
}

private fun snapListMarkerCaret(
    next: TextFieldValue,
    previousCaret: Int,
    tapOffset: Int?,
    masked: MaskedDocument,
): TextFieldValue {
    if (!next.selection.collapsed) return next
    val caret = next.selection.start
    val line = lineRangeAt(next.text, caret)
    val hasRenderedMarker = masked.tasks.any { it.range.start >= line.start && it.range.end <= line.end } ||
        masked.styles.any { styled ->
            if (styled.kind != StyleKind.ListMarker) return@any false
            if (styled.range.start < line.start || styled.range.end > line.end) return@any false
            val transformedRange = masked.transformedRangeOf(styled.range)
            listMarkerPlaceholderIndexIn(
                masked.mask.transformedText,
                transformedRange.start,
                transformedRange.end,
            ) >= 0
        }
    if (!hasRenderedMarker) return next
    val range = listMarkerCaretRange(next.text, line) ?: return next
    val markerTransformedStart = masked.mask.originalToTransformed(range.start)
    if (caret == range.start && tapOffset != null) {
        val isEmptyMarkerLine = line.end == range.end
        if (tapOffset > markerTransformedStart + 1 || (isEmptyMarkerLine && tapOffset > markerTransformedStart)) {
            return next.copy(selection = TextRange(range.end))
        }
    }
    if (caret <= range.start || caret >= range.end) return next
    val tappedAfter = tapOffset?.let { offset ->
        offset > markerTransformedStart
    }
    val target = caretTargetForTaskRange(range, caret, previousCaret, tappedAfter)
    if (target == caret) return next
    return next.copy(selection = TextRange(target))
}

private fun contextMenuStateFor(
    masked: MaskedDocument,
    value: TextFieldValue,
    anchor: Offset,
): FormatPopupState? {
    val text = masked.mask.originalText
    if (text != value.text) return null
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val range = MdRange(start, end)
    val linkEntry = masked.links.firstOrNull { start in it.range.start..it.range.end && end <= it.range.end }
    val linkRange = inlineLinkAt(text, start) ?: linkEntry?.range
    val parsedParts = linkRange?.let { parseLinkParts(text, it) }
    return FormatPopupState(
        range = range,
        anchor = Rect(anchor.x, anchor.y, anchor.x, anchor.y),
        formats = inlineFormatsCovering(masked.styles, range),
        headingLevel = headingLevelAt(masked.styles, range.start),
        lineMarker = lineMarkerKindAt(text, range.start),
        alignment = alignmentAt(text, range.start),
        sourceText = text.substring(start, end),
        isLink = linkRange != null,
        linkRange = linkRange,
        linkLabel = parsedParts?.first ?: "",
        linkTarget = parsedParts?.second ?: linkEntry?.target,
    )
}

internal class PointerDragSelectionGuard {
    private var dragActive: Boolean = false
    private var awaitingPressStart: Boolean = false
    private var needsRecomposeSync: Boolean = false
    private var anchorSelection: TextRange? = null
    private var expectedComposedSelection: TextRange? = null

    fun onPrimaryPress(shiftPressed: Boolean, isTouch: Boolean = false) {
        if (!isTouch && shiftPressed) {
            reset()
            return
        }
        dragActive = true
        awaitingPressStart = true
        needsRecomposeSync = false
        anchorSelection = null
        expectedComposedSelection = null
    }

    fun onPointerMove(primaryPressed: Boolean, isTouch: Boolean = false) {
        if (!primaryPressed) {
            reset()
            return
        }
        if (!isTouch && awaitingPressStart) {
            awaitingPressStart = false
        }
    }

    fun onPointerRelease() {
        reset()
    }

    fun onComposed(selection: TextRange) {
        val expected = expectedComposedSelection ?: return
        if (selection == expected) {
            needsRecomposeSync = false
            expectedComposedSelection = null
        }
    }

    fun reconcile(previousText: String, next: TextFieldValue): TextFieldValue {
        if (!dragActive) return next
        if (next.text != previousText) {
            reset()
            return next
        }
        if (awaitingPressStart) {
            awaitingPressStart = false
            anchorSelection = next.selection
            needsRecomposeSync = true
            expectedComposedSelection = next.selection
            return next
        }
        if (!needsRecomposeSync) return next
        val anchor = anchorSelection ?: return next
        val dragEnd = next.selection.end
        val corrected = when {
            anchor.collapsed -> TextRange(anchor.start, dragEnd)
            dragEnd >= anchor.max -> TextRange(anchor.min, dragEnd)
            dragEnd <= anchor.min -> TextRange(anchor.max, dragEnd)
            else -> anchor
        }
        expectedComposedSelection = corrected
        return if (corrected == next.selection) next else next.copy(selection = corrected)
    }

    fun updateAnchorIfChanged(beforeSnap: TextRange, afterSnap: TextRange) {
        if (!dragActive || beforeSnap == afterSnap) return
        if (anchorSelection == beforeSnap) {
            anchorSelection = afterSnap
        }
        if (expectedComposedSelection == beforeSnap) {
            expectedComposedSelection = afterSnap
        }
    }

    fun reset() {
        dragActive = false
        awaitingPressStart = false
        needsRecomposeSync = false
        anchorSelection = null
        expectedComposedSelection = null
    }
}

internal fun Modifier.trackPointerSelectionDrag(
    guard: PointerDragSelectionGuard,
    isPrimaryPointerDown: MutableState<Boolean>? = null,
): Modifier =
    pointerInput(guard, isPrimaryPointerDown) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val isTouch = event.changes.any { it.type == PointerType.Touch }
                val isPressed = if (isTouch) {
                    event.changes.any { it.pressed }
                } else {
                    event.buttons.isPrimaryPressed
                }
                when (event.type) {
                    PointerEventType.Press -> {
                        if (!event.buttons.isSecondaryPressed && event.changes.any { it.pressed }) {
                            isPrimaryPointerDown?.value = true
                        }
                        if (isPressed) {
                            guard.onPrimaryPress(
                                shiftPressed = !isTouch && event.keyboardModifiers.isShiftPressed,
                                isTouch = isTouch,
                            )
                        }
                    }
                    PointerEventType.Move -> {
                        if (event.changes.none { it.pressed }) {
                            isPrimaryPointerDown?.value = false
                        }
                        guard.onPointerMove(
                            primaryPressed = isPressed,
                            isTouch = isTouch,
                        )
                    }
                    PointerEventType.Release -> {
                        if (event.changes.none { it.pressed }) {
                            isPrimaryPointerDown?.value = false
                        }
                        if (!isTouch || event.changes.none { it.pressed }) {
                            guard.onPointerRelease()
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

private fun Modifier.markdownContextMenu(
    layoutOf: () -> TextLayoutResult?,
    onRequest: (Offset) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
            val change = event.changes.firstOrNull() ?: continue
            if (layoutOf() != null) {
                onRequest(change.position)
                event.changes.forEach { it.consume() }
            }
        }
    }
}

private fun rawContextMenuStateFor(
    document: MdDocument,
    value: TextFieldValue,
    anchor: Offset,
): FormatPopupState? {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val range = MdRange(start, end)
    val linkEntry = document.links.firstOrNull { start in it.range.start..it.range.end && end <= it.range.end }
    val linkRange = inlineLinkAt(text, start) ?: linkEntry?.range
    val parsedParts = linkRange?.let { parseLinkParts(text, it) }
    return FormatPopupState(
        range = range,
        anchor = Rect(anchor.x, anchor.y, anchor.x, anchor.y),
        formats = inlineFormatsCovering(document.styles, range),
        headingLevel = headingLevelAt(document.styles, range.start),
        lineMarker = lineMarkerKindAt(text, range.start),
        alignment = alignmentAt(text, range.start),
        sourceText = text.substring(start, end),
        isLink = linkRange != null,
        linkRange = linkRange,
        linkLabel = parsedParts?.first ?: "",
        linkTarget = parsedParts?.second ?: linkEntry?.target,
    )
}

private fun Modifier.markdownTaps(
    maskedOf: () -> MaskedDocument,
    layoutOf: () -> TextLayoutResult?,
    column: CaretColumn,
    toggleOnText: Boolean,
    onTapOffset: (Int) -> Unit,
    onToggleTask: (MdRange, Boolean) -> Unit,
    onOpenLink: (String) -> Unit,
    onLongPressLink: ((String) -> Unit)? = null,
    onCopyCode: (MdCodeBlock) -> Unit,
): Modifier = pointerInput(toggleOnText, onLongPressLink != null) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
        column.x = null
        val layout = layoutOf() ?: return@awaitEachGesture
        val masked = maskedOf()
        onTapOffset(layout.getOffsetForPosition(down.position))
        val target = targetAt(masked, layout, down.position, toggleOnText) ?: return@awaitEachGesture
        if (target is TapTarget.Link || target is TapTarget.Image) {
            var last = down.position
            var travelled = 0f
            val linkTarget = when (target) {
                is TapTarget.Link -> target.link.target
                is TapTarget.Image -> target.image.linkTarget ?: target.image.target
                else -> null
            }
            if (onLongPressLink != null && linkTarget != null) {
                val liftedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                        travelled += (change.position - last).getDistance()
                        last = change.position
                        if (travelled > slop) return@withTimeoutOrNull true
                        if (!change.pressed) {
                            val hasNavModifier = event.keyboardModifiers.isCtrlPressed ||
                                event.keyboardModifiers.isMetaPressed
                            if (hasNavModifier && targetAt(masked, layout, last, toggleOnText) == target) {
                                change.consume()
                                onOpenLink(linkTarget)
                            }
                            return@withTimeoutOrNull true
                        }
                    }
                    @Suppress("UNREACHABLE_CODE")
                    false
                }
                if (liftedEarly == null && travelled <= slop) {
                    onLongPressLink(linkTarget)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                    }
                }
                return@awaitEachGesture
            }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                travelled += (change.position - last).getDistance()
                last = change.position
                if (travelled > slop) return@awaitEachGesture
                if (!change.pressed) {
                    val hasNavModifier = event.keyboardModifiers.isCtrlPressed ||
                        event.keyboardModifiers.isMetaPressed
                    if (hasNavModifier && targetAt(masked, layout, last, toggleOnText) == target) {
                        change.consume()
                        if (linkTarget != null) onOpenLink(linkTarget)
                    }
                    return@awaitEachGesture
                }
            }
        }
        down.consume()
        var last = down.position
        var travelled = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            travelled += (change.position - last).getDistance()
            last = change.position
            if (travelled > slop) return@awaitEachGesture
            change.consume()
            if (!change.pressed) break
        }
        if (targetAt(masked, layout, last, toggleOnText) != target) return@awaitEachGesture
        when (target) {
            is TapTarget.Task -> onToggleTask(target.task.range, !target.task.checked)
            is TapTarget.CopyCode -> onCopyCode(target.block)
            is TapTarget.Link -> onOpenLink(target.link.target)
            is TapTarget.Image -> onOpenLink(target.image.linkTarget ?: target.image.target)
        }
    }
}

private fun Modifier.markdownHover(
    maskedOf: () -> MaskedDocument,
    layoutOf: () -> TextLayoutResult?,
    toggleOnText: Boolean,
    onOverTarget: (Boolean) -> Unit,
    onHoveredTaskChange: (Int?) -> Unit,
): Modifier = pointerInput(toggleOnText) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Exit) {
                onOverTarget(false)
                onHoveredTaskChange(null)
                continue
            }
            val position = event.changes.lastOrNull()?.position
            val layout = layoutOf()
            if (position == null || layout == null) {
                onOverTarget(false)
                onHoveredTaskChange(null)
                continue
            }
            val masked = maskedOf()
            val target = targetAt(masked, layout, position, toggleOnText)
            val hasNavModifier = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
            val showHand = when (target) {
                is TapTarget.Link, is TapTarget.Image -> hasNavModifier
                is TapTarget.Task, is TapTarget.CopyCode -> true
                null -> false
            }
            onOverTarget(showHand)
            onHoveredTaskChange((target as? TapTarget.Task)?.task?.range?.start)
        }
    }
}

private fun targetAt(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    position: Offset,
    toggleOnText: Boolean,
): TapTarget? {
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    if (position.y < 0f || position.y > layout.size.height) return null

    val line = layout.getLineForVerticalPosition(position.y)

    masked.codeBlocks.forEach { block ->
        val headerLine = codeHeaderLineOf(masked, layout, block) ?: return@forEach
        if (headerLine != line) return@forEach
        if (codeCopyRect(layout, headerLine).inflate(TapPadding).contains(position)) {
            return TapTarget.CopyCode(block)
        }
    }

    if (!toggleOnText) {
        if (position.x < layout.getLineLeft(line) - TaskTapPadding) return null
        if (position.x > layout.getLineRight(line) + TaskTapPadding) return null
    }

    val offset = layout.getOffsetForPosition(position)

    masked.tasks.forEach { task ->
        val transformedRange = masked.transformedRangeOf(task.range)
        val taskStart = transformedRange.start.coerceIn(0, length)
        val taskLine = layout.getLineForOffset(taskStart)
        if (abs(taskLine - line) > 1) return@forEach
        val box = boundingBoxOf(layout, transformedRange, length)
        if (box != null && box.inflate(TaskTapPadding).contains(position)) {
            return TapTarget.Task(task)
        }
    }

    masked.links.forEach { link ->
        val range = masked.transformedRangeOf(link.range)
        if (offset >= range.start && offset < range.end) return TapTarget.Link(link)
    }

    masked.images.forEach { image ->
        val range = masked.transformedRangeOf(image.range)
        if (offset >= range.start && offset < range.end) return TapTarget.Image(image)
    }

    if (toggleOnText) {
        val originalOffset = masked.mask.transformedToOriginal(offset)
        val sourceLine = lineRangeAt(masked.mask.originalText, originalOffset)
        masked.tasks.forEach { task ->
            if (task.range.start >= sourceLine.start && task.range.start <= sourceLine.end) {
                return TapTarget.Task(task)
            }
        }
    }
    return null
}

private fun boundingBoxOf(
    layout: TextLayoutResult,
    range: MdRange,
    length: Int,
): Rect? {
    val start = range.start.coerceIn(0, length)
    val end = range.end.coerceIn(start, length)
    if (end <= start) return null
    val firstLine = layout.getLineForOffset(start)
    val lastLine = layout.getLineForOffset(end - 1)
    var left: Float
    var right: Float
    if (firstLine == lastLine) {
        val head = layout.getBoundingBox(start)
        val tail = layout.getBoundingBox(end - 1)
        left = minOf(head.left, tail.left)
        right = maxOf(head.right, tail.right)
    } else {
        left = layout.getLineLeft(firstLine)
        right = layout.getLineRight(firstLine)
        for (line in firstLine + 1..lastLine) {
            left = minOf(left, layout.getLineLeft(line))
            right = maxOf(right, layout.getLineRight(line))
        }
    }
    return Rect(
        left = left,
        top = layout.getLineTop(firstLine),
        right = right,
        bottom = layout.getLineBottom(lastLine),
    )
}

private fun caretBoundsOf(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    caretOffset: Int,
    margin: Float,
): Rect = plainCaretBoundsOf(
    layout = layout,
    caretOffset = masked.mask.originalToTransformed(caretOffset),
    margin = margin,
)

private fun plainCaretBoundsOf(
    layout: TextLayoutResult,
    caretOffset: Int,
    margin: Float,
): Rect {
    val length = layout.layoutInput.text.length
    val offset = caretOffset.coerceIn(0, length)
    val line = layout.getLineForOffset(offset)
    val x = layout.getHorizontalPosition(offset, usePrimaryDirection = true)
    return Rect(
        left = x,
        top = layout.getLineTop(line) - margin,
        right = x,
        bottom = layout.getLineBottom(line) + margin,
    )
}

private const val BoxSideRatio = 0.768f
private const val BoxCornerRatio = 0.28f
private const val BoxStrokeRatio = 0.115f
private const val BoxBaselineRatio = 0.33f
private const val CheckStrokeRatio = 0.15f
private const val BulletRadiusRatio = 0.175f
private const val NestedBulletRadiusRatio = 0.165f
private const val NestedBulletStrokeRatio = 0.085f
private const val DeepBulletSideRatio = 0.26f
private const val BulletBaselineRatio = 0.31f
private const val CodeCopyRatio = 0.62f
private const val CodeGutterRatio = 0.3f
private const val CodeCornerRatio = 0.35f
private const val RuleStrokeRatio = 0.07f
private const val QuoteBarRatio = 0.13f
private const val TableStrokeRatio = 0.05f

internal fun visibleVerticalSpan(
    viewportTop: Float,
    viewportHeight: Float,
    fullHeight: Float,
    overscan: Float = ViewportOverscanPx,
): Pair<Float, Float>? {
    val top = (viewportTop - overscan).coerceAtLeast(0f)
    val bottom = if (viewportHeight > 0f) {
        viewportTop + viewportHeight + overscan
    } else {
        fullHeight + overscan
    }
    if (bottom < 0f || top > fullHeight) return null
    return top to bottom.coerceAtLeast(top)
}

private fun visibleLineRange(
    layout: TextLayoutResult,
    viewportTop: Float,
    viewportHeight: Float,
    fullHeight: Float,
): IntRange {
    val (top, bottom) = visibleVerticalSpan(viewportTop, viewportHeight, fullHeight) ?: return IntRange.EMPTY
    val first = layout.getLineForVerticalPosition(top)
    val last = layout.getLineForVerticalPosition(bottom)
    return first..last
}

private fun Modifier.drawSearchMatches(
    matchesOf: () -> List<IntRange>,
    activeMatchIndexOf: () -> Int,
    layoutOf: () -> TextLayoutResult?,
    toTransformed: (Int) -> Int,
    viewportTopPx: () -> Float,
    viewportHeightPx: () -> Float,
    matchColor: Color,
    activeMatchColor: Color,
): Modifier = drawWithContent {
    val matches = matchesOf()
    val layout = layoutOf()
    if (matches.isNotEmpty() && layout != null) {
        val length = layout.layoutInput.text.length
        if (length > 0) {
            val visibleLines = visibleLineRange(layout, viewportTopPx(), viewportHeightPx(), size.height)
            if (!visibleLines.isEmpty()) {
                val activeIndex = activeMatchIndexOf()
                val corner = CornerRadius(SearchMatchCornerPx, SearchMatchCornerPx)
                matches.forEachIndexed { index, range ->
                    val start = toTransformed(range.first).coerceIn(0, length)
                    val end = toTransformed(range.last + 1).coerceIn(start, length)
                    if (end <= start) return@forEachIndexed
                    val firstLine = layout.getLineForOffset(start)
                    val lastLine = layout.getLineForOffset(end - 1)
                    if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@forEachIndexed
                    val fill = if (index == activeIndex) activeMatchColor else matchColor
                    val startLine = maxOf(firstLine, visibleLines.first)
                    val endLine = minOf(lastLine, visibleLines.last)
                    for (line in startLine..endLine) {
                        val lineStart = maxOf(start, layout.getLineStart(line))
                        val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
                        if (lineEnd <= lineStart) continue
                        val startBox = layout.getBoundingBox(lineStart)
                        val endBox = layout.getBoundingBox(lineEnd - 1)
                        val left = minOf(startBox.left, endBox.left)
                        val right = maxOf(startBox.right, endBox.right)
                        val top = layout.getLineTop(line)
                        val bottom = layout.getLineBottom(line)
                        drawRoundRect(
                            color = fill,
                            topLeft = Offset(left, top),
                            size = Size((right - left).coerceAtLeast(1f), bottom - top),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
    }
    drawContent()
}

private fun Modifier.drawExternalSelection(
    rangeOf: () -> MdRange?,
    layoutOf: () -> TextLayoutResult?,
    maskedOf: () -> MaskedDocument,
    color: Color,
): Modifier = drawWithContent {
    val range = rangeOf()
    val layout = layoutOf()
    if (range != null && layout != null) {
        val length = layout.layoutInput.text.length
        val masked = maskedOf()
        val start = masked.mask.originalToTransformed(range.start.coerceIn(0, masked.mask.originalText.length))
            .coerceIn(0, length)
        val end = masked.mask.originalToTransformed(range.end.coerceIn(range.start, masked.mask.originalText.length))
            .coerceIn(start, length)
        if (end > start) {
            val corner = CornerRadius(SearchMatchCornerPx, SearchMatchCornerPx)
            val firstLine = layout.getLineForOffset(start)
            val lastLine = layout.getLineForOffset(end - 1)
            for (line in firstLine..lastLine) {
                val lineStart = maxOf(start, layout.getLineStart(line))
                val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
                if (lineEnd <= lineStart) continue
                val startBox = layout.getBoundingBox(lineStart)
                val endBox = layout.getBoundingBox(lineEnd - 1)
                val left = minOf(startBox.left, endBox.left)
                val right = maxOf(startBox.right, endBox.right)
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(line)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(1f), bottom - top),
                    cornerRadius = corner,
                )
            }
        }
    }
    drawContent()
}

private fun codeHeaderLineOf(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    block: MdCodeBlock,
): Int? {
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    val start = masked.mask.originalToTransformed(block.range.start).coerceIn(0, length)
    return layout.getLineForOffset(start)
}

private fun codeCopyRect(layout: TextLayoutResult, line: Int): Rect {
    val top = layout.getLineTop(line)
    val bottom = layout.getLineBottom(line)
    val height = bottom - top
    val side = height * CodeCopyRatio
    val right = layout.size.width.toFloat() - height * CodeGutterRatio
    return Rect(right - side, top + (height - side) / 2f, right, top + (height + side) / 2f)
}

private fun Modifier.drawBlockDecorations(
    maskedOf: () -> MaskedDocument,
    layoutOf: () -> TextLayoutResult?,
    viewportTopPx: () -> Float,
    viewportHeightPx: () -> Float,
    measurer: TextMeasurer,
    labelCache: MutableMap<String, TextLayoutResult>,
    listMarkerCache: MutableMap<String, TextLayoutResult>,
    checkPath: Path,
    copyPainter: Painter,
    checkPainter: Painter,
    copiedBlockStartOf: () -> Int?,
    inlineImagesOf: () -> Map<String, ImageBitmap?>,
    labelStyle: TextStyle,
    listMarkerStyle: TextStyle,
    codeBlockCornerRadius: Dp,
    bodyFontSizePx: Float,
    codeFontSizePx: Float,
    headingFontSizesPx: List<Float>,
    codeBackground: Color,
    keyBackground: Color,
    codeBorder: Color,
    labelColor: Color,
    copiedColor: Color,
    outline: Color,
    fill: Color,
    check: Color,
    hoverOutline: Color,
    hoverFill: Color,
    hoverSurface: Color,
    hoveredTaskStartOf: () -> Int?,
    taskHoverProgressOf: () -> Float,
    bullet: Color,
    bulletNested: Color,
    bulletDeep: Color,
    rule: Color,
    quoteBar: Color,
    headingDivider: Color,
    calloutBackground: Color,
    calloutAccentOf: (String) -> Color,
    tableLine: Color,
    tableHeader: Color,
): Modifier = drawWithContent {
    val layout = layoutOf()
    if (layout == null) {
        drawContent()
        return@drawWithContent
    }
    val masked = maskedOf()
    val transformed = masked.mask.transformedText
    val limit = layout.layoutInput.text.length
    val visibleLines = visibleLineRange(layout, viewportTopPx(), viewportHeightPx(), size.height)
    if (visibleLines.isEmpty()) {
        drawContent()
        return@drawWithContent
    }
    val cornerPx = codeBlockCornerRadius.toPx()
    val codeHorizPad = 8.dp.toPx()
    val codeVerticalPad = codeHorizPad
    val inlinePillPadPx = 2.dp.toPx()
    val inlinePillCorner = CornerRadius(4.dp.toPx())
    val barWidthPx = 3.dp.toPx()
    val quoteBarWidthPx = 2.5.dp.toPx()
    val headingDividerStrokePx = 1.dp.toPx()
    val headingDividerInsetPx = 2.dp.toPx()
    val quotePad = 2.dp.toPx()
    val quoteLeftPad = 10.dp.toPx()
    val quoteRightPad = 6.dp.toPx()

    val grids = masked.tables.mapNotNull { table ->
        if (limit == 0) return@mapNotNull null
        val startOffset = masked.mask.originalToTransformed(table.range.start).coerceIn(0, limit)
        val endOffset = masked.mask.originalToTransformed(table.range.end).coerceIn(startOffset, limit)
        val firstLine = layout.getLineForOffset(startOffset)
        val lastLine = layout.getLineForOffset(endOffset)
        if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@mapNotNull null
        tableGeometryOf(masked, layout, table)
    }

    grids.forEach { grid ->
        grid.headerBounds?.let { header ->
            drawRect(
                color = tableHeader,
                topLeft = Offset(grid.left, header.top),
                size = Size(grid.right - grid.left, header.bottom - header.top),
            )
        }
    }

    masked.callouts.forEach { callout ->
        if (limit == 0) return@forEach
        val start = masked.mask.originalToTransformed(callout.range.start).coerceIn(0, limit)
        val end = masked.mask.originalToTransformed(callout.range.end).coerceIn(start, limit)
        val firstLine = layout.getLineForOffset(start)
        val lastLine = layout.getLineForOffset(if (end > start) end - 1 else end)
        if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@forEach
        val top = layout.getLineTop(firstLine)
        val bottom = layout.getLineBottom(lastLine)
        val corner = CornerRadius(cornerPx)
        val accent = calloutAccentOf(callout.kind)
        drawRoundRect(
            color = lerp(calloutBackground, accent, 0.08f),
            topLeft = Offset(0f, top),
            size = Size(size.width, bottom - top),
            cornerRadius = corner,
        )
        val isRtl = isRtlLine(masked.mask.originalText, callout.range.start, callout.range.end)
        val barX = if (isRtl) size.width - barWidthPx / 2f else barWidthPx / 2f
        drawLine(
            color = accent,
            start = Offset(barX, top),
            end = Offset(barX, bottom),
            strokeWidth = barWidthPx,
        )
    }

    masked.codeBlocks.forEach { block ->
        val headerLine = codeHeaderLineOf(masked, layout, block) ?: return@forEach
        val start = masked.mask.originalToTransformed(block.range.start).coerceIn(0, limit)
        val end = masked.mask.originalToTransformed(block.range.end).coerceIn(start, limit)
        val lastLine = layout.getLineForOffset(if (end > start) end - 1 else end)
        if (lastLine < visibleLines.first || headerLine > visibleLines.last) return@forEach
        val top = (layout.getLineTop(headerLine) - codeVerticalPad).coerceAtLeast(0f)
        val bottom = layout.getLineBottom(lastLine) + codeVerticalPad
        val corner = CornerRadius(cornerPx)
        drawRoundRect(
            color = codeBackground,
            topLeft = Offset(-codeHorizPad, top),
            size = Size(size.width + codeHorizPad * 2f, bottom - top),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = codeBorder,
            topLeft = Offset(-codeHorizPad, top),
            size = Size(size.width + codeHorizPad * 2f, bottom - top),
            cornerRadius = corner,
            style = Stroke(width = 1f),
        )
        if (!block.isIndented) {
            val headerBottom = layout.getLineBottom(headerLine)
            drawLine(
                color = codeBorder,
                start = Offset(-codeHorizPad, headerBottom),
                end = Offset(size.width + codeHorizPad, headerBottom),
                strokeWidth = 1f,
            )
        }
    }

    val quoteSpans = masked.styles.filter { styled ->
        styled.kind == StyleKind.Quote &&
            masked.callouts.none { it.range.overlaps(styled.range) } &&
            masked.quoteMarkers.any { marker ->
                marker.start >= styled.range.start &&
                    marker.end <= styled.range.end &&
                    masked.transformedRangeOf(marker).length == QuoteIndentSpaces
            }
    }
    val quoteLevelIndentPx = if (quoteSpans.isNotEmpty()) {
        val sampleBox = masked.quoteMarkers
            .asSequence()
            .map { masked.transformedRangeOf(it) }
            .firstOrNull { it.length == QuoteIndentSpaces }
            ?.let { boundingBoxOf(layout, it, transformed.length) }
        sampleBox?.let { (it.right - it.left).takeIf { width -> width > 0f } }
            ?: measurer.measure(" ".repeat(QuoteIndentSpaces), listMarkerStyle).size.width.toFloat()
    } else {
        0f
    }
    val quoteDraws = quoteSpans.mapNotNull { quote ->
        if (limit == 0) return@mapNotNull null
        val start = masked.mask.originalToTransformed(quote.range.start).coerceIn(0, limit)
        val end = masked.mask.originalToTransformed(quote.range.end).coerceIn(start, limit)
        val firstLine = layout.getLineForOffset(start)
        val lastLine = layout.getLineForOffset(if (end > start) end - 1 else start)
        if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@mapNotNull null
        val depth = quoteSpans.count { other ->
            other.range != quote.range &&
                other.range.start <= quote.range.start &&
                other.range.end >= quote.range.end
        }
        val top = layout.getLineTop(firstLine) - quotePad
        val bottom = layout.getLineBottom(lastLine) + quotePad
        val isRtl = isRtlLine(masked.mask.originalText, quote.range.start, quote.range.end)
        val indentOffset = depth * quoteLevelIndentPx
        val boxLeft = if (isRtl) -quoteRightPad else indentOffset - quoteLeftPad
        val boxRight = if (isRtl) size.width - indentOffset + quoteLeftPad else size.width + quoteRightPad
        val boxWidth = (boxRight - boxLeft).coerceAtLeast(0f)
        val barX = if (isRtl) size.width - indentOffset + 5.dp.toPx() else indentOffset - 5.dp.toPx()
        QuoteDrawInfo(
            depth = depth,
            top = top,
            bottom = bottom,
            boxLeft = boxLeft,
            boxWidth = boxWidth,
            barX = barX,
        )
    }

    quoteDraws.filter { it.depth == 0 }.forEach { quote ->
        drawRoundRect(
            color = calloutBackground.copy(alpha = 0.28f),
            topLeft = Offset(quote.boxLeft, quote.top),
            size = Size(quote.boxWidth, quote.bottom - quote.top),
            cornerRadius = CornerRadius(cornerPx),
        )
    }

    if (limit > 0) {
        masked.styles.forEach { styled ->
            val pillColor = when (styled.kind) {
                StyleKind.InlineCode -> codeBackground
                StyleKind.KeyboardKey -> keyBackground
                else -> return@forEach
            }
            val range = masked.transformedRangeOf(styled.range)
            if (range.length <= 0) return@forEach
            val start = range.start.coerceIn(0, limit)
            val end = range.end.coerceIn(start, limit)
            if (end <= start) return@forEach
            val firstLine = layout.getLineForOffset(start)
            val lastLine = layout.getLineForOffset(end - 1)
            if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@forEach
            val effectiveFontPx = if (styled.kind == StyleKind.InlineCode) {
                val heading = masked.styles.firstOrNull {
                    it.kind.isHeading && it.range.start <= styled.range.start && it.range.end >= styled.range.end
                }
                if (heading != null) headingFontSizesPx[heading.kind.headingLevel - 1] * 0.85f else codeFontSizePx
            } else {
                codeFontSizePx
            }
            val startLine = maxOf(firstLine, visibleLines.first)
            val endLine = minOf(lastLine, visibleLines.last)
            for (line in startLine..endLine) {
                val lineStart = maxOf(start, layout.getLineStart(line))
                val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
                if (lineEnd <= lineStart) continue
                val startBox = layout.getBoundingBox(lineStart)
                val endBox = layout.getBoundingBox(lineEnd - 1)
                val left = (minOf(startBox.left, endBox.left) - inlinePillPadPx).coerceAtLeast(0f)
                val right = maxOf(startBox.right, endBox.right) + inlinePillPadPx
                val lineTop = layout.getLineTop(line)
                val lineBottom = layout.getLineBottom(line)
                val baseline = layout.getLineBaseline(line)
                val pillTop = (baseline - effectiveFontPx * 0.92f).coerceAtLeast(lineTop)
                val pillBottom = (baseline + effectiveFontPx * 0.28f).coerceAtMost(lineBottom)
                drawRoundRect(
                    color = pillColor,
                    topLeft = Offset(left, pillTop),
                    size = Size((right - left).coerceAtLeast(1f), (pillBottom - pillTop).coerceAtLeast(1f)),
                    cornerRadius = inlinePillCorner,
                )
            }
        }
    }

    drawContent()

    val copiedStart = copiedBlockStartOf()
    masked.codeBlocks.forEach { block ->
        val headerLine = codeHeaderLineOf(masked, layout, block) ?: return@forEach
        if (headerLine < visibleLines.first || headerLine > visibleLines.last) return@forEach
        val top = layout.getLineTop(headerLine)
        val height = layout.getLineBottom(headerLine) - top
        val headerRevealed = masked.transformedRangeOf(block.headerRange).length > 0
        if (!block.isIndented && !headerRevealed) {
            val label = block.language.ifEmpty { "text" }
            val measured = labelCache.getOrPut(label) { measurer.measure(label, labelStyle) }
            val labelY = top - codeVerticalPad * 0.75f + (height - measured.size.height) / 2f
            drawText(
                textLayoutResult = measured,
                color = labelColor,
                topLeft = Offset(
                    x = height * CodeGutterRatio,
                    y = labelY.coerceAtLeast((top - codeVerticalPad).coerceAtLeast(0f)),
                ),
            )
        }
        val copy = codeCopyRect(layout, headerLine)
        if (block.isIndented) {
            drawRoundRect(
                color = codeBackground,
                topLeft = Offset(copy.left - 2f, copy.top - 2f),
                size = Size(copy.width + 4f, copy.height + 4f),
                cornerRadius = CornerRadius(4f),
            )
        }
        val isCopied = copiedStart == block.range.start
        val iconPainter = if (isCopied) checkPainter else copyPainter
        val iconTint = if (isCopied) copiedColor else labelColor
        translate(left = copy.left, top = copy.top) {
            with(iconPainter) {
                draw(size = Size(copy.width, copy.height), colorFilter = ColorFilter.tint(iconTint))
            }
        }
    }

    val hoveredTaskStart = hoveredTaskStartOf()
    val taskHoverProgress = taskHoverProgressOf()
    masked.tasks.forEach { task ->
        val range = masked.transformedRangeOf(task.range)
        val boxOffset = range.start + range.length / 2
        if (transformed.getOrNull(boxOffset) != TaskBoxPlaceholder) return@forEach
        val line = layout.getLineForOffset(boxOffset)
        if (line < visibleLines.first || line > visibleLines.last) return@forEach
        val glyph = boundingBoxOf(layout, MdRange(boxOffset, boxOffset + 1), transformed.length)
            ?: return@forEach
        val baseline = layout.getLineBaseline(line)
        val hoverProgress = if (hoveredTaskStart == task.range.start) taskHoverProgress else 0f
        drawTaskBox(
            checkPath = checkPath,
            glyph = glyph,
            baseline = baseline,
            checked = task.checked,
            outline = outline,
            fill = fill,
            check = check,
            hoverProgress = hoverProgress,
            hoverOutline = hoverOutline,
            hoverFill = hoverFill,
            hoverSurface = hoverSurface,
        )
    }

    val bulletRadius = bodyFontSizePx * BulletRadiusRatio
    if (bulletRadius > 0f && limit > 0) {
        val originalText = masked.mask.originalText
        masked.styles.forEach { styled ->
            if (styled.kind != StyleKind.ListMarker) return@forEach
            val range = masked.transformedRangeOf(styled.range)
            if (range.length <= 0) return@forEach
            val placeholderIndex = listMarkerPlaceholderIndexIn(transformed, range.start, range.end)
            if (placeholderIndex < 0) return@forEach
            val line = layout.getLineForOffset(placeholderIndex)
            if (line < visibleLines.first || line > visibleLines.last) return@forEach
            val glyph = boundingBoxOf(layout, MdRange(placeholderIndex, placeholderIndex + 1), transformed.length)
                ?: return@forEach
            val baseline = layout.getLineBaseline(line)
            val centerX = (glyph.left + glyph.right) / 2f
            val token = listMarkerTokenOf(originalText, styled.range)
            val indentLevel = listIndentLevelOf(originalText, styled.range.start)
            val markerColor = when (indentLevel % 3) {
                0 -> bullet
                1 -> bulletNested
                else -> bulletDeep
            }
            if (token.length == 1 && (token[0] == '-' || token[0] == '*' || token[0] == '+')) {
                val centerY = baseline - bodyFontSizePx * BulletBaselineRatio
                when (indentLevel) {
                    0 -> drawCircle(
                        color = markerColor,
                        radius = bulletRadius,
                        center = Offset(x = centerX, y = centerY),
                    )

                    1 -> drawCircle(
                        color = markerColor,
                        radius = bodyFontSizePx * NestedBulletRadiusRatio,
                        center = Offset(x = centerX, y = centerY),
                        style = Stroke(width = (bodyFontSizePx * NestedBulletStrokeRatio).coerceAtLeast(1.2f)),
                    )

                    else -> {
                        val side = bodyFontSizePx * DeepBulletSideRatio
                        drawRoundRect(
                            color = markerColor,
                            topLeft = Offset(x = centerX - side / 2f, y = centerY - side / 2f),
                            size = Size(side, side),
                            cornerRadius = CornerRadius(side * 0.25f),
                        )
                    }
                }
            } else if (token.isNotEmpty()) {
                val measured = listMarkerCache.getOrPut(token) { measurer.measure(token, listMarkerStyle) }
                drawText(
                    textLayoutResult = measured,
                    color = markerColor,
                    topLeft = Offset(
                        x = centerX - measured.size.width / 2f,
                        y = baseline - measured.firstBaseline,
                    ),
                )
            }
        }
    }

    masked.rules.forEach { range ->
        val collapsed = masked.transformedRangeOf(range)
        if (collapsed.length != 0) return@forEach
        val line = layout.getLineForOffset(collapsed.start.coerceIn(0, transformed.length))
        if (line < visibleLines.first || line > visibleLines.last) return@forEach
        val top = layout.getLineTop(line)
        val height = layout.getLineBottom(line) - top
        val y = top + height / 2f
        drawLine(
            color = rule,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = (height * RuleStrokeRatio).coerceAtLeast(1f),
        )
    }

    quoteDraws.forEach { quote ->
        val capInset = if (quote.bottom - quote.top > quoteBarWidthPx) quoteBarWidthPx else 0f
        drawLine(
            color = quoteBar,
            start = Offset(quote.barX, quote.top + capInset),
            end = Offset(quote.barX, quote.bottom - capInset),
            strokeWidth = quoteBarWidthPx,
            cap = StrokeCap.Round,
        )
    }

    grids.forEach { grid -> drawTableGrid(grid, tableLine) }

    if (limit > 0) {
        val inlineImages = inlineImagesOf()
        val imageBadgeCorner = CornerRadius(4.dp.toPx())
        masked.images.forEach { image ->
            val range = masked.transformedRangeOf(image.range)
            if (range.length <= 0) return@forEach
            val start = range.start.coerceIn(0, limit)
            val end = range.end.coerceIn(start, limit)
            if (end <= start) return@forEach
            val firstLine = layout.getLineForOffset(start)
            val lastLine = layout.getLineForOffset(end - 1)
            if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@forEach
            val box = boundingBoxOf(layout, MdRange(start, end), limit) ?: return@forEach
            val baseline = layout.getLineBaseline(firstLine)
            val top = (baseline - bodyFontSizePx * 0.92f).coerceAtLeast(box.top)
            val bottom = (baseline + bodyFontSizePx * 0.28f).coerceAtMost(box.bottom)
            val boxHeight = (bottom - top).coerceAtLeast(1f)
            val boxWidth = box.width.coerceAtLeast(1f)
            val bitmap = inlineImages[image.target]
            if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                drawRoundRect(
                    color = codeBackground,
                    topLeft = Offset(box.left, top),
                    size = Size(boxWidth, boxHeight),
                    cornerRadius = imageBadgeCorner,
                )
                val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                val fitHeight = boxHeight
                val fitWidth = (fitHeight * aspect).coerceAtMost(boxWidth)
                val dstX = (box.left + (boxWidth - fitWidth) / 2f).roundToInt()
                val dstY = top.roundToInt()
                drawImage(
                    image = bitmap,
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(fitWidth.roundToInt().coerceAtLeast(1), fitHeight.roundToInt().coerceAtLeast(1)),
                )
                drawRoundRect(
                    color = codeBorder,
                    topLeft = Offset(box.left, top),
                    size = Size(boxWidth, boxHeight),
                    cornerRadius = imageBadgeCorner,
                    style = Stroke(width = 1f),
                )
            } else {
                drawRoundRect(
                    color = codeBorder,
                    topLeft = Offset(box.left, top),
                    size = Size(boxWidth, boxHeight),
                    cornerRadius = imageBadgeCorner,
                    style = Stroke(width = 1f),
                )
            }
        }

        val abbrDash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()), 0f)
        val abbrStroke = 1.dp.toPx()
        val abbrOffset = 2.dp.toPx()
        masked.abbreviations.forEach { abbr ->
            val range = masked.transformedRangeOf(abbr.range)
            if (range.length <= 0) return@forEach
            val start = range.start.coerceIn(0, limit)
            val end = range.end.coerceIn(start, limit)
            if (end <= start) return@forEach
            val firstLine = layout.getLineForOffset(start)
            val lastLine = layout.getLineForOffset(end - 1)
            if (lastLine < visibleLines.first || firstLine > visibleLines.last) return@forEach
            for (line in maxOf(firstLine, visibleLines.first)..minOf(lastLine, visibleLines.last)) {
                val lineStart = maxOf(start, layout.getLineStart(line))
                val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
                if (lineEnd <= lineStart) continue
                val startBox = layout.getBoundingBox(lineStart)
                val endBox = layout.getBoundingBox(lineEnd - 1)
                val left = minOf(startBox.left, endBox.left)
                val right = maxOf(startBox.right, endBox.right)
                val y = (layout.getLineBaseline(line) + abbrOffset).coerceAtMost(layout.getLineBottom(line))
                drawLine(
                    color = labelColor,
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = abbrStroke,
                    pathEffect = abbrDash,
                )
            }
        }
    }
}

private class QuoteDrawInfo(
    val depth: Int,
    val top: Float,
    val bottom: Float,
    val boxLeft: Float,
    val boxWidth: Float,
    val barX: Float,
)

private fun listMarkerTokenOf(text: String, range: MdRange): String {
    val end = range.end.coerceIn(0, text.length)
    var start = range.start.coerceIn(0, end)
    while (start < end && (text[start] == ' ' || text[start] == '\t')) start++
    var tokenEnd = start
    while (tokenEnd < end && text[tokenEnd] != ' ' && text[tokenEnd] != '\t') tokenEnd++
    return if (tokenEnd > start) text.substring(start, tokenEnd) else ""
}

private fun listIndentLevelOf(text: String, offset: Int): Int {
    var cursor = offset.coerceIn(0, text.length)
    while (cursor > 0 && text[cursor - 1] != '\n') cursor--
    var spaces = 0
    while (cursor < text.length) {
        when (text[cursor]) {
            ' ' -> spaces++
            '\t' -> spaces += 2
            else -> break
        }
        cursor++
    }
    return spaces / 2
}

private class RowBounds(
    val top: Float,
    val bottom: Float,
    val left: Float,
    val right: Float,
)

private class TableGeometry(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val columns: List<Float>,
    val rowBottoms: List<Float>,
    val headerBounds: RowBounds?,
    val stroke: Float,
)

private fun tableGeometryOf(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    table: MdTableGrid,
): TableGeometry? {
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    val delimiter = table.delimiterRange
    if (delimiter != null && masked.transformedRangeOf(delimiter).length != 0) return null

    val columns = table.dividers.mapNotNull { divider ->
        if (masked.transformedRangeOf(divider.range).length != divider.replacementLength) {
            return@mapNotNull null
        }
        val start = masked.mask.originalToTransformed(divider.range.start) + divider.leadingSpaces
        val gutter = MdRange(start, start + divider.gutterSpaces)
        boundingBoxOf(layout, gutter, length)?.let { (it.left + it.right) / 2f }
    }
    if (columns.isEmpty()) return null

    val rows = table.rowRanges.mapNotNull { rowBoundsOf(masked, layout, it, length) }
    if (rows.isEmpty()) return null
    val first = rows.first()
    val lineHeight = (first.bottom - first.top).coerceAtLeast(1f)
    val rowLeft = rows.minOf { it.left }
    val rowRight = rows.maxOf { it.right }
    val left = if (columns.size >= 2 && columns.first() <= rowLeft + lineHeight) {
        columns.first()
    } else {
        rowLeft
    }
    val right = if (columns.size >= 2 && columns.last() >= rowRight - lineHeight) {
        columns.last()
    } else {
        rowRight
    }
    return TableGeometry(
        left = left,
        right = right,
        top = first.top,
        bottom = rows.last().bottom,
        columns = columns,
        rowBottoms = rows.map { it.bottom },
        headerBounds = table.headerRange?.let { rowBoundsOf(masked, layout, it, length) },
        stroke = (lineHeight * TableStrokeRatio).coerceAtLeast(1f),
    )
}

private fun rowBoundsOf(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    range: MdRange,
    length: Int,
): RowBounds? {
    val start = masked.mask.originalToTransformed(range.start).coerceIn(0, length)
    val end = masked.mask.originalToTransformed(range.end).coerceIn(start, length)
    val firstLine = layout.getLineForOffset(start)
    val lastLine = layout.getLineForOffset(end)
    if (lastLine < firstLine) return null
    var left = layout.getLineLeft(firstLine)
    var right = layout.getLineRight(firstLine)
    for (line in firstLine + 1..lastLine) {
        left = minOf(left, layout.getLineLeft(line))
        right = maxOf(right, layout.getLineRight(line))
    }
    return RowBounds(
        top = layout.getLineTop(firstLine),
        bottom = layout.getLineBottom(lastLine),
        left = left,
        right = right,
    )
}

private fun DrawScope.drawTableGrid(grid: TableGeometry, color: Color) {
    grid.columns.forEach { x ->
        drawLine(
            color = color,
            start = Offset(x, grid.top),
            end = Offset(x, grid.bottom),
            strokeWidth = grid.stroke,
        )
    }
    drawLine(
        color = color,
        start = Offset(grid.left, grid.top),
        end = Offset(grid.right, grid.top),
        strokeWidth = grid.stroke,
    )
    grid.rowBottoms.forEach { y ->
        drawLine(
            color = color,
            start = Offset(grid.left, y),
            end = Offset(grid.right, y),
            strokeWidth = grid.stroke,
        )
    }
}

private fun DrawScope.drawTaskBox(
    checkPath: Path,
    glyph: Rect,
    baseline: Float,
    checked: Boolean,
    outline: Color,
    fill: Color,
    check: Color,
    hoverProgress: Float,
    hoverOutline: Color,
    hoverFill: Color,
    hoverSurface: Color,
) {
    val side = minOf(glyph.width, glyph.height) * BoxSideRatio
    if (side <= 0f) return
    val centerY = baseline - glyph.width * BoxBaselineRatio
    val topLeft = Offset(
        x = glyph.left + (glyph.width - side) / 2f,
        y = centerY - side / 2f,
    )
    val size = Size(side, side)
    val corner = CornerRadius(side * BoxCornerRatio)

    if (checked) {
        val boxFill = if (hoverProgress > 0f) lerp(fill, hoverFill, hoverProgress) else fill
        drawRoundRect(color = boxFill, topLeft = topLeft, size = size, cornerRadius = corner)
        checkPath.reset()
        checkPath.moveTo(topLeft.x + side * 0.26f, topLeft.y + side * 0.52f)
        checkPath.lineTo(topLeft.x + side * 0.44f, topLeft.y + side * 0.70f)
        checkPath.lineTo(topLeft.x + side * 0.75f, topLeft.y + side * 0.30f)
        drawPath(
            path = checkPath,
            color = check,
            style = Stroke(
                width = side * CheckStrokeRatio,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    } else {
        val stroke = side * BoxStrokeRatio
        val insetTopLeft = Offset(topLeft.x + stroke / 2f, topLeft.y + stroke / 2f)
        val insetSize = Size(side - stroke, side - stroke)
        if (hoverProgress > 0f) {
            drawRoundRect(
                color = hoverSurface.copy(alpha = hoverSurface.alpha * hoverProgress),
                topLeft = insetTopLeft,
                size = insetSize,
                cornerRadius = corner,
            )
        }
        val boxOutline = if (hoverProgress > 0f) lerp(outline, hoverOutline, hoverProgress) else outline
        drawRoundRect(
            color = boxOutline,
            topLeft = insetTopLeft,
            size = insetSize,
            cornerRadius = corner,
            style = Stroke(width = stroke),
        )
    }
}

private fun Modifier.editorHistoryKeys(
    onUndoOf: () -> (() -> Unit)?,
    onRedoOf: () -> (() -> Unit)?,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (!(event.isCtrlPressed || event.isMetaPressed) || event.isAltPressed) return@onPreviewKeyEvent false
    when {
        event.key == Key.Z && !event.isShiftPressed -> {
            val handler = onUndoOf() ?: return@onPreviewKeyEvent false
            handler()
            true
        }

        (event.key == Key.Z && event.isShiftPressed) || (event.key == Key.Y && !event.isShiftPressed) -> {
            val handler = onRedoOf() ?: return@onPreviewKeyEvent false
            handler()
            true
        }

        else -> false
    }
}

private fun Modifier.pasteKeys(
    onPasteOf: () -> (() -> Unit)?,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (!(event.isCtrlPressed || event.isMetaPressed) || event.isAltPressed || event.isShiftPressed) {
        return@onPreviewKeyEvent false
    }
    if (event.key != Key.V) return@onPreviewKeyEvent false
    val handler = onPasteOf() ?: return@onPreviewKeyEvent false
    handler()
    true
}

private fun Modifier.tabIndentKeys(
    onFormat: (FormatAction) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (event.key != Key.Tab) return@onPreviewKeyEvent false
    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return@onPreviewKeyEvent false
    onFormat(FormatAction.Indent(outdent = event.isShiftPressed))
    true
}

private fun wrapPairFor(codePoint: Int): Pair<String, String>? = when (codePoint) {
    '*'.code -> "*" to "*"
    '_'.code -> "_" to "_"
    '`'.code -> "`" to "`"
    '~'.code -> "~" to "~"
    '='.code -> "==" to "=="
    '('.code -> "(" to ")"
    '['.code -> "[" to "]"
    '{'.code -> "{" to "}"
    '"'.code -> "\"" to "\""
    else -> null
}

private fun Modifier.selectionWrapKeys(
    valueOf: () -> TextFieldValue,
    onFormat: (FormatAction) -> Unit,
): Modifier {
    var swallowedCodePoint: Int? = null
    return onPreviewKeyEvent { event ->
        val codePoint = event.utf16CodePoint
        when (event.type) {
            KeyEventType.KeyDown -> {
                if (!event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
                    val value = valueOf()
                    if (!value.selection.collapsed) {
                        val pair = wrapPairFor(codePoint)
                        if (pair != null) {
                            swallowedCodePoint = codePoint
                            onFormat(FormatAction.WrapSelection(pair.first, pair.second))
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                swallowedCodePoint = null
                false
            }

            KeyEventType.Unknown -> {
                if (codePoint != 0 && codePoint == swallowedCodePoint) {
                    swallowedCodePoint = null
                    return@onPreviewKeyEvent true
                }
                if (!event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
                    val value = valueOf()
                    if (!value.selection.collapsed) {
                        val pair = wrapPairFor(codePoint)
                        if (pair != null) {
                            onFormat(FormatAction.WrapSelection(pair.first, pair.second))
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                false
            }

            KeyEventType.KeyUp -> {
                if (swallowedCodePoint != null && codePoint == swallowedCodePoint) {
                    swallowedCodePoint = null
                    return@onPreviewKeyEvent true
                }
                false
            }

            else -> false
        }
    }
}

private fun Modifier.enterContinuesList(
    valueOf: () -> TextFieldValue,
    onFormat: (FormatAction) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
    if (event.isShiftPressed || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return@onPreviewKeyEvent false
    }
    val caret = listContinuationCaret(valueOf()) ?: return@onPreviewKeyEvent false
    onFormat(FormatAction.ContinueList(caret))
    true
}

internal fun listContinuationCaret(value: TextFieldValue): Int? {
    if (!value.selection.collapsed) return null
    val caret = value.selection.start.coerceIn(0, value.text.length)
    if (lineMarkerKindAt(value.text, caret) == LineMarkerKind.None) return null
    return caret
}

private fun Modifier.deletePreviousWordKey(
    onDeletePreviousWord: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (event.key != Key.Backspace) return@onPreviewKeyEvent false
    val ctrlOnly = event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed
    val altOnly = event.isAltPressed && !event.isCtrlPressed && !event.isMetaPressed
    if (!ctrlOnly && !altOnly) return@onPreviewKeyEvent false
    onDeletePreviousWord()
    true
}

private fun Modifier.backspaceRemovesTaskMarker(
    valueOf: () -> TextFieldValue,
    onFormat: (FormatAction) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (event.key != Key.Backspace) return@onPreviewKeyEvent false
    if (event.isShiftPressed || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return@onPreviewKeyEvent false
    }
    val value = valueOf()
    if (!value.selection.collapsed) return@onPreviewKeyEvent false
    if (!caretAfterTaskMarker(value.text, value.selection.start)) return@onPreviewKeyEvent false
    onFormat(FormatAction.DeleteTaskMarker(value.selection.start))
    true
}

private fun Modifier.backspaceAtStart(
    valueOf: () -> TextFieldValue,
    handlerOf: () -> (() -> Unit)?,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (event.key != Key.Backspace) return@onPreviewKeyEvent false
    if (event.isShiftPressed || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return@onPreviewKeyEvent false
    }
    val value = valueOf()
    if (!value.selection.collapsed || value.selection.start != 0) return@onPreviewKeyEvent false
    val handler = handlerOf() ?: return@onPreviewKeyEvent false
    handler()
    true
}

private fun Modifier.verticalCaretKeys(
    valueOf: () -> TextFieldValue,
    maskedOf: () -> MaskedDocument,
    layoutOf: () -> TextLayoutResult?,
    column: CaretColumn,
    onValueChange: (TextFieldValue) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val downwards = when (event.key) {
        Key.DirectionDown -> true
        Key.DirectionUp -> false
        else -> {
            column.x = null
            return@onPreviewKeyEvent false
        }
    }
    if (event.isShiftPressed || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        column.x = null
        return@onPreviewKeyEvent false
    }
    val layout = layoutOf() ?: return@onPreviewKeyEvent false
    val moved = caretByLine(valueOf(), maskedOf(), layout, downwards, column)
    onValueChange(moved)
    true
}

private fun caretByLine(
    value: TextFieldValue,
    masked: MaskedDocument,
    layout: TextLayoutResult,
    downwards: Boolean,
    column: CaretColumn,
): TextFieldValue {
    val mask = masked.mask
    val caret = mask.originalToTransformed(value.selection.start)
    val line = layout.getLineForOffset(caret)
    val targetLine = line + if (downwards) 1 else -1
    if (targetLine < 0) {
        column.x = null
        return value.copy(selection = TextRange(0))
    }
    if (targetLine >= layout.lineCount) {
        column.x = null
        return value.copy(selection = TextRange(value.text.length))
    }
    val x = column.x ?: layout.getHorizontalPosition(caret, usePrimaryDirection = true)
    column.x = x
    val y = (layout.getLineTop(targetLine) + layout.getLineBottom(targetLine)) / 2f
    val target = mask.transformedToOriginal(layout.getOffsetForPosition(Offset(x, y)))
    return value.copy(selection = TextRange(target.coerceIn(0, value.text.length)))
}

private fun TextStyle.lineHeightPx(density: Density): Float = with(density) {
    when {
        lineHeight.isSp -> lineHeight.toPx()
        lineHeight.isEm && fontSize.isSp -> fontSize.toPx() * lineHeight.value
        fontSize.isSp -> fontSize.toPx() * 1.4f
        else -> 24f
    }
}

private data class CaretScrollKey(
    val activeCaret: Int,
    val expectedText: String,
    val viewportPx: Float,
    val keyboardInset: Int,
    val isFocused: Boolean,
    val caretTopInScroll: Float,
    val hasSelection: Boolean,
)

private class CaretScrollState {
    var previousCaretTopPx: Float? = null
    var lastRevealId: Int? = null
    var lastStateKey: CaretScrollKey? = null
}

private fun applyCaretScrollSync(
    activeCaret: Int,
    transformedCaret: Int,
    expectedText: String,
    result: TextLayoutResult,
    viewportPx: Float,
    keyboardInset: Int,
    revealRequest: RevealRequest?,
    isFocused: Boolean,
    scrollState: ScrollState?,
    fieldTopPx: Float,
    caretMargin: Float,
    bodyLineHeightPx: Float,
    lastPointerTap: MutableState<Boolean>,
    caretScrollState: CaretScrollState,
    hasSelection: Boolean,
    isPointerDown: Boolean = false,
) {
    if (scrollState == null) return
    if (isPointerDown && !hasSelection) return
    if (result.layoutInput.text.text != expectedText) return
    if (!isFocused && keyboardInset <= 0) {
        caretScrollState.previousCaretTopPx = null
        caretScrollState.lastStateKey = null
        return
    }
    val reveal = revealRequest?.takeIf {
        it.id != caretScrollState.lastRevealId && it.offset == activeCaret && viewportPx > 0f
    }
    if (reveal != null) return

    val offset = transformedCaret.coerceIn(0, result.layoutInput.text.length)
    val line = result.getLineForOffset(offset)
    val lineTop = result.getLineTop(line)
    val lineBottom = result.getLineBottom(line)
    val caretTopInScroll = fieldTopPx + lineTop
    val caretBottomInScroll = fieldTopPx + lineBottom
    val lineHeight = (lineBottom - lineTop).coerceAtLeast(bodyLineHeightPx)
    val key = CaretScrollKey(
        activeCaret = activeCaret,
        expectedText = expectedText,
        viewportPx = viewportPx,
        keyboardInset = keyboardInset,
        isFocused = isFocused,
        caretTopInScroll = caretTopInScroll,
        hasSelection = hasSelection,
    )
    if (caretScrollState.lastStateKey == key) return

    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val target = computeCaretScrollTarget(
        currentScroll = scrollState.value,
        maxScroll = scrollState.maxValue,
        viewportPx = viewportPx,
        caretTopPx = caretTopInScroll,
        caretBottomPx = caretBottomInScroll,
        lineHeightPx = lineHeight,
        previousCaretTopPx = caretScrollState.previousCaretTopPx,
        isPointerTap = lastPointerTap.value,
        isMobile = isMobile,
        marginPx = caretMargin,
        hasSelection = hasSelection,
    )
    if (target == null) {
        caretScrollState.previousCaretTopPx = if (hasSelection) null else caretTopInScroll
        lastPointerTap.value = false
        caretScrollState.lastStateKey = key
        return
    }
    val before = scrollState.value
    scrollState.dispatchRawDelta((target - before).toFloat())
    val applied = scrollState.value - before
    lastPointerTap.value = false
    if (scrollState.value == target) {
        caretScrollState.previousCaretTopPx = if (hasSelection) null else caretTopInScroll
        caretScrollState.lastStateKey = key
    } else {
        caretScrollState.previousCaretTopPx = if (hasSelection) {
            null
        } else {
            (caretScrollState.previousCaretTopPx ?: caretTopInScroll) + applied
        }
    }
}

@Composable
private fun CaretScrollTracker(
    activeCaret: Int,
    transformedCaret: Int,
    expectedText: String,
    originalText: String,
    layout: TextLayoutResult?,
    viewportPx: Float,
    keyboardInset: Int,
    revealRequest: RevealRequest?,
    isFocused: Boolean,
    scrollState: ScrollState?,
    fieldTopPx: () -> Float,
    caretMargin: Float,
    bodyLineHeightPx: Float,
    lastPointerTap: MutableState<Boolean>,
    caretScrollState: CaretScrollState,
    bringCaretIntoView: BringIntoViewRequester,
    highlight: RevealHighlight,
    highlightScope: CoroutineScope,
    hasSelection: Boolean,
    isPointerDown: Boolean = false,
) {
    val isMobile = currentPlatformKind() == PlatformKind.Mobile

    LaunchedEffect(activeCaret, expectedText, layout, viewportPx, keyboardInset, revealRequest, isFocused, hasSelection, isPointerDown) {
        if (isPointerDown && !hasSelection) return@LaunchedEffect
        val result = layout ?: return@LaunchedEffect
        if (result.layoutInput.text.text != expectedText) return@LaunchedEffect
        val offset = transformedCaret.coerceIn(0, result.layoutInput.text.length)
        val line = result.getLineForOffset(offset)
        val lineTop = result.getLineTop(line)
        val lineBottom = result.getLineBottom(line)
        val fieldTop = fieldTopPx()
        val caretTopInScroll = fieldTop + lineTop
        val caretBottomInScroll = fieldTop + lineBottom
        val lineHeight = (lineBottom - lineTop).coerceAtLeast(bodyLineHeightPx)

        val reveal = revealRequest?.takeIf {
            it.id != caretScrollState.lastRevealId && it.offset == activeCaret && viewportPx > 0f
        }
        if (reveal != null) {
            val lineRange = lineRangeAt(originalText, activeCaret)
            highlightScope.launch { highlight.breathe(lineRange) }
            if (scrollState != null) {
                val target = (caretTopInScroll - caretMargin).roundToInt().coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(target)
            } else {
                val caret = plainCaretBoundsOf(result, offset, caretMargin)
                bringCaretIntoView.bringIntoView(caret.copy(bottom = caret.top + viewportPx))
            }
            caretScrollState.lastRevealId = reveal.id
            caretScrollState.previousCaretTopPx = if (hasSelection) null else caretTopInScroll
            lastPointerTap.value = false
            caretScrollState.lastStateKey = CaretScrollKey(
                activeCaret = activeCaret,
                expectedText = expectedText,
                viewportPx = viewportPx,
                keyboardInset = keyboardInset,
                isFocused = isFocused,
                caretTopInScroll = caretTopInScroll,
                hasSelection = hasSelection,
            )
            return@LaunchedEffect
        }

        if (!isFocused && keyboardInset <= 0) {
            caretScrollState.previousCaretTopPx = null
            caretScrollState.lastStateKey = null
            return@LaunchedEffect
        }

        val key = CaretScrollKey(
            activeCaret = activeCaret,
            expectedText = expectedText,
            viewportPx = viewportPx,
            keyboardInset = keyboardInset,
            isFocused = isFocused,
            caretTopInScroll = caretTopInScroll,
            hasSelection = hasSelection,
        )
        if (caretScrollState.lastStateKey == key) return@LaunchedEffect
        caretScrollState.lastStateKey = key

        if (scrollState != null) {
            val target = computeCaretScrollTarget(
                currentScroll = scrollState.value,
                maxScroll = scrollState.maxValue,
                viewportPx = viewportPx,
                caretTopPx = caretTopInScroll,
                caretBottomPx = caretBottomInScroll,
                lineHeightPx = lineHeight,
                previousCaretTopPx = caretScrollState.previousCaretTopPx,
                isPointerTap = lastPointerTap.value,
                isMobile = isMobile,
                marginPx = caretMargin,
                hasSelection = hasSelection,
            )
            caretScrollState.previousCaretTopPx = if (hasSelection) null else caretTopInScroll
            lastPointerTap.value = false
            if (target != null) {
                scrollState.scrollTo(target)
            }
        } else {
            caretScrollState.previousCaretTopPx = if (hasSelection) null else caretTopInScroll
            lastPointerTap.value = false
            bringCaretIntoView.bringIntoView(plainCaretBoundsOf(result, offset, caretMargin))
        }
    }
}
