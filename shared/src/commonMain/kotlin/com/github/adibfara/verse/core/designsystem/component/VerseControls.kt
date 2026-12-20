package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.platform.ClearFocusOnImeDismissed

private const val ButtonPressScale = 0.97f
private const val MinDragDivisor = 0.1f

@Composable
fun VerseTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    focusRequester: FocusRequester? = null,
    onSubmit: (() -> Unit)? = null,
    selectAllOnMount: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onPreviewKeyEvent: ((KeyEvent) -> Boolean)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val colors = VerseTheme.colors
    val borderColor by animateColorAsState(
        targetValue = if (focused) colors.accent else colors.border,
        animationSpec = tween(VerseTheme.motion.fastMillis),
    )
    var fieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = value,
                selection = if (selectAllOnMount) TextRange(0, value.length) else TextRange(value.length),
            ),
        )
    }
    var lastExternalValue by remember { mutableStateOf(value) }
    if (lastExternalValue != value) {
        lastExternalValue = value
        if (value != fieldValue.text) {
            fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
        }
    }
    val placeholderVisible = fieldValue.text.isEmpty()
    BasicTextField(
        value = fieldValue,
        onValueChange = { incomingValue ->
            fieldValue = incomingValue
            onValueChange(incomingValue.text)
        },
        modifier = modifier
            .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
            .then(
                if (onPreviewKeyEvent != null) {
                    Modifier.onPreviewKeyEvent(onPreviewKeyEvent)
                } else {
                    Modifier
                },
            )
            .background(colors.surfaceRaised, VerseTheme.shapes.small)
            .border(
                width = VerseTheme.sizes.borderWidth,
                color = borderColor,
                shape = VerseTheme.shapes.small,
            )
            .padding(horizontal = VerseTheme.spacing.sm, vertical = VerseTheme.spacing.sm),
        textStyle = VerseTheme.typography.uiBody.copy(color = colors.textPrimary),
        singleLine = singleLine,
        cursorBrush = SolidColor(colors.caret),
        interactionSource = interactionSource,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (onSubmit != null) ImeAction.Done else ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        decorationBox = { innerTextField ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    if (placeholderVisible) {
                        VerseText(
                            text = placeholder,
                            style = VerseTheme.typography.uiBody,
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
                trailing?.invoke()
            }
        },
    )
}

@Composable
fun VerseStepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    decreaseEnabled: Boolean = true,
    increaseEnabled: Boolean = true,
    decreaseDescription: String = "Decrease",
    increaseDescription: String = "Increase",
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.xs),
    ) {
        VerseIconButton(
            icon = VerseIcons.Minus,
            contentDescription = decreaseDescription,
            onClick = onDecrease,
            enabled = decreaseEnabled,
        )
        VerseText(
            text = value,
            modifier = Modifier.widthIn(min = VerseTheme.sizes.stepperValueWidth),
            style = VerseTheme.typography.uiLabel,
            color = VerseTheme.colors.textPrimary,
            maxLines = 1,
        )
        VerseIconButton(
            icon = VerseIcons.Plus,
            contentDescription = increaseDescription,
            onClick = onIncrease,
            enabled = increaseEnabled,
        )
    }
}

@Composable
fun VerseButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val colors = VerseTheme.colors
    val motion = VerseTheme.motion
    val targetBackground = when {
        !enabled -> colors.surfaceHover
        danger && primary && pressed -> colors.danger.copy(alpha = 0.85f)
        danger && primary && hovered -> colors.danger.copy(alpha = 0.92f)
        danger && primary -> colors.danger
        primary && pressed -> colors.accent.copy(alpha = 0.85f)
        primary && hovered -> colors.accent.copy(alpha = 0.92f)
        primary -> colors.accent
        pressed -> colors.surfaceSelected
        hovered -> colors.surfaceHover
        else -> colors.surfaceRaised
    }
    val background by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(motion.fastMillis),
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) ButtonPressScale else 1f,
        animationSpec = tween(motion.fastMillis),
    )
    val contentColor = when {
        !enabled -> colors.textMuted
        primary -> colors.textOnAccent
        danger -> colors.danger
        else -> colors.textPrimary
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(background, VerseTheme.shapes.small)
            .border(
                width = if (primary) VerseTheme.spacing.none else VerseTheme.sizes.borderWidth,
                color = if (primary) Color.Transparent else colors.border,
                shape = VerseTheme.shapes.small,
            )
            .hoverable(interactionSource, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = VerseTheme.spacing.lg, vertical = VerseTheme.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(text = label, style = VerseTheme.typography.uiLabel, color = contentColor, maxLines = 1)
    }
}

@Composable
fun VerseSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    Row(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .background(colors.sidebar, shapes.medium)
            .border(sizes.borderWidth, colors.border, shapes.medium)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            val pressed by interactionSource.collectIsPressedAsState()
            val segmentBackground by animateColorAsState(
                targetValue = when {
                    selected -> colors.surfaceRaised
                    pressed -> colors.surfaceSelected
                    hovered -> colors.surfaceHover
                    else -> colors.surfaceHover.copy(alpha = 0f)
                },
                animationSpec = tween(motion.fastMillis),
            )
            val segmentBorder by animateColorAsState(
                targetValue = if (selected) colors.border else colors.border.copy(alpha = 0f),
                animationSpec = tween(motion.fastMillis),
            )
            val segmentTextColor by animateColorAsState(
                targetValue = when {
                    selected -> colors.textPrimary
                    hovered -> colors.textPrimary
                    else -> colors.textSecondary
                },
                animationSpec = tween(motion.fastMillis),
            )
            val elevation = if (selected) VerseTheme.elevation.subtle else VerseTheme.elevation.none
            Box(
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .shadow(
                        elevation = elevation,
                        shape = shapes.small,
                        ambientColor = colors.shadow,
                        spotColor = colors.shadow,
                    )
                    .background(segmentBackground, shapes.small)
                    .border(sizes.borderWidth, segmentBorder, shapes.small)
                    .hoverable(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                VerseText(
                    text = option,
                    style = VerseTheme.typography.uiLabel,
                    color = segmentTextColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun VerseSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val shapes = VerseTheme.shapes
    val motion = VerseTheme.motion
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.surfaceHover
            checked -> colors.accent
            hovered -> colors.borderStrong
            else -> colors.border
        },
        animationSpec = tween(motion.fastMillis),
    )
    val thumbTravel = sizes.switchWidth - sizes.switchThumbSize - sizes.switchPadding * 2
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) thumbTravel else VerseTheme.spacing.none,
        animationSpec = tween(durationMillis = motion.standardMillis, easing = FastOutSlowInEasing),
    )
    Box(
        modifier = modifier
            .width(sizes.switchWidth)
            .height(sizes.switchHeight)
            .background(trackColor, shapes.round)
            .hoverable(interactionSource, enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(sizes.switchPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(sizes.switchThumbSize)
                .shadow(
                    elevation = VerseTheme.elevation.subtle,
                    shape = shapes.round,
                    ambientColor = colors.shadow,
                    spotColor = colors.shadow,
                )
                .background(colors.surfaceRaised, shapes.round),
        )
    }
}

@Composable
fun VerseKeycap(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    val spacing = VerseTheme.spacing
    Box(
        modifier = modifier
            .background(colors.surfaceHover, shapes.small)
            .border(VerseTheme.sizes.borderWidth, colors.border, shapes.small)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = text,
            style = VerseTheme.typography.uiSmall,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun VerseDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colors = VerseTheme.colors
    val shape = VerseTheme.shapes.large
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ClearFocusOnImeDismissed()
        Column(
            modifier = modifier
                .safeDrawingPadding()
                .padding(VerseTheme.spacing.lg)
                .widthIn(min = VerseTheme.sizes.dialogMinWidth, max = VerseTheme.sizes.dialogMaxWidth)
                .verseGlassSurface(
                    shape = shape,
                    elevated = true,
                    heavy = true,
                    elevation = VerseTheme.elevation.dialog,
                )
                .padding(VerseTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(VerseTheme.spacing.lg),
        ) {
            VerseText(text = title, style = VerseTheme.typography.uiTitle, color = colors.textPrimary)
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VerseTheme.spacing.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    }
}

@Composable
fun VerseSplitter(
    onDelta: (Float) -> Unit,
    modifier: Modifier = Modifier,
    dragDivisor: Float = 1f,
    onDoubleClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val active = hovered || dragging
    val colors = VerseTheme.colors
    val sizes = VerseTheme.sizes
    val motion = VerseTheme.motion
    val density = LocalDensity.current
    val latestOnDelta by rememberUpdatedState(onDelta)
    val latestDivisor by rememberUpdatedState(dragDivisor)
    val latestDoubleClick by rememberUpdatedState(onDoubleClick)

    val lineColor by animateColorAsState(
        targetValue = if (active) colors.accent else colors.border,
        animationSpec = tween(motion.fastMillis),
    )
    val lineWidth by animateDpAsState(
        targetValue = if (active) sizes.splitterActiveWidth else sizes.borderWidth,
        animationSpec = tween(motion.fastMillis),
    )

    Box(
        modifier = modifier
            .width(sizes.splitterWidth)
            .fillMaxHeight()
            .pointerHoverIcon(HorizontalResizePointerIcon)
            .hoverable(interactionSource)
            .pointerInput(density) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, dragAmount ->
                    change.consume()
                    val divisor = latestDivisor.coerceAtLeast(MinDragDivisor)
                    val dpDelta = (dragAmount.x / density.density) / divisor
                    latestOnDelta(dpDelta)
                }
            }
            .then(
                if (onDoubleClick != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { latestDoubleClick?.invoke() })
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(lineWidth)
                .fillMaxHeight()
                .background(lineColor),
        )
    }
}
