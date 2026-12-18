package com.github.adibfara.verse.uitest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.github.adibfara.verse.app.AppRoot
import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.app.WindowChrome
import com.github.adibfara.verse.core.designsystem.component.VerseDivider
import com.github.adibfara.verse.core.designsystem.component.VerseTestTags
import com.github.adibfara.verse.core.designsystem.component.VerseText
import com.github.adibfara.verse.core.designsystem.theme.MobileUiScale
import com.github.adibfara.verse.core.designsystem.theme.VerseSizes
import com.github.adibfara.verse.core.designsystem.theme.VerseSpacing
import com.github.adibfara.verse.core.designsystem.theme.VerseTheme
import com.github.adibfara.verse.core.designsystem.theme.mobileSizes
import com.github.adibfara.verse.core.designsystem.theme.mobileSpacing
import com.github.adibfara.verse.core.designsystem.theme.resolveTheme
import com.github.adibfara.verse.core.platform.LocalSimulatedImeHeightDp
import com.github.adibfara.verse.core.platform.PlatformKind
import org.koin.compose.KoinIsolatedContext

@Stable
class SimulatedKeyboardState(initialOpen: Boolean = false) {
    var isOpen by mutableStateOf(initialOpen)
        private set

    fun open() {
        isOpen = true
    }

    fun close() {
        isOpen = false
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VerseScenarioHost(
    env: UiTestEnvironment,
    keyboardState: SimulatedKeyboardState,
    launchArguments: LaunchArguments = LaunchArguments(),
) {
    val config = env.config
    val isMobile = config.viewport.platformKind == PlatformKind.Mobile
    val windowChrome = remember(isMobile, config.includeWindowChrome, config.windowControlsStyle) {
        if (!isMobile && config.includeWindowChrome) {
            WindowChrome(
                isMaximized = false,
                onMinimize = {},
                onToggleMaximize = {},
                onClose = {},
                draggableArea = { content -> content() },
                controlsStyle = config.windowControlsStyle,
            )
        } else {
            null
        }
    }

    val softwareKeyboardController = remember(keyboardState) {
        object : SoftwareKeyboardController {
            override fun show() {
                keyboardState.open()
            }

            override fun hide() {
                keyboardState.close()
            }
        }
    }

    KoinIsolatedContext(context = env.koinApp) {
        CompositionLocalProvider(
            LocalLifecycleOwner provides env.lifecycleOwner,
            LocalViewModelStoreOwner provides env.viewModelStoreOwner,
            LocalSoftwareKeyboardController provides softwareKeyboardController,
        ) {
            if (!isMobile) {
                CompositionLocalProvider(LocalSimulatedImeHeightDp provides 0.dp) {
                    AppRoot(
                        launchArguments = launchArguments,
                        windowChrome = windowChrome,
                    )
                }
            } else {
                val appState by env.workspaceViewModel.state.collectAsStateWithLifecycle()
                val theme = resolveTheme(appState.themeMode, appState.themeId)
                val imeHeightDp = if (keyboardState.isOpen) {
                    config.viewport.simulatedKeyboardHeightDp.dp
                } else {
                    0.dp
                }
                val interceptor = remember(keyboardState) {
                    PlatformTextInputInterceptor { request, nextHandler ->
                        keyboardState.open()
                        nextHandler.startInputMethod(request)
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CompositionLocalProvider(LocalSimulatedImeHeightDp provides imeHeightDp) {
                            InterceptPlatformTextInput(interceptor = interceptor) {
                                AppRoot(
                                    launchArguments = launchArguments,
                                    windowChrome = null,
                                )
                            }
                        }
                    }
                    if (keyboardState.isOpen) {
                        VerseTheme(
                            theme = theme,
                            editorFontSize = appState.settings.editorFontSize,
                            uiScale = MobileUiScale,
                            spacing = mobileSpacing(),
                            sizes = mobileSizes(),
                        ) {
                            SimulatedSoftKeyboard(
                                heightDp = config.viewport.simulatedKeyboardHeightDp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatedSoftKeyboard(
    heightDp: Int,
) {
    val colors = VerseTheme.colors
    val spacing = VerseTheme.spacing
    val shapes = VerseTheme.shapes
    val rows = remember {
        listOf(
            listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
            listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
            listOf("⇧", "Z", "X", "C", "V", "B", "N", "M", "⌫"),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .testTag(VerseTestTags.SimulatedKeyboard)
            .background(colors.sidebar),
    ) {
        VerseDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VerseText(
                text = "Simulated Keyboard",
                style = VerseTheme.typography.uiSmall,
                color = colors.textMuted,
            )
            VerseText(
                text = "IME",
                style = VerseTheme.typography.uiSmall,
                color = colors.accent,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = spacing.xs, vertical = spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            rows.forEach { keys ->
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    keys.forEach { key ->
                        val isSpecial = key == "⇧" || key == "⌫"
                        Box(
                            modifier = Modifier
                                .weight(if (isSpecial) 1.35f else 1f)
                                .fillMaxSize()
                                .background(
                                    if (isSpecial) colors.surfaceSelected else colors.surfaceRaised,
                                    shapes.small,
                                )
                                .border(VerseTheme.sizes.borderWidth, colors.border, shapes.small),
                            contentAlignment = Alignment.Center,
                        ) {
                            VerseText(
                                text = key,
                                style = VerseTheme.typography.uiLabel,
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                KeyboardBottomCap(
                    label = "?123",
                    isAccent = false,
                    modifier = Modifier.weight(1.4f),
                )
                KeyboardBottomCap(
                    label = ",",
                    isAccent = false,
                    modifier = Modifier.weight(1f),
                )
                KeyboardBottomCap(
                    label = "space",
                    isAccent = false,
                    modifier = Modifier.weight(4.2f),
                )
                KeyboardBottomCap(
                    label = ".",
                    isAccent = false,
                    modifier = Modifier.weight(1f),
                )
                KeyboardBottomCap(
                    label = "↵",
                    isAccent = true,
                    modifier = Modifier.weight(1.6f),
                )
            }
        }
    }
}

@Composable
private fun KeyboardBottomCap(
    label: String,
    isAccent: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = VerseTheme.colors
    val shapes = VerseTheme.shapes
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (isAccent) colors.accent else colors.surfaceRaised,
                shapes.small,
            )
            .border(
                VerseTheme.sizes.borderWidth,
                if (isAccent) colors.accent else colors.border,
                shapes.small,
            ),
        contentAlignment = Alignment.Center,
    ) {
        VerseText(
            text = label,
            style = VerseTheme.typography.uiSmall,
            color = if (isAccent) colors.textOnAccent else colors.textPrimary,
        )
    }
}
