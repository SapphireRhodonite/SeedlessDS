package com.seedlessds.app.emu

import com.seedlessds.app.R
import kotlin.math.floor

object DualScreenPresets {
    const val OFF = 0
    const val INTERNAL_TOP = 1
    const val INTERNAL_BOTTOM = 2
    const val AUTOMATIC = 3

    const val LAYOUT_FULLSCREEN = 4
    const val EXT_FULLSCREEN = 2

    const val ALIGN_TOP = 0
    const val ALIGN_CENTER = 1
    const val ALIGN_BOTTOM = 2

    fun labels(uiContext: android.content.Context) = listOf(uiContext.getString(R.string.presets_disabled_manual_layout), uiContext.getString(R.string.presets_top_here_bottom_on_tv), uiContext.getString(R.string.presets_bottom_here_top_on_tv), uiContext.getString(R.string.settings_automatic))
    fun alignLabels(uiContext: android.content.Context) = listOf(uiContext.getString(R.string.common_top), uiContext.getString(R.string.presets_centre), uiContext.getString(R.string.common_bottom))


    @Volatile var panelInternal: FloatArray? = null
    @Volatile var panelExternal: FloatArray? = null


    @Volatile var version = 0

    fun panel(w: Int, h: Int, xdpi: Float, ydpi: Float, densityDpi: Int): FloatArray =
        floatArrayOf(w.toFloat(), h.toFloat(), xdpi, ydpi, densityDpi.toFloat())

    @Synchronized fun publishInternal(p: FloatArray) {
        if (panelInternal?.contentEquals(p) == true) return
        panelInternal = p; version++
    }

    @Synchronized fun publishExternal(p: FloatArray) {
        if (panelExternal?.contentEquals(p) == true) return
        panelExternal = p; version++
    }


    fun live(s: DsSettings): Boolean = s.extDisplayType != 0 && s.dualScreenPreset != OFF && ExternalSurface.attached

    fun singleScreen(s: DsSettings): Boolean = live(s) || (ExternalSurface.attached && s.dualScreenPreset == OFF && s.singleScreen)

    fun configuredSingle(s: DsSettings): Boolean = s.dualScreenPreset != OFF || s.singleScreen

    @Volatile private var mainOnLowerPanel = false

    @Synchronized fun setMainOnLowerPanel(lower: Boolean) {
        if (mainOnLowerPanel != lower) {
            mainOnLowerPanel = lower
            version++
        }
    }

    fun singleBottom(s: DsSettings): Boolean = when (s.dualScreenPreset) {
        AUTOMATIC -> mainOnLowerPanel
        OFF -> s.singleBottom
        else -> s.dualScreenPreset == INTERNAL_BOTTOM
    }

    fun externalScreen(s: DsSettings): Int {
        val custom = ExternalLayout.profile
        val screen = if (custom != null && ExternalSurface.attached) {
            return if (custom.bottom) 1 else 0
        } else if (s.dualScreenPreset == AUTOMATIC) {
            if (mainOnLowerPanel) 0 else 1
        } else when (s.dualScreenPreset) {
            INTERNAL_TOP -> 1
            INTERNAL_BOTTOM -> 0
            else -> s.extDisplayScreen
        }
        return (screen xor (if (s.swapScreens) 1 else 0)) and 1
    }

    fun apply(s: DsSettings, preset: Int): DsSettings {
        if (preset == OFF) return s.copy(dualScreenPreset = OFF)
        return s.copy(
            dualScreenPreset = preset,
            singleScreen = true,
            singleBottom = preset == INTERNAL_BOTTOM,
            screenLayout = LAYOUT_FULLSCREEN,
            swapScreens = false,
            extDisplayType = EXT_FULLSCREEN,
            extDisplayScreen = if (preset == INTERNAL_BOTTOM) 0 else 1,
        )
    }


    private fun fitted(viewW: Float, viewH: Float, keepRatio: Boolean, integer: Boolean): Pair<Float, Float> {
        var w = viewW
        var h = viewH
        if (keepRatio || integer) {
            val a = 256f / 192f
            if (viewW / viewH > a) { h = viewH; w = viewH * a } else { w = viewW; h = viewW / a }
            if (integer) {
                val factor = floor(w / 256f).coerceAtLeast(1f)
                w = 256f * factor
                h = 192f * factor
            }
        }
        return Pair(w, h)
    }


    internal fun ppi(own: FloatArray?, other: FloatArray?): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        if (own == null || other == null || own.size < 5 || other.size < 5) return Pair(Pair(1f, 1f), Pair(1f, 1f))
        val realOk = own[2] > 0f && own[3] > 0f && other[2] > 0f && other[3] > 0f
        if (realOk) return Pair(Pair(own[2], own[3]), Pair(other[2], other[3]))
        if (own[4] > 0f && other[4] > 0f) return Pair(Pair(own[4], own[4]), Pair(other[4], other[4]))
        return Pair(Pair(1f, 1f), Pair(1f, 1f))
    }

    internal data class Extent(val w: Float, val h: Float) {
        fun smaller(other: Extent): Extent {
            val area = w * h
            val peerArea = other.w * other.h
            return if (area < peerArea || area == peerArea && w <= other.w) this else other
        }

        fun contained(width: Float, height: Float): Extent {
            val scale = minOf(1f, width / w, height / h)
            return Extent(w * scale, h * scale)
        }
    }

    fun rect(
        viewW: Float,
        viewH: Float,
        keepRatio: Boolean,
        integer: Boolean,
        fillW: Boolean,
        fillH: Boolean,
        align: Int,
        sameSize: Boolean = false,
        own: FloatArray? = null,
        other: FloatArray? = null,
        horizontal: Int = 1,
    ): FloatArray {
        var (w, h) = fitted(viewW, viewH, keepRatio, integer)

        if (sameSize && other != null && other[0] > 0f && other[1] > 0f) {
            val (ow, oh) = fitted(other[0], other[1], keepRatio, integer)
            val (mine, theirs) = ppi(own, other)
            val target = Extent(w / mine.first, h / mine.second)
                .smaller(Extent(ow / theirs.first, oh / theirs.second))
                .contained(minOf(viewW / mine.first, other[0] / theirs.first),
                    minOf(viewH / mine.second, other[1] / theirs.second))
            w = target.w * mine.first
            h = target.h * mine.second
        } else if (keepRatio || integer) {
            if (fillW) w = viewW
            if (fillH) h = viewH
        }
        val x = when (horizontal) { 0 -> 0f; 2 -> viewW - w; else -> (viewW - w) / 2f }
        val y = when (align) {
            ALIGN_TOP -> 0f
            ALIGN_BOTTOM -> viewH - h
            else -> (viewH - h) / 2f
        }
        return floatArrayOf(x, y, w, h)
    }
}
