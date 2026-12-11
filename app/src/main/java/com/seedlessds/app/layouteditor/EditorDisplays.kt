package com.seedlessds.app.layouteditor

import kotlin.math.roundToInt
import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.seedlessds.app.emu.isBuiltInPanel
import com.seedlessds.app.layouteditor.domain.model.layout.*

internal data class EditorDisplays(val secondary: Display, val pair: LayoutDisplayPair) {
    fun variant(size: IntSize) = singlePanelVariant(size).copy(displays = pair)
}

@Composable
internal fun rememberEditorDisplays(): EditorDisplays? {
    val view = LocalView.current
    val manager = remember(view) { view.context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager }
    var result by remember(view) { mutableStateOf<EditorDisplays?>(null) }
    DisposableEffect(view, manager) {
        fun descriptor(display: Display): LayoutDisplay {
            val size = Point()
            @Suppress("DEPRECATION") display.getRealSize(size)
            return LayoutDisplay(display.displayId, if (display.isBuiltInPanel()) LayoutDisplay.Type.BUILT_IN else LayoutDisplay.Type.EXTERNAL, size.x, size.y)
        }
        fun refresh() {
            val own = view.display
            val others = manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).filter {
                it.displayId != own?.displayId && it.isValid && it.state == Display.STATE_ON && it.flags and Display.FLAG_PRIVATE == 0
            }
            val secondary = others.firstOrNull { it.isBuiltInPanel() } ?: others.firstOrNull()
            result = if (own != null && secondary != null)
                EditorDisplays(secondary, LayoutDisplayPair(descriptor(own), descriptor(secondary))) else null
        }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = refresh()
            override fun onDisplayChanged(id: Int) = refresh()
            override fun onDisplayRemoved(id: Int) = refresh()
        }
        manager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        refresh()
        onDispose { manager.unregisterDisplayListener(listener) }
    }
    return result
}

internal fun LayoutConfiguration.layoutForDisplays(variant: UILayoutVariant): UILayout? {
    layoutVariants[variant]?.let { return it }
    val secondary = variant.displays.secondaryScreenDisplay ?: return null
    return layoutVariants.entries.firstOrNull { (key, _) ->
        key.displays.secondaryScreenDisplay?.let {
            key.copy(displays = key.displays.copy(secondaryScreenDisplay = it.copy(id = secondary.id))) == variant
        } == true
    }?.value
}

internal fun LayoutConfiguration.playLayout(view: android.view.View, size: IntSize, displays: EditorDisplays?, fold: Boolean = false): UILayout? {
    if (size.width <= 0 || size.height <= 0) return null
    fun variant(s: IntSize) = displays?.variant(s) ?: singlePanelVariant(s, fold)
    layoutForDisplays(variant(size))?.let { return it }
    val display = view.display ?: return null
    val full = Point()
    @Suppress("DEPRECATION")
    display.getRealSize(full)
    if (full.x <= 0 || full.y <= 0 || size.width > full.x || size.height > full.y) return null
    val authored = layoutForDisplays(variant(IntSize(full.x, full.y))) ?: return null
    val scale = minOf(size.width.toFloat() / full.x, size.height.toFloat() / full.y)
    val dx = (size.width - full.x * scale) / 2f
    val dy = (size.height - full.y * scale) / 2f
    val main = authored.mainScreenLayout
    return authored.copy(mainScreenLayout = main.copy(components = main.components?.map { piece ->
        val r = piece.rect
        val x = (dx + r.x * scale).roundToInt()
        val y = (dy + r.y * scale).roundToInt()
        val right = (dx + r.right * scale).roundToInt()
        val bottom = (dy + r.bottom * scale).roundToInt()
        piece.copy(rect = r.copy(x = x, y = y, width = (right - x).coerceAtLeast(1), height = (bottom - y).coerceAtLeast(1)))
    }))
}
