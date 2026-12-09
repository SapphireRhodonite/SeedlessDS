package com.seedlessds.app.emu

import kotlin.math.floor
import kotlin.math.min

internal val DsSettings.hasSinglePreset get() = OptionalLayoutTemplate.supports(singlePanelPreset)
internal fun DsSettings.singleKeepRatio() = singleRatio == 1 || singleRatio == -1 && singlePanelPreset in 0..2

private fun DsSettings.fitSlot(x: Float, y: Float, width: Float, height: Float,
        defaultAlignment: Int, horizontalAnchor: Float = .5f, bottom: Boolean = false): FloatArray {
    val scale = min(width / 256f, height / 192f)
    val fitted = if (singleInteger && scale >= 1f) floor(scale) else scale
    val keep = singleKeepRatio() || singleInteger
    fun extent(available: Float, native: Float, fill: Boolean): Float =
        if (keep && !fill) native * fitted else available
    val w = extent(width, 256f, if (bottom) singleBottomFillW else singleFillW)
    val h = extent(height, 192f, if (bottom) singleBottomFillH else singleFillH)
    val alignment = if (bottom) singleBottomAlign else singleAlign
    val anchor = when (if (alignment < 0) defaultAlignment else alignment) {
        DualScreenPresets.ALIGN_TOP -> 0f
        DualScreenPresets.ALIGN_BOTTOM -> 1f
        else -> .5f
    }
    val hx = when (if (bottom) singleBottomHorizontal else singleHorizontal) { 0 -> 0f; 1 -> .5f; 2 -> 1f; else -> horizontalAnchor }
    return floatArrayOf(x + (width - w) * hx, y + (height - h) * anchor, w, h)
}

internal enum class OptionalLayoutTemplate(val id: Int, val label: Int) {
    TOUCH_HYBRID(5, com.seedlessds.app.R.string.layout_touch_hybrid),
    VERTICAL_GAP(6, com.seedlessds.app.R.string.layout_vertical_gap);

    companion object {
        fun from(id: Int?) = entries.firstOrNull { it.id == id }
        fun supports(id: Int) = id in 0..2 || id == 4 || from(id) != null
    }

    fun rectangles(width: Int, height: Int, density: Float, cfg: DsSettings): Pair<FloatArray, FloatArray> {
        val w = width.toFloat()
        val h = height.toFloat()
        fun lcd(slotWidth: Float, second: Boolean) =
            cfg.fitSlot(0f, 0f, slotWidth, slotWidth * .75f, 1, bottom = second != cfg.swapScreens)
        val firstAlign = if (cfg.swapScreens) cfg.singleBottomAlign else cfg.singleAlign
        val secondAlign = if (cfg.swapScreens) cfg.singleAlign else cfg.singleBottomAlign
        val firstX = if (cfg.swapScreens) cfg.singleBottomHorizontal else cfg.singleHorizontal
        val secondX = if (cfg.swapScreens) cfg.singleHorizontal else cfg.singleBottomHorizontal
        fun anchor(value: Int) = when (value) {
            DualScreenPresets.ALIGN_TOP -> 0f
            DualScreenPresets.ALIGN_BOTTOM -> 1f
            else -> .5f
        }
        return when (this) {
            TOUCH_HYBRID -> {
                val gap = minOf(2f * density, w / 8f)
                val unit = min((w - gap) / 7f, h / 3.75f)
                val bottom = lcd(5f * unit, true)
                val top = lcd(2f * unit, false)
                val start = (w - 7f * unit - gap) / 2f
                bottom[0] = start + (5f * unit - bottom[2]) * if (secondX < 0) .5f else secondX * .5f
                bottom[1] = (h - bottom[3]) * anchor(secondAlign)
                top[0] = start + 5f * unit + gap + (2f * unit - top[2]) * if (firstX < 0) .5f else firstX * .5f
                top[1] = (h - top[3]) * anchor(firstAlign)
                top to bottom
            }
            VERTICAL_GAP -> {
                val gap = minOf(24f * density, h / 3f, w * .75f)
                val half = (h - gap) / 2f
                val width = min(w, half / .75f)
                val top = lcd(width, false)
                val bottom = lcd(width, true)
                top[0] = (w - top[2]) * if (firstX < 0) .5f else firstX * .5f
                bottom[0] = (w - bottom[2]) * if (secondX < 0) .5f else secondX * .5f
                val slack = (h - top[3] - bottom[3] - gap).coerceAtLeast(0f)
                top[1] = slack * anchor(firstAlign)
                bottom[1] = top[3] + gap + maxOf(top[1], slack * anchor(secondAlign))
                top to bottom
            }
        }
    }
}

internal fun singlePanelRects(width: Int, height: Int, cfg: DsSettings, gap: Float): Pair<FloatArray, FloatArray> {
    val w = width.toFloat()
    val h = height.toFloat()
    return when (cfg.singlePanelPreset) {
        1 -> {
            val margin = min(8f, min(w * .04f, h * .04f))
            val extra = gap.coerceIn(0f, w * .2f)
            cfg.fitSlot(0f, 0f, w * .72f - extra / 2, h, 1, 0f, cfg.swapScreens) to
                cfg.fitSlot(w * .76f - margin + extra / 2, 0f, w * .24f - extra / 2, h - margin, 2, 1f, !cfg.swapScreens)
        }
        2 -> {
            val half = (h - gap.coerceIn(0f, (h - 2f).coerceAtLeast(0f))) / 2f
            cfg.fitSlot(0f, 0f, w, half, 2, bottom = cfg.swapScreens) to cfg.fitSlot(0f, h - half, w, half, 0, bottom = !cfg.swapScreens)
        }
        else -> {
            val half = (w - gap.coerceIn(0f, (w - 2f).coerceAtLeast(0f))) / 2f
            cfg.fitSlot(0f, 0f, half, h, 1, bottom = cfg.swapScreens) to cfg.fitSlot(w - half, 0f, half, h, 1, bottom = !cfg.swapScreens)
        }
    }
}

internal fun FoldSeam.singleSlots(w: Int, h: Int, cfg: DsSettings): Pair<FloatArray, FloatArray> {
    if (!cfg.hasSinglePreset) return lcdSlots(w, h, cfg.copy(dualScreenPreset = DualScreenPresets.OFF, integerScale = false))
    return if (horizontal) cfg.fitSlot(0f, 0f, w.toFloat(), start.toFloat(), 1) to
        cfg.fitSlot(0f, end.toFloat(), w.toFloat(), (h - end).toFloat(), 1)
    else cfg.fitSlot(0f, 0f, start.toFloat(), h.toFloat(), 1) to
        cfg.fitSlot(end.toFloat(), 0f, (w - end).toFloat(), h.toFloat(), 1)
}
