package com.github.adibfara.verse.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun strokeIcon(name: String, build: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = build,
        )
    }.build()

private fun filledIcon(name: String, build: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = build,
        )
    }.build()

private fun PathBuilder.segment(fromX: Float, fromY: Float, toX: Float, toY: Float) {
    moveTo(fromX, fromY)
    lineTo(toX, toY)
}

private fun PathBuilder.circle(centerX: Float, centerY: Float, radius: Float) {
    val control = radius * 0.5523f
    moveTo(centerX + radius, centerY)
    curveTo(
        centerX + radius, centerY + control,
        centerX + control, centerY + radius,
        centerX, centerY + radius,
    )
    curveTo(
        centerX - control, centerY + radius,
        centerX - radius, centerY + control,
        centerX - radius, centerY,
    )
    curveTo(
        centerX - radius, centerY - control,
        centerX - control, centerY - radius,
        centerX, centerY - radius,
    )
    curveTo(
        centerX + control, centerY - radius,
        centerX + radius, centerY - control,
        centerX + radius, centerY,
    )
    close()
}

private fun PathBuilder.dot(centerX: Float, centerY: Float) {
    moveTo(centerX, centerY)
    lineTo(centerX, centerY + 0.05f)
}

private fun PathBuilder.documentOutline() {
    moveTo(6f, 3f)
    lineTo(14f, 3f)
    lineTo(19f, 8f)
    lineTo(19f, 21f)
    lineTo(6f, 21f)
    close()
    moveTo(14f, 3f)
    lineTo(14f, 8f)
    lineTo(19f, 8f)
}

private fun PathBuilder.folderOutline() {
    moveTo(3f, 6f)
    lineTo(9f, 6f)
    lineTo(11f, 9f)
    lineTo(21f, 9f)
    lineTo(21f, 19f)
    lineTo(3f, 19f)
    close()
}

private fun PathBuilder.roundedSquare(x: Float, y: Float, size: Float, radius: Float) {
    val right = x + size
    val bottom = y + size
    moveTo(x + radius, y)
    lineTo(right - radius, y)
    curveTo(right - radius * 0.45f, y, right, y + radius * 0.45f, right, y + radius)
    lineTo(right, bottom - radius)
    curveTo(right, bottom - radius * 0.45f, right - radius * 0.45f, bottom, right - radius, bottom)
    lineTo(x + radius, bottom)
    curveTo(x + radius * 0.45f, bottom, x, bottom - radius * 0.45f, x, bottom - radius)
    lineTo(x, y + radius)
    curveTo(x, y + radius * 0.45f, x + radius * 0.45f, y, x + radius, y)
    close()
}

object VerseIcons {

    val ChevronLeft: ImageVector by lazy { strokeIcon("ChevronLeft") {
        moveTo(14.5f, 6f)
        lineTo(8.5f, 12f)
        lineTo(14.5f, 18f)
    } }

    val ChevronRight: ImageVector by lazy { strokeIcon("ChevronRight") {
        moveTo(9.5f, 6f)
        lineTo(15.5f, 12f)
        lineTo(9.5f, 18f)
    } }

    val ChevronDown: ImageVector by lazy { strokeIcon("ChevronDown") {
        moveTo(6f, 9.5f)
        lineTo(12f, 15.5f)
        lineTo(18f, 9.5f)
    } }

    val Close: ImageVector by lazy { strokeIcon("Close") {
        segment(18f, 6f, 6f, 18f)
        segment(6f, 6f, 18f, 18f)
    } }

    val Plus: ImageVector by lazy { strokeIcon("Plus") {
        segment(12f, 5f, 12f, 19f)
        segment(5f, 12f, 19f, 12f)
    } }

    val Minus: ImageVector by lazy {
        strokeIcon("Minus") {
            segment(5f, 12f, 19f, 12f)
        }
    }

    val Check: ImageVector by lazy { strokeIcon("Check") {
        moveTo(20f, 6f)
        lineTo(9f, 17f)
        lineTo(4f, 12f)
    } }

    val CheckSquare: ImageVector by lazy { strokeIcon("CheckSquare") {
        moveTo(6.5f, 4f)
        lineTo(17.5f, 4f)
        curveTo(18.9f, 4f, 20f, 5.1f, 20f, 6.5f)
        lineTo(20f, 17.5f)
        curveTo(20f, 18.9f, 18.9f, 20f, 17.5f, 20f)
        lineTo(6.5f, 20f)
        curveTo(5.1f, 20f, 4f, 18.9f, 4f, 17.5f)
        lineTo(4f, 6.5f)
        curveTo(4f, 5.1f, 5.1f, 4f, 6.5f, 4f)
        close()
        moveTo(8.8f, 12.2f)
        lineTo(11f, 14.4f)
        lineTo(15.6f, 9.4f)
    } }

    val Bullet: ImageVector by lazy { filledIcon("Bullet") {
        circle(12f, 12f, 5f)
    } }

    val Outline: ImageVector by lazy { strokeIcon("Outline") {
        segment(4f, 6f, 20f, 6f)
        segment(4f, 12f, 14f, 12f)
        segment(4f, 18f, 18f, 18f)
    } }

    val Hash: ImageVector by lazy { strokeIcon("Hash") {
        segment(4f, 9f, 20f, 9f)
        segment(4f, 15f, 20f, 15f)
        segment(10f, 3f, 8f, 21f)
        segment(16f, 3f, 14f, 21f)
    } }

    val ArrowLeft: ImageVector by lazy { strokeIcon("ArrowLeft") {
        segment(19f, 12f, 5f, 12f)
        moveTo(12f, 19f)
        lineTo(5f, 12f)
        lineTo(12f, 5f)
    } }

    val ArrowRight: ImageVector by lazy { strokeIcon("ArrowRight") {
        segment(5f, 12f, 19f, 12f)
        moveTo(12f, 5f)
        lineTo(19f, 12f)
        lineTo(12f, 19f)
    } }

    val Folder: ImageVector by lazy { strokeIcon("Folder") {
        folderOutline()
    } }

    val FolderPlus: ImageVector by lazy { strokeIcon("FolderPlus") {
        folderOutline()
        segment(12f, 11f, 12f, 17f)
        segment(9f, 14f, 15f, 14f)
    } }

    val FileText: ImageVector by lazy { strokeIcon("FileText") {
        documentOutline()
        segment(9f, 13f, 16f, 13f)
        segment(9f, 17f, 16f, 17f)
    } }

    val FilePlus: ImageVector by lazy { strokeIcon("FilePlus") {
        documentOutline()
        segment(12.5f, 12f, 12.5f, 18f)
        segment(9.5f, 15f, 15.5f, 15f)
    } }

    val Image: ImageVector by lazy { strokeIcon("Image") {
        moveTo(3f, 5f)
        lineTo(21f, 5f)
        lineTo(21f, 19f)
        lineTo(3f, 19f)
        close()
        circle(8.5f, 9.5f, 1.6f)
        moveTo(4f, 18f)
        lineTo(10f, 12f)
        lineTo(14f, 16f)
        lineTo(17f, 13f)
        lineTo(20.5f, 16.5f)
    } }

    val Search: ImageVector by lazy { strokeIcon("Search") {
        circle(11f, 11f, 6f)
        segment(15.5f, 15.5f, 20.5f, 20.5f)
    } }

    val SortLines: ImageVector by lazy { strokeIcon("SortLines") {
        segment(4f, 7f, 10f, 7f)
        segment(4f, 12f, 14f, 12f)
        segment(4f, 17f, 19f, 17f)
    } }

    val CollapseAll: ImageVector by lazy { strokeIcon("CollapseAll") {
        moveTo(7f, 10f)
        lineTo(12f, 5f)
        lineTo(17f, 10f)
        moveTo(7f, 14f)
        lineTo(12f, 19f)
        lineTo(17f, 14f)
    } }

    val PanelLeft: ImageVector by lazy { strokeIcon("PanelLeft") {
        moveTo(3f, 4.5f)
        lineTo(21f, 4.5f)
        lineTo(21f, 19.5f)
        lineTo(3f, 19.5f)
        close()
        segment(9.5f, 4.5f, 9.5f, 19.5f)
    } }

    val Sliders: ImageVector by lazy { strokeIcon("Sliders") {
        segment(4f, 21f, 4f, 14f)
        segment(4f, 10f, 4f, 3f)
        segment(12f, 21f, 12f, 12f)
        segment(12f, 8f, 12f, 3f)
        segment(20f, 21f, 20f, 16f)
        segment(20f, 12f, 20f, 3f)
        segment(1.5f, 14f, 6.5f, 14f)
        segment(9.5f, 8f, 14.5f, 8f)
        segment(17.5f, 16f, 22.5f, 16f)
    } }

    val Settings: ImageVector by lazy { strokeIcon("Settings") {
        circle(12f, 12f, 3f)
        moveTo(19.4f, 15f)
        curveTo(19.1f, 15.6f, 19.3f, 16.4f, 19.8f, 16.8f)
        lineTo(19.9f, 16.9f)
        curveTo(20.6f, 17.6f, 20.6f, 18.8f, 19.9f, 19.5f)
        curveTo(19.2f, 20.2f, 18f, 20.2f, 17.3f, 19.5f)
        lineTo(17.2f, 19.4f)
        curveTo(16.7f, 18.9f, 15.9f, 18.8f, 15.3f, 19.1f)
        curveTo(14.7f, 19.4f, 14.4f, 20f, 14.4f, 20.6f)
        lineTo(14.4f, 20.8f)
        curveTo(14.4f, 21.8f, 13.5f, 22.6f, 12.5f, 22.6f)
        curveTo(11.5f, 22.6f, 10.6f, 21.8f, 10.6f, 20.8f)
        lineTo(10.6f, 20.7f)
        curveTo(10.6f, 20f, 10.1f, 19.4f, 9.4f, 19.1f)
        curveTo(8.8f, 18.9f, 8f, 19f, 7.5f, 19.5f)
        lineTo(7.4f, 19.6f)
        curveTo(6.7f, 20.3f, 5.5f, 20.3f, 4.8f, 19.6f)
        curveTo(4.1f, 18.9f, 4.1f, 17.7f, 4.8f, 17f)
        lineTo(4.9f, 16.9f)
        curveTo(5.4f, 16.4f, 5.5f, 15.6f, 5.2f, 15f)
        curveTo(4.9f, 14.4f, 4.3f, 14.1f, 3.7f, 14.1f)
        lineTo(3.5f, 14.1f)
        curveTo(2.5f, 14.1f, 1.7f, 13.2f, 1.7f, 12.2f)
        curveTo(1.7f, 11.2f, 2.5f, 10.3f, 3.5f, 10.3f)
        lineTo(3.6f, 10.3f)
        curveTo(4.3f, 10.3f, 4.9f, 9.8f, 5.2f, 9.1f)
        curveTo(5.4f, 8.5f, 5.3f, 7.7f, 4.8f, 7.2f)
        lineTo(4.7f, 7.1f)
        curveTo(4f, 6.4f, 4f, 5.2f, 4.7f, 4.5f)
        curveTo(5.4f, 3.8f, 6.6f, 3.8f, 7.3f, 4.5f)
        lineTo(7.4f, 4.6f)
        curveTo(7.9f, 5.1f, 8.7f, 5.2f, 9.3f, 4.9f)
        curveTo(9.9f, 4.6f, 10.2f, 4f, 10.2f, 3.4f)
        lineTo(10.2f, 3.2f)
        curveTo(10.2f, 2.2f, 11.1f, 1.4f, 12.1f, 1.4f)
        curveTo(13.1f, 1.4f, 14f, 2.2f, 14f, 3.2f)
        lineTo(14f, 3.3f)
        curveTo(14f, 4f, 14.5f, 4.6f, 15.2f, 4.9f)
        curveTo(15.8f, 5.1f, 16.6f, 5f, 17.1f, 4.5f)
        lineTo(17.2f, 4.4f)
        curveTo(17.9f, 3.7f, 19.1f, 3.7f, 19.8f, 4.4f)
        curveTo(20.5f, 5.1f, 20.5f, 6.3f, 19.8f, 7f)
        lineTo(19.7f, 7.1f)
        curveTo(19.2f, 7.6f, 19.1f, 8.4f, 19.4f, 9f)
        curveTo(19.7f, 9.6f, 20.3f, 9.9f, 20.9f, 9.9f)
        lineTo(21.1f, 9.9f)
        curveTo(22.1f, 9.9f, 22.9f, 10.8f, 22.9f, 11.8f)
        curveTo(22.9f, 12.8f, 22.1f, 13.7f, 21.1f, 13.7f)
        lineTo(21f, 13.7f)
        curveTo(20.3f, 13.7f, 19.7f, 14.2f, 19.4f, 15f)
        close()
    } }

    val MoreVertical: ImageVector by lazy { strokeIcon("MoreVertical") {
        dot(12f, 5.5f)
        dot(12f, 12f)
        dot(12f, 18.5f)
    } }

    val MoreHorizontal: ImageVector by lazy {
        strokeIcon("MoreHorizontal") {
            dot(5.5f, 12f)
            dot(12f, 12f)
            dot(18.5f, 12f)
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("Calendar") {
            moveTo(4f, 5.5f)
            lineTo(20f, 5.5f)
            lineTo(20f, 20f)
            lineTo(4f, 20f)
            close()
            segment(8f, 3f, 8f, 6.5f)
            segment(16f, 3f, 16f, 6.5f)
            segment(4f, 10f, 20f, 10f)
            dot(8.5f, 14.5f)
            dot(12f, 14.5f)
            dot(15.5f, 14.5f)
        }
    }

    val Focus: ImageVector by lazy {
        strokeIcon("Focus") {
            moveTo(4f, 8.5f)
            lineTo(4f, 5.5f)
            curveTo(4f, 4.6f, 4.6f, 4f, 5.5f, 4f)
            lineTo(8.5f, 4f)
            moveTo(15.5f, 4f)
            lineTo(18.5f, 4f)
            curveTo(19.4f, 4f, 20f, 4.6f, 20f, 5.5f)
            lineTo(20f, 8.5f)
            moveTo(20f, 15.5f)
            lineTo(20f, 18.5f)
            curveTo(20f, 19.4f, 19.4f, 20f, 18.5f, 20f)
            lineTo(15.5f, 20f)
            moveTo(8.5f, 20f)
            lineTo(5.5f, 20f)
            curveTo(4.6f, 20f, 4f, 19.4f, 4f, 18.5f)
            lineTo(4f, 15.5f)
            circle(12f, 12f, 2.5f)
        }
    }

    val MaximizeFrame: ImageVector by lazy {
        strokeIcon("MaximizeFrame") {
            moveTo(4f, 9f)
            lineTo(4f, 4f)
            lineTo(9f, 4f)
            moveTo(15f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(20f, 20f)
            lineTo(15f, 20f)
            moveTo(9f, 20f)
            lineTo(4f, 20f)
            lineTo(4f, 15f)
        }
    }

    val Eye: ImageVector by lazy { strokeIcon("Eye") {
        moveTo(2.5f, 12f)
        curveTo(5.5f, 6.5f, 9f, 4.5f, 12f, 4.5f)
        curveTo(15f, 4.5f, 18.5f, 6.5f, 21.5f, 12f)
        curveTo(18.5f, 17.5f, 15f, 19.5f, 12f, 19.5f)
        curveTo(9f, 19.5f, 5.5f, 17.5f, 2.5f, 12f)
        close()
        circle(12f, 12f, 3f)
    } }

    val Pencil: ImageVector by lazy { strokeIcon("Pencil") {
        moveTo(3f, 21f)
        lineTo(4f, 16f)
        lineTo(16f, 4f)
        lineTo(20f, 8f)
        lineTo(8f, 20f)
        close()
        segment(14f, 6f, 18f, 10f)
    } }

    val Code: ImageVector by lazy { strokeIcon("Code") {
        moveTo(8f, 18f)
        lineTo(3f, 12f)
        lineTo(8f, 6f)
        moveTo(16f, 6f)
        lineTo(21f, 12f)
        lineTo(16f, 18f)
    } }

    val Trash: ImageVector by lazy { strokeIcon("Trash") {
        segment(3.5f, 6.5f, 20.5f, 6.5f)
        moveTo(8.5f, 6.5f)
        lineTo(8.5f, 4f)
        lineTo(15.5f, 4f)
        lineTo(15.5f, 6.5f)
        moveTo(5.5f, 6.5f)
        lineTo(5.5f, 20f)
        lineTo(18.5f, 20f)
        lineTo(18.5f, 6.5f)
        segment(10f, 10.5f, 10f, 16.5f)
        segment(14f, 10.5f, 14f, 16.5f)
    } }

    val Copy: ImageVector by lazy { strokeIcon("Copy") {
        moveTo(8.5f, 8.5f)
        lineTo(20f, 8.5f)
        lineTo(20f, 20f)
        lineTo(8.5f, 20f)
        close()
        moveTo(15.5f, 8.5f)
        lineTo(15.5f, 4f)
        lineTo(4f, 4f)
        lineTo(4f, 15.5f)
        lineTo(8.5f, 15.5f)
    } }

    val ExternalLink: ImageVector by lazy { strokeIcon("ExternalLink") {
        moveTo(14.5f, 3.5f)
        lineTo(20.5f, 3.5f)
        lineTo(20.5f, 9.5f)
        segment(10f, 14f, 20.5f, 3.5f)
        moveTo(18f, 13f)
        lineTo(18f, 20.5f)
        lineTo(3.5f, 20.5f)
        lineTo(3.5f, 6f)
        lineTo(11f, 6f)
    } }

    val MoveTo: ImageVector by lazy { strokeIcon("MoveTo") {
        folderOutline()
        segment(9f, 14f, 16f, 14f)
        moveTo(13f, 11f)
        lineTo(16f, 14f)
        lineTo(13f, 17f)
    } }

    val Sun: ImageVector by lazy { strokeIcon("Sun") {
        circle(12f, 12f, 4f)
        segment(12f, 2f, 12f, 4.5f)
        segment(12f, 19.5f, 12f, 22f)
        segment(2f, 12f, 4.5f, 12f)
        segment(19.5f, 12f, 22f, 12f)
        segment(5f, 5f, 6.8f, 6.8f)
        segment(17.2f, 17.2f, 19f, 19f)
        segment(19f, 5f, 17.2f, 6.8f)
        segment(6.8f, 17.2f, 5f, 19f)
    } }

    val Moon: ImageVector by lazy { strokeIcon("Moon") {
        moveTo(20f, 14.5f)
        curveTo(19f, 18.5f, 15.5f, 21f, 12f, 21f)
        curveTo(7f, 21f, 3f, 17f, 3f, 12f)
        curveTo(3f, 8f, 5.5f, 4.6f, 9.5f, 3.5f)
        curveTo(8.5f, 6f, 8.5f, 9f, 10.5f, 11.5f)
        curveTo(12.5f, 14f, 17f, 15.5f, 20f, 14.5f)
        close()
    } }

    val WindowMinimize: ImageVector by lazy { strokeIcon("WindowMinimize") {
        segment(5f, 12f, 19f, 12f)
    } }

    val WindowMaximize: ImageVector by lazy { strokeIcon("WindowMaximize") {
        moveTo(5f, 5f)
        lineTo(19f, 5f)
        lineTo(19f, 19f)
        lineTo(5f, 19f)
        close()
    } }

    val WindowRestore: ImageVector by lazy { strokeIcon("WindowRestore") {
        moveTo(4f, 8f)
        lineTo(16f, 8f)
        lineTo(16f, 20f)
        lineTo(4f, 20f)
        close()
        moveTo(8f, 8f)
        lineTo(8f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 16f)
        lineTo(16f, 16f)
    } }

    val Home: ImageVector by lazy { strokeIcon("Home") {
        moveTo(3.5f, 11f)
        lineTo(12f, 3.5f)
        lineTo(20.5f, 11f)
        moveTo(5.5f, 9.5f)
        lineTo(5.5f, 20f)
        lineTo(18.5f, 20f)
        lineTo(18.5f, 9.5f)
    } }

    val Menu: ImageVector by lazy { strokeIcon("Menu") {
        segment(4f, 6.5f, 20f, 6.5f)
        segment(4f, 12f, 20f, 12f)
        segment(4f, 17.5f, 20f, 17.5f)
    } }

    val Layers: ImageVector by lazy { strokeIcon("Layers") {
        moveTo(12f, 3.5f)
        lineTo(20.5f, 8f)
        lineTo(12f, 12.5f)
        lineTo(3.5f, 8f)
        close()
        moveTo(3.5f, 12.5f)
        lineTo(12f, 17f)
        lineTo(20.5f, 12.5f)
        moveTo(3.5f, 17f)
        lineTo(12f, 21.5f)
        lineTo(20.5f, 17f)
    } }

    val Heart: ImageVector by lazy { strokeIcon("Heart") {
        moveTo(12f, 20f)
        lineTo(4.5f, 12.6f)
        curveTo(2.6f, 10.7f, 2.6f, 7.6f, 4.5f, 5.8f)
        curveTo(6.3f, 4f, 9.2f, 4f, 11f, 5.8f)
        lineTo(12f, 6.8f)
        lineTo(13f, 5.8f)
        curveTo(14.8f, 4f, 17.7f, 4f, 19.5f, 5.8f)
        curveTo(21.4f, 7.6f, 21.4f, 10.7f, 19.5f, 12.6f)
        close()
    } }

    val HeartFilled: ImageVector by lazy { filledIcon("HeartFilled") {
        moveTo(12f, 20f)
        lineTo(4.5f, 12.6f)
        curveTo(2.6f, 10.7f, 2.6f, 7.6f, 4.5f, 5.8f)
        curveTo(6.3f, 4f, 9.2f, 4f, 11f, 5.8f)
        lineTo(12f, 6.8f)
        lineTo(13f, 5.8f)
        curveTo(14.8f, 4f, 17.7f, 4f, 19.5f, 5.8f)
        curveTo(21.4f, 7.6f, 21.4f, 10.7f, 19.5f, 12.6f)
        close()
    } }

    val Lock: ImageVector by lazy { strokeIcon("Lock") {
        moveTo(8f, 11f)
        lineTo(8f, 8f)
        curveTo(8f, 5.8f, 9.8f, 4f, 12f, 4f)
        curveTo(14.2f, 4f, 16f, 5.8f, 16f, 8f)
        lineTo(16f, 11f)
        moveTo(5f, 11f)
        lineTo(19f, 11f)
        lineTo(19f, 20f)
        lineTo(5f, 20f)
        close()
    } }

    val LockOpen: ImageVector by lazy { strokeIcon("LockOpen") {
        moveTo(8f, 11f)
        lineTo(8f, 7f)
        curveTo(8f, 4.8f, 9.8f, 3f, 12f, 3f)
        curveTo(13.9f, 3f, 15.4f, 4.1f, 16f, 5.6f)
        moveTo(5f, 11f)
        lineTo(19f, 11f)
        lineTo(19f, 20f)
        lineTo(5f, 20f)
        close()
    } }

    val Link: ImageVector by lazy { strokeIcon("Link") {
        moveTo(10.6f, 13.4f)
        curveTo(11.6f, 14.4f, 13.2f, 14.4f, 14.2f, 13.4f)
        lineTo(17.8f, 9.8f)
        curveTo(18.8f, 8.8f, 18.8f, 7.2f, 17.8f, 6.2f)
        curveTo(16.8f, 5.2f, 15.2f, 5.2f, 14.2f, 6.2f)
        lineTo(13.2f, 7.2f)
        moveTo(13.4f, 10.6f)
        curveTo(12.4f, 9.6f, 10.8f, 9.6f, 9.8f, 10.6f)
        lineTo(6.2f, 14.2f)
        curveTo(5.2f, 15.2f, 5.2f, 16.8f, 6.2f, 17.8f)
        curveTo(7.2f, 18.8f, 8.8f, 18.8f, 9.8f, 17.8f)
        lineTo(10.8f, 16.8f)
    } }

    val Columns: ImageVector by lazy { strokeIcon("Columns") {
        moveTo(4f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 20f)
        lineTo(4f, 20f)
        close()
        segment(12f, 4f, 12f, 20f)
    } }

    val Target: ImageVector by lazy { strokeIcon("Target") {
        circle(12f, 12f, 8.5f)
        circle(12f, 12f, 4f)
        dot(12f, 12f)
    } }

    val Share: ImageVector by lazy { strokeIcon("Share") {
        circle(18f, 5f, 2.5f)
        circle(6f, 12f, 2.5f)
        circle(18f, 19f, 2.5f)
        segment(8.2f, 10.8f, 15.8f, 6.2f)
        segment(8.2f, 13.2f, 15.8f, 17.8f)
    } }

    val TextFormat: ImageVector by lazy { strokeIcon("TextFormat") {
        moveTo(6f, 5f)
        lineTo(6f, 19f)
        moveTo(6f, 5f)
        lineTo(10.5f, 5f)
        curveTo(12.5f, 5f, 12.5f, 11.5f, 10.5f, 11.5f)
        lineTo(6f, 11.5f)
        moveTo(6f, 11.5f)
        lineTo(11.5f, 11.5f)
        curveTo(13.8f, 11.5f, 13.8f, 19f, 11.5f, 19f)
        lineTo(6f, 19f)
    } }

    val Mic: ImageVector by lazy { strokeIcon("Mic") {
        moveTo(9.5f, 5.5f)
        curveTo(9.5f, 3.6f, 10.6f, 2.5f, 12f, 2.5f)
        curveTo(13.4f, 2.5f, 14.5f, 3.6f, 14.5f, 5.5f)
        lineTo(14.5f, 11.5f)
        curveTo(14.5f, 13.4f, 13.4f, 14.5f, 12f, 14.5f)
        curveTo(10.6f, 14.5f, 9.5f, 13.4f, 9.5f, 11.5f)
        close()
        moveTo(6f, 11f)
        curveTo(6f, 14.9f, 8.7f, 18f, 12f, 18f)
        curveTo(15.3f, 18f, 18f, 14.9f, 18f, 11f)
        segment(12f, 18f, 12f, 21.5f)
        segment(8.5f, 21.5f, 15.5f, 21.5f)
    } }

    val Undo: ImageVector by lazy { strokeIcon("Undo") {
        moveTo(9f, 14f)
        lineTo(4f, 9f)
        lineTo(9f, 4f)
        moveTo(4f, 9f)
        lineTo(14.5f, 9f)
        curveTo(17.54f, 9f, 20f, 11.46f, 20f, 14.5f)
        curveTo(20f, 17.54f, 17.54f, 20f, 14.5f, 20f)
        lineTo(11f, 20f)
    } }

    val Redo: ImageVector by lazy { strokeIcon("Redo") {
        moveTo(15f, 14f)
        lineTo(20f, 9f)
        lineTo(15f, 4f)
        moveTo(20f, 9f)
        lineTo(9.5f, 9f)
        curveTo(6.46f, 9f, 4f, 11.46f, 4f, 14.5f)
        curveTo(4f, 17.54f, 6.46f, 20f, 9.5f, 20f)
        lineTo(13f, 20f)
    } }

    val Paperclip: ImageVector by lazy {
        strokeIcon("Paperclip") {
            moveTo(21.44f, 11.05f)
            lineTo(12.25f, 20.24f)
            curveTo(10.01f, 22.48f, 6.38f, 22.48f, 4.14f, 20.24f)
            curveTo(1.9f, 18f, 1.9f, 14.37f, 4.14f, 12.13f)
            lineTo(13.33f, 2.94f)
            curveTo(14.82f, 1.45f, 17.24f, 1.45f, 18.73f, 2.94f)
            curveTo(20.22f, 4.43f, 20.22f, 6.85f, 18.73f, 8.34f)
            lineTo(9.53f, 17.53f)
            curveTo(8.78f, 18.28f, 7.57f, 18.28f, 6.83f, 17.53f)
            curveTo(6.08f, 16.79f, 6.08f, 15.58f, 6.83f, 14.83f)
            lineTo(15.31f, 6.35f)
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("Camera") {
            moveTo(21f, 19f)
            curveTo(21f, 19.55f, 20.55f, 20f, 20f, 20f)
            lineTo(4f, 20f)
            curveTo(3.45f, 20f, 3f, 19.55f, 3f, 19f)
            lineTo(3f, 8f)
            curveTo(3f, 7.45f, 3.45f, 7f, 4f, 7f)
            lineTo(7.5f, 7f)
            lineTo(9.2f, 4.6f)
            curveTo(9.45f, 4.22f, 9.88f, 4f, 10.34f, 4f)
            lineTo(13.66f, 4f)
            curveTo(14.12f, 4f, 14.55f, 4.22f, 14.8f, 4.6f)
            lineTo(16.5f, 7f)
            lineTo(20f, 7f)
            curveTo(20.55f, 7f, 21f, 7.45f, 21f, 8f)
            close()
            circle(12f, 13.2f, 3.6f)
        }
    }

    val GripVertical: ImageVector by lazy {
        strokeIcon("GripVertical") {
            circle(9f, 5f, 1f)
            circle(9f, 12f, 1f)
            circle(9f, 19f, 1f)
            circle(15f, 5f, 1f)
            circle(15f, 12f, 1f)
            circle(15f, 19f, 1f)
        }
    }

    val GripHorizontal: ImageVector by lazy {
        strokeIcon("GripHorizontal") {
            circle(5f, 9f, 1f)
            circle(12f, 9f, 1f)
            circle(19f, 9f, 1f)
            circle(5f, 15f, 1f)
            circle(12f, 15f, 1f)
            circle(19f, 15f, 1f)
        }
    }

    val Highlighter: ImageVector by lazy {
        strokeIcon("Highlighter") {
            moveTo(9f, 11f)
            lineTo(3f, 17f)
            lineTo(3f, 21f)
            lineTo(7f, 21f)
            lineTo(13f, 15f)
            moveTo(22f, 12f)
            lineTo(17.4f, 16.6f)
            curveTo(16.6f, 17.4f, 15.4f, 17.4f, 14.6f, 16.6f)
            lineTo(7.4f, 9.4f)
            curveTo(6.6f, 8.6f, 6.6f, 7.4f, 7.4f, 6.6f)
            lineTo(12f, 2f)
        }
    }

    val Smile: ImageVector by lazy {
        strokeIcon("Smile") {
            circle(12f, 12f, 9f)
            moveTo(8.5f, 14.2f)
            curveTo(9.4f, 15.8f, 10.6f, 16.5f, 12f, 16.5f)
            curveTo(13.4f, 16.5f, 14.6f, 15.8f, 15.5f, 14.2f)
            dot(9f, 9.5f)
            dot(15f, 9.5f)
        }
    }

    val FolderOpen: ImageVector by lazy {
        strokeIcon("FolderOpen") {
            moveTo(3f, 19f)
            lineTo(3f, 6f)
            lineTo(9f, 6f)
            lineTo(11f, 9f)
            lineTo(19f, 9f)
            lineTo(19f, 12f)
            moveTo(3f, 19f)
            lineTo(5.8f, 12f)
            lineTo(21.5f, 12f)
            lineTo(18.7f, 19f)
            close()
        }
    }

    val FileDown: ImageVector by lazy {
        strokeIcon("FileDown") {
            documentOutline()
            segment(12.5f, 11.5f, 12.5f, 17.5f)
            moveTo(10f, 15f)
            lineTo(12.5f, 17.5f)
            lineTo(15f, 15f)
        }
    }

    val Bookmark: ImageVector by lazy {
        strokeIcon("Bookmark") {
            moveTo(6f, 4f)
            lineTo(18f, 4f)
            lineTo(18f, 20.5f)
            lineTo(12f, 16.5f)
            lineTo(6f, 20.5f)
            close()
        }
    }

    val Star: ImageVector by lazy {
        strokeIcon("Star") {
            moveTo(12f, 3.2f)
            lineTo(14.7f, 8.7f)
            lineTo(20.8f, 9.6f)
            lineTo(16.4f, 13.8f)
            lineTo(17.4f, 19.9f)
            lineTo(12f, 17f)
            lineTo(6.6f, 19.9f)
            lineTo(7.6f, 13.8f)
            lineTo(3.2f, 9.6f)
            lineTo(9.3f, 8.7f)
            close()
        }
    }

    val Book: ImageVector by lazy {
        strokeIcon("Book") {
            moveTo(5f, 19.5f)
            curveTo(5f, 18.1f, 6.1f, 17f, 7.5f, 17f)
            lineTo(19f, 17f)
            moveTo(7.5f, 3.5f)
            lineTo(19f, 3.5f)
            lineTo(19f, 20.5f)
            lineTo(7.5f, 20.5f)
            curveTo(6.1f, 20.5f, 5f, 19.4f, 5f, 18f)
            lineTo(5f, 6f)
            curveTo(5f, 4.6f, 6.1f, 3.5f, 7.5f, 3.5f)
            close()
        }
    }

    val Rocket: ImageVector by lazy {
        strokeIcon("Rocket") {
            moveTo(12f, 15f)
            lineTo(9f, 12f)
            curveTo(11f, 7.5f, 15.2f, 4.2f, 20.2f, 3.8f)
            curveTo(19.8f, 8.8f, 16.5f, 13f, 12f, 15f)
            close()
            moveTo(9f, 12f)
            lineTo(5.5f, 12.5f)
            lineTo(4f, 15.5f)
            lineTo(7f, 16f)
            moveTo(12f, 15f)
            lineTo(11.5f, 18.5f)
            lineTo(8.5f, 20f)
            lineTo(8f, 17f)
            moveTo(5f, 19f)
            curveTo(5f, 17.6f, 6f, 16.5f, 7.5f, 16.5f)
            circle(15f, 9f, 1.1f)
        }
    }

    val Tag: ImageVector by lazy {
        strokeIcon("Tag") {
            moveTo(11.6f, 3.5f)
            lineTo(4.5f, 3.5f)
            lineTo(4.5f, 10.6f)
            lineTo(12.9f, 19f)
            curveTo(13.7f, 19.8f, 15f, 19.8f, 15.8f, 19f)
            lineTo(19f, 15.8f)
            curveTo(19.8f, 15f, 19.8f, 13.7f, 19f, 12.9f)
            close()
            dot(8.2f, 7.2f)
        }
    }

    val Inbox: ImageVector by lazy {
        strokeIcon("Inbox") {
            moveTo(3.5f, 13f)
            lineTo(6.2f, 5.5f)
            lineTo(17.8f, 5.5f)
            lineTo(20.5f, 13f)
            lineTo(20.5f, 19f)
            lineTo(3.5f, 19f)
            close()
            moveTo(3.5f, 13f)
            lineTo(8.5f, 13f)
            lineTo(10f, 15.5f)
            lineTo(14f, 15.5f)
            lineTo(15.5f, 13f)
            lineTo(20.5f, 13f)
        }
    }

    val Archive: ImageVector by lazy {
        strokeIcon("Archive") {
            moveTo(3f, 4.5f)
            lineTo(21f, 4.5f)
            lineTo(21f, 8.5f)
            lineTo(3f, 8.5f)
            close()
            moveTo(4.5f, 8.5f)
            lineTo(4.5f, 19.5f)
            lineTo(19.5f, 19.5f)
            lineTo(19.5f, 8.5f)
            segment(10f, 12.5f, 14f, 12.5f)
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            circle(12f, 12f, 9f)
            segment(3f, 12f, 21f, 12f)
            moveTo(12f, 3f)
            curveTo(14.5f, 5.5f, 15.8f, 8.6f, 15.8f, 12f)
            curveTo(15.8f, 15.4f, 14.5f, 18.5f, 12f, 21f)
            curveTo(9.5f, 18.5f, 8.2f, 15.4f, 8.2f, 12f)
            curveTo(8.2f, 8.6f, 9.5f, 5.5f, 12f, 3f)
            close()
        }
    }

    val Lightbulb: ImageVector by lazy {
        strokeIcon("Lightbulb") {
            moveTo(9f, 14.5f)
            curveTo(7.4f, 13.4f, 6.5f, 11.6f, 6.5f, 9.5f)
            curveTo(6.5f, 6.4f, 9f, 4f, 12f, 4f)
            curveTo(15f, 4f, 17.5f, 6.4f, 17.5f, 9.5f)
            curveTo(17.5f, 11.6f, 16.6f, 13.4f, 15f, 14.5f)
            lineTo(14.5f, 17f)
            lineTo(9.5f, 17f)
            close()
            segment(9.5f, 20f, 14.5f, 20f)
        }
    }

    val Music: ImageVector by lazy {
        strokeIcon("Music") {
            moveTo(9f, 17.5f)
            lineTo(9f, 5.5f)
            lineTo(19f, 4f)
            lineTo(19f, 15.5f)
            circle(7f, 17.5f, 2.3f)
            circle(17f, 15.5f, 2.3f)
        }
    }

    val Terminal: ImageVector by lazy {
        strokeIcon("Terminal") {
            moveTo(4.5f, 17f)
            lineTo(10f, 11.5f)
            lineTo(4.5f, 6f)
            segment(12f, 18f, 19.5f, 18f)
        }
    }

    val Sparkles: ImageVector by lazy {
        strokeIcon("Sparkles") {
            moveTo(10.5f, 3.5f)
            lineTo(12f, 8.5f)
            lineTo(17f, 10f)
            lineTo(12f, 11.5f)
            lineTo(10.5f, 16.5f)
            lineTo(9f, 11.5f)
            lineTo(4f, 10f)
            lineTo(9f, 8.5f)
            close()
            segment(18f, 14.5f, 18f, 20.5f)
            segment(15f, 17.5f, 21f, 17.5f)
        }
    }

    val Table: ImageVector by lazy {
        strokeIcon("Table") {
            moveTo(3.5f, 4.5f)
            lineTo(20.5f, 4.5f)
            lineTo(20.5f, 19.5f)
            lineTo(3.5f, 19.5f)
            close()
            segment(3.5f, 9.5f, 20.5f, 9.5f)
            segment(3.5f, 14.5f, 20.5f, 14.5f)
            segment(10f, 4.5f, 10f, 19.5f)
        }
    }

    val VerseMark: ImageVector by lazy {
        strokeIcon("VerseMark") {
            moveTo(5.5f, 3.5f)
            lineTo(14.5f, 3.5f)
            lineTo(18.5f, 7.5f)
            lineTo(18.5f, 20.5f)
            lineTo(5.5f, 20.5f)
            close()
            moveTo(14.5f, 3.5f)
            lineTo(14.5f, 7.5f)
            lineTo(18.5f, 7.5f)
            moveTo(8.5f, 10.5f)
            lineTo(12f, 16.5f)
            lineTo(15.5f, 10.5f)
        }
    }

    val ListBullet: ImageVector by lazy {
        strokeIcon("ListBullet") {
            dot(4.5f, 6.5f)
            dot(4.5f, 12f)
            dot(4.5f, 17.5f)
            segment(8.5f, 6.5f, 20f, 6.5f)
            segment(8.5f, 12f, 20f, 12f)
            segment(8.5f, 17.5f, 20f, 17.5f)
        }
    }

    val ListOrdered: ImageVector by lazy {
        strokeIcon("ListOrdered") {
            moveTo(4f, 6f)
            lineTo(5.5f, 4.5f)
            lineTo(5.5f, 9f)
            segment(4f, 9f, 7f, 9f)
            moveTo(4f, 15.2f)
            curveTo(4f, 14.2f, 6.8f, 14.2f, 6.8f, 15.5f)
            curveTo(6.8f, 16.6f, 4f, 17.5f, 4f, 19f)
            lineTo(7f, 19f)
            segment(10f, 6.5f, 20f, 6.5f)
            segment(10f, 12f, 20f, 12f)
            segment(10f, 17.5f, 20f, 17.5f)
        }
    }

    val Heading: ImageVector by lazy {
        strokeIcon("Heading") {
            segment(6f, 5f, 6f, 19f)
            segment(18f, 5f, 18f, 19f)
            segment(6f, 12f, 18f, 12f)
        }
    }

    val Quote: ImageVector by lazy {
        strokeIcon("Quote") {
            segment(4.5f, 5.5f, 4.5f, 18.5f)
            segment(9.5f, 8f, 19.5f, 8f)
            segment(9.5f, 12f, 17.5f, 12f)
            segment(9.5f, 16f, 15.5f, 16f)
        }
    }

    val IndentIncrease: ImageVector by lazy {
        strokeIcon("IndentIncrease") {
            segment(3.5f, 5.5f, 20.5f, 5.5f)
            segment(10.5f, 10f, 20.5f, 10f)
            segment(10.5f, 14f, 20.5f, 14f)
            segment(3.5f, 18.5f, 20.5f, 18.5f)
            moveTo(3.5f, 9.5f)
            lineTo(6.5f, 12f)
            lineTo(3.5f, 14.5f)
        }
    }

    val IndentDecrease: ImageVector by lazy {
        strokeIcon("IndentDecrease") {
            segment(3.5f, 5.5f, 20.5f, 5.5f)
            segment(10.5f, 10f, 20.5f, 10f)
            segment(10.5f, 14f, 20.5f, 14f)
            segment(3.5f, 18.5f, 20.5f, 18.5f)
            moveTo(6.5f, 9.5f)
            lineTo(3.5f, 12f)
            lineTo(6.5f, 14.5f)
        }
    }

    val KeyboardHide: ImageVector by lazy {
        strokeIcon("KeyboardHide") {
            moveTo(3f, 5.5f)
            lineTo(21f, 5.5f)
            lineTo(21f, 14.5f)
            lineTo(3f, 14.5f)
            close()
            dot(6.5f, 8.5f)
            dot(10f, 8.5f)
            dot(14f, 8.5f)
            dot(17.5f, 8.5f)
            segment(7.5f, 11.8f, 16.5f, 11.8f)
            moveTo(9f, 17.5f)
            lineTo(12f, 20.5f)
            lineTo(15f, 17.5f)
        }
    }

    val FilesCopy: ImageVector by lazy {
        strokeIcon("FilesCopy") {
            moveTo(15f, 3.5f)
            lineTo(8f, 3.5f)
            lineTo(8f, 16.5f)
            lineTo(18f, 16.5f)
            lineTo(18f, 6.5f)
            close()
            moveTo(5.5f, 7.5f)
            lineTo(5.5f, 20.5f)
            lineTo(15f, 20.5f)
        }
    }

    val Bold: ImageVector by lazy {
        strokeIcon("Bold") {
            moveTo(6f, 4f)
            lineTo(14f, 4f)
            curveTo(16.21f, 4f, 18f, 5.79f, 18f, 8f)
            curveTo(18f, 10.21f, 16.21f, 12f, 14f, 12f)
            lineTo(6f, 12f)
            close()
            moveTo(6f, 12f)
            lineTo(15f, 12f)
            curveTo(17.21f, 12f, 19f, 13.79f, 19f, 16f)
            curveTo(19f, 18.21f, 17.21f, 20f, 15f, 20f)
            lineTo(6f, 20f)
            close()
        }
    }

    val Italic: ImageVector by lazy {
        strokeIcon("Italic") {
            segment(19f, 4f, 10f, 4f)
            segment(14f, 20f, 5f, 20f)
            segment(15f, 4f, 9f, 20f)
        }
    }

    val Strikethrough: ImageVector by lazy {
        strokeIcon("Strikethrough") {
            moveTo(16f, 4f)
            lineTo(11f, 4f)
            curveTo(8.5f, 4f, 7f, 5.4f, 7f, 7.5f)
            curveTo(7f, 9f, 8f, 10.2f, 9.8f, 10.8f)
            moveTo(8f, 20f)
            lineTo(13f, 20f)
            curveTo(15.5f, 20f, 17f, 18.6f, 17f, 16.5f)
            curveTo(17f, 14.9f, 16f, 13.8f, 14.1f, 13.1f)
            segment(4f, 12f, 20f, 12f)
        }
    }

    val AlignLeft: ImageVector by lazy {
        strokeIcon("AlignLeft") {
            segment(3f, 6f, 21f, 6f)
            segment(3f, 12f, 15f, 12f)
            segment(3f, 18f, 17f, 18f)
        }
    }

    val AlignCenter: ImageVector by lazy {
        strokeIcon("AlignCenter") {
            segment(3f, 6f, 21f, 6f)
            segment(6f, 12f, 18f, 12f)
            segment(4f, 18f, 20f, 18f)
        }
    }

    val AlignRight: ImageVector by lazy {
        strokeIcon("AlignRight") {
            segment(3f, 6f, 21f, 6f)
            segment(9f, 12f, 21f, 12f)
            segment(7f, 18f, 21f, 18f)
        }
    }

    val AlignJustify: ImageVector by lazy {
        strokeIcon("AlignJustify") {
            segment(3f, 6f, 21f, 6f)
            segment(3f, 12f, 21f, 12f)
            segment(3f, 18f, 21f, 18f)
        }
    }

    val Presentation: ImageVector by lazy {
        strokeIcon("Presentation") {
            segment(2f, 3f, 22f, 3f)
            moveTo(21f, 3f)
            lineTo(21f, 14f)
            curveTo(21f, 15.1f, 20.1f, 16f, 19f, 16f)
            lineTo(5f, 16f)
            curveTo(3.9f, 16f, 3f, 15.1f, 3f, 14f)
            lineTo(3f, 3f)
            moveTo(7f, 21f)
            lineTo(12f, 16f)
            lineTo(17f, 21f)
        }
    }

    val LayoutGrid: ImageVector by lazy {
        strokeIcon("LayoutGrid") {
            roundedSquare(3f, 3f, 7f, 1f)
            roundedSquare(14f, 3f, 7f, 1f)
            roundedSquare(14f, 14f, 7f, 1f)
            roundedSquare(3f, 14f, 7f, 1f)
        }
    }

    val Timer: ImageVector by lazy {
        strokeIcon("Timer") {
            segment(10f, 2f, 14f, 2f)
            segment(12f, 14f, 15f, 11f)
            circle(12f, 14f, 8f)
        }
    }

    val MinimizeFrame: ImageVector by lazy {
        strokeIcon("MinimizeFrame") {
            moveTo(9f, 4f)
            lineTo(9f, 9f)
            lineTo(4f, 9f)
            moveTo(15f, 4f)
            lineTo(15f, 9f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(15f, 15f)
            lineTo(15f, 20f)
            moveTo(9f, 20f)
            lineTo(9f, 15f)
            lineTo(4f, 15f)
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            moveTo(9.9f, 4.7f)
            curveTo(10.6f, 4.55f, 11.3f, 4.5f, 12f, 4.5f)
            curveTo(15f, 4.5f, 18.5f, 6.5f, 21.5f, 12f)
            curveTo(20.6f, 13.7f, 19.6f, 15.1f, 18.5f, 16.2f)
            moveTo(14.1f, 19.2f)
            curveTo(13.4f, 19.4f, 12.7f, 19.5f, 12f, 19.5f)
            curveTo(9f, 19.5f, 5.5f, 17.5f, 2.5f, 12f)
            curveTo(3.5f, 10.1f, 4.7f, 8.5f, 6f, 7.3f)
            moveTo(9.9f, 9.9f)
            curveTo(9.35f, 10.45f, 9f, 11.2f, 9f, 12f)
            curveTo(9f, 13.66f, 10.34f, 15f, 12f, 15f)
            curveTo(12.8f, 15f, 13.55f, 14.65f, 14.1f, 14.1f)
            segment(3f, 3f, 21f, 21f)
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            moveTo(6f, 4f)
            lineTo(20f, 12f)
            lineTo(6f, 20f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            moveTo(7f, 4f)
            lineTo(9f, 4f)
            curveTo(9.55f, 4f, 10f, 4.45f, 10f, 5f)
            lineTo(10f, 19f)
            curveTo(10f, 19.55f, 9.55f, 20f, 9f, 20f)
            lineTo(7f, 20f)
            curveTo(6.45f, 20f, 6f, 19.55f, 6f, 19f)
            lineTo(6f, 5f)
            curveTo(6f, 4.45f, 6.45f, 4f, 7f, 4f)
            close()
            moveTo(15f, 4f)
            lineTo(17f, 4f)
            curveTo(17.55f, 4f, 18f, 4.45f, 18f, 5f)
            lineTo(18f, 19f)
            curveTo(18f, 19.55f, 17.55f, 20f, 17f, 20f)
            lineTo(15f, 20f)
            curveTo(14.45f, 20f, 14f, 19.55f, 14f, 19f)
            lineTo(14f, 5f)
            curveTo(14f, 4.45f, 14.45f, 4f, 15f, 4f)
            close()
        }
    }

    val RotateCcw: ImageVector by lazy {
        strokeIcon("RotateCcw") {
            moveTo(3f, 12f)
            curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
            curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
            curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f)
            curveTo(9.48f, 3f, 7.1f, 4.02f, 5.26f, 5.74f)
            lineTo(3f, 8f)
            moveTo(3f, 3f)
            lineTo(3f, 8f)
            lineTo(8f, 8f)
        }
    }

    val RotateCw: ImageVector by lazy {
        strokeIcon("RotateCw") {
            moveTo(21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            curveTo(14.52f, 3f, 16.9f, 4.02f, 18.74f, 5.74f)
            lineTo(21f, 8f)
            moveTo(21f, 3f)
            lineTo(21f, 8f)
            lineTo(16f, 8f)
        }
    }

    val Volume2: ImageVector by lazy {
        strokeIcon("Volume2") {
            moveTo(11f, 5f)
            lineTo(6f, 9f)
            lineTo(2f, 9f)
            lineTo(2f, 15f)
            lineTo(6f, 15f)
            lineTo(11f, 19f)
            close()
            moveTo(15.54f, 8.46f)
            curveTo(17.49f, 10.41f, 17.49f, 13.59f, 15.54f, 15.54f)
            moveTo(19.07f, 4.93f)
            curveTo(22.97f, 8.83f, 22.97f, 15.17f, 19.07f, 19.07f)
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            moveTo(21f, 15f)
            verticalLineTo(19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            horizontalLineTo(5f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            verticalLineTo(15f)
            moveTo(7f, 10f)
            lineTo(12f, 15f)
            lineTo(17f, 10f)
            moveTo(12f, 15f)
            verticalLineTo(3f)
        }
    }
}
