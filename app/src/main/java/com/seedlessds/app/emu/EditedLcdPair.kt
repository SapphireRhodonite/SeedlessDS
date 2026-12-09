package com.seedlessds.app.emu

import com.seedlessds.app.layouteditor.domain.model.Rect
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent
import com.seedlessds.app.layouteditor.domain.model.layout.PositionedLayoutComponent

internal data class EditedLcdPair(val width: Int, val height: Int, val top: Rect, val bottom: Rect) {
    companion object {
        fun from(width: Int, height: Int, pieces: List<PositionedLayoutComponent>): EditedLcdPair? {
            val screens = pieces.filter { it.isScreen() }
            val hybrid = screens.singleOrNull()?.takeIf { it.component == LayoutComponent.HYBRID_SCREEN }?.rect
            val (top, bottom) = if (hybrid != null && hybrid.height >= 2) {
                val split = hybrid.height / 2
                hybrid.copy(height = split) to hybrid.copy(y = hybrid.y + split, height = hybrid.height - split)
            } else {
                val top = screens.singleOrNull { it.component == LayoutComponent.TOP_SCREEN } ?: return null
                val bottom = screens.singleOrNull { it.component == LayoutComponent.BOTTOM_SCREEN } ?: return null
                top.rect to bottom.rect
            }
            fun inside(rect: Rect) = rect.width in 1..width && rect.height in 1..height &&
                rect.x in 0..(width - rect.width) && rect.y in 0..(height - rect.height)
            return if (inside(top) && inside(bottom)) EditedLcdPair(width, height, top, bottom) else null
        }
    }
}
