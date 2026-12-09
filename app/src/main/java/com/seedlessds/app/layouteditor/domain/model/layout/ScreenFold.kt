package com.seedlessds.app.layouteditor.domain.model.layout

import com.seedlessds.app.layouteditor.domain.model.Rect
import com.seedlessds.app.layouteditor.domain.model.ui.Orientation

data class ScreenFold(
    val orientation: Orientation,
    val type: FoldType,
    val foldBounds: Rect,
) {
    
    enum class FoldType {
        SEAMLESS,
        GAP,
    }
}