package com.seedlessds.app.layouteditor

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutConfiguration
import com.seedlessds.app.layouteditor.ui.layouts.ui.LayoutsScreenContent
import com.seedlessds.app.layouteditor.ui.theme.MelonTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
internal fun ProfileSettings(game: String?, settings: com.seedlessds.app.emu.DsSettings, onSelectionChanged: suspend () -> Unit, onBack: () -> Unit) {
    val visit = com.seedlessds.app.emu.rememberPanelVisit(settings.extDisplayType == 0)
    val fold = visit.mode == com.seedlessds.app.emu.PanelMode.FOLD
    val independentPanels = visit.mode == com.seedlessds.app.emu.PanelMode.DUAL
    val preset = if (fold) settings.fold.order != 0 || settings.fold.single >= 0 else if (independentPanels) settings.dualScreenPreset != 0 else com.seedlessds.app.emu.OptionalLayoutTemplate.supports(settings.singlePanelPreset)
    val context = LocalContext.current
    val store = remember(context) { LayoutProfiles(context) }
    val scope = rememberCoroutineScope()
    var selection by remember(game, visit.mode) { mutableStateOf<LayoutProfiles.Selection?>(null) }
    var editing by remember(game, visit.mode) { mutableStateOf<LayoutConfiguration?>(null) }
    val deletedConflicts = remember { mutableMapOf<UUID, Set<UUID>>() }
    fun refresh(action: suspend () -> Unit = {}) {
        scope.launch {
            try {
                action()
                selection = store.selection(game, independentPanels, fold)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                Toast.makeText(context, R.string.layout_profile_storage_error, Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(store, game, visit.mode) { refresh() }
    BackHandler(onBack = onBack)
    editing?.let { current ->
        ProfileEditor(current, null, independentPanels, fold,
            save = { layout, copy ->
                val saved = store.save(layout, copy, game, copy || current.id == null, independentPanels, fold = fold)
                if (saved == store.selection(game, independentPanels, fold).effective?.id) onSelectionChanged()
            },
            done = { editing = null; refresh() })
        return
    }
    val data = selection ?: return
    val back by rememberUpdatedState(onBack)
    DisposableEffect(Unit) {
        val route: (Int) -> Boolean = { key ->
            if (com.seedlessds.app.emu.MenuKeyRouter.isCancel(key)) { back(); true } else false
        }
        com.seedlessds.app.emu.MenuKeyRouter.handler = route
        onDispose {
            if (com.seedlessds.app.emu.MenuKeyRouter.handler === route) com.seedlessds.app.emu.MenuKeyRouter.handler = null
        }
    }
    val default = LayoutConfiguration.newCustom().copy(id = LayoutConfiguration.DEFAULT_ID,
        name = stringResource(R.string.layout_profile_system), type = LayoutConfiguration.LayoutType.DEFAULT)
    val inherit = default.copy(id = null, name = stringResource(R.string.layout_profile_inherit))
    MelonTheme {
        LayoutsScreenContent(
            layouts = (if (game == null) listOf(default) else listOf(inherit, default)) + data.layouts,
            selectedLayoutId = if (preset) null else data.selected ?: if (game == null) LayoutConfiguration.DEFAULT_ID else null,
            markSelection = !preset,
            onLayoutSelected = { id ->
                refresh {
                    store.select(game, id, independentPanels, fold)
                    onSelectionChanged()
                }
            },
            onCreateLayout = { editing = LayoutConfiguration.newCustom() },
            onEditLayout = { id -> editing = data.layouts.firstOrNull { it.id == id } },
            onDeleteLayout = { layout -> layout.id?.let { id -> refresh {
                deletedConflicts[id] = store.selection().layouts.filter { it.id != id && it.name == layout.name }.mapNotNull { it.id }.toSet()
                store.remove(id)
                if (!preset && id == data.effective?.id) onSelectionChanged()
            } } },
            onUndoDelete = { layout -> refresh { store.merge(listOf(layout), layout.id?.let { deletedConflicts[it] }.orEmpty()) } },
            onBackClick = onBack,
        )
    }
}

@Composable
internal fun rememberProfileTransfers(): Pair<() -> Unit, () -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { LayoutProfiles(context) }
    fun transfer(work: suspend () -> Unit) {
        scope.launch {
            val message = try {
                withContext(Dispatchers.IO) { work() }
                R.string.layout_profile_transfer_complete
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: LayoutNameExistsException) {
                Toast.makeText(context, context.getString(R.string.layout_editor_layout_name) + ": " + context.getString(R.string.library_already_exists), Toast.LENGTH_SHORT).show()
                return@launch
            }
            catch (_: Exception) { R.string.layout_profile_storage_error }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) transfer {
            val json = requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() }
            store.merge(LayoutProfiles.decode(json))
        }
    }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) transfer {
            val json = LayoutProfiles.encode(store.selection().layouts)
            requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(json) }
        }
    }
    return { read.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } to { write.launch("layouts.json") }
}
