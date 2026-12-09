package com.seedlessds.app.layouteditor.ui.common.componentbuilders

import android.content.Context
import androidx.core.content.ContextCompat
import com.seedlessds.app.R

class BottomScreenLayoutComponentViewBuilder : ScreenLayoutComponentViewBuilder() {
    override fun getBackgroundDrawable(context: Context) = ContextCompat.getDrawable(context, R.drawable.layout_editor_background_bottom_screen)
}