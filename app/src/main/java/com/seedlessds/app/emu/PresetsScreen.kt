package com.seedlessds.app.emu

import kotlinx.coroutines.launch
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutConfiguration
import androidx.compose.material.icons.rounded.MoreVert
import com.seedlessds.app.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PresetsScreen(
    settings: DsSettings,
    onChange: (DsSettings) -> Unit,
    layoutGameKey: String? = null,
    inGame: Boolean = false,
    onGapChanged: () -> Unit = {},
    onLayoutChanged: suspend () -> Unit = {},
    onBack: () -> Unit,
) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val visit = rememberPanelVisit(settings.extDisplayType == 0)
    val fold = visit.mode == PanelMode.FOLD
    val physical = visit.mode == PanelMode.DUAL
    val foldActive = fold && settings.fold.order != 0
    val dual = physical || foldActive
    val ids = if (physical) listOf(0, 1, 2) else listOf(-1, 0, 1, 2, 4, 5, 6)
    val labels = if (physical) listOf(R.string.saved_layout_disabled, R.string.order_internal_top, R.string.order_internal_bottom)
        else listOf(R.string.saved_layout_disabled, R.string.settings_landscape_1_1, R.string.settings_landscape_x_1, R.string.settings_vertical, R.string.settings_fullscreen, R.string.layout_touch_hybrid, R.string.layout_vertical_gap)
    val selected = if (foldActive) Int.MIN_VALUE else if (fold) settings.fold.single else if (dual) settings.dualScreenPreset else settings.singlePanelPreset
    val presetOn = if (foldActive) true else if (dual) selected != DualScreenPresets.OFF else selected in ids.drop(1)
    var page by remember(visit.mode) { mutableStateOf(Page.MAIN) }
    fun goBack() { if (page == Page.MAIN) onBack() else page = Page.MAIN }
    androidx.activity.compose.BackHandler(enabled = page != Page.MAIN) { goBack() }
    val scroll = androidx.compose.runtime.key(page) { rememberScrollState() }
    var mainFocus by remember(visit.mode) { androidx.compose.runtime.mutableIntStateOf(0) }
    var listFocus by remember(visit.mode) { androidx.compose.runtime.mutableIntStateOf(-1) }
    val titleId = if (inGame) R.string.screen_presets_name else R.string.screen_presets_settings
    val store = remember(uiContext) { com.seedlessds.app.layouteditor.LayoutProfiles(uiContext) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var layouts by remember(layoutGameKey, visit.mode) { mutableStateOf<com.seedlessds.app.layouteditor.LayoutProfiles.Selection?>(null) }
    var saving by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(store, layoutGameKey, visit.mode) {
        try { layouts = store.selection(layoutGameKey, physical, fold) }
        catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { android.widget.Toast.makeText(uiContext, R.string.layout_profile_storage_error, android.widget.Toast.LENGTH_SHORT).show() }
    }
    val custom = !presetOn && layouts?.effective != null
    var gap by remember { androidx.compose.runtime.mutableIntStateOf(SettingsRepo.screenGapDp) }
    fun choose(activate: Boolean = true, write: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                write()
                layouts = store.selection(layoutGameKey, physical, fold)
                if (activate) onLayoutChanged()
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { android.widget.Toast.makeText(uiContext, R.string.layout_profile_storage_error, android.widget.Toast.LENGTH_SHORT).show() }
            finally { saving = false }
        }
    }

    var editing by remember(visit.mode) { mutableStateOf<LayoutConfiguration?>(null) }
    var pending by remember(visit.mode) { mutableStateOf<LayoutConfiguration?>(null) }
    pending?.let { layout ->
        com.seedlessds.app.layouteditor.ui.layouts.ui.ConfirmLayoutDelete(layout, { pending = null }) {
            pending = null
            choose(!presetOn && layout.id == layouts?.effective?.id) { store.remove(requireNotNull(layout.id)) }
        }
    }
    editing?.let { draft ->
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = Color.Black) {
            com.seedlessds.app.layouteditor.ProfileEditor(draft, null, physical, fold,
                save = { layout, copy ->
                    val select = copy || draft.id == null
                    val saved = store.save(layout, copy, layoutGameKey, select, physical, fold = fold)
                    layouts = store.selection(layoutGameKey, physical, fold)
                    if (select || !presetOn && saved == layouts?.effective?.id) onLayoutChanged()
                },
                done = { editing = null })
        }
        return
    }
    val selectedRow = layouts?.let { state ->
        val i = state.layouts.indexOfFirst { it.id == state.effective?.id }
        if (i < 0) 0 else i + 1 + (if (inGame || layoutGameKey != null) 1 else 0)
    } ?: 0
    val offset = if (inGame || layoutGameKey != null) 2 else 1
    val focused = if (page == Page.LAYOUTS) layouts?.layouts?.getOrNull(listFocus - offset) else null
    SeedlessScreenScaffold(
        translucent = inGame,
        title = when (page) {
            Page.MAIN -> uiContext.getString(titleId)
            Page.LAYOUTS -> uiContext.getString(R.string.layout_profile_layouts)
            Page.FILL -> uiContext.getString(R.string.presets_fill_area)
            Page.HORIZONTAL -> uiContext.getString(R.string.horizontal_alignment)
            Page.ALIGN -> uiContext.getString(R.string.common_vertical_alignment)
        },
        subtitle = when (page) {
            Page.MAIN -> if (!presetOn) uiContext.getString(R.string.presets_disabled) else uiContext.getString(R.string.common_active_3)
            Page.LAYOUTS -> uiContext.getString(titleId)
            else -> uiContext.getString(titleId)
        },
        onBack = ::goBack,
        hints = listOf(
            GamepadHint(null, uiContext.getString(R.string.common_navigate)),
            GamepadHint(uiContext.getString(R.string.button_a), uiContext.getString(R.string.common_change)),
            GamepadHint(uiContext.getString(R.string.button_b), uiContext.getString(R.string.common_back)),
        ) + if (focused == null) emptyList() else listOf(
            GamepadHint("X", uiContext.getString(R.string.layout_profile_edit)),
            GamepadHint("Y", uiContext.getString(R.string.layout_profile_delete))),
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            androidx.compose.runtime.key(page, visit.mode, page == Page.MAIN && !inGame && presetOn, page == Page.MAIN && custom, if (page == Page.MAIN) selected else null, if (page == Page.LAYOUTS) layouts else null) {
            RowCursorHost(
                onCancel = ::goBack,
                resetKey = page,
                initialRow = when (page) { Page.MAIN -> mainFocus; Page.LAYOUTS -> selectedRow; else -> 0 },
                restoreScroll = page == Page.MAIN,
                onFocus = { if (page == Page.MAIN) mainFocus = it else if (page == Page.LAYOUTS) listFocus = it },
                shortcut = { index, key ->
                    val item = if (page == Page.LAYOUTS) layouts?.layouts?.getOrNull(index - offset) else null
                    when {
                        item == null || saving -> page == Page.LAYOUTS && (key == android.view.KeyEvent.KEYCODE_BUTTON_X || key == android.view.KeyEvent.KEYCODE_BUTTON_Y)
                        key == android.view.KeyEvent.KEYCODE_BUTTON_X -> { editing = item; true }
                        key == android.view.KeyEvent.KEYCODE_BUTTON_Y -> { pending = item; true }
                        else -> false
                    }
                },
                scroll = scroll,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .centerScrollViewport(LocalCenterScroll.current)
                        .verticalScroll(scroll)
                        .padding(horizontal = 16.dp),
                ) {
                    val panelNote = DeviceProfiles.current(androidx.compose.ui.platform.LocalContext.current)?.let { uiContext.getString(R.string.presets_panel_sizes_from_the_profile, it.name) } ?: ""
                    when (page) {
                        Page.MAIN -> {
                            if (fold) {
                                SeedlessSectionLabel(uiContext.getString(R.string.fold_panel_presets))
                                listOf(R.string.fold_first_top, R.string.fold_first_bottom).forEachIndexed { i, label ->
                                    SeedlessRow(onClick = { onChange(settings.copy(fold = settings.fold.copy(order = i + 1))) }) {
                                        RowLabel(uiContext.getString(label), Modifier.weight(1f))
                                        if (settings.fold.order == i + 1) Icon(Icons.Rounded.Check, null, tint = seedless.green)
                                    }
                                }
                            }
                            if (fold || inGame || !presetOn) {
                                SeedlessRow(modifier = Modifier.padding(vertical = 3.dp),
                                    external = info(uiContext.getString(R.string.layout_profile_layouts),
                                        uiContext.getString(if (presetOn) R.string.shared_layouts_description else R.string.presets_presets_disabled_the_layout_settings_apply_as)),
                                    onClick = { page = Page.LAYOUTS }) {
                                    RowLabel(uiContext.getString(R.string.layout_profile_layouts), Modifier.weight(1f))
                                    Chevron()
                                }
                            }
                            SeedlessSectionLabel(uiContext.getString(R.string.common_preset))
                            labels.forEachIndexed { i, resource ->
                                val label = uiContext.getString(resource)
                                SeedlessRow(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    external = info(label, uiContext.getString(R.string.screen_presets_description)),
                                    onClick = { mainFocus = i + (if (fold) 3 else if (inGame || i == 0) 1 else 0); onChange(when {
                                        fold -> settings.copy(fold = settings.fold.copy(order = 0, single = ids[i]))
                                        dual -> settings.copy(dualScreenPreset = ids[i])
                                        ids[i] in 0..2 -> settings.copy(singlePanelPreset = ids[i], singleRatio = 1,
                                            singleFillW = false, singleFillH = false, singleBottomFillW = false, singleBottomFillH = false,
                                            singleAlign = 1, singleBottomAlign = 1, singleHorizontal = 1, singleBottomHorizontal = 1)
                                        else -> settings.copy(singlePanelPreset = ids[i])
                                    }) },
                                ) {
                                    RowLabel(label, Modifier.weight(1f))
                                    if (ids[i] == selected) {
                                        Icon(
                                            Icons.Rounded.Check, null,
                                            tint = seedless.green,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            SeedlessSectionLabel(uiContext.getString(R.string.common_scaling))
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_keep_ds_ratio),
                                checked = if (visit.mode != PanelMode.SINGLE) visit.ratio.value else settings.singleKeepRatio(),
                                external = info(uiContext.getString(R.string.common_keep_ds_ratio), uiContext.getString(R.string.common_each_screen_holds_256_192_inside_its_panel)),
                                onToggle = { if (visit.mode != PanelMode.SINGLE) visit.ratio.value = it else onChange(settings.copy(singleRatio = if (it) 1 else 0)) },
                            )
                            if (physical) SeedlessToggleRow(
                                label = uiContext.getString(R.string.presets_same_screen_size),
                                checked = settings.dsSameSize,
                                external = info(uiContext.getString(R.string.presets_same_screen_size), uiContext.getString(R.string.presets_both_screens_take_the_size_of_the_smaller_panel_so_they_line_up_exactly_fil) + panelNote),
                                onToggle = { onChange(settings.copy(dsSameSize = it)) },
                            )
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_integer_scale),
                                checked = if (foldActive) settings.fold.integer else if (dual) settings.integerScale else settings.singleInteger,
                                external = info(uiContext.getString(R.string.common_integer_scale), uiContext.getString(R.string.common_scales_by_a_whole_number_so_a_ds_pixel_is)),
                                onToggle = { onChange(if (foldActive) settings.copy(fold = settings.fold.copy(integer = it)) else if (dual) settings.copy(integerScale = it) else settings.copy(singleInteger = it)) },
                            )
                            Spacer(Modifier.height(10.dp))
                            if (!custom) {
                                if (!dual && selected !in listOf(4, 5, 6)) {
                                    SeedlessRow(onClick = {
                                        SettingsRepo.cycleScreenGap(uiContext)
                                        gap = SettingsRepo.screenGapDp
                                        onGapChanged()
                                    }) {
                                        RowLabel(uiContext.getString(R.string.screen_gap), Modifier.weight(1f))
                                        RowLabel(uiContext.getString(when (gap) {
                                            8 -> R.string.screen_gap_small
                                            16 -> R.string.settings_medium
                                            24 -> R.string.screen_gap_large
                                            else -> R.string.settings_off
                                        }))
                                    }
                                }
                                if (!fold) SeedlessRow(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    external = info(uiContext.getString(R.string.presets_fill_area), uiContext.getString(R.string.presets_let_each_screen_span_its_panel_even_where_the)),
                                    onClick = { page = Page.FILL },
                                ) {
                                    RowLabel(uiContext.getString(R.string.presets_fill_area), Modifier.weight(1f))
                                    Chevron()
                                }
                                SeedlessRow(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    external = info(uiContext.getString(R.string.common_vertical_alignment), uiContext.getString(R.string.presets_where_the_space_left_over_goes_on_each_panel)),
                                    onClick = { page = Page.ALIGN },
                                ) {
                                    RowLabel(uiContext.getString(R.string.common_vertical_alignment), Modifier.weight(1f))
                                    Chevron()
                                }
                                SeedlessRow(onClick = { page = Page.HORIZONTAL }) {
                                    RowLabel(uiContext.getString(R.string.horizontal_alignment), Modifier.weight(1f))
                                    Chevron()
                                }
                            }
                        }
                        Page.LAYOUTS -> layouts?.let { choices ->
                            val def = com.seedlessds.app.layouteditor.domain.model.layout.LayoutConfiguration.DEFAULT_ID
                            if (!inGame && layoutGameKey != null) LayoutChoice(uiContext.getString(R.string.layout_profile_inherit),
                                !presetOn && choices.selected == null && choices.ownTemplate == null) { choose { store.select(layoutGameKey, null, physical, fold) } }
                            LayoutChoice(uiContext.getString(R.string.layout_profile_system), !presetOn && choices.template == null && choices.effective == null && (inGame || choices.selected == def || layoutGameKey == null)) { choose { store.select(layoutGameKey, def, physical, fold) } }
                            if (inGame) LayoutChoice(uiContext.getString(R.string.pause_create_layout), false) {
                                editing = LayoutConfiguration.newCustom()
                            }
                            for (layout in choices.layouts) {
                                LayoutChoice(layout.name.orEmpty(), !presetOn && choices.effective?.id == layout.id,
                                    edit = { editing = layout }, remove = { pending = layout }) {
                                    choose { store.select(layoutGameKey, layout.id, physical, fold) }
                                }
                            }
                        } ?: Unit
                        Page.FILL -> {
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_first_region else if (dual) R.string.common_this_device else R.string.common_top_screen))
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_fill_width),
                                checked = if (dual) settings.dsIntFillW else settings.singleFillW,
                                onToggle = { onChange(if (dual) settings.copy(dsIntFillW = it) else settings.copy(singleFillW = it)) },
                            )
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_fill_height),
                                checked = if (dual) settings.dsIntFillH else settings.singleFillH,
                                onToggle = { onChange(if (dual) settings.copy(dsIntFillH = it) else settings.copy(singleFillH = it)) },
                            )
                            Spacer(Modifier.height(10.dp))
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_second_region else if (dual) R.string.common_external_display else R.string.common_bottom_screen))
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_fill_width),
                                checked = if (dual) settings.dsExtFillW else settings.singleBottomFillW,
                                onToggle = { onChange(if (dual) settings.copy(dsExtFillW = it) else settings.copy(singleBottomFillW = it)) },
                            )
                            SeedlessToggleRow(
                                label = uiContext.getString(R.string.common_fill_height),
                                checked = if (dual) settings.dsExtFillH else settings.singleBottomFillH,
                                onToggle = { onChange(if (dual) settings.copy(dsExtFillH = it) else settings.copy(singleBottomFillH = it)) },
                            )
                        }
                        Page.ALIGN -> {
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_first_region else if (dual) R.string.common_this_device else R.string.common_top_screen))
                            AlignRows(if (foldActive) settings.fold.firstY else if (dual) settings.dsIntAlign else settings.singleAlign) {
                                onChange(if (foldActive) settings.copy(fold = settings.fold.copy(firstY = it)) else if (dual) settings.copy(dsIntAlign = it) else settings.copy(singleAlign = it))
                            }
                            Spacer(Modifier.height(10.dp))
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_second_region else if (dual) R.string.common_external_display else R.string.common_bottom_screen))
                            AlignRows(if (foldActive) settings.fold.secondY else if (dual) settings.dsExtAlign else settings.singleBottomAlign) {
                                onChange(if (foldActive) settings.copy(fold = settings.fold.copy(secondY = it)) else if (dual) settings.copy(dsExtAlign = it) else settings.copy(singleBottomAlign = it))
                            }
                        }
                        Page.HORIZONTAL -> {
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_first_region else if (dual) R.string.common_this_device else R.string.common_top_screen))
                            AlignRows(if (foldActive) settings.fold.firstX else if (dual) settings.dsIntHorizontal else settings.singleHorizontal, horizontal = true) {
                                onChange(if (foldActive) settings.copy(fold = settings.fold.copy(firstX = it)) else if (dual) settings.copy(dsIntHorizontal = it) else settings.copy(singleHorizontal = it))
                            }
                            Spacer(Modifier.height(10.dp))
                            SeedlessSectionLabel(uiContext.getString(if (foldActive) R.string.fold_second_region else if (dual) R.string.common_external_display else R.string.common_bottom_screen))
                            AlignRows(if (foldActive) settings.fold.secondX else if (dual) settings.dsExtHorizontal else settings.singleBottomHorizontal, horizontal = true) {
                                onChange(if (foldActive) settings.copy(fold = settings.fold.copy(secondX = it)) else if (dual) settings.copy(dsExtHorizontal = it) else settings.copy(singleBottomHorizontal = it))
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            }
        }
    }
}

private enum class Page { MAIN, FILL, ALIGN, HORIZONTAL, LAYOUTS }

@Composable
private fun LayoutChoice(label: String, selected: Boolean, edit: (() -> Unit)? = null, remove: (() -> Unit)? = null, choose: () -> Unit) {
    SeedlessRow(modifier = Modifier.padding(vertical = 3.dp), onClick = choose) {
        RowLabel(label, Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.Check, null, tint = seedless.green, modifier = Modifier.size(20.dp))
        if (edit != null && remove != null) {
            var open by remember { mutableStateOf(false) }
            Box {
                androidx.compose.material3.IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MoreVert, androidx.compose.ui.res.stringResource(R.string.layout_profile_options), tint = seedless.text)
                }
                androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for ((labelId, action) in listOf(R.string.layout_profile_edit to edit, R.string.layout_profile_delete to remove)) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(labelId)) },
                            onClick = { open = false; action() })
                    }
                }
            }
        }
    }
}

@Composable
private fun info(title: String, description: String): @Composable () -> Unit =
    run {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    { ExternalSettingInfo(title = title, description = description, crumb = uiContext.getString(R.string.screen_presets_name)) }
}

@Composable
private fun RowLabel(text: String, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = text,
        color = seedless.text,
        fontFamily = Manrope,
        fontSize = 13.5.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        modifier = modifier.padding(end = 12.dp),
    )
}

@Composable
private fun AlignRows(selected: Int, horizontal: Boolean = false, onSelect: (Int) -> Unit) {
    val uiContext = androidx.compose.ui.platform.LocalContext.current
    val labels = if (horizontal) listOf(uiContext.getString(R.string.common_left), uiContext.getString(R.string.presets_centre), uiContext.getString(R.string.common_right)) else DualScreenPresets.alignLabels(uiContext)
    labels.forEachIndexed { i, label ->
        SeedlessRow(
            modifier = Modifier.padding(vertical = 3.dp),
            onClick = { onSelect(i) },
        ) {
            RowLabel(label, Modifier.weight(1f))
            if (i == (if (selected < 0) 1 else selected)) {
                Icon(Icons.Rounded.Check, null, tint = seedless.green, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
        tint = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.size(20.dp),
    )
}
