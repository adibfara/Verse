package com.github.adibfara.verse.uitest

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Density
import com.github.adibfara.verse.app.LaunchArguments
import com.github.adibfara.verse.core.platform.JvmPlatformOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.File

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
fun verseUiScenario(
    name: String,
    profile: ShellProfile = ShellProfile.Desktop,
    configure: ScenarioConfigBuilder.() -> Unit = {},
    block: VerseUiDriver.() -> Unit,
) {
    val config = ScenarioConfigBuilder(profile).apply(configure).build()
    runVerseUiScenario(
        config = config,
        name = name,
        outputDir = File(resolveCapturesRoot(), sanitizeSegment(name)),
        block = block,
    )
}

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal fun runVerseUiScenario(
    config: ScenarioConfig,
    name: String,
    outputDir: File,
    captureFinalIfEmpty: Boolean = false,
    block: VerseUiDriver.() -> Unit,
): List<StepSnapshotDto> {
    val env = UiTestEnvironment(config)
    val previousPlatform = JvmPlatformOverride.platformKind
    JvmPlatformOverride.platformKind = config.viewport.platformKind
    Dispatchers.setMain(env.dispatchers.main)

    try {
        env.seedInitialState()
        env.lifecycleOwner.start()
        val keyboardState = SimulatedKeyboardState(initialOpen = config.initialKeyboardOpen)
        val recorder = StepCaptureRecorder(
            scenarioName = name,
            env = env,
            keyboardState = keyboardState,
            outputDir = outputDir,
        )

        val widthPx = (config.viewport.widthDp * config.viewport.density).toInt().coerceAtLeast(1)
        val heightPx = (config.viewport.heightDp * config.viewport.density).toInt().coerceAtLeast(1)

        runTest {
            val uiTestHost = DesktopComposeUiTest(
                width = widthPx,
                height = heightPx,
                density = Density(config.viewport.density),
                useStandardTestDispatcherForComposition = false,
            )
            uiTestHost.runTest {
                uiTestHost.setContent {
                    VerseScenarioHost(
                        env = env,
                        keyboardState = keyboardState,
                        launchArguments = LaunchArguments(),
                    )
                }
                val driver = VerseUiDriver(
                    uiTest = uiTestHost,
                    env = env,
                    keyboardState = keyboardState,
                    recorder = recorder,
                )
                driver.settleInitialMount()
                try {
                    driver.block()
                    if (captureFinalIfEmpty && recorder.snapshots.isEmpty()) {
                        recorder.capture("final", uiTestHost)
                    }
                } finally {
                    recorder.finish()
                }
            }
        }
        return recorder.snapshots
    } finally {
        try {
            env.tearDown()
        } finally {
            Dispatchers.resetMain()
            JvmPlatformOverride.platformKind = previousPlatform
        }
    }
}
