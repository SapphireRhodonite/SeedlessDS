package com.seedlessds.app.layouteditor.ui.layouteditor.model

import com.seedlessds.app.layouteditor.domain.model.layout.BackgroundMode
import java.util.UUID

data class LayoutBackgroundProperties(
    val backgroundId: UUID?,
    val backgroundMode: BackgroundMode,
)