package com.github.adibfara.verse.feature.icons.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.github.adibfara.verse.feature.icons.LucideIconCatalog

private const val LucideStrokeWidth = 2f
private const val LucideViewportSize = 24f

fun lucideIconVectorOrNull(name: String): ImageVector? = LucideIconVectors.getOrNull(name)

val LucideIconNames: List<String> get() = LucideIconCatalog.iconNames

private object LucideIconVectors {

    private val byName: Map<String, Lazy<ImageVector>> by lazy {
        LucideIconCatalog.icons.keys.associateWith { name -> lazy { buildLucideIcon(name) } }
    }

    fun getOrNull(name: String): ImageVector? = byName[name]?.value
}

private fun buildLucideIcon(name: String): ImageVector {
    val asset = LucideIconCatalog.icons.getValue(name)
    return ImageVector.Builder(
        name = "Lucide-$name",
        defaultWidth = LucideViewportSize.dp,
        defaultHeight = LucideViewportSize.dp,
        viewportWidth = LucideViewportSize,
        viewportHeight = LucideViewportSize,
    ).apply {
        asset.paths.forEach { pathData ->
            addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = LucideStrokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}
