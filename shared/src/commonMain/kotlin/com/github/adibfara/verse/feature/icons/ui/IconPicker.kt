package com.github.adibfara.verse.feature.icons.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.adibfara.verse.core.designsystem.component.VerseBottomSheet
import com.github.adibfara.verse.core.designsystem.component.VerseButton
import com.github.adibfara.verse.core.designsystem.component.VerseDialog
import com.github.adibfara.verse.core.designsystem.component.VerseIcon
import com.github.adibfara.verse.core.designsystem.component.VerseSegmentedControl
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.component.VerseTextField
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme

private data class EmojiItem(
    val emoji: String,
    val keywords: String,
)

private data class EmojiCategory(
    val title: String,
    val items: List<EmojiItem>,
)

private val PickerTabs = listOf("Emoji", "Icons")
private const val EmojiColumns = 8
private const val VectorColumns = 6

private val EmojiCategories = listOf(
    EmojiCategory(
        title = "Notes & Docs",
        items = listOf(
            EmojiItem("📝", "memo note write edit pencil"),
            EmojiItem("📓", "notebook journal diary"),
            EmojiItem("📚", "books library reading study"),
            EmojiItem("📖", "open book read chapter"),
            EmojiItem("📄", "page document file"),
            EmojiItem("📋", "clipboard checklist tasks"),
            EmojiItem("📌", "pin pushpin important"),
            EmojiItem("🔖", "bookmark tag save"),
            EmojiItem("🗂️", "folders index dividers"),
            EmojiItem("📁", "folder directory"),
            EmojiItem("📅", "calendar date schedule"),
            EmojiItem("✏️", "pencil draft sketch"),
            EmojiItem("🗒️", "notepad spiral notes"),
            EmojiItem("📰", "newspaper article news"),
            EmojiItem("🏷️", "label tag price"),
            EmojiItem("📦", "box package archive"),
        ),
    ),
    EmojiCategory(
        title = "Work & Tech",
        items = listOf(
            EmojiItem("💻", "laptop computer code dev"),
            EmojiItem("🚀", "rocket launch ship deploy"),
            EmojiItem("⚡", "lightning zap fast power"),
            EmojiItem("🔧", "wrench tool fix config"),
            EmojiItem("⚙️", "gear settings cog"),
            EmojiItem("💡", "bulb idea lightbulb"),
            EmojiItem("🔬", "microscope research science"),
            EmojiItem("🧪", "test tube experiment lab"),
            EmojiItem("🛠️", "tools build engineering"),
            EmojiItem("📈", "chart growth metrics"),
            EmojiItem("🎯", "target goal focus dart"),
            EmojiItem("🔑", "key secret auth password"),
            EmojiItem("🔒", "lock security private"),
            EmojiItem("📡", "antenna signal api network"),
            EmojiItem("🧠", "brain thinking ai knowledge"),
            EmojiItem("🗄️", "cabinet database storage"),
        ),
    ),
    EmojiCategory(
        title = "Nature & Places",
        items = listOf(
            EmojiItem("🌱", "seedling plant grow sprout"),
            EmojiItem("🌿", "herb leaf nature"),
            EmojiItem("🌲", "tree evergreen forest"),
            EmojiItem("🌸", "blossom flower cherry spring"),
            EmojiItem("☀️", "sun bright day light"),
            EmojiItem("🌙", "moon night sleep dark"),
            EmojiItem("🌊", "wave ocean water sea"),
            EmojiItem("🔥", "fire flame hot streak"),
            EmojiItem("⛰️", "mountain peak hike"),
            EmojiItem("🌍", "globe earth world"),
            EmojiItem("🏠", "house home base"),
            EmojiItem("🧭", "compass explore guide"),
            EmojiItem("🌈", "rainbow color sky"),
            EmojiItem("❄️", "snowflake winter cold"),
            EmojiItem("🍀", "clover luck green"),
            EmojiItem("🪐", "planet saturn space"),
        ),
    ),
    EmojiCategory(
        title = "Symbols & Objects",
        items = listOf(
            EmojiItem("⭐", "star favorite rating"),
            EmojiItem("✨", "sparkles magic shine new"),
            EmojiItem("❤️", "heart love like red"),
            EmojiItem("💜", "purple heart love"),
            EmojiItem("💙", "blue heart love"),
            EmojiItem("💚", "green heart love"),
            EmojiItem("✅", "check done complete task"),
            EmojiItem("❗", "exclamation alert important"),
            EmojiItem("❓", "question help faq"),
            EmojiItem("🎵", "music note audio song"),
            EmojiItem("🎨", "palette art design paint"),
            EmojiItem("📷", "camera photo image"),
            EmojiItem("🏆", "trophy award win prize"),
            EmojiItem("💎", "gem diamond crystal"),
            EmojiItem("☕", "coffee cafe drink morning"),
            EmojiItem("🧩", "puzzle piece plugin"),
        ),
    ),
    EmojiCategory(
        title = "Faces",
        items = listOf(
            EmojiItem("😊", "smile happy blush"),
            EmojiItem("😎", "cool sunglasses"),
            EmojiItem("🤔", "thinking hmm wonder"),
            EmojiItem("🥳", "party celebrate birthday"),
            EmojiItem("🤓", "nerd geek glasses"),
            EmojiItem("🤩", "star eyes excited"),
            EmojiItem("😌", "relieved calm peaceful"),
            EmojiItem("😴", "sleep tired zzz"),
            EmojiItem("🙌", "hands praise celebrate"),
            EmojiItem("👍", "thumbs up ok approve"),
            EmojiItem("👋", "wave hello hi"),
            EmojiItem("🎉", "confetti tada celebrate"),
            EmojiItem("🤖", "robot bot automation"),
            EmojiItem("👻", "ghost spooky fun"),
            EmojiItem("🦊", "fox animal clever"),
            EmojiItem("🦉", "owl wisdom night"),
        ),
    ),
)

@Composable
fun IconPickerDialog(
    currentIcon: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    VerseDialog(
        title = "Choose icon",
        onDismiss = onDismiss,
        actions = {
            if (currentIcon != null) {
                VerseButton(
                    label = "Remove icon",
                    onClick = {
                        onSelect(null)
                        onDismiss()
                    },
                    danger = true,
                )
            }
            VerseButton(
                label = "Close",
                onClick = onDismiss,
            )
        },
    ) {
        IconPickerContent(
            currentIcon = currentIcon,
            onSelect = { selected ->
                onSelect(selected)
                onDismiss()
            },
            scrollableGrid = false,
        )
    }
}

@Composable
fun IconPickerBottomSheet(
    currentIcon: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = VerseTheme.spacing
    VerseBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                VerseText(
                    text = "Choose icon",
                    style = VerseTheme.typography.uiTitle,
                    color = VerseTheme.colors.textPrimary,
                )
                if (currentIcon != null) {
                    VerseButton(
                        label = "Remove icon",
                        onClick = {
                            onSelect(null)
                            onDismiss()
                        },
                        danger = true,
                    )
                }
            }
            IconPickerContent(
                currentIcon = currentIcon,
                onSelect = { selected ->
                    onSelect(selected)
                    onDismiss()
                },
                scrollableGrid = true,
            )
        }
    }
}

@Composable
private fun IconPickerContent(
    currentIcon: String?,
    onSelect: (String?) -> Unit,
    scrollableGrid: Boolean,
) {
    val spacing = VerseTheme.spacing
    val initialTab = if (currentIcon?.startsWith(VectorIconPrefix) == true) 1 else 0
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    var customEmoji by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        VerseSegmentedControl(
            options = PickerTabs,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
        )

        VerseTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = if (selectedTab == 0) "Filter emojis..." else "Filter icons...",
            modifier = Modifier.fillMaxWidth(),
        )

        val listModifier = if (scrollableGrid) {
            Modifier
                .fillMaxWidth()
                .heightIn(max = VerseTheme.sizes.dialogMaxListHeight)
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Column(
            modifier = listModifier,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            if (selectedTab == 0) {
                CustomEmojiInputRow(
                    value = customEmoji,
                    onValueChange = { customEmoji = it },
                    onApply = {
                        val trimmed = customEmoji.trim()
                        if (trimmed.isNotEmpty()) {
                            onSelect(encodeEmojiIcon(trimmed))
                        }
                    },
                )
                EmojiCategoryList(
                    query = query,
                    currentIcon = currentIcon,
                    onPick = { emoji -> onSelect(encodeEmojiIcon(emoji)) },
                )
            } else {
                VectorIconGrid(
                    query = query,
                    currentIcon = currentIcon,
                    onPick = { name -> onSelect(encodeVectorIcon(name)) },
                )
            }
        }
    }
}

@Composable
private fun CustomEmojiInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    onApply: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm),
    ) {
        VerseTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = "Custom emoji...",
            onSubmit = onApply,
            modifier = Modifier.weight(1f),
        )
        VerseButton(
            label = "Use",
            onClick = onApply,
            primary = true,
            enabled = value.trim().isNotEmpty(),
        )
    }
}

@Composable
private fun EmojiCategoryList(
    query: String,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val trimmedQuery = query.trim().lowercase()
    val filtered = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            EmojiCategories
        } else {
            EmojiCategories.mapNotNull { category ->
                val matches = category.items.filter { item ->
                    item.emoji.contains(trimmedQuery) ||
                        item.keywords.contains(trimmedQuery) ||
                        category.title.lowercase().contains(trimmedQuery)
                }
                if (matches.isEmpty()) null else category.copy(items = matches)
            }
        }
    }

    if (filtered.isEmpty()) {
        VerseText(
            text = "No matching emojis",
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
            modifier = Modifier.padding(vertical = VerseTheme.spacing.sm),
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.md)) {
        filtered.forEach { category ->
            Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs)) {
                VerseText(
                    text = category.title,
                    style = VerseTheme.typography.uiSmall,
                    color = VerseTheme.colors.textMuted,
                )
                category.items.chunked(EmojiColumns).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
                    ) {
                        rowItems.forEach { item ->
                            val selected = currentIcon == encodeEmojiIcon(item.emoji)
                            EmojiCell(
                                emoji = item.emoji,
                                selected = selected,
                                onClick = { onPick(item.emoji) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(EmojiColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VectorIconGrid(
    query: String,
    currentIcon: String?,
    onPick: (String) -> Unit,
) {
    val trimmedQuery = query.trim().lowercase()
    val filtered = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            BuiltInVectorIcons
        } else {
            BuiltInVectorIcons.filter { (name, _) -> name.contains(trimmedQuery) }
        }
    }

    if (filtered.isEmpty()) {
        VerseText(
            text = "No matching icons",
            style = VerseTheme.typography.uiSmall,
            color = VerseTheme.colors.textMuted,
            modifier = Modifier.padding(vertical = VerseTheme.spacing.sm),
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs)) {
        filtered.chunked(VectorColumns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
            ) {
                rowItems.forEach { (name, vector) ->
                    val selected = currentIcon == encodeVectorIcon(name)
                    VectorIconCell(
                        name = name,
                        icon = vector,
                        selected = selected,
                        onClick = { onPick(name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(VectorColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EmojiCell(
    emoji: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor = if (selected) colors.accent else Color.Transparent

    Box(
        modifier = modifier
            .size(36.dp)
            .background(background, VerseTheme.shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = emoji,
            style = VerseTheme.typography.uiBody.copy(fontSize = 18.sp),
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun VectorIconCell(
    name: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.accentSubtle
            hovered -> colors.surfaceHover
            else -> colors.surfaceHover.copy(alpha = 0f)
        },
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    val borderColor = if (selected) colors.accent else Color.Transparent
    val tint = if (selected) colors.accent else colors.textPrimary

    Box(
        modifier = modifier
            .size(40.dp)
            .background(background, VerseTheme.shapes.small)
            .border(VerseTheme.sizes.borderWidth, borderColor, VerseTheme.shapes.small)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        VerseIcon(
            icon = icon,
            contentDescription = name,
            tint = tint,
            size = VerseTheme.sizes.iconLarge,
        )
    }
}
