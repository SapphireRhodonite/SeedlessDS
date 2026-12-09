package com.seedlessds.app.emu

import com.seedlessds.app.layouteditor.domain.model.Rect
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

internal data class LayoutSlotFit(
    val keepRatio: Boolean,
    val integer: Boolean,
    val fillWidth: Boolean,
    val fillHeight: Boolean,
    val align: Int,
    val horizontal: Int,
) {
    fun fit(slot: Rect): Rect {
        if ((!keepRatio && !integer) || slot.width <= 0 || slot.height <= 0) return slot
        val scale = min(slot.width / 256f, slot.height / 192f)
        val factor = if (integer && scale >= 1f) floor(scale) else scale
        val w = if (fillWidth) slot.width else (256f * factor).roundToInt().coerceIn(1, slot.width)
        val h = if (fillHeight) slot.height else (192f * factor).roundToInt().coerceIn(1, slot.height)
        val dy = when (align) {
            DualScreenPresets.ALIGN_TOP -> 0
            DualScreenPresets.ALIGN_BOTTOM -> slot.height - h
            else -> (slot.height - h) / 2
        }
        return Rect(slot.x + when (horizontal) { 0 -> 0; 2 -> slot.width - w; else -> (slot.width - w) / 2 }, slot.y + dy, w, h)
    }

    fun fit(slot: FloatArray): FloatArray {
        if (!keepRatio && !integer) return slot
        val r = fit(Rect(slot[0].roundToInt(), slot[1].roundToInt(), slot[2].roundToInt(), slot[3].roundToInt()))
        return floatArrayOf(r.x.toFloat(), r.y.toFloat(), r.width.toFloat(), r.height.toFloat())
    }

    fun fit(layers: ProfileLayers) = layers.copy(backToFront = layers.backToFront.map { it.copy(rect = fit(it.rect)) })
}

internal fun DsSettings.layoutSlotFit(dual: Boolean, external: Boolean = false, bottom: Boolean = false) =
    if (dual) LayoutSlotFit(dsKeepRatio, integerScale,
        if (external) dsExtFillW else dsIntFillW, if (external) dsExtFillH else dsIntFillH,
        if (external) dsExtAlign else dsIntAlign, if (external) dsExtHorizontal else dsIntHorizontal)
    else if (bottom) LayoutSlotFit(singleKeepRatio(), singleInteger, singleBottomFillW, singleBottomFillH, singleBottomAlign, singleBottomHorizontal)
    else LayoutSlotFit(singleKeepRatio(), singleInteger, singleFillW, singleFillH, singleAlign, singleHorizontal)

internal fun DsSettings.forCustomLayout() = copy(
    singleFillW = false, singleFillH = false, singleBottomFillW = false, singleBottomFillH = false,
    singleAlign = 1, singleBottomAlign = 1, singleHorizontal = 1, singleBottomHorizontal = 1,
    dsIntFillW = false, dsIntFillH = false, dsExtFillW = false, dsExtFillH = false,
    dsIntAlign = 1, dsExtAlign = 1, dsIntHorizontal = 1, dsExtHorizontal = 1,
)
