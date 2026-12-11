package com.seedlessds.app.layouteditor.domain.model.layout

import com.seedlessds.app.layouteditor.domain.model.Point
import com.seedlessds.app.layouteditor.domain.model.ui.Orientation

data class UILayoutVariant(
    val uiSize: Point,
    val uiInsets: Insets,
    val orientation: Orientation,
    val folds: List<ScreenFold>,
    val displays: LayoutDisplayPair,
    val foldInterior: Boolean = false,
) {
    fun supportsScreenGap(layoutType: LayoutConfiguration.LayoutType): Boolean =
        layoutType == LayoutConfiguration.LayoutType.DEFAULT && displays.secondaryScreenDisplay == null && folds.isEmpty()
}