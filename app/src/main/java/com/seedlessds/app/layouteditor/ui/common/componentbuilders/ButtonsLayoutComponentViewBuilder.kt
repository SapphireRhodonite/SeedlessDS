package com.seedlessds.app.layouteditor.ui.common.componentbuilders

import android.content.Context
import android.view.View
import android.widget.ImageView
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.ui.common.LayoutComponentViewBuilder

class ButtonsLayoutComponentViewBuilder : LayoutComponentViewBuilder() {
    override fun build(context: Context): View {
        return ImageView(context).apply {
            setImageResource(R.drawable.layout_editor_buttons)
        }
    }

    override fun getAspectRatio() = 1f
}