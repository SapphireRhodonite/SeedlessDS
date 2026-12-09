package com.seedlessds.app.layouteditor.ui.layouteditor.ui

import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.layout.BackgroundMode
import com.seedlessds.app.layouteditor.ui.common.component.dialog.BaseDialog
import com.seedlessds.app.layouteditor.ui.common.component.dialog.DialogButton
import com.seedlessds.app.layouteditor.ui.common.preference.ActionLauncherItem
import com.seedlessds.app.layouteditor.ui.common.preference.SingleChoiceItem
import java.util.UUID

@Composable
fun LayoutBackgroundDialog(
    backgroundId: UUID?,
    backgroundMode: BackgroundMode,
    loadBackgroundName: suspend (UUID) -> String?,
    onOpenBackgroundPicker: () -> Unit,
    onBackgroundModeUpdate: (BackgroundMode) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    var backgroundName by remember { mutableStateOf<String?>(null) }
    val currentLoadBackgroundName by rememberUpdatedState(loadBackgroundName)

    LaunchedEffect(backgroundId) {
        backgroundName = if (backgroundId != null) {
            currentLoadBackgroundName(backgroundId)
        } else {
            null
        }
    }

    val modeOptions = stringArrayResource(R.array.layout_editor_background_portrait_mode_options)

    BaseDialog(
        title = stringResource(R.string.layout_editor_layout_background_title),
        onDismiss = onDismiss,
        content = { padding ->
            ActionLauncherItem(
                name = stringResource(R.string.layout_editor_background_name),
                value = backgroundName ?: stringResource(R.string.layout_editor_none),
                onLaunchAction = onOpenBackgroundPicker,
                horizontalPadding = padding.calculateStartPadding(LocalLayoutDirection.current),
            )

            SingleChoiceItem(
                name = stringResource(R.string.layout_editor_background_mode),
                value = modeOptions.getOrElse(backgroundMode.ordinal) { "" },
                items = modeOptions.toList(),
                selectedItemIndex = backgroundMode.ordinal,
                onItemSelected = { onBackgroundModeUpdate(BackgroundMode.entries[it]) },
                horizontalPadding = padding.calculateStartPadding(LocalLayoutDirection.current),
            )
        },
        buttons = {
            DialogButton(
                text = stringResource(R.string.layout_editor_cancel),
                onClick = onDismiss,
            )
            DialogButton(
                text = stringResource(R.string.layout_editor_ok),
                onClick = onSave,
            )
        }
    )
}
