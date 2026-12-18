package com.github.adibfara.verse.feature.tabs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseContextMenu
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.FilePath
import com.github.adibfara.verse.core.model.OpenTab
import com.github.adibfara.verse.core.model.TabId
import com.github.adibfara.verse.feature.tabs.TabsEvent
import com.github.adibfara.verse.feature.tabs.TabsUiState
import kotlin.math.roundToInt

private class TabBounds {
    private val lefts = mutableMapOf<TabId, Float>()
    private val rights = mutableMapOf<TabId, Float>()

    fun update(id: TabId, left: Float, right: Float) {
        lefts[id] = left
        rights[id] = right
    }

    fun prune(activeIds: Set<TabId>) {
        lefts.keys.retainAll(activeIds)
        rights.keys.retainAll(activeIds)
    }

    fun rangeOf(id: TabId): Pair<Float, Float>? {
        val left = lefts[id] ?: return null
        val right = rights[id] ?: return null
        return left to right
    }

    fun centerOf(id: TabId): Float? {
        val left = lefts[id] ?: return null
        val right = rights[id] ?: return null
        return (left + right) / 2f
    }
}

private data class TabContextMenuState(
    val tab: OpenTab,
    val offset: IntOffset,
)

@Composable
fun TabStrip(
    state: TabsUiState,
    onEvent: (TabsEvent) -> Unit,
    modifier: Modifier = Modifier,
    onCloseOthers: ((TabId) -> Unit)? = null,
    onCloseAll: (() -> Unit)? = null,
    onRevealInFileManager: ((FilePath) -> Unit)? = null,
    customIcons: Map<FilePath, String> = emptyMap(),
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val density = LocalDensity.current
    val bounds = remember { TabBounds() }
    val scrollState = rememberScrollState()
    val latestTabs by rememberUpdatedState(state.tabs)
    val latestOnEvent by rememberUpdatedState(onEvent)

    var draggingTabId by remember { mutableStateOf<TabId?>(null) }
    var dragStartPointerX by remember { mutableFloatStateOf(0f) }
    var dragStartCenterX by remember { mutableFloatStateOf(0f) }
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var contextMenu by remember { mutableStateOf<TabContextMenuState?>(null) }

    LaunchedEffect(state.tabs) {
        val ids = state.tabs.map { it.id }.toSet()
        bounds.prune(ids)
        if (contextMenu != null && contextMenu?.tab?.id !in ids) {
            contextMenu = null
        }
        if (draggingTabId != null && draggingTabId !in ids) {
            draggingTabId = null
            totalDragX = 0f
        }
    }

    LaunchedEffect(state.activeTabId, state.tabs.size) {
        val activeId = state.activeTabId ?: return@LaunchedEffect
        var range = bounds.rangeOf(activeId)
        if (range == null) {
            withFrameNanos { }
            range = bounds.rangeOf(activeId)
        }
        val (left, right) = range ?: return@LaunchedEffect
        val viewport = scrollState.viewportSize
        if (viewport <= 0) return@LaunchedEffect
        val marginPx = with(density) { spacing.sm.toPx() }
        val currentScroll = scrollState.value.toFloat()
        val targetScroll = when {
            left - marginPx < currentScroll ->
                (left - marginPx).roundToInt().coerceAtLeast(0)

            right + marginPx > currentScroll + viewport ->
                (right + marginPx - viewport).roundToInt().coerceIn(0, scrollState.maxValue)

            else -> null
        }
        if (targetScroll != null && targetScroll != scrollState.value) {
            scrollState.animateScrollTo(targetScroll)
        }
    }

    val edgeFadeWidthPx = with(density) { spacing.xl.toPx() }
    val wheelScope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(VerseTheme.sizes.tabBarHeight)
            .pointerInput(scrollState) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll) {
                            val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                            val amount = if (delta.x != 0f) delta.x else delta.y
                            if (amount != 0f && scrollState.maxValue > 0) {
                                wheelScope.launch { scrollState.scrollBy(amount * 48f) }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VerseTheme.sizes.tabBarHeight)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val fadePx = edgeFadeWidthPx.coerceAtMost(size.width / 4f)
                    if (fadePx > 0f && scrollState.canScrollBackward) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startX = 0f,
                                endX = fadePx,
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    if (fadePx > 0f && scrollState.canScrollForward) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadePx,
                                endX = size.width,
                            ),
                            topLeft = Offset(size.width - fadePx, 0f),
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                .horizontalScroll(scrollState)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
        state.tabs.forEach { tab ->
            key(tab.id) {
                val isDragging = draggingTabId == tab.id
                val visualOffsetX = if (isDragging) {
                    val virtualCenter = dragStartCenterX + totalDragX
                    val currentCenter = bounds.centerOf(tab.id) ?: dragStartCenterX
                    virtualCenter - currentCenter
                } else {
                    0f
                }

                TabItem(
                    tab = tab,
                    isActive = tab.id == state.activeTabId,
                    customIcon = customIcons[tab.path],
                    onActivate = { latestOnEvent(TabsEvent.Activate(tab.id)) },
                    onClose = { latestOnEvent(TabsEvent.Close(tab.id)) },
                    onBoundsChanged = { left, right -> bounds.update(tab.id, left, right) },
                    isDragging = isDragging,
                    dragOffsetX = visualOffsetX,
                    onDragStart = { startPointerX ->
                        contextMenu = null
                        draggingTabId = tab.id
                        dragStartPointerX = startPointerX
                        dragStartCenterX = bounds.centerOf(tab.id) ?: startPointerX
                        totalDragX = 0f
                    },
                    onDragTo = { pointerX ->
                        if (draggingTabId != tab.id) return@TabItem
                        totalDragX = pointerX - dragStartPointerX
                        val virtualCenterX = dragStartCenterX + totalDragX
                        val tabs = latestTabs
                        val currentIndex = tabs.indexOfFirst { it.id == tab.id }
                        if (currentIndex < 0) return@TabItem

                        val rightNeighbor = tabs.getOrNull(currentIndex + 1)
                        val rightMid = rightNeighbor?.let { bounds.centerOf(it.id) }
                        val leftNeighbor = tabs.getOrNull(currentIndex - 1)
                        val leftMid = leftNeighbor?.let { bounds.centerOf(it.id) }

                        when {
                            rightMid != null && virtualCenterX > rightMid ->
                                latestOnEvent(TabsEvent.Move(currentIndex, currentIndex + 1))

                            leftMid != null && virtualCenterX < leftMid ->
                                latestOnEvent(TabsEvent.Move(currentIndex, currentIndex - 1))
                        }
                    },
                    onDragEnd = {
                        if (draggingTabId == tab.id) {
                            draggingTabId = null
                            totalDragX = 0f
                        }
                    },
                    onSecondaryClick = { localOffset ->
                        contextMenu = TabContextMenuState(
                            tab = tab,
                            offset = IntOffset(
                                x = localOffset.x.roundToInt(),
                                y = localOffset.y.roundToInt(),
                            ),
                        )
                    },
                    overlayContent = if (contextMenu?.tab?.id == tab.id) {
                        {
                            val menuState = contextMenu
                            if (menuState != null) {
                                TabContextMenu(
                                    tabCount = state.tabs.size,
                                    offset = menuState.offset,
                                    onClose = { latestOnEvent(TabsEvent.Close(menuState.tab.id)) },
                                    onCloseOthers = {
                                        onCloseOthers?.invoke(menuState.tab.id)
                                            ?: latestOnEvent(TabsEvent.CloseOthers(menuState.tab.id))
                                    },
                                    onCloseAll = {
                                        onCloseAll?.invoke()
                                            ?: latestOnEvent(TabsEvent.CloseAll)
                                    },
                                    onRevealInFileManager = onRevealInFileManager?.let { reveal ->
                                        { reveal(menuState.tab.path) }
                                    },
                                    onDismiss = { contextMenu = null },
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
    }
}

@Composable
private fun TabContextMenu(
    tabCount: Int,
    offset: IntOffset,
    onClose: () -> Unit,
    onCloseOthers: () -> Unit,
    onCloseAll: () -> Unit,
    onRevealInFileManager: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val entries = buildList {
        add(
            MenuEntry.Action(
                label = "Close",
                icon = VerseIcons.Close,
                onClick = onClose,
            ),
        )
        add(
            MenuEntry.Action(
                label = "Close others",
                enabled = tabCount > 1,
                onClick = onCloseOthers,
            ),
        )
        add(
            MenuEntry.Action(
                label = "Close all",
                enabled = tabCount > 0,
                onClick = onCloseAll,
            ),
        )
        if (onRevealInFileManager != null) {
            add(MenuEntry.Separator)
            add(
                MenuEntry.Action(
                    label = "Reveal in file manager",
                    icon = VerseIcons.ExternalLink,
                    onClick = onRevealInFileManager,
                ),
            )
        }
    }
    VerseContextMenu(
        entries = entries,
        offset = offset,
        onDismiss = onDismiss,
    )
}
