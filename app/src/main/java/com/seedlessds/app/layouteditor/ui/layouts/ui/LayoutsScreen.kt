package com.seedlessds.app.layouteditor.ui.layouts.ui

import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import com.seedlessds.app.layouteditor.ui.common.GamepadHint
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.SnackbarHostState
import androidx.compose.material.SnackbarResult
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequester.Companion.FocusRequesterFactory.component1
import androidx.compose.ui.focus.FocusRequester.Companion.FocusRequesterFactory.component2
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutConfiguration
import java.util.UUID

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun LayoutsScreenContent(
    layouts: List<LayoutConfiguration>,
    selectedLayoutId: UUID?,
    markSelection: Boolean,
    onLayoutSelected: (UUID?) -> Unit,
    onCreateLayout: () -> Unit,
    onEditLayout: (UUID) -> Unit,
    onDeleteLayout: (LayoutConfiguration) -> Unit,
    onUndoDelete: (LayoutConfiguration) -> Unit,
    onBackClick: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scaffoldState = rememberScaffoldState(snackbarHostState = snackbarHostState)
    val initialFocusRequester = remember { FocusRequester() }
    var pending by remember { mutableStateOf<LayoutConfiguration?>(null) }
    var customFocus by remember { mutableStateOf(false) }
    val deleteLayoutEvent = remember {
        MutableSharedFlow<LayoutConfiguration>(extraBufferCapacity = 10, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    pending?.let { layout ->
        ConfirmLayoutDelete(layout, { pending = null }) {
            pending = null
            deleteLayoutEvent.tryEmit(layout)
            onDeleteLayout(layout)
        }
    }
    val input = androidx.compose.ui.platform.LocalInputModeManager.current
    LaunchedEffect(Unit) {
        input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
        initialFocusRequester.requestFocus()
    }

    val colors = com.seedlessds.app.layouteditor.ui.theme.watermelon
    com.seedlessds.app.layouteditor.ui.common.WatermelonScreenScaffold(
        title = stringResource(R.string.layout_profile_layouts),
        onBack = onBackClick,
        scaffoldState = scaffoldState,
        hints = listOf(GamepadHint(null, stringResource(R.string.common_navigate)),
            GamepadHint("A", stringResource(R.string.layout_profile_pause_hint_accept)),
            GamepadHint("B", stringResource(R.string.common_back))) +
            if (customFocus) listOf(GamepadHint("X", stringResource(R.string.layout_profile_edit)),
                GamepadHint("Y", stringResource(R.string.layout_profile_delete))) else emptyList(),
        actions = {
            IconButton(modifier = Modifier.onFocusChanged { if (it.hasFocus) customFocus = false }
                .onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown && it.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BUTTON_A) {
                        if (it.nativeKeyEvent.repeatCount == 0) onCreateLayout()
                        true
                    } else false
                }, onClick = onCreateLayout) {
                Icon(
                    painter = rememberVectorPainter(Icons.Default.Add),
                    contentDescription = stringResource(R.string.layout_profile_action_layouts_new),
                    tint = colors.text,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize()
                .focusRequester(initialFocusRequester)
                .consumeWindowInsets(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 12.dp,
                bottom = padding.calculateBottomPadding() + 12.dp,
            ),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            item(key = "new-layout") {
                LayoutItem(layouts.first().copy(name = stringResource(R.string.layout_profile_action_layouts_new)),
                    false, onCreateLayout, {}, {}) { customFocus = false }
            }
            items(
                items = layouts,
                key = { it.id?.toString() ?: "global" },
            ) { layout ->
                LayoutItem(
                    layout = layout,
                    isSelected = markSelection && layout.id == selectedLayoutId,
                    onLayoutSelected = { onLayoutSelected(layout.id) },
                    onEditLayout = { layout.id?.let(onEditLayout) },
                    onDeleteLayout = { pending = layout },
                    onFocused = { customFocus = it },
                )
            }
        }
    }

    val resources = LocalContext.current.resources
    LaunchedEffect(deleteLayoutEvent) {
        deleteLayoutEvent.collect { layout ->
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(R.string.layout_profile_named_layout_deleted, layout.name),
                actionLabel = resources.getString(R.string.layout_profile_undo),
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndoDelete(layout)
            }
        }
    }
}

@Composable
private fun LayoutItem(
    layout: LayoutConfiguration,
    isSelected: Boolean,
    onLayoutSelected: () -> Unit,
    onEditLayout: () -> Unit,
    onDeleteLayout: () -> Unit,
    onFocused: (Boolean) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val (mainFocusRequester, optionsFocusRequester) = remember { FocusRequester.createRefs() }
    val isCustomLayout = layout.type == LayoutConfiguration.LayoutType.CUSTOM
    val colors = com.seedlessds.app.layouteditor.ui.theme.watermelon
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(13.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) colors.surface3 else colors.surface2)
            .let { if (focused) it.border(2.dp, colors.red, shape) else it }
            .onFocusChanged { if (it.hasFocus) onFocused(isCustomLayout) }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_BUTTON_A -> {
                            if (event.nativeKeyEvent.repeatCount == 0) {
                                if (isCustomLayout && !focused) showMenu = true else onLayoutSelected()
                            }
                            true
                        }
                        android.view.KeyEvent.KEYCODE_BUTTON_X -> { if (isCustomLayout && event.nativeKeyEvent.repeatCount == 0) onEditLayout(); true }
                        android.view.KeyEvent.KEYCODE_BUTTON_Y -> { if (isCustomLayout && event.nativeKeyEvent.repeatCount == 0) onDeleteLayout(); true }
                        else -> false
                    }
                } else false
            }
            .focusRequester(mainFocusRequester)
            .focusProperties {
                end = if (isCustomLayout) optionsFocusRequester else FocusRequester.Default
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onLayoutSelected)
            .onKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Menu) {
                    showMenu = true
                    true
                } else {
                    false
                }
            }
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            text = layout.name.orEmpty(),
            color = colors.text,
            style = MaterialTheme.typography.body1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (isSelected) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Filled.Check,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.padding(horizontal = 6.dp).size(20.dp),
            )
        }

        if (isCustomLayout) {
            Box {
                IconButton(
                    modifier = Modifier
                        .focusRequester(optionsFocusRequester)
                        .focusProperties {
                            start = mainFocusRequester
                        },
                    onClick = { showMenu = true },
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.layout_profile_options),
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        onClick = {
                            showMenu = false
                            onEditLayout()
                        },
                    ) {
                        Text(stringResource(R.string.layout_profile_edit))
                    }

                    DropdownMenuItem(
                        onClick = {
                            showMenu = false
                            onDeleteLayout()
                        },
                    ) {
                        Text(stringResource(R.string.layout_profile_delete))
                    }
                }
            }
        } else {
            // Placeholder box to ensure the UI has the same height for all items, even if they don't display the options dropdown. This height is equal to the minimum
            // interactive component size as defined by the minimumInteractiveComponentSize() modifier
            Box(Modifier.height(48.dp))
        }
    }
}


@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun ConfirmLayoutDelete(layout: LayoutConfiguration, cancel: () -> Unit, confirm: () -> Unit) {
    val focus = remember { FocusRequester() }
    var deletion by remember { mutableStateOf(false) }
    val deleteFocus = remember { FocusRequester() }
    val ring = com.seedlessds.app.layouteditor.ui.theme.watermelon.red
    fun highlight(selected: Boolean) = if (selected) Modifier.border(2.dp, ring, androidx.compose.foundation.shape.RoundedCornerShape(22.dp)) else Modifier
    androidx.compose.material3.AlertDialog(
        onDismissRequest = cancel,
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) false else when (event.nativeKeyEvent.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_UP -> { deletion = false; focus.requestFocus(); true }
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT, android.view.KeyEvent.KEYCODE_DPAD_DOWN -> { deletion = true; deleteFocus.requestFocus(); true }
                android.view.KeyEvent.KEYCODE_BUTTON_B, android.view.KeyEvent.KEYCODE_BACK -> { cancel(); true }
                android.view.KeyEvent.KEYCODE_BUTTON_A, android.view.KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (event.nativeKeyEvent.repeatCount == 0) { if (deletion) confirm() else cancel() }
                    true
                }
                else -> false
            }
        },
        title = { androidx.compose.material3.Text(stringResource(R.string.common_delete_2, layout.name.orEmpty())) },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = cancel, modifier = highlight(!deletion).focusRequester(focus).onFocusChanged { if (it.isFocused) deletion = false }) {
                androidx.compose.material3.Text(stringResource(R.string.common_cancel))
            }
            val input = androidx.compose.ui.platform.LocalInputModeManager.current
            LaunchedEffect(Unit) {
                input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
                focus.requestFocus()
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = confirm, modifier = highlight(deletion).focusRequester(deleteFocus).onFocusChanged { if (it.isFocused) deletion = true }) {
                androidx.compose.material3.Text(stringResource(R.string.common_delete))
            }
        }
    )
}
