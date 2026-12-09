package com.seedlessds.app.layouteditor.ui.common.componentbuilders

import android.content.Context
import android.view.View
import android.widget.ImageView
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent
import com.seedlessds.app.layouteditor.ui.common.LayoutComponentViewBuilder

class SingleButtonLayoutComponentViewBuilder(private val layoutComponent: LayoutComponent) : LayoutComponentViewBuilder() {
    override fun build(context: Context): View {
        return ImageView(context).apply {
            setImageResource(getInputDrawable())
        }
    }

    override fun getAspectRatio() = 1f

    internal fun getInputDrawable(): Int {
        return when (layoutComponent) {
            LayoutComponent.BUTTON_A -> R.drawable.layout_editor_button_a
            LayoutComponent.BUTTON_B -> R.drawable.layout_editor_button_b
            LayoutComponent.BUTTON_X -> R.drawable.layout_editor_button_x
            LayoutComponent.BUTTON_Y -> R.drawable.layout_editor_button_y
            LayoutComponent.BUTTON_L -> R.drawable.layout_editor_button_l
            LayoutComponent.BUTTON_R -> R.drawable.layout_editor_button_r
            LayoutComponent.BUTTON_START -> R.drawable.layout_editor_button_start
            LayoutComponent.BUTTON_SELECT -> R.drawable.layout_editor_button_select
            LayoutComponent.BUTTON_HINGE -> R.drawable.layout_editor_button_toggle_lid
            LayoutComponent.BUTTON_PAUSE -> R.drawable.layout_editor_button_pause
            LayoutComponent.BUTTON_FAST_FORWARD_TOGGLE -> R.drawable.layout_editor_button_fast_forward
            LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT -> R.drawable.layout_editor_ic_touch_enabled
            LayoutComponent.BUTTON_RESET -> R.drawable.layout_editor_button_reset
            LayoutComponent.BUTTON_SWAP_SCREENS -> R.drawable.layout_editor_button_swap_screens
            LayoutComponent.BUTTON_QUICK_SAVE -> R.drawable.layout_editor_button_quick_save
            LayoutComponent.BUTTON_QUICK_LOAD -> R.drawable.layout_editor_button_quick_load
            LayoutComponent.BUTTON_REWIND -> R.drawable.layout_editor_button_rewind
            LayoutComponent.BUTTON_SWAP_LAYOUTS -> R.drawable.layout_editor_button_swap_screens
            LayoutComponent.BUTTON_CYCLE_LAYOUT -> R.drawable.layout_editor_button_reset
            LayoutComponent.BUTTON_TURBO -> R.drawable.layout_editor_button_fast_forward
            LayoutComponent.BUTTON_HOLD_MIC -> R.drawable.layout_editor_button_microphone
            LayoutComponent.BUTTON_MICROPHONE_TOGGLE -> R.drawable.layout_editor_button_microphone
            else -> -1
        }
    }
}
