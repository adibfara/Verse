package com.github.adibfara.verse.feature.slideshow

import com.github.adibfara.verse.core.model.FilePath

data class SlideshowSession(
    val noteTitle: String,
    val markdown: String,
    val sourcePath: FilePath?,
)
