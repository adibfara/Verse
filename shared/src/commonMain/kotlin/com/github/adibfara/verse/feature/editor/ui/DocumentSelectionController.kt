package com.github.adibfara.verse.feature.editor.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import com.github.adibfara.verse.core.markdown.BlockEdge
import com.github.adibfara.verse.core.markdown.DocPosition
import com.github.adibfara.verse.core.markdown.DocumentSegment
import com.github.adibfara.verse.core.markdown.DocumentSelection
import com.github.adibfara.verse.core.markdown.MaskedDocument
import com.github.adibfara.verse.core.markdown.cellTextAt
import com.github.adibfara.verse.core.markdown.sameUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

data class TableCellFocusTarget(
    val segmentIndex: Int,
    val row: Int,
    val col: Int,
    val offset: Int,
)

class SelectionTextEntry {
    var coords: LayoutCoordinates? = null
    var layout: TextLayoutResult? = null
    var masked: MaskedDocument? = null
    var textLength: Int = 0
}

class SelectionCellEntry {
    var coords: LayoutCoordinates? = null
    var layout: TextLayoutResult? = null
    var masked: MaskedDocument? = null
    var textLength: Int = 0
}

class SelectionTableEntry {
    var coords: LayoutCoordinates? = null
    val cells = mutableMapOf<Pair<Int, Int>, SelectionCellEntry>()
}

class DocumentSelectionRegistry {
    val texts = mutableMapOf<Int, SelectionTextEntry>()
    val tables = mutableMapOf<Int, SelectionTableEntry>()
    val embedded = mutableMapOf<Int, LayoutCoordinates?>()
    val exclusions = mutableMapOf<String, LayoutCoordinates?>()
    var segments: List<DocumentSegment> = emptyList()

    fun registerText(
        segmentIndex: Int,
        coords: LayoutCoordinates?,
        layout: TextLayoutResult?,
        masked: MaskedDocument?,
        textLength: Int,
    ) {
        val entry = texts.getOrPut(segmentIndex) { SelectionTextEntry() }
        if (coords != null) entry.coords = coords
        if (layout != null) entry.layout = layout
        if (masked != null) entry.masked = masked
        entry.textLength = textLength
    }

    fun registerTable(segmentIndex: Int, coords: LayoutCoordinates?) {
        val entry = tables.getOrPut(segmentIndex) { SelectionTableEntry() }
        if (coords != null) entry.coords = coords
    }

    fun registerCell(
        segmentIndex: Int,
        row: Int,
        col: Int,
        coords: LayoutCoordinates?,
        layout: TextLayoutResult?,
        masked: MaskedDocument?,
        textLength: Int,
    ) {
        val table = tables.getOrPut(segmentIndex) { SelectionTableEntry() }
        val entry = table.cells.getOrPut(row to col) { SelectionCellEntry() }
        if (coords != null) entry.coords = coords
        if (layout != null) entry.layout = layout
        if (masked != null) entry.masked = masked
        entry.textLength = textLength
    }

    fun registerEmbedded(segmentIndex: Int, coords: LayoutCoordinates?) {
        if (coords != null) embedded[segmentIndex] = coords else embedded.putIfAbsent(segmentIndex, null)
    }

    fun registerExclusion(key: String, coords: LayoutCoordinates?) {
        if (coords != null) exclusions[key] = coords
    }

    fun retainOnly(segmentIndices: Set<Int>) {
        texts.keys.retainAll(segmentIndices)
        tables.keys.retainAll(segmentIndices)
        embedded.keys.retainAll(segmentIndices)
    }

    fun isExcluded(container: LayoutCoordinates, point: Offset): Boolean {
        if (!container.isAttached) return false
        for (coords in exclusions.values) {
            if (coords == null || !coords.isAttached) continue
            val local = coords.localPositionOf(container, point)
            if (local.x >= 0f && local.y >= 0f &&
                local.x <= coords.size.width.toFloat() && local.y <= coords.size.height.toFloat()
            ) {
                return true
            }
        }
        return false
    }

    fun hitTest(container: LayoutCoordinates, point: Offset, exactOnly: Boolean = false): DocPosition? {
        if (!container.isAttached || isExcluded(container, point)) return null
        val width = container.size.width.toFloat().coerceAtLeast(1f)
        val height = container.size.height.toFloat().coerceAtLeast(1f)
        val bounded = Offset(
            x = point.x.coerceIn(0f, width),
            y = point.y.coerceIn(0f, height),
        )
        for ((index, entry) in texts.entries.sortedBy { it.key }) {
            val coords = entry.coords ?: continue
            val layout = entry.layout ?: continue
            val masked = entry.masked ?: continue
            if (!coords.isAttached) continue
            val local = coords.localPositionOf(container, bounded)
            if (local.x < 0f || local.y < 0f || local.x > coords.size.width || local.y > coords.size.height) continue
            val clamped = Offset(
                x = local.x.coerceIn(0f, coords.size.width.toFloat().coerceAtLeast(1f)),
                y = local.y.coerceIn(0f, coords.size.height.toFloat().coerceAtLeast(1f)),
            )
            val transformed = layout.getOffsetForPosition(clamped)
            val original = masked.mask.transformedToOriginal(transformed).coerceIn(0, entry.textLength)
            return DocPosition.Text(index, original)
        }
        for ((index, table) in tables.entries.sortedBy { it.key }) {
            if (!exactOnly) {
                val tableCoords = table.coords
                if (tableCoords != null && tableCoords.isAttached) {
                    val local = tableCoords.localPositionOf(container, bounded)
                    if (local.x >= 0f && local.y >= 0f &&
                        local.x <= tableCoords.size.width && local.y <= tableCoords.size.height
                    ) {
                        snapToNearestCell(container, bounded, index, table)?.let { return it }
                    }
                }
            }
            for ((rowCol, cell) in table.cells.entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))) {
                val coords = cell.coords ?: continue
                val layout = cell.layout ?: continue
                val masked = cell.masked ?: continue
                if (!coords.isAttached) continue
                val local = coords.localPositionOf(container, bounded)
                if (local.x < 0f || local.y < 0f || local.x > coords.size.width || local.y > coords.size.height) continue
                val clamped = Offset(
                    x = local.x.coerceIn(0f, coords.size.width.toFloat().coerceAtLeast(1f)),
                    y = local.y.coerceIn(0f, coords.size.height.toFloat().coerceAtLeast(1f)),
                )
                val transformed = layout.getOffsetForPosition(clamped)
                val original = masked.mask.transformedToOriginal(transformed).coerceIn(0, cell.textLength)
                return DocPosition.TableCell(index, rowCol.first, rowCol.second, original)
            }
        }
        for ((index, coords) in embedded.entries.sortedBy { it.key }) {
            if (coords == null || !coords.isAttached) continue
            val local = coords.localPositionOf(container, bounded)
            if (local.x < 0f || local.y < 0f || local.x > coords.size.width || local.y > coords.size.height) continue
            val edge = if (local.y < coords.size.height / 2f) BlockEdge.Start else BlockEdge.End
            return DocPosition.EmbeddedBlock(index, edge)
        }
        if (exactOnly) return null
        return snapInGap(container, bounded)
    }

    private fun snapToNearestCell(
        container: LayoutCoordinates,
        point: Offset,
        segmentIndex: Int,
        table: SelectionTableEntry,
    ): DocPosition? {
        var best: Pair<Int, Int>? = null
        var bestDistance = Float.MAX_VALUE
        var bestEntry: SelectionCellEntry? = null
        for ((rowCol, cell) in table.cells) {
            val coords = cell.coords ?: continue
            if (!coords.isAttached) continue
            val origin = containerOrigin(container, coords) ?: continue
            val dx = when {
                point.x < origin.x -> origin.x - point.x
                point.x > origin.x + coords.size.width -> point.x - (origin.x + coords.size.width)
                else -> 0f
            }
            val dy = when {
                point.y < origin.y -> origin.y - point.y
                point.y > origin.y + coords.size.height -> point.y - (origin.y + coords.size.height)
                else -> 0f
            }
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = rowCol
                bestEntry = cell
            }
        }
        val chosen = best ?: return null
        val entry = bestEntry ?: return null
        val coords = entry.coords ?: return null
        val layout = entry.layout ?: return DocPosition.TableCell(segmentIndex, chosen.first, chosen.second, 0)
        val masked = entry.masked ?: return DocPosition.TableCell(segmentIndex, chosen.first, chosen.second, 0)
        val local = coords.localPositionOf(container, point)
        val clamped = Offset(
            x = local.x.coerceIn(0f, coords.size.width.toFloat().coerceAtLeast(1f)),
            y = local.y.coerceIn(0f, coords.size.height.toFloat().coerceAtLeast(1f)),
        )
        val transformed = layout.getOffsetForPosition(clamped)
        val original = masked.mask.transformedToOriginal(transformed).coerceIn(0, entry.textLength)
        return DocPosition.TableCell(segmentIndex, chosen.first, chosen.second, original)
    }

    private fun snapInGap(container: LayoutCoordinates, point: Offset): DocPosition? {
        val bounds = mutableListOf<Triple<Int, Float, Float>>()
        for ((index, entry) in texts) {
            val coords = entry.coords ?: continue
            val origin = containerOrigin(container, coords) ?: continue
            bounds.add(Triple(index, origin.y, origin.y + coords.size.height))
        }
        for ((index, table) in tables) {
            val coords = table.coords ?: continue
            if (!coords.isAttached) continue
            val origin = containerOrigin(container, coords) ?: continue
            bounds.add(Triple(index, origin.y, origin.y + coords.size.height))
        }
        for ((index, coords) in embedded) {
            if (coords == null || !coords.isAttached) continue
            val origin = containerOrigin(container, coords) ?: continue
            bounds.add(Triple(index, origin.y, origin.y + coords.size.height))
        }
        if (bounds.isEmpty()) return null
        val sorted = bounds.sortedBy { it.second }
        val previous = sorted.lastOrNull { it.third <= point.y }
        val next = sorted.firstOrNull { it.second >= point.y }
        return when {
            previous != null && next != null -> {
                val distanceToPrevious = (point.y - previous.third).let { abs(it) }
                val distanceToNext = abs(next.second - point.y)
                if (distanceToPrevious <= distanceToNext) {
                    endPositionOf(previous.first) ?: startPositionOf(next.first)
                } else {
                    startPositionOf(next.first) ?: endPositionOf(previous.first)
                }
            }
            previous != null -> endPositionOf(previous.first)
            next != null -> startPositionOf(next.first)
            else -> null
        }
    }

    private fun containerOrigin(container: LayoutCoordinates, coords: LayoutCoordinates): Offset? {
        if (!container.isAttached || !coords.isAttached) return null
        return container.localPositionOf(coords, Offset.Zero)
    }

    private fun startPositionOf(segmentIndex: Int): DocPosition? {
        val segment = segments.getOrNull(segmentIndex) ?: return null
        return when (segment) {
            is DocumentSegment.Text -> DocPosition.Text(segmentIndex, 0)
            is DocumentSegment.Table -> DocPosition.TableCell(segmentIndex, -1, 0, 0)
            is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details ->
                DocPosition.EmbeddedBlock(segmentIndex, BlockEdge.Start)
        }
    }

    private fun endPositionOf(segmentIndex: Int): DocPosition? {
        val segment = segments.getOrNull(segmentIndex) ?: return null
        return when (segment) {
            is DocumentSegment.Text -> DocPosition.Text(
                segmentIndex,
                (segment.range.end - segment.range.start).coerceAtLeast(0),
            )
            is DocumentSegment.Table -> {
                val row = if (segment.data.rows.isEmpty()) -1 else segment.data.rows.lastIndex
                val col = (segment.data.columnCount - 1).coerceAtLeast(0)
                DocPosition.TableCell(segmentIndex, row, col, cellTextAt(segment.data, row, col).length)
            }
            is DocumentSegment.Image, is DocumentSegment.Frontmatter, is DocumentSegment.Details ->
                DocPosition.EmbeddedBlock(segmentIndex, BlockEdge.End)
        }
    }
}

private class ContainerHolder {
    var coords: LayoutCoordinates? = null
}

private fun boundsSize(coords: LayoutCoordinates): Size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())

@Composable
fun Modifier.documentDragSelection(
    registry: DocumentSelectionRegistry,
    enabled: Boolean,
    currentSelection: () -> DocumentSelection?,
    priorAnchor: () -> DocPosition?,
    onSelectionChange: (DocumentSelection?) -> Unit,
    hostFocusRequester: FocusRequester,
    scrollState: ScrollState?,
    viewportHeightPx: Float,
): Modifier {
    val holder = remember { ContainerHolder() }
    val scope = rememberCoroutineScope()
    val currentOnSelectionChange by androidx.compose.runtime.rememberUpdatedState(onSelectionChange)
    val currentSelectionState by androidx.compose.runtime.rememberUpdatedState(currentSelection)
    val priorAnchorState by androidx.compose.runtime.rememberUpdatedState(priorAnchor)
    return this
        .onGloballyPositioned { holder.coords = it }
        .pointerInput(enabled, registry, viewportHeightPx) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                var anchorCandidate: DocPosition? = null
                var promoted = false
                var dragId: PointerId? = null
                var autoScrollCounter = 0
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val container = holder.coords
                    val change = event.changes.firstOrNull { it.id == dragId }
                    when (event.type) {
                        PointerEventType.Press -> {
                            val pressed = event.changes.firstOrNull() ?: continue
                            if (!event.buttons.isPrimaryPressed) continue
                            val coords = container ?: continue
                            val hit = registry.hitTest(coords, pressed.position, exactOnly = true)
                            val shiftPressed = event.keyboardModifiers.isShiftPressed
                            if (shiftPressed && hit != null) {
                                val existing = currentSelectionState()
                                val anchor = existing?.anchor ?: priorAnchorState()
                                if (anchor != null && !sameUnit(anchor, hit)) {
                                    currentOnSelectionChange(DocumentSelection(anchor, hit))
                                    pressed.consume()
                                    event.changes.forEach { it.consume() }
                                    runCatching { hostFocusRequester.requestFocus() }
                                    anchorCandidate = anchor
                                    promoted = true
                                    dragId = pressed.id
                                    continue
                                }
                            }
                            anchorCandidate = hit
                            promoted = false
                            dragId = pressed.id
                            if (!shiftPressed && !registry.isExcluded(coords, pressed.position)) {
                                currentOnSelectionChange(null)
                            }
                        }
                        PointerEventType.Move -> {
                            val anchor = anchorCandidate ?: continue
                            val moving = change ?: event.changes.firstOrNull() ?: continue
                            if (!event.buttons.isPrimaryPressed) {
                                val settled = currentSelectionState()
                                if (settled != null && !settled.isCrossUnit) {
                                    currentOnSelectionChange(null)
                                }
                                anchorCandidate = null
                                promoted = false
                                dragId = null
                                continue
                            }
                            val coords = container ?: continue
                            val hit = registry.hitTest(coords, moving.position, exactOnly = false) ?: continue
                            if (!promoted && sameUnit(anchor, hit)) continue
                            promoted = true
                            currentOnSelectionChange(DocumentSelection(anchor, hit))
                            event.changes.forEach { it.consume() }
                            runCatching { hostFocusRequester.requestFocus() }
                            autoScrollCounter++
                            maybeAutoScroll(
                                scope = scope,
                                scrollState = scrollState,
                                pointY = moving.position.y,
                                viewportHeightPx = viewportHeightPx,
                                counter = autoScrollCounter,
                            )
                        }
                        PointerEventType.Release -> {
                            if (promoted) {
                                event.changes.forEach { it.consume() }
                            }
                            val settled = currentSelectionState()
                            if (settled != null && !settled.isCrossUnit) {
                                currentOnSelectionChange(null)
                            }
                            anchorCandidate = null
                            promoted = false
                            dragId = null
                        }
                        PointerEventType.Exit -> Unit
                        else -> Unit
                    }
                }
            }
        }
}

private fun maybeAutoScroll(
    scope: CoroutineScope,
    scrollState: ScrollState?,
    pointY: Float,
    viewportHeightPx: Float,
    counter: Int,
) {
    val state = scrollState ?: return
    if (viewportHeightPx <= 0f) return
    if (counter % 3 != 0) return
    val viewportTop = state.value.toFloat()
    val edgePx = 48f
    val delta = when {
        pointY < viewportTop + edgePx && state.value > 0 -> -24f
        pointY > viewportTop + viewportHeightPx - edgePx && state.canScrollForward -> 24f
        else -> 0f
    }
    if (delta == 0f) return
    scope.launch { state.scrollBy(delta) }
}
