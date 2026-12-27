package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIconButton
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MarkdownParser
import com.github.adibfara.verse.core.markdown.MarkdownTableData
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.MdDocument
import com.github.adibfara.verse.core.markdown.MdImage
import com.github.adibfara.verse.core.markdown.MdRange
import com.github.adibfara.verse.core.markdown.StyleKind
import com.github.adibfara.verse.core.markdown.TableCellSelection
import com.github.adibfara.verse.core.markdown.TableColumnAlign
import com.github.adibfara.verse.core.markdown.buildMaskedText
import com.github.adibfara.verse.core.markdown.isRtlLine
import com.github.adibfara.verse.core.markdown.looksLikeWebUrl
import com.github.adibfara.verse.core.markdown.markdownWebLinkFor
import com.github.adibfara.verse.core.markdown.maskDocument
import com.github.adibfara.verse.core.markdown.maskEditsFor
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.persistence.LinkPasteStyle
import com.github.adibfara.verse.core.platform.ClipboardContent
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import com.github.adibfara.verse.core.platform.fetchPageTitle
import com.github.adibfara.verse.feature.editor.PastedLinkPrompt
import com.github.adibfara.verse.feature.viewer.ui.LocalSpaceImageLoader
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class TableCellPasteSupport(
    val readClipboard: suspend () -> ClipboardContent,
    val saveImageAndFormat: suspend (ClipboardContent.Image) -> String?,
    val defaultLinkPasteStyle: () -> LinkPasteStyle,
)

private data class RowLayoutBand(val topPx: Float, val heightPx: Float)

@Composable
fun MarkdownTableBlock(
    data: MarkdownTableData,
    readOnly: Boolean,
    onDataChange: (MarkdownTableData) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteTable: (() -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
    onOpenImageInNewTab: ((String) -> Unit)? = onOpenLink,
    pasteSupport: TableCellPasteSupport? = null,
    segmentIndex: Int = -1,
    cellSelectionOf: ((Int, Int) -> TableCellSelection)? = null,
    pendingFocusTarget: TableCellFocusTarget? = null,
    onCellCaretAnchor: ((Int, Int, Int) -> Unit)? = null,
    selectionRegistry: DocumentSelectionRegistry? = null,
    moreHighlighting: Boolean = false,
) {
    if (data.columnCount <= 0) return

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val cellParser = remember { MarkdownParser() }
    val markdownStyles = rememberMarkdownStyles(moreHighlighting)
    val isMobile = currentPlatformKind() == PlatformKind.Mobile
    val showDesktopHandles = !readOnly && !isMobile

    val cellStyle = typography.editorTable
    val headerStyle = remember(cellStyle) { cellStyle.copy(fontWeight = FontWeight.SemiBold) }
    val horizontalCellPad = spacing.md * 2
    val extraCaretSpace = spacing.md
    val minColWidth = sizes.tableCellMinWidth
    val maxColWidth = sizes.tableCellMaxWidth
    val minImageColWidth = sizes.tableImageMinWidth
    val controlSize = sizes.tableControlSize
    val controlGap = spacing.xs
    val rowHandleWidth = if (showDesktopHandles) sizes.iconSmall + spacing.xs else 0.dp

    val measuredWidths: List<Dp> = remember(data, readOnly, cellStyle, headerStyle, density, minColWidth, maxColWidth, minImageColWidth) {
        (0 until data.columnCount).map { col ->
            val headerText = data.headers.getOrElse(col) { "" }
            val headerSample = if (headerText.isNotEmpty() || readOnly) {
                headerText.ifEmpty { " " }
            } else {
                "Column ${col + 1}"
            }
            val headerDoc = parseTableCellInlineDocument(cellParser, headerSample)
            val visibleHeader = buildMaskedText(headerSample, maskEditsFor(headerDoc)).transformedText
            var maxPx = textMeasurer.measure(
                text = visibleHeader.ifEmpty { " " },
                style = headerStyle,
                softWrap = false,
                maxLines = 1,
            ).size.width
            if (headerDoc.images.isNotEmpty()) {
                val imageDp = headerDoc.images.maxOf { it.requestedWidthDp?.dp ?: minImageColWidth }
                maxPx = maxOf(maxPx, with(density) { imageDp.roundToPx() })
            }
            data.rows.forEach { row ->
                val cellText = row.getOrElse(col) { "" }
                if (cellText.isNotEmpty()) {
                    val cellDoc = parseTableCellInlineDocument(cellParser, cellText)
                    if (cellDoc.images.isNotEmpty()) {
                        val imageDp = cellDoc.images.maxOf { it.requestedWidthDp?.dp ?: minImageColWidth }
                        maxPx = maxOf(maxPx, with(density) { imageDp.roundToPx() })
                    }
                    if (!tableCellHasOnlyImages(cellText, cellDoc.images)) {
                        val visibleCell = buildMaskedText(cellText, maskEditsFor(cellDoc)).transformedText
                        val widthPx = textMeasurer.measure(
                            text = visibleCell.ifEmpty { " " },
                            style = cellStyle,
                            softWrap = false,
                            maxLines = 1,
                        ).size.width
                        if (widthPx > maxPx) maxPx = widthPx
                    }
                }
            }
            val measuredDp = with(density) { maxPx.toDp() } + horizontalCellPad + extraCaretSpace
            measuredDp.coerceIn(minColWidth, maxColWidth)
        }
    }

    val wrapperInteraction = remember { MutableInteractionSource() }
    val isWrapperHovered by wrapperInteraction.collectIsHoveredAsState()
    val minusGutterInteraction = remember { MutableInteractionSource() }
    val isMinusGutterHovered by minusGutterInteraction.collectIsHoveredAsState()
    val minusButtonInteraction = remember { MutableInteractionSource() }
    val isMinusButtonHovered by minusButtonInteraction.collectIsHoveredAsState()
    val isMinusHovered = isMinusGutterHovered || isMinusButtonHovered
    val addRowButtonInteraction = remember { MutableInteractionSource() }
    val isAddRowHovered by addRowButtonInteraction.collectIsHoveredAsState()
    var hoveredRowIndex by remember { mutableStateOf<Int?>(null) }
    var activeRowIndex by remember { mutableStateOf<Int?>(null) }
    var lingeringRemoveRow by remember { mutableStateOf<Int?>(null) }
    var headerFocused by remember { mutableStateOf(false) }

    var activeCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastFocusedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingFocusCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingScrollToEnd by remember { mutableStateOf(false) }
    var pendingScrollToStart by remember { mutableStateOf(false) }
    var optionsSheetOpen by remember { mutableStateOf(false) }
    var optionsTargetCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tableExpanded by remember {
        mutableStateOf(data.rows.all { row -> row.all { it.isBlank() } })
    }
    LaunchedEffect(activeCell) {
        if (activeCell != null) tableExpanded = true
    }

    var draggedCol by remember { mutableStateOf<Int?>(null) }
    var colDragDeltaPx by remember { mutableFloatStateOf(0f) }
    var draggedRow by remember { mutableStateOf<Int?>(null) }
    var rowDragDeltaPx by remember { mutableFloatStateOf(0f) }

    val rowBands = remember { mutableStateMapOf<Int, RowLayoutBand>() }
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var tableHeightPx by remember { mutableFloatStateOf(0f) }

    val horizontalScrollState = rememberScrollState()
    val currentData by rememberUpdatedState(data)
    val currentOnDataChange by rememberUpdatedState(onDataChange)

    val focusGrid = remember(data.rows.size, data.columnCount) {
        List(data.rows.size + 1) { List(data.columnCount) { FocusRequester() } }
    }

    fun insertRowAfterAndFocus(gridRow: Int) {
        if (readOnly) return
        val insertAt = gridRow.coerceIn(0, currentData.rows.size)
        pendingFocusCell = (insertAt + 1) to 0
        pendingScrollToStart = true
        currentOnDataChange(currentData.withRowAdded(insertAt))
    }

    fun addRowAndFocus() {
        insertRowAfterAndFocus(currentData.rows.size)
    }

    fun addColumnAndFocus() {
        val nextCol = currentData.columnCount
        pendingFocusCell = 0 to nextCol
        pendingScrollToEnd = true
        currentOnDataChange(currentData.withColumnAdded())
    }

    fun moveFocus(gridRow: Int, col: Int, forward: Boolean) {
        val totalRows = focusGrid.size
        val cols = data.columnCount
        if (totalRows == 0 || cols == 0) return
        val flat = gridRow * cols + col + if (forward) 1 else -1
        if (flat in 0 until (totalRows * cols)) {
            val nextRow = flat / cols
            val nextCol = flat % cols
            runCatching { focusGrid[nextRow][nextCol].requestFocus() }
        }
    }

    fun advanceImeCell(gridRow: Int, col: Int) {
        val totalRows = focusGrid.size
        val cols = currentData.columnCount
        if (totalRows == 0 || cols == 0) return
        val isLastCell = gridRow == totalRows - 1 && col == cols - 1
        if (isLastCell) {
            addRowAndFocus()
        } else {
            moveFocus(gridRow, col, forward = true)
        }
    }

    LaunchedEffect(
        pendingFocusCell,
        pendingScrollToEnd,
        pendingScrollToStart,
        data.rows.size,
        data.columnCount,
    ) {
        if (!pendingScrollToEnd && !pendingScrollToStart && pendingFocusCell == null) return@LaunchedEffect
        withFrameNanos { }
        val focusTarget = pendingFocusCell
        if (focusTarget != null) {
            val requester = focusGrid.getOrNull(focusTarget.first)?.getOrNull(focusTarget.second)
            if (requester != null) {
                pendingFocusCell = null
                runCatching { requester.requestFocus() }
            }
        }
        if (pendingScrollToEnd) {
            pendingScrollToEnd = false
            horizontalScrollState.animateScrollTo(horizontalScrollState.maxValue)
        } else if (pendingScrollToStart) {
            pendingScrollToStart = false
            horizontalScrollState.animateScrollTo(0)
        }
    }

    LaunchedEffect(pendingFocusTarget) {
        val target = pendingFocusTarget ?: return@LaunchedEffect
        pendingFocusCell = (if (target.row == -1) 0 else target.row + 1) to target.col
    }

    LaunchedEffect(hoveredRowIndex, activeRowIndex, isMinusHovered, data.rows.size, showDesktopHandles) {
        if (!showDesktopHandles) {
            lingeringRemoveRow = null
            return@LaunchedEffect
        }
        val immediate = hoveredRowIndex ?: activeRowIndex
        when {
            immediate != null && immediate in data.rows.indices -> {
                lingeringRemoveRow = immediate
            }
            lingeringRemoveRow == null -> Unit
            lingeringRemoveRow !in data.rows.indices -> {
                lingeringRemoveRow = null
            }
            isMinusHovered -> Unit
            else -> {
                delay(1000L)
                lingeringRemoveRow = null
            }
        }
    }

    val isTableActive = isWrapperHovered || activeRowIndex != null || headerFocused || isMinusHovered || isAddRowHovered
    val showPlusButtons = showDesktopHandles && isTableActive
    val removeRowTarget = lingeringRemoveRow?.takeIf {
        showDesktopHandles && draggedRow == null && it in data.rows.indices
    }

    BoxWithConstraints(
        modifier = modifier
            .testTag(VerseTestTags.TableBlock)
            .fillMaxWidth()
            .hoverable(wrapperInteraction),
    ) {
        val containerMaxWidth = maxWidth
        val rightGutter = if (showDesktopHandles) controlSize + controlGap else 0.dp
        val availableWidth = (maxWidth - rightGutter).coerceAtLeast(minColWidth)
        val totalMeasured = measuredWidths.fold(0.dp) { acc, w -> acc + w } + rowHandleWidth
        val needsHorizontalScroll = totalMeasured > availableWidth
        val columnWidths: List<Dp> = remember(measuredWidths, availableWidth, needsHorizontalScroll, rowHandleWidth) {
            val contentTotal = measuredWidths.fold(0.dp) { acc, w -> acc + w }
            val availableForCols = (availableWidth - rowHandleWidth).coerceAtLeast(minColWidth)
            if (needsHorizontalScroll || contentTotal <= 0.dp || contentTotal >= availableForCols) {
                measuredWidths
            } else {
                val extra = availableForCols - contentTotal
                measuredWidths.map { w -> w + extra * (w / contentTotal) }
            }
        }
        val columnWidthsPx = remember(columnWidths, density) {
            columnWidths.map { with(density) { it.toPx() } }
        }
        val renderedTableWidth = columnWidths.fold(rowHandleWidth) { acc, w -> acc + w }
        val tableViewportWidth = if (needsHorizontalScroll) availableWidth else renderedTableWidth
        val dropColTarget = draggedCol?.let { from ->
            computeTargetIndex(from, colDragDeltaPx, columnWidthsPx)
        }
        val clampedColDragDeltaPx = draggedCol?.let { from ->
            if (from in columnWidthsPx.indices) {
                var left = 0f
                for (i in 0 until from) left += columnWidthsPx[i]
                val total = columnWidthsPx.sum()
                val maxDelta = (total - left - columnWidthsPx[from]).coerceAtLeast(0f)
                colDragDeltaPx.coerceIn(-left, maxDelta)
            } else {
                0f
            }
        } ?: 0f
        val colVisualShiftsPx: List<Float> = List(data.columnCount) { col ->
            val from = draggedCol
            val targetNeighborShift = when {
                from == null || dropColTarget == null || col == from -> 0f
                from < dropColTarget && col in (from + 1)..dropColTarget ->
                    -(columnWidthsPx.getOrElse(from) { 0f })
                from > dropColTarget && col in dropColTarget until from ->
                    columnWidthsPx.getOrElse(from) { 0f }
                else -> 0f
            }
            val animatedShift by animateFloatAsState(
                targetValue = targetNeighborShift,
                animationSpec = tween(VerseTheme.motion.fastMillis),
            )
            when {
                from == null -> 0f
                col == from -> clampedColDragDeltaPx
                else -> animatedShift
            }
        }

        val rowHeightsPx = (0 until data.rows.size).map { idx ->
            rowBands[idx]?.heightPx?.coerceAtLeast(24f) ?: 36f
        }
        val dropRowTarget = draggedRow?.let { from ->
            computeTargetIndex(from, rowDragDeltaPx, rowHeightsPx)
        }
        val clampedRowDragDeltaPx = draggedRow?.let { from ->
            if (from in rowHeightsPx.indices) {
                var top = 0f
                for (i in 0 until from) top += rowHeightsPx[i]
                val total = rowHeightsPx.sum()
                val maxDelta = (total - top - rowHeightsPx[from]).coerceAtLeast(0f)
                rowDragDeltaPx.coerceIn(-top, maxDelta)
            } else {
                0f
            }
        } ?: 0f
        val rowVisualShiftsPx: List<Float> = List(data.rows.size) { rowIndex ->
            val from = draggedRow
            val draggedHeight = from?.let { rowBands[it]?.heightPx ?: 36f } ?: 36f
            val targetNeighborShift = when {
                from == null || dropRowTarget == null || rowIndex == from -> 0f
                from < dropRowTarget && rowIndex in (from + 1)..dropRowTarget -> -draggedHeight
                from > dropRowTarget && rowIndex in dropRowTarget until from -> draggedHeight
                else -> 0f
            }
            val animatedShift by animateFloatAsState(
                targetValue = targetNeighborShift,
                animationSpec = tween(VerseTheme.motion.fastMillis),
            )
            when {
                from == null -> 0f
                rowIndex == from -> clampedRowDragDeltaPx
                else -> animatedShift
            }
        }

        val plusAlpha by animateFloatAsState(
            targetValue = if (showPlusButtons) 1f else 0f,
            animationSpec = tween(VerseTheme.motion.fastMillis),
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                val tableShape = RoundedCornerShape(sizes.tableCornerRadius)

                Box(
                    modifier = Modifier
                        .width(tableViewportWidth)
                        .clip(tableShape)
                        .background(colors.surface, tableShape)
                        .border(sizes.borderWidth, colors.border, tableShape)
                        .onGloballyPositioned { coords ->
                            tableHeightPx = coords.size.height.toFloat()
                            selectionRegistry?.registerTable(segmentIndex, coords)
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .testTag(VerseTestTags.TableScrollContainer)
                            .horizontalScroll(horizontalScrollState)
                            .width(renderedTableWidth),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .background(colors.tableHeaderBackground)
                                .onGloballyPositioned { coords ->
                                    headerHeightPx = coords.size.height.toFloat()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showDesktopHandles) {
                                Box(modifier = Modifier.width(rowHandleWidth).fillMaxHeight())
                            }
                            for (col in 0 until data.columnCount) {
                                if (col > 0) {
                                    val isDropEdge = dropColTarget != null && draggedCol != null &&
                                        ((dropColTarget == col && dropColTarget < draggedCol!!) ||
                                            (dropColTarget == col - 1 && dropColTarget > draggedCol!!))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(if (isDropEdge) 2.dp else sizes.borderWidth)
                                            .background(if (isDropEdge) colors.accent else colors.border),
                                    )
                                }
                                val colWidth = columnWidths[col]
                                val cellText = data.headers.getOrElse(col) { "" }
                                val align = textAlignFor(data.alignments.getOrElse(col) { TableColumnAlign.None })
                                val isDraggedCol = draggedCol == col
                                val colShiftPx = colVisualShiftsPx.getOrElse(col) { 0f }
                                val isHeaderCellActive = isMobile && activeCell == (0 to col)
                                Box(
                                    modifier = Modifier
                                        .width(colWidth)
                                        .fillMaxHeight()
                                        .zIndex(if (isDraggedCol) 10f else 0f)
                                        .graphicsLayer {
                                            translationX = colShiftPx
                                            alpha = if (isDraggedCol) 0.94f else 1f
                                        }
                                        .then(
                                            when {
                                                isDraggedCol -> Modifier
                                                    .background(colors.surfaceRaised)
                                                    .border(sizes.borderWidth, colors.accent.copy(alpha = 0.5f))

                                                isHeaderCellActive -> Modifier.background(
                                                    colors.accentSubtle.copy(alpha = 0.28f),
                                                )

                                                else -> Modifier
                                            },
                                        ),
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        TableCellInput(
                                            value = cellText,
                                            placeholder = if (readOnly) null else "Column ${col + 1}",
                                            readOnly = readOnly,
                                            pasteSupport = pasteSupport,
                                            isMobile = isMobile,
                                            cellParser = cellParser,
                                            markdownStyles = markdownStyles,
                                            onOpenLink = onOpenLink,
                                            onOpenImageInNewTab = onOpenImageInNewTab,
                                            style = headerStyle.copy(
                                                color = colors.textPrimary,
                                                textAlign = align,
                                                textDirection = if (isRtlLine(cellText)) TextDirection.Rtl else TextDirection.Ltr,
                                            ),
                                            focusRequester = focusGrid[0][col],
                                            onFocusChange = { focused ->
                                                if (focused) {
                                                    headerFocused = true
                                                    activeRowIndex = null
                                                    activeCell = 0 to col
                                                    lastFocusedCell = 0 to col
                                                } else {
                                                    if (headerFocused) headerFocused = false
                                                    if (activeCell == 0 to col) activeCell = null
                                                }
                                            },
                                            onValueChange = { updated ->
                                                currentOnDataChange(currentData.withCellUpdated(-1, col, updated))
                                            },
                                            onTab = { shift -> moveFocus(0, col, forward = !shift) },
                                            onEnter = { insertRowAfterAndFocus(0) },
                                            onImeNext = { advanceImeCell(0, col) },
                                            cellSelection = cellSelectionOf?.invoke(-1, col) ?: TableCellSelection.None,
                                            pendingCaretOffset = pendingFocusTarget
                                                ?.takeIf { it.segmentIndex == segmentIndex && it.row == -1 && it.col == col }
                                                ?.offset,
                                            onCaretAnchor = { offset -> onCellCaretAnchor?.invoke(-1, col, offset) },
                                            onRegisterCell = { coords, cellLayout, cellMasked, textLength ->
                                                selectionRegistry?.registerCell(segmentIndex, -1, col, coords, cellLayout, cellMasked, textLength)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    horizontal = spacing.md,
                                                    vertical = spacing.sm,
                                                ),
                                        )
                                        if (showDesktopHandles) {
                                            val handleAlpha by animateFloatAsState(
                                                targetValue = if (isTableActive || draggedCol == col) 0.75f else 0f,
                                                animationSpec = tween(VerseTheme.motion.fastMillis),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .fillMaxWidth()
                                                    .height(sizes.iconSmall + spacing.xxs)
                                                    .graphicsLayer { alpha = handleAlpha }
                                                    .onGloballyPositioned { selectionRegistry?.registerExclusion("table-$segmentIndex-col-$col", it) }
                                                    .pointerHoverIcon(PointerIcon.Hand)
                                                    .pointerInput(col, columnWidthsPx) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = {
                                                                draggedCol = col
                                                                colDragDeltaPx = 0f
                                                            },
                                                            onDragEnd = {
                                                                val from = draggedCol
                                                                if (from != null) {
                                                                    val target = computeTargetIndex(
                                                                        from,
                                                                        colDragDeltaPx,
                                                                        columnWidthsPx,
                                                                    )
                                                                    if (target != from) {
                                                                        currentOnDataChange(
                                                                            currentData.withColumnMoved(from, target),
                                                                        )
                                                                    }
                                                                }
                                                                draggedCol = null
                                                                colDragDeltaPx = 0f
                                                            },
                                                            onDragCancel = {
                                                                draggedCol = null
                                                                colDragDeltaPx = 0f
                                                            },
                                                            onHorizontalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                colDragDeltaPx += dragAmount
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                VerseIcon(
                                                    icon = VerseIcons.GripHorizontal,
                                                    contentDescription = "Reorder column",
                                                    tint = if (draggedCol == col) colors.accent else colors.textMuted,
                                                    size = sizes.iconSmall,
                                                )
                                            }
                                        }
                                    }
                                    if (dropColTarget == 0 && draggedCol != null && draggedCol != 0 && col == 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxHeight()
                                                .width(2.dp)
                                                .background(colors.accent),
                                        )
                                    }
                                    if (dropColTarget == data.columnCount - 1 &&
                                        draggedCol != null &&
                                        draggedCol != data.columnCount - 1 &&
                                        col == data.columnCount - 1
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight()
                                                .width(2.dp)
                                                .background(colors.accent),
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.borderWidth)
                                .background(colors.borderStrong),
                        )

                        data.rows.forEachIndexed { rowIndex, row ->
                            val isDropBefore = dropRowTarget == rowIndex &&
                                draggedRow != null &&
                                dropRowTarget < draggedRow!!
                            val isDropAfter = dropRowTarget == rowIndex &&
                                draggedRow != null &&
                                dropRowTarget > draggedRow!!

                            if (rowIndex > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (isDropBefore) 2.dp else sizes.borderWidth)
                                        .background(if (isDropBefore) colors.accent else colors.border),
                                )
                            } else if (isDropBefore) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(colors.accent),
                                )
                            }

                            val rowInteraction = remember(rowIndex) { MutableInteractionSource() }
                            val isRowHovered by rowInteraction.collectIsHoveredAsState()
                            if (isRowHovered) {
                                hoveredRowIndex = rowIndex
                            } else if (hoveredRowIndex == rowIndex) {
                                hoveredRowIndex = null
                            }

                            val isActiveRow = activeRowIndex == rowIndex
                            val rowBackground by animateColorAsState(
                                targetValue = when {
                                    isActiveRow -> colors.tableRowActive
                                    isRowHovered -> colors.surfaceHover.copy(alpha = 0.55f)
                                    else -> colors.surfaceHover.copy(alpha = 0f)
                                },
                                animationSpec = tween(VerseTheme.motion.fastMillis),
                            )

                            val isDraggedRow = draggedRow == rowIndex
                            val rowShiftPx = rowVisualShiftsPx.getOrElse(rowIndex) { 0f }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .zIndex(if (isDraggedRow) 10f else 0f)
                                    .graphicsLayer {
                                        translationY = rowShiftPx
                                        alpha = if (isDraggedRow) 0.95f else 1f
                                    }
                                    .then(
                                        if (isDraggedRow) {
                                            Modifier
                                                .shadow(VerseTheme.elevation.subtle)
                                                .background(colors.surfaceRaised)
                                                .border(sizes.borderWidth, colors.accent.copy(alpha = 0.6f))
                                        } else {
                                            Modifier.background(rowBackground)
                                        },
                                    )
                                    .hoverable(rowInteraction)
                                    .onGloballyPositioned { coords ->
                                        if (draggedRow == null || rowBands[rowIndex] == null) {
                                            rowBands[rowIndex] = RowLayoutBand(
                                                topPx = coords.positionInParent().y,
                                                heightPx = coords.size.height.toFloat(),
                                            )
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showDesktopHandles) {
                                    val showRowHandle = isRowHovered || isActiveRow || draggedRow == rowIndex
                                    val handleAlpha by animateFloatAsState(
                                        targetValue = if (showRowHandle) 0.75f else 0f,
                                        animationSpec = tween(VerseTheme.motion.fastMillis),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(rowHandleWidth)
                                            .fillMaxHeight()
                                            .graphicsLayer { alpha = handleAlpha }
                                            .onGloballyPositioned { selectionRegistry?.registerExclusion("table-$segmentIndex-row-$rowIndex", it) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .pointerInput(rowIndex, data.rows.size) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        draggedRow = rowIndex
                                                        rowDragDeltaPx = 0f
                                                    },
                                                    onDragEnd = {
                                                        val from = draggedRow
                                                        if (from != null) {
                                                            val heights = (0 until currentData.rows.size).map { idx ->
                                                                rowBands[idx]?.heightPx?.coerceAtLeast(24f) ?: 36f
                                                            }
                                                            val target = computeTargetIndex(from, rowDragDeltaPx, heights)
                                                            if (target != from) {
                                                                currentOnDataChange(
                                                                    currentData.withRowMoved(from, target),
                                                                )
                                                            }
                                                        }
                                                        draggedRow = null
                                                        rowDragDeltaPx = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggedRow = null
                                                        rowDragDeltaPx = 0f
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        rowDragDeltaPx += dragAmount
                                                    },
                                                )
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        VerseIcon(
                                            icon = VerseIcons.GripVertical,
                                            contentDescription = "Reorder row",
                                            tint = if (draggedRow == rowIndex) colors.accent else colors.textMuted,
                                            size = sizes.iconSmall,
                                        )
                                    }
                                }

                                for (col in 0 until data.columnCount) {
                                    if (col > 0) {
                                        val isDropEdge = dropColTarget != null && draggedCol != null &&
                                            ((dropColTarget == col && dropColTarget < draggedCol!!) ||
                                                (dropColTarget == col - 1 && dropColTarget > draggedCol!!))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .width(if (isDropEdge) 2.dp else sizes.borderWidth)
                                                .background(if (isDropEdge) colors.accent else colors.border),
                                        )
                                    }
                                    val colWidth = columnWidths[col]
                                    val cellText = row.getOrElse(col) { "" }
                                    val align = textAlignFor(data.alignments.getOrElse(col) { TableColumnAlign.None })
                                    val isDraggedCol = draggedCol == col
                                    val colShiftPx = colVisualShiftsPx.getOrElse(col) { 0f }
                                    val isCellActive = isMobile && activeCell == ((rowIndex + 1) to col)
                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .fillMaxHeight()
                                            .zIndex(if (isDraggedCol) 10f else 0f)
                                            .graphicsLayer {
                                                translationX = colShiftPx
                                                alpha = if (isDraggedCol) 0.94f else 1f
                                            }
                                            .then(
                                                when {
                                                    isDraggedCol -> Modifier
                                                        .background(colors.tableRowActive)
                                                        .border(sizes.borderWidth, colors.accent.copy(alpha = 0.5f))

                                                    isCellActive -> Modifier.background(
                                                        colors.accentSubtle.copy(alpha = 0.28f),
                                                    )

                                                    else -> Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        TableCellInput(
                                            value = cellText,
                                            placeholder = null,
                                            readOnly = readOnly,
                                            pasteSupport = pasteSupport,
                                            isMobile = isMobile,
                                            cellParser = cellParser,
                                            markdownStyles = markdownStyles,
                                            onOpenLink = onOpenLink,
                                            onOpenImageInNewTab = onOpenImageInNewTab,
                                            style = cellStyle.copy(
                                                color = colors.textPrimary,
                                                textAlign = align,
                                                textDirection = if (isRtlLine(cellText)) TextDirection.Rtl else TextDirection.Ltr,
                                            ),
                                            focusRequester = focusGrid[rowIndex + 1][col],
                                            onFocusChange = { focused ->
                                                if (focused) {
                                                    activeRowIndex = rowIndex
                                                    headerFocused = false
                                                    activeCell = (rowIndex + 1) to col
                                                    lastFocusedCell = (rowIndex + 1) to col
                                                } else {
                                                    if (activeRowIndex == rowIndex) activeRowIndex = null
                                                    if (activeCell == (rowIndex + 1) to col) activeCell = null
                                                }
                                            },
                                            onValueChange = { updated ->
                                                currentOnDataChange(currentData.withCellUpdated(rowIndex, col, updated))
                                            },
                                            onTab = { shift -> moveFocus(rowIndex + 1, col, forward = !shift) },
                                            onEnter = { insertRowAfterAndFocus(rowIndex + 1) },
                                            onImeNext = { advanceImeCell(rowIndex + 1, col) },
                                            cellSelection = cellSelectionOf?.invoke(rowIndex, col) ?: TableCellSelection.None,
                                            pendingCaretOffset = pendingFocusTarget
                                                ?.takeIf { it.segmentIndex == segmentIndex && it.row == rowIndex && it.col == col }
                                                ?.offset,
                                            onCaretAnchor = { offset -> onCellCaretAnchor?.invoke(rowIndex, col, offset) },
                                            onRegisterCell = { coords, cellLayout, cellMasked, textLength ->
                                                selectionRegistry?.registerCell(segmentIndex, rowIndex, col, coords, cellLayout, cellMasked, textLength)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                                        )
                                    }
                                }
                            }

                            if (isDropAfter) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(colors.accent),
                                )
                            }
                        }
                    }

                    if (horizontalScrollState.canScrollBackward || horizontalScrollState.canScrollForward) {
                        Box(modifier = Modifier.matchParentSize()) {
                            if (horizontalScrollState.canScrollBackward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(spacing.lg)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    colors.surface.copy(alpha = 0.88f),
                                                    colors.surface.copy(alpha = 0f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                            if (horizontalScrollState.canScrollForward) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(spacing.lg)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    colors.surface.copy(alpha = 0f),
                                                    colors.surface.copy(alpha = 0.88f),
                                                ),
                                            ),
                                        ),
                                )
                            }
                        }
                    }
                }

                if (showDesktopHandles) {
                    val gutterHeight = with(density) { tableHeightPx.toDp() }.coerceAtLeast(controlSize)
                    var lastMinusBand by remember { mutableStateOf<RowLayoutBand?>(null) }
                    val activeMinusTarget = removeRowTarget
                    val activeMinusBand = activeMinusTarget?.let { rowBands[it] }
                    if (activeMinusTarget != null && activeMinusBand != null) {
                        lastMinusBand = activeMinusBand
                    }
                    val showMinusButton = activeMinusTarget != null && activeMinusBand != null
                    val minusAlpha by animateFloatAsState(
                        targetValue = if (showMinusButton) 1f else 0f,
                        animationSpec = tween(VerseTheme.motion.fastMillis),
                    )
                    val displayBand = activeMinusBand ?: lastMinusBand

                    Box(
                        modifier = Modifier
                            .width(rightGutter)
                            .height(gutterHeight)
                            .hoverable(minusGutterInteraction)
                            .padding(start = controlGap),
                    ) {
                        val controlPx = with(density) { controlSize.toPx() }
                        if (showPlusButtons || plusAlpha > 0.01f) {
                            val addColYOffsetPx = ((headerHeightPx - controlPx) / 2f)
                                .coerceAtLeast(0f)
                                .roundToInt()
                            TableControlButton(
                                icon = VerseIcons.Plus,
                                contentDescription = "Add column",
                                size = controlSize,
                                alpha = plusAlpha,
                                enabled = showPlusButtons,
                                onClick = { currentOnDataChange(currentData.withColumnAdded()) },
                                modifier = Modifier.offset { IntOffset(0, addColYOffsetPx) },
                            )
                        }
                        if (displayBand != null && (showMinusButton || minusAlpha > 0.01f)) {
                            val yOffsetPx = (displayBand.topPx + (displayBand.heightPx - controlPx) / 2f)
                                .coerceAtLeast(headerHeightPx)
                                .roundToInt()
                            TableControlButton(
                                icon = VerseIcons.Minus,
                                contentDescription = "Remove row",
                                size = controlSize,
                                alpha = minusAlpha,
                                enabled = showMinusButton,
                                dangerOnHover = true,
                                onClick = {
                                    val rowToRemove = activeMinusTarget ?: return@TableControlButton
                                    currentOnDataChange(currentData.withRowRemoved(rowToRemove))
                                    lingeringRemoveRow = null
                                    activeRowIndex = null
                                    hoveredRowIndex = null
                                },
                                modifier = Modifier
                                    .offset { IntOffset(0, yOffsetPx) }
                                    .hoverable(minusButtonInteraction),
                            )
                        }
                    }
                }
            }

            if (horizontalScrollState.maxValue > 0) {
                TableHorizontalScrollIndicator(
                    scrollState = horizontalScrollState,
                    modifier = Modifier.width(tableViewportWidth),
                )
            }

            if (showDesktopHandles) {
                if (showPlusButtons || plusAlpha > 0.01f) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Popup(
                            alignment = Alignment.TopStart,
                            properties = PopupProperties(focusable = false),
                        ) {
                            Box(
                                modifier = Modifier
                                    .hoverable(addRowButtonInteraction)
                                    .padding(top = controlGap),
                            ) {
                                TableControlButton(
                                    icon = VerseIcons.Plus,
                                    contentDescription = "Add row",
                                    size = controlSize,
                                    alpha = plusAlpha,
                                    enabled = showPlusButtons,
                                    onClick = { currentOnDataChange(currentData.withRowAdded()) },
                                )
                            }
                        }
                    }
                }
            } else if (isMobile && !readOnly) {
                val showExpandedBar = activeCell != null || tableExpanded
                AnimatedVisibility(visible = showExpandedBar) {
                    MobileTableActionBar(
                        rowCount = data.rows.size,
                        columnCount = data.columnCount,
                        onAddRow = ::addRowAndFocus,
                        onAddColumn = ::addColumnAndFocus,
                        onOpenOptions = {
                            optionsTargetCell = activeCell ?: lastFocusedCell
                            optionsSheetOpen = true
                        },
                    )
                }
                AnimatedVisibility(visible = !showExpandedBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xs),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TableActionChip(
                            icon = VerseIcons.MoreHorizontal,
                            label = "${data.rows.size}×${data.columnCount}",
                            contentDescription = "Table options",
                            onClick = {
                                optionsTargetCell = activeCell ?: lastFocusedCell
                                optionsSheetOpen = true
                            },
                            iconAfterLabel = true,
                            subtle = true,
                            modifier = Modifier.testTag(VerseTestTags.TableOptions),
                        )
                    }
                }
            }
        }
    }

    if (optionsSheetOpen && !readOnly) {
        MobileTableOptionsSheet(
            data = data,
            targetCell = optionsTargetCell,
            onDataChange = { updated ->
                lastFocusedCell = null
                currentOnDataChange(updated)
            },
            onDeleteTable = onDeleteTable,
            onDismiss = { optionsSheetOpen = false },
        )
    }
}

@Composable
private fun TableHorizontalScrollIndicator(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .padding(top = spacing.xs)
            .height(sizes.scrollbarWidth)
            .clip(shapes.round)
            .background(colors.border.copy(alpha = 0.45f)),
    ) {
        val viewportPx = with(density) { maxWidth.toPx() }
        val totalPx = viewportPx + scrollState.maxValue.toFloat()
        val thumbFraction = if (totalPx > 0f) (viewportPx / totalPx).coerceIn(0.15f, 1f) else 1f
        val thumbWidth = maxWidth * thumbFraction
        val trackSpanPx = with(density) { (maxWidth - thumbWidth).toPx() }.coerceAtLeast(0f)
        val scrollFraction = if (scrollState.maxValue > 0) {
            (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val offsetPx = (trackSpanPx * scrollFraction).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetPx, 0) }
                .width(thumbWidth)
                .fillMaxHeight()
                .background(colors.scrollbar, shapes.round),
        )
    }
}

@Composable
private fun MobileTableActionBar(
    rowCount: Int,
    columnCount: Int,
    onAddRow: () -> Unit,
    onAddColumn: () -> Unit,
    onOpenOptions: () -> Unit,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        TableActionChip(
            icon = VerseIcons.Plus,
            label = "Row",
            contentDescription = "Add row",
            onClick = onAddRow,
            modifier = Modifier.testTag(VerseTestTags.TableAddRow),
        )
        TableActionChip(
            icon = VerseIcons.Plus,
            label = "Column",
            contentDescription = "Add column",
            onClick = onAddColumn,
            modifier = Modifier.testTag(VerseTestTags.TableAddColumn),
        )
        Spacer(modifier = Modifier.weight(1f))
        VerseText(
            text = "${rowCount}×${columnCount}",
            style = VerseTheme.typography.uiSmall,
            color = colors.textMuted,
            maxLines = 1,
        )
        TableActionChip(
            icon = VerseIcons.MoreHorizontal,
            label = null,
            contentDescription = "Table options",
            onClick = onOpenOptions,
            modifier = Modifier.testTag(VerseTestTags.TableOptions),
        )
    }
}

@Composable
private fun TableActionChip(
    icon: ImageVector,
    label: String?,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconAfterLabel: Boolean = false,
    subtle: Boolean = false,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = when {
            pressed -> colors.surfaceSelected
            subtle -> colors.surface
            else -> colors.surfaceRaised
        },
        animationSpec = tween(motion.fastMillis),
    )

    Row(
        modifier = modifier
            .heightIn(min = sizes.iconButtonSmall)
            .clip(shapes.medium)
            .background(background, shapes.medium)
            .border(sizes.borderWidth, colors.border, shapes.medium)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .padding(
                horizontal = if (label != null) spacing.sm else spacing.xs,
                vertical = spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        if (iconAfterLabel && label != null) {
            VerseText(
                text = label,
                style = VerseTheme.typography.uiSmall,
                color = if (subtle) colors.textMuted else colors.textPrimary,
                maxLines = 1,
            )
            VerseIcon(
                icon = icon,
                contentDescription = contentDescription,
                tint = if (subtle) colors.textMuted else colors.textSecondary,
                size = sizes.iconSmall,
            )
        } else {
            VerseIcon(
                icon = icon,
                contentDescription = contentDescription,
                tint = if (subtle) colors.textMuted else colors.textSecondary,
                size = sizes.iconSmall,
            )
            if (label != null) {
                VerseText(
                    text = label,
                    style = VerseTheme.typography.uiSmall,
                    color = if (subtle) colors.textMuted else colors.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MobileTableOptionsSheet(
    data: MarkdownTableData,
    targetCell: Pair<Int, Int>?,
    onDataChange: (MarkdownTableData) -> Unit,
    onDeleteTable: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val targetBodyRow = targetCell?.first?.let { it - 1 }?.takeIf { it in data.rows.indices }
    val targetCol = targetCell?.second?.takeIf { it in 0 until data.columnCount }

    val entries = buildList {
        if (targetBodyRow != null) {
            add(
                MenuEntry.Action(
                    label = "Insert row above",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withRowAdded(targetBodyRow)) },
                ),
            )
            add(
                MenuEntry.Action(
                    label = "Insert row below",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withRowAdded(targetBodyRow + 1)) },
                ),
            )
        } else {
            add(
                MenuEntry.Action(
                    label = "Add row",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withRowAdded()) },
                ),
            )
        }

        if (targetCol != null) {
            add(
                MenuEntry.Action(
                    label = "Insert column left",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withColumnAdded(targetCol)) },
                ),
            )
            add(
                MenuEntry.Action(
                    label = "Insert column right",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withColumnAdded(targetCol + 1)) },
                ),
            )
        } else {
            add(
                MenuEntry.Action(
                    label = "Add column",
                    icon = VerseIcons.Plus,
                    onClick = { onDataChange(data.withColumnAdded()) },
                ),
            )
        }

        val moveEntries = buildList {
            if (targetBodyRow != null && targetBodyRow > 0) {
                add(
                    MenuEntry.Action(
                        label = "Move row up",
                        onClick = { onDataChange(data.withRowMoved(targetBodyRow, targetBodyRow - 1)) },
                    ),
                )
            }
            if (targetBodyRow != null && targetBodyRow < data.rows.lastIndex) {
                add(
                    MenuEntry.Action(
                        label = "Move row down",
                        onClick = { onDataChange(data.withRowMoved(targetBodyRow, targetBodyRow + 1)) },
                    ),
                )
            }
            if (targetCol != null && targetCol > 0) {
                add(
                    MenuEntry.Action(
                        label = "Move column left",
                        icon = VerseIcons.ArrowLeft,
                        onClick = { onDataChange(data.withColumnMoved(targetCol, targetCol - 1)) },
                    ),
                )
            }
            if (targetCol != null && targetCol < data.columnCount - 1) {
                add(
                    MenuEntry.Action(
                        label = "Move column right",
                        icon = VerseIcons.ArrowRight,
                        onClick = { onDataChange(data.withColumnMoved(targetCol, targetCol + 1)) },
                    ),
                )
            }
        }
        if (moveEntries.isNotEmpty()) {
            add(MenuEntry.Separator)
            addAll(moveEntries)
        }

        val destructiveEntries = buildList {
            if (data.rows.isNotEmpty()) {
                add(
                    MenuEntry.Action(
                        label = "Remove row",
                        icon = VerseIcons.Minus,
                        danger = true,
                        onClick = { onDataChange(data.withRowRemoved(targetBodyRow ?: data.rows.lastIndex)) },
                    ),
                )
            }
            if (data.columnCount > 1) {
                add(
                    MenuEntry.Action(
                        label = "Remove column",
                        icon = VerseIcons.Minus,
                        danger = true,
                        onClick = { onDataChange(data.withColumnRemoved(targetCol ?: (data.columnCount - 1))) },
                    ),
                )
            }
            onDeleteTable?.let { deleteTable ->
                add(
                    MenuEntry.Action(
                        label = "Delete table",
                        icon = VerseIcons.Trash,
                        danger = true,
                        onClick = deleteTable,
                    ),
                )
            }
        }
        if (destructiveEntries.isNotEmpty()) {
            add(MenuEntry.Separator)
            addAll(destructiveEntries)
        }
    }

    VerseBottomSheet(onDismiss = onDismiss) {
        VerseMenuSheetList(
            entries = entries,
            onEntryClicked = onDismiss,
        )
    }
}

private val TableInlineStyleKinds = setOf(
    StyleKind.Bold,
    StyleKind.Italic,
    StyleKind.Strikethrough,
    StyleKind.InlineCode,
    StyleKind.Link,
    StyleKind.ImageAlt,
    StyleKind.Highlight,
    StyleKind.Superscript,
    StyleKind.Subscript,
    StyleKind.Underline,
    StyleKind.KeyboardKey,
    StyleKind.FootnoteRef,
)

private fun parseTableCellInlineDocument(parser: MarkdownParser, text: String): MdDocument {
    val parsed = parser.parse(text, includeBlocks = false)
    val inlineStyles = parsed.styles.filter { it.kind in TableInlineStyleKinds }
    val blockedMarkers = (parsed.quoteMarkers + parsed.rules).toSet()
    val inlineMarkers = parsed.markers.filter { marker ->
        if (marker in blockedMarkers) return@filter false
        inlineStyles.any { marker.start >= it.range.start && marker.end <= it.range.end } ||
            (marker.length == 1 && marker.start in text.indices && text[marker.start] == '\\')
    }
    return parsed.copy(
        styles = inlineStyles,
        markers = inlineMarkers,
        decorations = emptyList(),
        tasks = emptyList(),
        codeBlocks = emptyList(),
        rules = emptyList(),
        quoteMarkers = emptyList(),
        tables = emptyList(),
        callouts = emptyList(),
    )
}

internal fun tableCellHasOnlyImages(text: String, images: List<MdImage>): Boolean {
    if (images.isEmpty()) return false
    var cursor = 0
    for (image in images.sortedBy { it.range.start }) {
        val start = image.range.start.coerceIn(cursor, text.length)
        for (index in cursor until start) {
            if (!text[index].isWhitespace()) return false
        }
        cursor = image.range.end.coerceIn(start, text.length)
    }
    for (index in cursor until text.length) {
        if (!text[index].isWhitespace()) return false
    }
    return true
}

internal fun removeImageFromTableCell(text: String, range: MdRange): String {
    val start = range.start.coerceIn(0, text.length)
    val end = range.end.coerceIn(start, text.length)
    val before = text.substring(0, start)
    val after = text.substring(end)
    return when {
        before.isBlank() && after.isBlank() -> ""
        before.isBlank() -> after.trimStart()
        after.isBlank() -> before.trimEnd()
        before.endsWith(' ') && after.startsWith(' ') -> before + after.drop(1)
        else -> before + after
    }
}

@Composable
private fun TableCellInput(
    value: String,
    placeholder: String?,
    readOnly: Boolean,
    pasteSupport: TableCellPasteSupport? = null,
    isMobile: Boolean,
    cellParser: MarkdownParser,
    markdownStyles: MarkdownStyles,
    onOpenLink: ((String) -> Unit)?,
    onOpenImageInNewTab: ((String) -> Unit)?,
    style: TextStyle,
    focusRequester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    onTab: (Boolean) -> Unit,
    onEnter: () -> Unit,
    onImeNext: () -> Unit,
    modifier: Modifier = Modifier,
    cellSelection: TableCellSelection = TableCellSelection.None,
    pendingCaretOffset: Int? = null,
    onCaretAnchor: ((Int) -> Unit)? = null,
    onRegisterCell: ((LayoutCoordinates?, TextLayoutResult?, MaskedDocument, Int) -> Unit)? = null,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val density = LocalDensity.current
    val pasteScope = rememberCoroutineScope()
    val codeFontSizePx = with(density) { VerseTheme.typography.editorCode.fontSize.toPx() }
    val inlinePillPadPx = with(density) { 2.dp.toPx() }
    val inlinePillCorner = with(density) { CornerRadius(4.dp.toPx()) }
    val inlineDoc = remember(value, cellParser) { parseTableCellInlineDocument(cellParser, value) }
    val images = inlineDoc.images
    val imageOnly = remember(value, images) { tableCellHasOnlyImages(value, images) }
    var isFocused by remember { mutableStateOf(false) }
    var editRequested by remember { mutableStateOf(false) }
    val showTextField = !imageOnly || isFocused || (editRequested && !readOnly)
    LaunchedEffect(editRequested, showTextField) {
        if (editRequested && showTextField) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            editRequested = false
        }
    }
    val edits = remember(inlineDoc) { maskEditsFor(inlineDoc) }
    val masked = remember(inlineDoc, edits, value) {
        maskDocument(inlineDoc, edits, value)
    }
    val transformation = remember(masked, markdownStyles) {
        MarkdownVisualTransformation(masked, markdownStyles)
    }
    val activeTransformation = if (isFocused && images.isNotEmpty()) VisualTransformation.None else transformation
    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    var cellFieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    var cellCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    LaunchedEffect(value) {
        if (cellFieldValue.text != value) {
            val start = cellFieldValue.selection.start.coerceIn(0, value.length)
            val end = cellFieldValue.selection.end.coerceIn(start, value.length)
            cellFieldValue = cellFieldValue.copy(text = value, selection = TextRange(start, end))
        }
    }
    LaunchedEffect(pendingCaretOffset, isFocused) {
        val offset = pendingCaretOffset ?: return@LaunchedEffect
        if (!isFocused) return@LaunchedEffect
        val clamped = offset.coerceIn(0, cellFieldValue.text.length)
        if (cellFieldValue.selection.start != clamped || cellFieldValue.selection.end != clamped) {
            cellFieldValue = cellFieldValue.copy(selection = TextRange(clamped))
        }
    }
    val currentOnRegisterCell = rememberUpdatedState(onRegisterCell)
    val currentOnCaretAnchor = rememberUpdatedState(onCaretAnchor)
    val displayedCellValue = if (cellSelection is TableCellSelection.None) {
        cellFieldValue
    } else {
        cellFieldValue.copy(
            selection = TextRange(cellFieldValue.selection.start.coerceIn(0, cellFieldValue.text.length)),
        )
    }
    val cellDragGuard = remember { PointerDragSelectionGuard() }
    SideEffect {
        currentOnRegisterCell.value?.invoke(cellCoords, layout.value, masked, value.length)
        if (isFocused) {
            currentOnCaretAnchor.value?.invoke(cellFieldValue.selection.start)
        }
        cellDragGuard.onComposed(displayedCellValue.selection)
    }
    val overLink = remember { mutableStateOf(false) }
    val currentMasked = rememberUpdatedState(masked)
    val currentOpenLink = rememberUpdatedState(onOpenLink)
    val currentValue = rememberUpdatedState(value)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentPasteSupport = rememberUpdatedState(pasteSupport)
    var cellPastePrompt by remember { mutableStateOf<PastedLinkPrompt?>(null) }
    var cellTitleFetchJob by remember { mutableStateOf<Job?>(null) }

    fun formatCellLink(rawUrl: String, fetchedTitle: String?, linkStyle: LinkPasteStyle): String = when (linkStyle) {
        LinkPasteStyle.PlainUrl -> rawUrl
        LinkPasteStyle.LinkedUrl -> markdownWebLinkFor(rawUrl, selectedLabel = null)
        LinkPasteStyle.TitleUrl -> markdownWebLinkFor(rawUrl, selectedLabel = fetchedTitle)
    }

    fun handleCellPaste() {
        val support = currentPasteSupport.value ?: return
        pasteScope.launch {
            when (val content = support.readClipboard()) {
                is ClipboardContent.Image -> {
                    val snippet = support.saveImageAndFormat(content) ?: return@launch
                    val existing = currentValue.value
                    val updated = if (existing.isEmpty()) snippet else "$existing $snippet"
                    cellPastePrompt = null
                    currentOnValueChange.value(updated)
                }

                is ClipboardContent.Text -> {
                    val trimmed = content.text.trim()
                    if (looksLikeWebUrl(trimmed)) {
                        val defaultStyle = support.defaultLinkPasteStyle()
                        val normalized = if (trimmed.startsWith("www.", ignoreCase = true)) {
                            "https://$trimmed"
                        } else {
                            trimmed
                        }
                        val initialText = formatCellLink(trimmed, fetchedTitle = null, linkStyle = defaultStyle)
                        val existing = currentValue.value
                        val separator = if (existing.isNotEmpty() && !existing.endsWith(' ')) " " else ""
                        val insertStart = existing.length + separator.length
                        val updated = "$existing$separator$initialText"
                        val insertedRange = MdRange(insertStart, insertStart + initialText.length)
                        cellTitleFetchJob?.cancel()
                        cellPastePrompt = PastedLinkPrompt(
                            path = FilePath.Root,
                            range = insertedRange,
                            rawUrl = trimmed,
                            normalizedUrl = normalized,
                            fetchedTitle = null,
                            isFetchingTitle = true,
                            style = defaultStyle,
                        )
                        currentOnValueChange.value(updated)
                        cellTitleFetchJob = pasteScope.launch {
                            val title = fetchPageTitle(normalized)?.trim()?.takeIf { it.isNotEmpty() }
                            val prompt = cellPastePrompt ?: return@launch
                            if (prompt.rawUrl != trimmed) return@launch
                            if (title != null && prompt.style == LinkPasteStyle.TitleUrl) {
                                val titled = formatCellLink(trimmed, title, LinkPasteStyle.TitleUrl)
                                val latest = currentValue.value
                                val start = prompt.range.start.coerceIn(0, latest.length)
                                val end = prompt.range.end.coerceIn(start, latest.length)
                                val replaced = latest.replaceRange(start, end, titled)
                                cellPastePrompt = prompt.copy(
                                    range = MdRange(start, start + titled.length),
                                    fetchedTitle = title,
                                    isFetchingTitle = false,
                                )
                                currentOnValueChange.value(replaced)
                            } else {
                                cellPastePrompt = prompt.copy(fetchedTitle = title, isFetchingTitle = false)
                            }
                        }
                    } else {
                        val clean = content.text.replace('\n', ' ').replace('\r', ' ')
                        val existing = currentValue.value
                        cellPastePrompt = null
                        currentOnValueChange.value(existing + clean)
                    }
                }

                ClipboardContent.Empty -> Unit
            }
        }
    }

    val boxAlignment = when (style.textAlign) {
        TextAlign.Center -> Alignment.Center
        TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val columnAlignment = when (style.textAlign) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End, TextAlign.Right -> Alignment.End
        else -> Alignment.Start
    }
    Column(
        modifier = modifier.then(
            if (!showTextField && !readOnly) {
                Modifier
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            editRequested = true
                        }
                    }
                    .focusable()
            } else {
                Modifier
            },
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        horizontalAlignment = columnAlignment,
    ) {
        if (showTextField) {
            Box(modifier = Modifier.fillMaxWidth()) {
                BasicTextField(
                    value = displayedCellValue,
                    onValueChange = { nextValue ->
                        if (!readOnly) {
                            val guarded = cellDragGuard.reconcile(cellFieldValue.text, nextValue)
                            cellPastePrompt = null
                            val next = guarded.text
                            if (next.length == value.length + 1 && next.contains('\n')) {
                                onEnter()
                            } else {
                                cellFieldValue = guarded
                                onCaretAnchor?.invoke(guarded.selection.start)
                                onValueChange(next.replace('\n', ' ').replace('\r', ' '))
                            }
                        }
                    },
                    readOnly = readOnly,
                    textStyle = style,
                    cursorBrush = SolidColor(colors.caret),
                    visualTransformation = activeTransformation,
        onTextLayout = { result ->
            layout.value = result
            currentOnRegisterCell.value?.invoke(cellCoords, result, currentMasked.value, value.length)
        },
        keyboardOptions = if (isMobile) {
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            )
        } else {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        },
        keyboardActions = if (isMobile) {
            KeyboardActions(
                onNext = { onImeNext() },
                onDone = { onImeNext() },
            )
        } else {
            KeyboardActions.Default
        },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = boxAlignment,
            ) {
                if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                    VerseText(
                        text = placeholder,
                        style = style,
                        color = colors.textMuted.copy(alpha = 0.6f),
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .drawWithContent {
                            val textLayout = layout.value
                            val current = currentMasked.value
                            val limit = textLayout?.layoutInput?.text?.length ?: 0
                            if (textLayout != null && limit > 0) {
                                current.styles.forEach { styled ->
                                    val pillColor = when (styled.kind) {
                                        StyleKind.InlineCode -> colors.codeBackground
                                        StyleKind.KeyboardKey -> colors.surfaceHover
                                        else -> return@forEach
                                    }
                                    val range = current.transformedRangeOf(styled.range)
                                    if (range.length <= 0) return@forEach
                                    val start = range.start.coerceIn(0, limit)
                                    val end = range.end.coerceIn(start, limit)
                                    if (end <= start) return@forEach
                                    val firstLine = textLayout.getLineForOffset(start)
                                    val lastLine = textLayout.getLineForOffset(end - 1)
                                    for (line in firstLine..lastLine) {
                                        val lineStart = maxOf(start, textLayout.getLineStart(line))
                                        val lineEnd = minOf(end, textLayout.getLineEnd(line, visibleEnd = true))
                                        if (lineEnd <= lineStart) continue
                                        val startBox = textLayout.getBoundingBox(lineStart)
                                        val endBox = textLayout.getBoundingBox(lineEnd - 1)
                                        val left = (minOf(startBox.left, endBox.left) - inlinePillPadPx).coerceAtLeast(0f)
                                        val right = maxOf(startBox.right, endBox.right) + inlinePillPadPx
                                        val lineTop = textLayout.getLineTop(line)
                                        val lineBottom = textLayout.getLineBottom(line)
                                        val baseline = textLayout.getLineBaseline(line)
                                        val pillTop = (baseline - codeFontSizePx * 0.92f).coerceAtLeast(lineTop)
                                        val pillBottom = (baseline + codeFontSizePx * 0.28f).coerceAtMost(lineBottom)
                                        drawRoundRect(
                                            color = pillColor,
                                            topLeft = Offset(left, pillTop),
                                            size = Size((right - left).coerceAtLeast(1f), (pillBottom - pillTop).coerceAtLeast(1f)),
                                            cornerRadius = inlinePillCorner,
                                        )
                                    }
                                }
                            }
                            val selectionColor = colors.selectionBackground
                            when (val selection = cellSelection) {
                                is TableCellSelection.Full -> {
                                    drawRect(color = selectionColor, size = size)
                                }
                                is TableCellSelection.Partial -> {
                                    val textLayout = layout.value
                                    val current = currentMasked.value
                                    val limit = textLayout?.layoutInput?.text?.length ?: 0
                                    if (textLayout != null && limit > 0) {
                                        val range = current.transformedRangeOf(selection.range)
                                        val start = range.start.coerceIn(0, limit)
                                        val end = range.end.coerceIn(start, limit)
                                        if (end > start) {
                                            val firstLine = textLayout.getLineForOffset(start)
                                            val lastLine = textLayout.getLineForOffset(end - 1)
                                            for (line in firstLine..lastLine) {
                                                val lineStart = maxOf(start, textLayout.getLineStart(line))
                                                val lineEnd = minOf(end, textLayout.getLineEnd(line, visibleEnd = true))
                                                if (lineEnd <= lineStart) continue
                                                val startBox = textLayout.getBoundingBox(lineStart)
                                                val endBox = textLayout.getBoundingBox(lineEnd - 1)
                                                val left = minOf(startBox.left, endBox.left)
                                                val right = maxOf(startBox.right, endBox.right)
                                                drawRect(
                                                    color = selectionColor,
                                                    topLeft = Offset(left, textLayout.getLineTop(line)),
                                                    size = Size(
                                                        (right - left).coerceAtLeast(1f),
                                                        textLayout.getLineBottom(line) - textLayout.getLineTop(line),
                                                    ),
                                                )
                                            }
                                        }
                                    } else {
                                        drawRect(color = selectionColor, size = size)
                                    }
                                }
                                is TableCellSelection.None -> Unit
                            }
                            drawContent()
                        }
                        .trackPointerSelectionDrag(cellDragGuard)
                        .pointerInput(Unit) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val handler = currentOpenLink.value ?: return@awaitEachGesture
                                val textLayout = layout.value ?: return@awaitEachGesture
                                val target = tableCellLinkAt(currentMasked.value, textLayout, down.position)
                                    ?: return@awaitEachGesture
                                var last = down.position
                                var travelled = 0f
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: return@awaitEachGesture
                                    travelled += (change.position - last).getDistance()
                                    last = change.position
                                    if (travelled > slop) return@awaitEachGesture
                                    if (!change.pressed) {
                                        if (tableCellLinkAt(currentMasked.value, textLayout, last) == target) {
                                            change.consume()
                                            handler(target)
                                        }
                                        return@awaitEachGesture
                                    }
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type == PointerEventType.Exit || currentOpenLink.value == null) {
                                        overLink.value = false
                                        continue
                                    }
                                    val pos = event.changes.lastOrNull()?.position
                                    val textLayout = layout.value
                                    overLink.value = pos != null && textLayout != null &&
                                        tableCellLinkAt(currentMasked.value, textLayout, pos) != null
                                }
                            }
                        }
                        .pointerHoverIcon(
                            icon = if (overLink.value) PointerIcon.Hand else PointerIcon.Default,
                            overrideDescendants = overLink.value,
                        ),
                ) {
                    innerTextField()
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                cellCoords = coords
                currentOnRegisterCell.value?.invoke(coords, layout.value, currentMasked.value, value.length)
            }
            .focusRequester(focusRequester)
            .onFocusChanged { focusState ->
                isFocused = focusState.isFocused
                if (!focusState.isFocused) {
                    cellPastePrompt = null
                    editRequested = false
                }
                onFocusChange(focusState.isFocused)
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (!readOnly &&
                    currentPasteSupport.value != null &&
                    (event.isCtrlPressed || event.isMetaPressed) &&
                    !event.isAltPressed &&
                    !event.isShiftPressed &&
                    event.key == Key.V
                ) {
                    handleCellPaste()
                    return@onPreviewKeyEvent true
                }
                if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Tab -> {
                        onTab(event.isShiftPressed)
                        true
                    }

                    Key.Enter, Key.NumPadEnter -> {
                        onEnter()
                        true
                    }

                    else -> false
                }
            },
    )
    cellPastePrompt?.let { prompt ->
        val textLayout = layout.value
        val anchor = if (textLayout != null) {
            val endT = masked.mask.originalToTransformed(prompt.range.end.coerceIn(0, masked.mask.originalText.length))
                .coerceIn(0, textLayout.layoutInput.text.length)
            textLayout.getCursorRect(endT)
        } else {
            Rect.Zero
        }
        PasteLinkPopup(
            prompt = prompt,
            anchor = anchor,
            onSelectStyle = { style ->
                val latest = currentValue.value
                val start = prompt.range.start.coerceIn(0, latest.length)
                val end = prompt.range.end.coerceIn(start, latest.length)
                val replacement = formatCellLink(prompt.rawUrl, prompt.fetchedTitle, style)
                val replaced = latest.replaceRange(start, end, replacement)
                cellPastePrompt = prompt.copy(
                    range = MdRange(start, start + replacement.length),
                    style = style,
                )
                currentOnValueChange.value(replaced)
            },
            onDismiss = { cellPastePrompt = null },
        )
    }
            }
        }
        if (images.isNotEmpty()) {
            val imageOpenHandler = onOpenImageInNewTab ?: onOpenLink
            images.forEach { image ->
                TableCellImage(
                    image = image,
                    readOnly = readOnly,
                    isMobile = isMobile,
                    onOpenImage = imageOpenHandler?.let { handler ->
                        { handler(image.linkTarget ?: image.target) }
                    },
                    onEdit = if (readOnly) null else {
                        { editRequested = true }
                    },
                    onDelete = if (readOnly) null else {
                        {
                            val updated = removeImageFromTableCell(currentValue.value, image.range)
                            currentOnValueChange.value(updated)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private sealed interface TableCellImageState {
    data object Loading : TableCellImageState
    data class Loaded(val bitmap: ImageBitmap) : TableCellImageState
    data object Failed : TableCellImageState
}

@Composable
private fun TableCellImage(
    image: MdImage,
    readOnly: Boolean,
    isMobile: Boolean,
    onOpenImage: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val loader = LocalSpaceImageLoader.current
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val typography = VerseTheme.typography

    var loadState by remember(image.target) { mutableStateOf<TableCellImageState>(TableCellImageState.Loading) }
    LaunchedEffect(image.target, loader) {
        loadState = TableCellImageState.Loading
        val decoded = loader.load(image.target)
        loadState = if (decoded != null) TableCellImageState.Loaded(decoded) else TableCellImageState.Failed
    }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val showActions = (hovered || isMobile) && (onOpenImage != null || (!readOnly && (onEdit != null || onDelete != null)))
    val actionsAlpha by animateFloatAsState(
        targetValue = if (showActions) 1f else 0f,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )

    val imageShape = RoundedCornerShape(sizes.imageCornerRadius)
    val widthConstraint = image.requestedWidthDp?.let { Modifier.widthIn(max = it.dp) } ?: Modifier

    Box(
        modifier = modifier
            .then(widthConstraint)
            .clip(imageShape)
            .border(sizes.borderWidth, colors.border, imageShape)
            .background(colors.surfaceRaised, imageShape)
            .hoverable(interactionSource)
            .then(
                if (onOpenImage != null) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenImage,
                        )
                } else {
                    Modifier
                },
            ),
    ) {
        when (val state = loadState) {
            TableCellImageState.Loading -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
            ) {
                VerseIcon(
                    icon = VerseIcons.Image,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.iconSmall,
                )
                VerseText(
                    text = "Loading...",
                    style = typography.uiSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }

            is TableCellImageState.Loaded -> Image(
                bitmap = state.bitmap,
                contentDescription = image.alt.ifBlank { image.target },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sizes.tableImageMaxHeight),
            )

            TableCellImageState.Failed -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                VerseIcon(
                    icon = VerseIcons.Image,
                    contentDescription = null,
                    tint = colors.textMuted,
                    size = sizes.icon,
                )
                VerseText(
                    text = image.alt.ifBlank { image.target },
                    style = typography.uiSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                )
            }
        }

        if (actionsAlpha > 0f) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs)
                    .graphicsLayer { alpha = actionsAlpha }
                    .background(colors.surfaceRaised.copy(alpha = 0.92f), shapes.medium)
                    .border(sizes.borderWidth, colors.border, shapes.medium)
                    .padding(spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                onOpenImage?.let { open ->
                    VerseIconButton(
                        icon = VerseIcons.ExternalLink,
                        contentDescription = "Open image",
                        tooltip = "Open in new tab",
                        onClick = open,
                        iconSize = sizes.iconSmall,
                    )
                }
                if (!readOnly) {
                    onEdit?.let { edit ->
                        VerseIconButton(
                            icon = VerseIcons.Pencil,
                            contentDescription = "Edit image markdown",
                            tooltip = "Edit markdown",
                            onClick = edit,
                            iconSize = sizes.iconSmall,
                        )
                    }
                    onDelete?.let { delete ->
                        VerseIconButton(
                            icon = VerseIcons.Trash,
                            contentDescription = "Delete image",
                            tooltip = "Delete image",
                            onClick = delete,
                            iconSize = sizes.iconSmall,
                        )
                    }
                }
            }
        }
    }
}

private fun tableCellLinkAt(
    masked: MaskedDocument,
    layout: TextLayoutResult,
    position: Offset,
): String? {
    if (masked.links.isEmpty()) return null
    val length = layout.layoutInput.text.length
    if (length == 0) return null
    if (position.y < 0f || position.y > layout.size.height) return null
    val line = layout.getLineForVerticalPosition(position.y)
    if (position.x < layout.getLineLeft(line) || position.x > layout.getLineRight(line)) return null
    val offset = layout.getOffsetForPosition(position)
    masked.links.forEach { link ->
        val range = masked.transformedRangeOf(link.range)
        if (offset >= range.start && offset < range.end) return link.target
    }
    return null
}

@Composable
private fun TableControlButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    alpha: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dangerOnHover: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val background by animateColorAsState(
        targetValue = when {
            hovered && dangerOnHover -> colors.danger.copy(alpha = 0.14f)
            hovered -> colors.surfaceHover
            else -> colors.surfaceRaised
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor = if (hovered && dangerOnHover) colors.danger else colors.border
    val tint = if (hovered && dangerOnHover) colors.danger else colors.textSecondary

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(shapes.round)
            .background(background, shapes.round)
            .border(VerseTheme.sizes.borderWidth, borderColor, shapes.round)
            .hoverable(interactionSource)
            .then(
                if (enabled) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = contentDescription,
            tint = tint,
            size = VerseTheme.sizes.iconSmall,
        )
    }
}

private fun textAlignFor(align: TableColumnAlign): TextAlign = when (align) {
    TableColumnAlign.Left -> TextAlign.Start
    TableColumnAlign.Center -> TextAlign.Center
    TableColumnAlign.Right -> TextAlign.End
    TableColumnAlign.None -> TextAlign.Unspecified
}

private fun computeTargetIndex(from: Int, deltaPx: Float, sizesPx: List<Float>): Int {
    if (sizesPx.isEmpty()) return from
    val clampedFrom = from.coerceIn(0, sizesPx.lastIndex)
    var center = sizesPx[clampedFrom] / 2f
    for (i in 0 until clampedFrom) center += sizesPx[i]
    val movedCenter = center + deltaPx
    var cursor = 0f
    for (i in sizesPx.indices) {
        val nextCursor = cursor + sizesPx[i]
        if (movedCenter < nextCursor) return i
        cursor = nextCursor
    }
    return sizesPx.lastIndex
}
