package com.github.adibfara.verse.core.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.awt.event.MouseWheelEvent
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

private const val ScrollConfigOwnerClassName =
    "androidx.compose.foundation.gestures.DesktopScrollable_desktopKt"
private const val ScrollConfigClassName =
    "androidx.compose.foundation.gestures.ScrollConfig"
private const val WindowsWheelScrollLinesPerNotch = 3f
private val WindowsWheelNotch = 100.dp
private const val SmoothScrollingProperty = "compose.scrolling.smooth.enabled"

@Composable
actual fun PlatformScrollBehavior(content: @Composable () -> Unit) {
    val local = remember { localScrollConfigLocalOrNull() }
    val config = remember(local) {
        if (isWindowsHost()) local?.let { createWindowsScrollConfig() } else null
    }
    if (local == null || config == null) {
        content()
        return
    }
    CompositionLocalProvider(local provides config) {
        content()
    }
}

internal fun localScrollConfigLocalOrNull(): ProvidableCompositionLocal<Any?>? = runCatching {
    val ownerClass = Class.forName(ScrollConfigOwnerClassName)
    val getter = ownerClass.getMethod("getLocalScrollConfig")
    @Suppress("UNCHECKED_CAST")
    getter.invoke(null) as ProvidableCompositionLocal<Any?>
}.getOrNull()

internal fun createWindowsScrollConfig(): Any? = runCatching {
    val scrollConfigClass = Class.forName(ScrollConfigClassName)
    Proxy.newProxyInstance(
        scrollConfigClass.classLoader,
        arrayOf(scrollConfigClass),
        WindowsScrollConfigHandler(),
    )
}.getOrNull()

internal fun windowsMouseWheelScroll(
    type: PointerEventType,
    totalScrollDelta: Offset,
    totalPanGestureOffset: Offset,
    bounds: IntSize,
    scrollAmount: Float,
    scrollByPage: Boolean,
    pixelsPerLine: Float,
): Offset {
    if (type == PointerEventType.PanMove) return totalPanGestureOffset
    val x = if (scrollByPage) {
        totalScrollDelta.x * bounds.width * -scrollAmount
    } else {
        totalScrollDelta.x * pixelsPerLine * -scrollAmount
    }
    val y = if (scrollByPage) {
        totalScrollDelta.y * bounds.height * -scrollAmount
    } else {
        totalScrollDelta.y * pixelsPerLine * -scrollAmount
    }
    return Offset(x, y)
}

private class WindowsScrollConfigHandler : InvocationHandler {
    override fun invoke(proxy: Any?, method: Method?, args: Array<out Any?>?): Any? {
        val methodName = method?.name ?: return null
        return when {
            methodName.startsWith("calculateMouseWheelScroll") -> calculateFromInvocation(args)
            methodName == "isSmoothScrollingEnabled" ->
                System.getProperty(SmoothScrollingProperty) != "false"
            methodName == "isPreciseWheelScroll" -> false
            methodName == "toString" -> "VerseWindowsScrollConfig"
            methodName == "hashCode" -> System.identityHashCode(proxy)
            methodName == "equals" -> proxy === args?.getOrNull(0)
            else -> null
        }
    }
}

private fun calculateFromInvocation(args: Array<out Any?>?): Long {
    val parameters = args ?: return 0L
    val density = parameters.getOrNull(0) as? Density ?: return 0L
    val event = parameters.getOrNull(1) as? PointerEvent ?: return 0L
    val packedBounds = parameters.getOrNull(2) as? Long ?: return 0L
    return calculateWindowsMouseWheelScroll(
        density = density,
        event = event,
        bounds = intSizeFromPacked(packedBounds),
    ).packedValue
}

private fun calculateWindowsMouseWheelScroll(
    density: Density,
    event: PointerEvent,
    bounds: IntSize,
): Offset {
    val awtWheelEvent = event.awtEventOrNull as? MouseWheelEvent
    val scrollAmount = awtWheelEvent?.scrollAmount?.toFloat() ?: 1f
    val scrollByPage = awtWheelEvent?.scrollType == MouseWheelEvent.WHEEL_BLOCK_SCROLL
    val totalScrollDelta = event.changes.fold(Offset.Zero) { acc, change ->
        Offset(
            x = acc.x + change.scrollDelta.x,
            y = acc.y + change.scrollDelta.y,
        )
    }
    val totalPanGestureOffset = event.changes.fold(Offset.Zero) { acc, change ->
        Offset(
            x = acc.x - change.panOffset.x,
            y = acc.y - change.panOffset.y,
        )
    }
    val pixelsPerLine = with(density) { WindowsWheelNotch.toPx() } / WindowsWheelScrollLinesPerNotch
    return windowsMouseWheelScroll(
        type = event.type,
        totalScrollDelta = totalScrollDelta,
        totalPanGestureOffset = totalPanGestureOffset,
        bounds = bounds,
        scrollAmount = scrollAmount,
        scrollByPage = scrollByPage,
        pixelsPerLine = pixelsPerLine,
    )
}

private fun intSizeFromPacked(packed: Long): IntSize =
    IntSize(
        width = (packed ushr 32).toInt(),
        height = packed.toInt(),
    )

private fun isWindowsHost(): Boolean =
    System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")
