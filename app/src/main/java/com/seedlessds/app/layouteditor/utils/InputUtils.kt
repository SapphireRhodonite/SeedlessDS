package com.seedlessds.app.layouteditor.utils

import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent

fun getLayoutComponentName(layoutComponent: LayoutComponent): Int {
    return when (layoutComponent) {
        LayoutComponent.TOP_SCREEN -> R.string.layout_editor_top_screen
        LayoutComponent.BOTTOM_SCREEN -> R.string.layout_editor_bottom_screen
        LayoutComponent.HYBRID_SCREEN -> R.string.layout_editor_hybrid_screen
        LayoutComponent.SLOT2_ANALOG -> R.string.layout_editor_input_slot2_analog
        LayoutComponent.DPAD -> R.string.layout_editor_input_dpad
        LayoutComponent.BUTTONS -> R.string.layout_editor_input_abxy_buttons
        LayoutComponent.BUTTON_A -> R.string.layout_editor_input_a
        LayoutComponent.BUTTON_B -> R.string.layout_editor_input_b
        LayoutComponent.BUTTON_X -> R.string.layout_editor_input_x
        LayoutComponent.BUTTON_Y -> R.string.layout_editor_input_y
        LayoutComponent.BUTTON_L -> R.string.layout_editor_input_l
        LayoutComponent.BUTTON_R -> R.string.layout_editor_input_r
        LayoutComponent.BUTTON_START -> R.string.layout_editor_input_start
        LayoutComponent.BUTTON_SELECT -> R.string.layout_editor_input_select
        LayoutComponent.BUTTON_HINGE -> R.string.layout_editor_input_lid
        LayoutComponent.BUTTON_PAUSE -> R.string.layout_editor_input_pause
        LayoutComponent.BUTTON_FAST_FORWARD_TOGGLE -> R.string.layout_editor_input_fast_forward
        LayoutComponent.BUTTON_SWAP_LAYOUTS -> R.string.common_swap_layouts_1_2
        LayoutComponent.BUTTON_CYCLE_LAYOUT -> R.string.common_cycle_layouts
        LayoutComponent.BUTTON_TURBO -> R.string.common_turbo_rapid_fire
        LayoutComponent.BUTTON_HOLD_MIC -> R.string.hold_mic
        LayoutComponent.BUTTON_MICROPHONE_TOGGLE -> R.string.layout_editor_input_microphone
        LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT -> R.string.layout_editor_input_toggle_soft_input
        LayoutComponent.BUTTON_RESET -> R.string.layout_editor_reset
        LayoutComponent.BUTTON_SWAP_SCREENS -> R.string.layout_editor_input_swap_screens
        LayoutComponent.BUTTON_QUICK_SAVE -> R.string.layout_editor_input_quick_save
        LayoutComponent.BUTTON_QUICK_LOAD -> R.string.layout_editor_input_quick_load
        LayoutComponent.BUTTON_REWIND -> R.string.layout_editor_rewind
    }
}
