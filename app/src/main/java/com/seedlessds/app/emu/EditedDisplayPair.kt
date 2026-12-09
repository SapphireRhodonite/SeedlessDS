package com.seedlessds.app.emu

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import com.seedlessds.app.layouteditor.domain.model.Rect
import com.seedlessds.app.layouteditor.domain.model.layout.*
import com.seedlessds.app.layouteditor.impl.ScreenUnitsConverter
import com.seedlessds.app.layouteditor.impl.layout.DefaultLayoutProvider

internal data class EditedPanel(val size: IntSize, val layout: ScreenLayout, val layers: ProfileLayers) {
    val rect = layers.backToFront.firstOrNull()?.rect ?: Rect(0, 0, 0, 0)
    val bottom = layers.backToFront.firstOrNull()?.bottom == true
    val simple = layers.backToFront.size == 1 && layers.backToFront.first().alpha == 1f
    fun matches(w: Int, h: Int) = size.width == w && size.height == h
    fun pixels(w: Int, h: Int): FloatArray? = if (size.width == w && size.height == h)
        floatArrayOf(rect.x.toFloat(), rect.y.toFloat(), rect.width.toFloat(), rect.height.toFloat()) else null
}

internal data class EditedDisplayPair(val main: EditedPanel, val secondary: EditedPanel) {
    private fun equalized(first: FloatArray, second: FloatArray, settings: DsSettings): EditedDisplayPair {
        val a = main.layers.backToFront.filter { it.alpha > 0f }
        val b = secondary.layers.backToFront.filter { it.alpha > 0f }
        if (a.isEmpty() || b.isEmpty() || (a + b).all { it.bottom == a.first().bottom }) return this
        val (mainDpi, secondaryDpi) = DualScreenPresets.ppi(first, second)
        fun inches(layer: ProfileLayer, dpi: Pair<Float, Float>) =
            DualScreenPresets.Extent(layer.rect.width / dpi.first, layer.rect.height / dpi.second)
        var target = (a.map { inches(it, mainDpi) } + b.map { inches(it, secondaryDpi) })
            .reduce(DualScreenPresets.Extent::smaller)
        fun contain(panel: EditedPanel, layers: List<ProfileLayer>, dpi: Pair<Float, Float>, align: Int, hx: Int) {
            for (layer in layers) {
                val r = layer.rect
                val horizontal = when (hx) { 0 -> panel.size.width - r.right; 2 -> r.x; else -> 2 * minOf(r.x, panel.size.width - r.right) }.coerceAtLeast(0)
                val top = r.y.coerceAtLeast(0)
                val bottom = (panel.size.height - r.bottom).coerceAtLeast(0)
                val vertical = when (align) {
                    DualScreenPresets.ALIGN_TOP -> bottom
                    DualScreenPresets.ALIGN_BOTTOM -> top
                    else -> 2 * minOf(top, bottom)
                }
                target = target.contained((r.width + horizontal) / dpi.first, (r.height + vertical) / dpi.second)
            }
        }
        contain(main, a, mainDpi, settings.dsIntAlign, settings.dsIntHorizontal)
        contain(secondary, b, secondaryDpi, settings.dsExtAlign, settings.dsExtHorizontal)
        fun fit(panel: EditedPanel, dpi: Pair<Float, Float>, align: Int, horizontal: Int): EditedPanel {
            val w = (target.w * dpi.first).roundToInt().coerceAtLeast(1)
            val h = (target.h * dpi.second).roundToInt().coerceAtLeast(1)
            val fitted = panel.layers.backToFront.map { layer ->
                val r = layer.rect
                val dy = when (align) {
                    DualScreenPresets.ALIGN_TOP -> 0
                    DualScreenPresets.ALIGN_BOTTOM -> r.height - h
                    else -> (r.height - h) / 2
                }
                if (layer.alpha == 0f) layer else layer.copy(rect = Rect(r.x + when (horizontal) { 0 -> 0; 2 -> r.width - w; else -> (r.width - w) / 2 }, r.y + dy, w, h))
            }
            return panel.copy(layers = panel.layers.copy(backToFront = fitted))
        }
        return EditedDisplayPair(fit(main, mainDpi, settings.dsIntAlign, settings.dsIntHorizontal), fit(secondary, secondaryDpi, settings.dsExtAlign, settings.dsExtHorizontal))
    }

    companion object {
        fun from(context: Context, variant: UILayoutVariant, layout: UILayout, settings: DsSettings): EditedDisplayPair? {
            val display = variant.displays.secondaryScreenDisplay ?: return null
            val defaults = if (layout.mainScreenLayout.components == null || layout.secondaryScreenLayout.components == null)
                DefaultLayoutProvider(context, ScreenUnitsConverter(context)).buildDefaultLayout(variant)
            else null

            fun read(stored: ScreenLayout, fallback: ScreenLayout?, size: IntSize, external: Boolean): EditedPanel? {
                val screen = if (stored.components == null) stored.copy(components = fallback?.components) else stored
                val layers = screen.components?.let {
                    ProfileLayers.from(size.width, size.height, it, settings.swapScreens, panel = true, individualTiles = external)
                } ?: return null
                return EditedPanel(size, screen, settings.layoutSlotFit(true, external).fit(layers))
            }
            val main = read(layout.mainScreenLayout, defaults?.mainScreenLayout, IntSize(variant.uiSize.x, variant.uiSize.y), false) ?: return null
            val secondary = read(layout.secondaryScreenLayout, defaults?.secondaryScreenLayout, IntSize(display.width, display.height), true) ?: return null
            val pair = EditedDisplayPair(main, secondary)
            if (!settings.dsSameSize || settings.extDisplayType == 0 || settings.dualScreenPreset != DualScreenPresets.OFF) return pair
            val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            fun metrics(id: Int, size: IntSize): FloatArray? {
                val panel = manager.getDisplay(id) ?: return null
                val dm = DisplayMetrics()
                @Suppress("DEPRECATION") panel.getRealMetrics(dm)
                val ppi = DeviceProfiles.dpiFor(context, panel)
                return DualScreenPresets.panel(size.width, size.height, ppi ?: dm.xdpi, ppi ?: dm.ydpi, dm.densityDpi)
            }
            val first = metrics(variant.displays.mainScreenDisplay.id, main.size) ?: return pair
            val second = metrics(display.id, secondary.size) ?: return pair
            return pair.equalized(first, second, settings)
        }
    }
}
