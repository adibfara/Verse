package com.github.adibfara.verse

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.awt.Window
import java.util.concurrent.ConcurrentHashMap

private const val NsWindowBelow = -1L
private const val NsGlassEffectViewStyleRegular = 0L
private const val NsVisualEffectMaterialSidebar = 7L
private const val NsVisualEffectBlendingModeBehindWindow = 0L
private const val NsVisualEffectStateActive = 1L
private const val ObjcBoolTrue: Byte = 1
private const val ObjcBoolFalse: Byte = 0

private interface ObjCRuntime : Library {
    fun objc_getClass(name: String): Pointer?
    fun sel_registerName(name: String): Pointer
    fun objc_msgSend(receiver: Pointer, selector: Pointer): Pointer?
    fun objc_msgSend(receiver: Pointer, selector: Pointer, arg1: Pointer?): Pointer?
    fun objc_msgSend(receiver: Pointer, selector: Pointer, arg1: Long): Pointer?
    fun objc_msgSend(receiver: Pointer, selector: Pointer, arg1: Byte): Pointer?
    fun objc_msgSend(receiver: Pointer, selector: Pointer, arg1: Double): Pointer?
    fun objc_msgSend(receiver: Pointer, selector: Pointer, arg1: String): Pointer?
    fun objc_msgSend(
        receiver: Pointer,
        selector: Pointer,
        arg1: Double,
        arg2: Double,
        arg3: Double,
        arg4: Double,
    ): Pointer?
    fun objc_msgSend(
        receiver: Pointer,
        selector: Pointer,
        arg1: Pointer?,
        arg2: Long,
        arg3: Pointer?,
    ): Pointer?
}

private interface DispatchLibrary : Library {
    interface DispatchFunction : Callback {
        fun invoke(context: Pointer?)
    }

    fun dispatch_async_f(queue: Pointer, context: Pointer?, work: DispatchFunction)
}

private data class AttachedBackdrop(
    val view: Pointer,
    val isNativeGlass: Boolean,
)

private object MacLiquidGlassBridge {

    private val objc: ObjCRuntime? by lazy {
        if (!isMacOs()) null else runCatching { Native.load("objc", ObjCRuntime::class.java) }.getOrNull()
    }

    private val dispatch: DispatchLibrary? by lazy {
        if (!isMacOs()) null else runCatching { Native.load("System", DispatchLibrary::class.java) }.getOrNull()
    }

    private val mainQueue: Pointer? by lazy {
        if (!isMacOs()) return@lazy null
        runCatching {
            NativeLibrary.getInstance("System").getGlobalVariableAddress("_dispatch_main_q")
        }.getOrNull() ?: runCatching {
            NativeLibrary.getProcess().getGlobalVariableAddress("_dispatch_main_q")
        }.getOrNull()
    }

    private val attachedBackdrops = ConcurrentHashMap<Long, AttachedBackdrop>()
    private val pendingCallbacks = ConcurrentHashMap.newKeySet<DispatchLibrary.DispatchFunction>()
    private val selectorCache = ConcurrentHashMap<String, Pointer>()

    fun apply(awtWindow: Window, enabled: Boolean, isDarkTheme: Boolean, cornerRadius: Double, tintArgb: Int) {
        if (!isMacOs()) return
        val title = awtWindow.titleForMatch() ?: return
        dispatchOnMainQueue {
            runCatching {
                val nsWindow = findNsWindow(title) ?: return@runCatching
                if (enabled) {
                    enableOnMainThread(nsWindow, isDarkTheme, cornerRadius, tintArgb)
                } else {
                    disableOnMainThread(nsWindow)
                }
            }
        }
    }

    fun remove(awtWindow: Window) {
        if (!isMacOs()) return
        val title = awtWindow.titleForMatch() ?: return
        dispatchOnMainQueue {
            runCatching {
                val nsWindow = findNsWindow(title) ?: return@runCatching
                disableOnMainThread(nsWindow)
            }
        }
    }

    private fun dispatchOnMainQueue(block: () -> Unit) {
        val lib = dispatch ?: return
        val queue = mainQueue ?: return
        lateinit var callback: DispatchLibrary.DispatchFunction
        callback = object : DispatchLibrary.DispatchFunction {
            override fun invoke(context: Pointer?) {
                try {
                    block()
                } finally {
                    pendingCallbacks.remove(callback)
                }
            }
        }
        pendingCallbacks.add(callback)
        runCatching {
            lib.dispatch_async_f(queue, null, callback)
        }.onFailure {
            pendingCallbacks.remove(callback)
        }
    }

    private fun enableOnMainThread(
        nsWindow: Pointer,
        isDarkTheme: Boolean,
        cornerRadius: Double,
        tintArgb: Int,
    ) {
        val runtime = objc ?: return
        val windowKey = Pointer.nativeValue(nsWindow)

        runtime.objc_msgSend(nsWindow, sel(runtime, "setOpaque:"), ObjcBoolFalse)
        val nsColorClass = runtime.objc_getClass("NSColor")
        if (nsColorClass != null) {
            val clearColor = runtime.objc_msgSend(nsColorClass, sel(runtime, "clearColor"))
            runtime.objc_msgSend(nsWindow, sel(runtime, "setBackgroundColor:"), clearColor)
        }
        runtime.objc_msgSend(nsWindow, sel(runtime, "setHasShadow:"), ObjcBoolTrue)
        applyAppearance(runtime, nsWindow, isDarkTheme)

        val existing = attachedBackdrops[windowKey]
        if (existing != null) {
            updateBackdropGeometry(runtime, existing, cornerRadius, tintArgb)
            runtime.objc_msgSend(nsWindow, sel(runtime, "invalidateShadow"))
            return
        }

        val contentView = runtime.objc_msgSend(nsWindow, sel(runtime, "contentView")) ?: return
        val backdrop = createBackdropView(runtime, cornerRadius, tintArgb) ?: return

        runtime.objc_msgSend(backdrop.view, sel(runtime, "setTranslatesAutoresizingMaskIntoConstraints:"), ObjcBoolFalse)
        val superview = runtime.objc_msgSend(contentView, sel(runtime, "superview"))
        val host = superview ?: contentView
        val relativeTo = if (superview != null) contentView else null
        runtime.objc_msgSend(
            host,
            sel(runtime, "addSubview:positioned:relativeTo:"),
            backdrop.view,
            NsWindowBelow,
            relativeTo,
        )
        pinEdges(runtime, backdrop.view, contentView)
        attachedBackdrops[windowKey] = backdrop
        runtime.objc_msgSend(nsWindow, sel(runtime, "invalidateShadow"))
    }

    private fun disableOnMainThread(nsWindow: Pointer) {
        val runtime = objc ?: return
        val windowKey = Pointer.nativeValue(nsWindow)
        val existing = attachedBackdrops.remove(windowKey)
        if (existing != null) {
            runtime.objc_msgSend(existing.view, sel(runtime, "removeFromSuperview"))
            runtime.objc_msgSend(existing.view, sel(runtime, "release"))
        }
        runtime.objc_msgSend(nsWindow, sel(runtime, "setAppearance:"), null)
        runtime.objc_msgSend(nsWindow, sel(runtime, "invalidateShadow"))
    }

    private fun createBackdropView(
        runtime: ObjCRuntime,
        cornerRadius: Double,
        tintArgb: Int,
    ): AttachedBackdrop? {
        val glassClass = runtime.objc_getClass("NSGlassEffectView")
        if (glassClass != null) {
            val allocated = runtime.objc_msgSend(glassClass, sel(runtime, "alloc"))
            val view = allocated?.let { runtime.objc_msgSend(it, sel(runtime, "init")) }
            if (view != null) {
                if (respondsTo(runtime, view, "setStyle:")) {
                    runtime.objc_msgSend(view, sel(runtime, "setStyle:"), NsGlassEffectViewStyleRegular)
                }
                if (respondsTo(runtime, view, "setCornerRadius:")) {
                    runtime.objc_msgSend(view, sel(runtime, "setCornerRadius:"), cornerRadius)
                }
                applyGlassTintColor(runtime, view, tintArgb)
                return AttachedBackdrop(view = view, isNativeGlass = true)
            }
        }

        val visualClass = runtime.objc_getClass("NSVisualEffectView") ?: return null
        val allocated = runtime.objc_msgSend(visualClass, sel(runtime, "alloc")) ?: return null
        val view = runtime.objc_msgSend(allocated, sel(runtime, "init")) ?: return null
        runtime.objc_msgSend(view, sel(runtime, "setMaterial:"), NsVisualEffectMaterialSidebar)
        runtime.objc_msgSend(view, sel(runtime, "setBlendingMode:"), NsVisualEffectBlendingModeBehindWindow)
        runtime.objc_msgSend(view, sel(runtime, "setState:"), NsVisualEffectStateActive)
        runtime.objc_msgSend(view, sel(runtime, "setWantsLayer:"), ObjcBoolTrue)
        val layer = runtime.objc_msgSend(view, sel(runtime, "layer"))
        if (layer != null) {
            runtime.objc_msgSend(layer, sel(runtime, "setCornerRadius:"), cornerRadius)
            runtime.objc_msgSend(layer, sel(runtime, "setMasksToBounds:"), ObjcBoolTrue)
        }
        return AttachedBackdrop(view = view, isNativeGlass = false)
    }

    private fun updateBackdropGeometry(
        runtime: ObjCRuntime,
        backdrop: AttachedBackdrop,
        cornerRadius: Double,
        tintArgb: Int,
    ) {
        if (backdrop.isNativeGlass) {
            if (respondsTo(runtime, backdrop.view, "setCornerRadius:")) {
                runtime.objc_msgSend(backdrop.view, sel(runtime, "setCornerRadius:"), cornerRadius)
            }
            applyGlassTintColor(runtime, backdrop.view, tintArgb)
        } else {
            val layer = runtime.objc_msgSend(backdrop.view, sel(runtime, "layer"))
            if (layer != null) {
                runtime.objc_msgSend(layer, sel(runtime, "setCornerRadius:"), cornerRadius)
            }
        }
    }

    private fun applyGlassTintColor(runtime: ObjCRuntime, view: Pointer, tintArgb: Int) {
        if (!respondsTo(runtime, view, "setTintColor:")) return
        val nsColorClass = runtime.objc_getClass("NSColor") ?: return
        val red = ((tintArgb ushr 16) and 0xFF) / 255.0
        val green = ((tintArgb ushr 8) and 0xFF) / 255.0
        val blue = (tintArgb and 0xFF) / 255.0
        val nsColor = runtime.objc_msgSend(
            nsColorClass,
            sel(runtime, "colorWithSRGBRed:green:blue:alpha:"),
            red,
            green,
            blue,
            0.22,
        ) ?: return
        runtime.objc_msgSend(view, sel(runtime, "setTintColor:"), nsColor)
    }

    private fun applyAppearance(runtime: ObjCRuntime, nsWindow: Pointer, isDarkTheme: Boolean) {
        val appearanceClass = runtime.objc_getClass("NSAppearance") ?: return
        val name = nsString(runtime, if (isDarkTheme) "NSAppearanceNameDarkAqua" else "NSAppearanceNameAqua")
            ?: return
        val appearance = runtime.objc_msgSend(appearanceClass, sel(runtime, "appearanceNamed:"), name)
        runtime.objc_msgSend(nsWindow, sel(runtime, "setAppearance:"), appearance)
    }

    private fun pinEdges(runtime: ObjCRuntime, view: Pointer, target: Pointer) {
        val anchors = listOf("leadingAnchor", "trailingAnchor", "topAnchor", "bottomAnchor")
        val equalSel = sel(runtime, "constraintEqualToAnchor:")
        val activeSel = sel(runtime, "setActive:")
        for (anchor in anchors) {
            val anchorSel = sel(runtime, anchor)
            val viewAnchor = runtime.objc_msgSend(view, anchorSel) ?: continue
            val targetAnchor = runtime.objc_msgSend(target, anchorSel) ?: continue
            val constraint = runtime.objc_msgSend(viewAnchor, equalSel, targetAnchor) ?: continue
            runtime.objc_msgSend(constraint, activeSel, ObjcBoolTrue)
        }
    }

    private fun findNsWindow(expectedTitle: String): Pointer? {
        val runtime = objc ?: return null
        val nsAppClass = runtime.objc_getClass("NSApplication") ?: return null
        val app = runtime.objc_msgSend(nsAppClass, sel(runtime, "sharedApplication")) ?: return null
        val windows = runtime.objc_msgSend(app, sel(runtime, "windows")) ?: return null
        val count = Pointer.nativeValue(runtime.objc_msgSend(windows, sel(runtime, "count")))
        if (count <= 0L) return null

        val objectAtIndexSel = sel(runtime, "objectAtIndex:")
        val titleSel = sel(runtime, "title")
        val utf8Sel = sel(runtime, "UTF8String")
        val contentViewSel = sel(runtime, "contentView")
        val isVisibleSel = sel(runtime, "isVisible")

        var fallbackMatch: Pointer? = null
        for (index in 0L until count) {
            val candidate = runtime.objc_msgSend(windows, objectAtIndexSel, index) ?: continue
            val titleObj = runtime.objc_msgSend(candidate, titleSel) ?: continue
            val cStr = runtime.objc_msgSend(titleObj, utf8Sel) ?: continue
            val title = runCatching { cStr.getString(0, "UTF-8") }.getOrNull() ?: continue
            if (title != expectedTitle) continue
            runtime.objc_msgSend(candidate, contentViewSel) ?: continue
            val visible = (Pointer.nativeValue(runtime.objc_msgSend(candidate, isVisibleSel)) and 0xFFL) != 0L
            if (visible) return candidate
            if (fallbackMatch == null) fallbackMatch = candidate
        }
        return fallbackMatch
    }

    private fun nsString(runtime: ObjCRuntime, text: String): Pointer? {
        val nsStringClass = runtime.objc_getClass("NSString") ?: return null
        return runtime.objc_msgSend(nsStringClass, sel(runtime, "stringWithUTF8String:"), text)
    }

    private fun respondsTo(runtime: ObjCRuntime, target: Pointer, selectorName: String): Boolean {
        val result = runtime.objc_msgSend(target, sel(runtime, "respondsToSelector:"), sel(runtime, selectorName))
        return (Pointer.nativeValue(result) and 0xFFL) != 0L
    }

    private fun sel(runtime: ObjCRuntime, name: String): Pointer =
        selectorCache.computeIfAbsent(name) { runtime.sel_registerName(it) }

    private fun Window.titleForMatch(): String? = when (this) {
        is java.awt.Frame -> title
        is java.awt.Dialog -> title
        else -> null
    }?.takeIf { it.isNotEmpty() }
}

fun Window.applyMacLiquidGlass(
    enabled: Boolean,
    isDarkTheme: Boolean,
    cornerRadius: Double = 12.0,
    tintArgb: Int = 0,
) {
    MacLiquidGlassBridge.apply(
        awtWindow = this,
        enabled = enabled,
        isDarkTheme = isDarkTheme,
        cornerRadius = cornerRadius,
        tintArgb = tintArgb,
    )
}

fun Window.removeMacLiquidGlass() {
    MacLiquidGlassBridge.remove(this)
}
