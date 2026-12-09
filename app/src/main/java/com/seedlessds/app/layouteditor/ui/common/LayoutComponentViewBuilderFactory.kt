package com.seedlessds.app.layouteditor.ui.common

import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent

interface LayoutComponentViewBuilderFactory {
    fun getLayoutComponentViewBuilder(layoutComponent: LayoutComponent): LayoutComponentViewBuilder
}