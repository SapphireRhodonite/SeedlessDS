package com.seedlessds.app.layouteditor.ui.common.componentbuilders

import android.content.Context
import com.seedlessds.app.layouteditor.ui.common.LayoutComponentViewBuilder
import com.seedlessds.app.layouteditor.ui.emulator.input.view.Slot2AnalogView

class Slot2AnalogLayoutComponentViewBuilder : LayoutComponentViewBuilder() {
    override fun build(context: Context) = Slot2AnalogView(context)
    override fun getAspectRatio() = 1f
}
