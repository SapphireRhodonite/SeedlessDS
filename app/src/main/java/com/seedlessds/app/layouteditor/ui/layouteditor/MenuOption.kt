package com.seedlessds.app.layouteditor.ui.layouteditor

import androidx.annotation.StringRes
import com.seedlessds.app.R

enum class MenuOption(@field:StringRes val stringRes: Int) {
    PROPERTIES(R.string.layout_editor_properties),
    BACKGROUNDS(R.string.layout_editor_background),
    REVERT(R.string.layout_editor_revert_changes),
    RESET(R.string.layout_editor_reset_default),
    SAVE_AS_NEW(R.string.layout_editor_save_as_new),
    SAVE_AND_EXIT(R.string.layout_editor_save_and_exit),
    EXIT_WITHOUT_SAVING(R.string.layout_editor_exit_without_saving)
}
