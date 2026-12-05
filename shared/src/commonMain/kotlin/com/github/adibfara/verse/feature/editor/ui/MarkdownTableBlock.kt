package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.markdown.MarkdownTableData
import com.github.adibfara.verse.core.markdown.TableColumnAlign
import com.github.adibfara.verse.core.markdown.isRtlLine
import com.github.adibfara.verse.core.platform.PlatformKind
import com.github.adibfara.verse.core.platform.currentPlatformKind
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class RowLayoutBand(val topPx: Float, val heightPx: Float)

@Composable
fun MarkdownTableBlock(
    data: MarkdownTableData,
    readOnly: Boolean,
    onDataChange: (MarkdownTableData) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (data.columnCount <= 0) return

    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val typography = VerseTheme.typography
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val isMobile = currentPlatformKind() == PlatformKind.Mobile

    val cellStyle = typography.editorTable
    val headerStyle = remember(cellStyle) { cellStyle.copy(fontWeight = FontWeight.SemiBold) }
    val horizontalCellPad = spacing.md * 2
    val extraCaretSpace = spacing.md
    val minColWidth = sizes.tableCellMinWidth
    val maxColWidth = sizes.tableCellMaxWidth
    val controlSize = sizes.tableControlSize
    val controlGap = spacing.xs
    val rowHandleWidth = if (readOnly) 0.dp else sizes.iconSmall + spacing.xs

    val measuredWidths: List<Dp> = remember(data, cellStyle, headerStyle, density, minColWidth, maxColWidth) {
        (0 until data.columnCount).map { col ->
            var maxPx = textMeasurer.measure(
                text = data.headers.getOrElse(col) { "" }.ifEmpty { " " },
                style = headerStyle,
                softWrap = false,
                maxLines = 1,
            ).size.width
            data.rows.forEach { row ->
                val cellText = row.getOrElse(col) { "" }
                if (cellText.isNotEmpty()) {
                    val widthPx = textMeasurer.measure(
                        text = cellText,
                        style = cellStyle,
                        softWrap = false,
                        maxLines = 1,
                    ).size.width
                    if (widthPx > maxPx) maxPx = widthPx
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
    var hoveredRowIndex by remember { mutableStateOf<Int?>(null) }
    var activeRowIndex by remember { mutableStateOf<Int?>(null) }
    var lingeringRemoveRow by remember { mutableStateOf<Int?>(null) }
    var headerFocused by remember { mutableStateOf(false) }

    var draggedCol by remember { mutableStateOf<Int?>(null) }
    var colDragDeltaPx by remember { mutableFloatStateOf(0f) }
    var draggedRow by remember { mutableStateOf<Int?>(null) }
    var rowDragDeltaPx by remember { mutableFloatStateOf(0f) }

    val rowBands = remember { mutableStateMapOf<Int, RowLayoutBand>() }
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var tableHeightPx by remember { mutableFloatStateOf(0f) }

    val currentData by rememberUpdatedState(data)
    val currentOnDataChange by rememberUpdatedState(onDataChange)

    val focusGrid = remember(data.rows.size, data.columnCount) {
        List(data.rows.size + 1) { List(data.columnCount) { FocusRequester() } }
    }

    fun moveFocus(gridRow: Int, col: Int, forward: Boolean) {
        val totalRows = focusGrid.size
        val cols = data.columnCount
        if (totalRows == 0 || cols == 0) return
        val flat = gridRow * cols + col + if (forward) 1 else -1
        if (flat in 0 until (totalRows * cols)) {
            val nextRow = flat / cols
            val nextCol = flat % cols
            focusGrid[nextRow][nextCol].requestFocus()
        }
    }

    fun moveFocusDown(gridRow: Int, col: Int) {
        val nextRow = gridRow + 1
        if (nextRow < focusGrid.size && col in 0 until data.columnCount) {
            focusGrid[nextRow][col].requestFocus()
        }
    }

    LaunchedEffect(hoveredRowIndex, activeRowIndex, isMinusHovered, data.rows.size) {
        val immediate = if (isMobile) activeRowIndex else (hoveredRowIndex ?: activeRowIndex)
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

    val isTableActive = isWrapperHovered || activeRowIndex != null || headerFocused || isMinusHovered
    val showPlusButtons = !readOnly && (isMobile || isTableActive)
    val removeRowTarget = lingeringRemoveRow?.takeIf { !readOnly && draggedRow == null && it in data.rows.indices }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .hoverable(wrapperInteraction),
    ) {
        val containerMaxWidth = maxWidth
        val rightGutter = if (readOnly) 0.dp else controlSize + controlGap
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
            if (!readOnly) {
                Box(
                    modifier = Modifier
                        .width((renderedTableWidth + rightGutter).coerceAtMost(containerMaxWidth))
                        .height(controlSize + controlGap),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    TableControlButton(
                        icon = VerseIcons.Plus,
                        contentDescription = "Add column",
                        size = controlSize,
                        alpha = plusAlpha,
                        enabled = showPlusButtons,
                        onClick = { currentOnDataChange(currentData.withColumnAdded()) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                val tableShape = RoundedCornerShape(sizes.tableCornerRadius)
                val scrollModifier = if (needsHorizontalScroll) {
                    Modifier.horizontalScroll(rememberScrollState())
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .width(if (needsHorizontalScroll) availableWidth else renderedTableWidth)
                        .clip(tableShape)
                        .background(colors.surface, tableShape)
                        .border(sizes.borderWidth, colors.border, tableShape)
                        .onGloballyPositioned { coords ->
                            tableHeightPx = coords.size.height.toFloat()
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .then(scrollModifier)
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
                            if (!readOnly) {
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
                                            if (isDraggedCol) {
                                                Modifier
                                                    .background(colors.surfaceRaised)
                                                    .border(sizes.borderWidth, colors.accent.copy(alpha = 0.5f))
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        if (!readOnly) {
                                            val handleAlpha by animateFloatAsState(
                                                targetValue = if (isTableActive || isMobile || draggedCol == col) 0.75f else 0f,
                                                animationSpec = tween(VerseTheme.motion.fastMillis),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(sizes.iconSmall + spacing.xxs)
                                                    .graphicsLayer { alpha = handleAlpha }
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
                                        TableCellInput(
                                            value = cellText,
                                            readOnly = readOnly,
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
                                                } else if (headerFocused) {
                                                    headerFocused = false
                                                }
                                            },
                                            onValueChange = { updated ->
                                                currentOnDataChange(currentData.withCellUpdated(-1, col, updated))
                                            },
                                            onTab = { shift -> moveFocus(0, col, forward = !shift) },
                                            onEnter = { moveFocusDown(0, col) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    horizontal = spacing.md,
                                                    vertical = spacing.sm,
                                                ),
                                        )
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
                                if (!readOnly) {
                                    val showRowHandle = isRowHovered || isActiveRow || isMobile || draggedRow == rowIndex
                                    val handleAlpha by animateFloatAsState(
                                        targetValue = if (showRowHandle) 0.75f else 0f,
                                        animationSpec = tween(VerseTheme.motion.fastMillis),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(rowHandleWidth)
                                            .fillMaxHeight()
                                            .graphicsLayer { alpha = handleAlpha }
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
                                                if (isDraggedCol) {
                                                    Modifier
                                                        .background(colors.tableRowActive)
                                                        .border(sizes.borderWidth, colors.accent.copy(alpha = 0.5f))
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        TableCellInput(
                                            value = cellText,
                                            readOnly = readOnly,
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
                                                } else if (activeRowIndex == rowIndex) {
                                                    activeRowIndex = null
                                                }
                                            },
                                            onValueChange = { updated ->
                                                currentOnDataChange(currentData.withCellUpdated(rowIndex, col, updated))
                                            },
                                            onTab = { shift -> moveFocus(rowIndex + 1, col, forward = !shift) },
                                            onEnter = { moveFocusDown(rowIndex + 1, col) },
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
                }

                if (!readOnly) {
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
                        if (displayBand != null && (showMinusButton || minusAlpha > 0.01f)) {
                            val controlPx = with(density) { controlSize.toPx() }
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

            if (!readOnly) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(controlSize + controlGap),
                    contentAlignment = Alignment.CenterStart,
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
}

@Composable
private fun TableCellInput(
    value: String,
    readOnly: Boolean,
    style: TextStyle,
    focusRequester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    onTab: (Boolean) -> Unit,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    BasicTextField(
        value = value,
        onValueChange = { next ->
            if (!readOnly) onValueChange(next.replace('\n', ' ').replace('\r', ' '))
        },
        readOnly = readOnly,
        textStyle = style,
        cursorBrush = SolidColor(colors.caret),
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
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
