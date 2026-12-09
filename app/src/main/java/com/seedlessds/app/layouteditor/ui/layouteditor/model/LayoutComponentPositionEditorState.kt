package com.seedlessds.app.layouteditor.ui.layouteditor.model

import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent

data class LayoutComponentPositionEditorState(
    val component: LayoutComponent,
    val x: Int,
    val y: Int,
    val maxX: Int,
    val maxY: Int,
)
