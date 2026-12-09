package com.seedlessds.app.layouteditor.impl.dtos.layout

import com.seedlessds.app.layouteditor.domain.model.layout.ScreenFold
import com.seedlessds.app.layouteditor.utils.enumValueOfIgnoreCase

data class ScreenFoldDto(
    val orientation: String,
    val type: String,
    val foldBounds: RectDto,
) {

    fun toModel(): ScreenFold {
        return ScreenFold(
            enumValueOfIgnoreCase(orientation),
            enumValueOfIgnoreCase(type),
            foldBounds.toModel(),
        )
    }

    companion object {
        fun fromModel(fold: ScreenFold): ScreenFoldDto {
            return ScreenFoldDto(
                fold.orientation.name,
                fold.type.name,
                RectDto.fromModel(fold.foldBounds),
            )
        }
    }
}