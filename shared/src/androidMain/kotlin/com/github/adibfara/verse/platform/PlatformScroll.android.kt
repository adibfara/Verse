package com.github.adibfara.verse.core.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformScrollBehavior(content: @Composable () -> Unit) {
    content()
}
