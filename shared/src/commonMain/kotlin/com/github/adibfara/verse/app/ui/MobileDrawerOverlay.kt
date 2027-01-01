package com.github.adibfara.verse.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.core.designsystem.component.LocalBottomSheetDismiss
import com.github.adibfara.verse.core.designsystem.component.MenuEntry
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseIcons
import com.github.adibfara.verse.core.designsystem.component.VerseMenuSheetList
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.verseGlassSurface
import com.github.adibfara.verse.core.designsystem.theme.LocalVerseHazeState
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.model.RecentSpace
import com.github.adibfara.verse.core.model.SortOrder
import com.github.adibfara.verse.core.model.SpaceId
import com.github.adibfara.verse.feature.explorer.ExplorerEvent
import com.github.adibfara.verse.feature.explorer.ExplorerUiState
import com.github.adibfara.verse.feature.explorer.ui.ExplorerToolbar
import com.github.adibfara.verse.feature.explorer.ui.FileTree
import com.github.adibfara.verse.feature.viewer.AudioPlaybackEvent
import com.github.adibfara.verse.feature.viewer.AudioPlaybackUiState
import com.github.adibfara.verse.feature.viewer.ui.AudioMiniPlayer
import dev.chrisbanes.haze.HazeState

@Composable
fun MobileDrawerPanel(
    explorerState: ExplorerUiState,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    recentSpaces: List<RecentSpace>,
    onOpenSpace: (RecentSpace) -> Unit,
    onCloseSpace: (RecentSpace) -> Unit,
    onAddSpace: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    currentSpaceId: SpaceId? = null,
    onOpenDailyNote: (() -> Unit)? = null,
    onChangeJournalFolder: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    colorFolderIcons: Boolean = false,
    audioState: AudioPlaybackUiState = AudioPlaybackUiState(),
    onAudioEvent: (AudioPlaybackEvent) -> Unit = {},
    showAudioMiniPlayer: Boolean = false,
    onOpenAudioTrack: () -> Unit = {},
    onUpdateAction: (() -> Unit)? = null,
    updateTooltip: String? = null,
    isUpdateReady: Boolean = false,
) {
    var actionsOpen by remember { mutableStateOf(false) }
    var journalMenuOpen by remember { mutableStateOf(false) }
    val drawerHazeState = remember { HazeState() }
    val extraAudioPadding = if (showAudioMiniPlayer) {
        VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg
    } else {
        0.dp
    }
    val footerPadding = VerseTheme.sizes.floatingBarHeight + VerseTheme.spacing.lg + extraAudioPadding

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                ),
            ),
    ) {
        FileTree(
            state = explorerState,
            onEvent = onExplorerEvent,
            modifier = Modifier.fillMaxSize(),
            toolbarContent = {
                ExplorerToolbar(
                    sortOrder = explorerState.sortOrder,
                    onNewNote = { onExplorerEvent(ExplorerEvent.RequestNewNote(null)) },
                    onNewFolder = { onExplorerEvent(ExplorerEvent.RequestNewFolder(null)) },
                    onSortOrderChange = { onExplorerEvent(ExplorerEvent.ChangeSortOrder(it)) },
                    onCollapseAll = { onExplorerEvent(ExplorerEvent.CollapseAll) },
                    followEnabled = explorerState.followEnabled,
                    onToggleFollow = { onExplorerEvent(ExplorerEvent.ToggleFollowSelection) },
                    favoritesFilterEnabled = explorerState.favoritesFilterEnabled,
                    onToggleFavoritesFilter = { onExplorerEvent(ExplorerEvent.ToggleFavoritesFilter) },
                    onOpenQuickOpen = onOpenSearch,
                    showSortOrder = false,
                    showFavoritesFilter = true,
                    showCollapseAll = false,
                    onOpenMoreActions = { actionsOpen = true },
                    showCreateActions = false,
                    emphasizedActions = true,
                    topPadding = 0.dp,
                )
            },
            hazeState = drawerHazeState,
            showToolbar = false,
            showFooter = false,
            recentSpaces = recentSpaces,
            currentSpaceId = currentSpaceId,
            onSwitchSpace = onOpenSpace,
            onCloseSpace = onCloseSpace,
            onAddSpace = onAddSpace,
            onOpenSettings = onOpenSettings,
            colorFolderIcons = colorFolderIcons,
            bottomContentPadding = footerPadding,
        )

        CompositionLocalProvider(LocalVerseHazeState provides drawerHazeState) {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
            ) {
                if (showAudioMiniPlayer) {
                    AudioMiniPlayer(
                        state = audioState,
                        onTogglePlayPause = { onAudioEvent(AudioPlaybackEvent.TogglePlayPause) },
                        onSeekTo = { onAudioEvent(AudioPlaybackEvent.SeekTo(it)) },
                        onClose = { onAudioEvent(AudioPlaybackEvent.CloseMiniPlayer) },
                        onOpenTrack = onOpenAudioTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VerseTheme.spacing.sm),
                    )
                }
                DrawerFooter(
                    onNewNote = { onExplorerEvent(ExplorerEvent.RequestNewNote(null)) },
                    onNewFolder = { onExplorerEvent(ExplorerEvent.RequestNewFolder(null)) },
                    onOpenDailyNote = onOpenDailyNote,
                    onChangeJournalFolder = onChangeJournalFolder,
                    onRequestJournalMenu = { journalMenuOpen = true },
                    onUpdateAction = onUpdateAction,
                    updateTooltip = updateTooltip,
                    isUpdateReady = isUpdateReady,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (actionsOpen) {
        ExplorerActionsBottomSheet(
            explorerState = explorerState,
            onExplorerEvent = onExplorerEvent,
            onOpenSettings = onOpenSettings,
            onDismiss = { actionsOpen = false },
        )
    }

    if (journalMenuOpen) {
        VerseBottomSheet(onDismiss = { journalMenuOpen = false }) {
            VerseMenuSheetList(
                entries = listOf(
                    MenuEntry.Action(
                        label = "Change journal folder",
                        icon = VerseIcons.FolderPlus,
                        onClick = { onChangeJournalFolder?.invoke() },
                    ),
                ),
                onEntryClicked = { journalMenuOpen = false },
            )
        }
    }
}

@Composable
private fun ExplorerActionsBottomSheet(
    explorerState: ExplorerUiState,
    onExplorerEvent: (ExplorerEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val entries = buildList {
        add(
            MenuEntry.Action(
                label = "Collapse all",
                icon = VerseIcons.CollapseAll,
                onClick = { onExplorerEvent(ExplorerEvent.CollapseAll) },
            ),
        )
        add(
            MenuEntry.Action(
                label = "Follow active file",
                icon = if (explorerState.followEnabled) VerseIcons.Check else VerseIcons.Target,
                onClick = { onExplorerEvent(ExplorerEvent.ToggleFollowSelection) },
            ),
        )
        add(MenuEntry.Separator)
        SortOrder.entries.forEach { order ->
            add(
                MenuEntry.Action(
                    label = order.label,
                    icon = if (order == explorerState.sortOrder) VerseIcons.Check else null,
                    onClick = { onExplorerEvent(ExplorerEvent.ChangeSortOrder(order)) },
                ),
            )
        }
        add(MenuEntry.Separator)
        add(
            MenuEntry.Action(
                label = "Settings",
                icon = VerseIcons.Settings,
                onClick = onOpenSettings,
            ),
        )
    }
    VerseBottomSheet(onDismiss = onDismiss) {
        VerseMenuSheetList(
            entries = entries,
            onEntryClicked = onDismiss,
        )
    }
}

@Composable
private fun DrawerFooter(
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
    onOpenDailyNote: (() -> Unit)?,
    onChangeJournalFolder: (() -> Unit)?,
    onRequestJournalMenu: () -> Unit,
    onUpdateAction: (() -> Unit)? = null,
    updateTooltip: String? = null,
    isUpdateReady: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val spacing = VerseTheme.spacing
    val compact = onUpdateAction != null
    Row(
        modifier = modifier
            .verseGlassSurface(shape = RectangleShape, elevated = true)
            .padding(horizontal = spacing.xs, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.SpaceEvenly else Arrangement.Start,
    ) {
        val actionModifier = if (compact) Modifier else Modifier.weight(1f)
        DrawerFooterAction(
            icon = VerseIcons.FilePlus,
            label = "File",
            onClick = onNewNote,
            compact = compact,
            modifier = actionModifier,
        )
        DrawerFooterAction(
            icon = VerseIcons.FolderPlus,
            label = "Folder",
            onClick = onNewFolder,
            compact = compact,
            modifier = actionModifier,
        )
        if (onOpenDailyNote != null) {
            DrawerFooterAction(
                icon = VerseIcons.Calendar,
                label = "Today",
                onClick = onOpenDailyNote,
                onLongClick = if (onChangeJournalFolder != null) onRequestJournalMenu else null,
                compact = compact,
                modifier = actionModifier,
            )
        }
        if (onUpdateAction != null) {
            DrawerFooterIconAction(
                icon = VerseIcons.Download,
                contentDescription = updateTooltip ?: "Update Verse",
                highlighted = isUpdateReady,
                onClick = onUpdateAction,
            )
        }
    }
}

@Composable
private fun DrawerFooterIconAction(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) colors.surfaceSelected else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Box(
        modifier = modifier
            .height(VerseTheme.sizes.touchTarget)
            .clip(VerseTheme.shapes.small)
            .background(background, VerseTheme.shapes.small)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = VerseTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = if (highlighted) colors.accent else colors.textSecondary,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}

@Composable
private fun DrawerFooterAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val colors = VerseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) colors.surfaceSelected else colors.surfaceHover.copy(alpha = 0f),
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    Row(
        modifier = modifier
            .height(VerseTheme.sizes.touchTarget)
            .clip(VerseTheme.shapes.small)
            .background(background, VerseTheme.shapes.small)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = { onLongClick?.invoke() },
            )
            .padding(horizontal = if (compact) VerseTheme.spacing.xs else VerseTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            if (compact) VerseTheme.spacing.xxs else VerseTheme.spacing.xs,
            Alignment.CenterHorizontally,
        ),
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            size = VerseTheme.sizes.iconLarge,
        )
        VerseText(
            text = label,
            style = VerseTheme.typography.uiLabel,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}
