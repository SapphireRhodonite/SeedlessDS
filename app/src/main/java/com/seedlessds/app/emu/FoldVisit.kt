package com.seedlessds.app.emu

internal enum class PanelMode { SINGLE, FOLD, DUAL }

internal fun panelMode(secondary: Boolean, mirror: Boolean, internal: Boolean, crossing: Boolean,
                       foldCapable: Boolean, shortestDpWithoutFeature: Float): PanelMode = when {
    secondary -> if (mirror) PanelMode.SINGLE else PanelMode.DUAL
    internal && (crossing || foldCapable && shortestDpWithoutFeature >= 600f) -> PanelMode.FOLD
    else -> PanelMode.SINGLE
}

data class FoldOptions(val order: Int = 0, val single: Int = -1, val integer: Boolean = false,
                       val firstY: Int = 1, val secondY: Int = 1,
                       val firstX: Int = 1, val secondX: Int = 1)

internal data class PanelRouting(val mode: PanelMode, val keepRatio: Boolean, val seam: FoldSeam?) {
    fun settings(s: DsSettings): DsSettings = when (mode) {
        PanelMode.SINGLE -> s
        PanelMode.DUAL -> s.copy(dsKeepRatio = keepRatio)
        PanelMode.FOLD -> s.copy(dualScreenPreset = s.fold.order, singlePanelPreset = s.fold.single,
            singleRatio = if (keepRatio) 1 else 0,
            singleFillW = false, singleFillH = false, singleBottomFillW = false, singleBottomFillH = false, dsKeepRatio = keepRatio, dsSameSize = false,
            integerScale = s.fold.integer, dsIntAlign = s.fold.firstY, dsExtAlign = s.fold.secondY,
            dsIntHorizontal = s.fold.firstX, dsExtHorizontal = s.fold.secondX,
            dsIntFillW = false, dsIntFillH = false, dsExtFillW = false, dsExtFillH = false)
    }
    fun firstIsBottom(settings: DsSettings) = (settings.dualScreenPreset == DualScreenPresets.INTERNAL_BOTTOM) xor settings.swapScreens

    fun split(w: Int, h: Int, density: Float, gap: Float): FoldSeam {
        seam?.takeIf { it.start > 0 && it.end < if (it.horizontal) h else w }?.let { return it }
        val stacked = h >= w || h >= 480f * density
        val extent = if (stacked) h else w
        val space = kotlin.math.round(gap).toInt().coerceIn(0, (extent - 2).coerceAtLeast(0))
        val start = (extent - space) / 2
        return FoldSeam(stacked, start, start + space)
    }
}
