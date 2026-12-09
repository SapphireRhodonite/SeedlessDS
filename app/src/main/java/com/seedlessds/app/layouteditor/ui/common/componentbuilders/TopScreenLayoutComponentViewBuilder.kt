package com.seedlessds.app.layouteditor.ui.common.componentbuilders

import android.content.Context
import androidx.core.content.ContextCompat
import com.seedlessds.app.R

class TopScreenLayoutComponentViewBuilder : ScreenLayoutComponentViewBuilder() {
    override fun getBackgroundDrawable(context: Context) = ContextCompat.getDrawable(context, R.drawable.layout_editor_background_top_screen)
}