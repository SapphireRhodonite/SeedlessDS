package com.seedlessds.app.emu

import androidx.compose.ui.geometry.Rect as UiRect
import androidx.compose.ui.unit.IntOffset
import com.seedlessds.app.layouteditor.domain.model.Rect
import com.seedlessds.app.layouteditor.domain.model.layout.*
import kotlin.math.roundToInt

internal fun inheritedGameLayout(gl: DsGlView, origin: IntOffset, controls: Map<String, UiRect>): UILayout {
    val components = mutableListOf<PositionedLayoutComponent>()
    fun add(component: LayoutComponent, rect: Rect) {
        if (rect.width > 0 && rect.height > 0) components += PositionedLayoutComponent(rect, component)
    }
    fun screen(component: LayoutComponent, box: FloatArray) =
        add(component, Rect(box[0].roundToInt(), box[1].roundToInt(), box[2].roundToInt(), box[3].roundToInt()))
    screen(LayoutComponent.TOP_SCREEN, gl.topScreenRect)
    screen(LayoutComponent.BOTTOM_SCREEN, gl.bottomScreenRect)
    val types = mapOf("dpad" to LayoutComponent.DPAD, "face" to LayoutComponent.BUTTONS, "menu" to LayoutComponent.BUTTON_PAUSE,
        "lbtn" to LayoutComponent.BUTTON_L, "rbtn" to LayoutComponent.BUTTON_R, "start" to LayoutComponent.BUTTON_START,
        "select" to LayoutComponent.BUTTON_SELECT)
    types.forEach { (id, component) ->
        controls[id]?.let { box -> add(component, Rect(box.left.roundToInt()-origin.x, box.top.roundToInt()-origin.y,
            box.width.roundToInt(), box.height.roundToInt())) }
    }
    return UILayout(ScreenLayout(components), ScreenLayout())
}
