package com.github.adibfara.verse.core.platform

import androidx.compose.runtime.Composable

@Composable
expect fun PlatformScrollBehavior(content: @Composable () -> Unit)
