package com.seedlessds.app.layouteditor.domain.model

import com.seedlessds.app.layouteditor.domain.model.layout.BackgroundMode

data class RuntimeBackground(val background: Background?, val mode: BackgroundMode) {

    companion object {
        val None = RuntimeBackground(null, BackgroundMode.STRETCH)
    }
}