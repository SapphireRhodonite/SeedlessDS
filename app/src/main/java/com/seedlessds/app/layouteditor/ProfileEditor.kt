package com.seedlessds.app.layouteditor

import android.content.Intent
import com.seedlessds.app.layouteditor.backgrounds.LayoutGalleryActivity
import com.seedlessds.app.layouteditor.backgrounds.LayoutBackgrounds
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.domain.model.Point
import com.seedlessds.app.layouteditor.domain.model.layout.*
import com.seedlessds.app.layouteditor.domain.model.ui.Orientation
import com.seedlessds.app.layouteditor.impl.ScreenUnitsConverter
import com.seedlessds.app.layouteditor.impl.layout.DefaultLayoutProvider
import com.seedlessds.app.layouteditor.ui.layouteditor.EditorDraft
import com.seedlessds.app.layouteditor.ui.layouteditor.LayoutEditorSurface
import com.seedlessds.app.layouteditor.ui.layouteditor.model.LayoutTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

internal fun singlePanelVariant(size: IntSize, fold: Boolean = false) = UILayoutVariant(
    Point(size.width, size.height), Insets.Zero,
    if (size.width > size.height) Orientation.LANDSCAPE else Orientation.PORTRAIT,
    emptyList(), LayoutDisplayPair(LayoutDisplay(0, LayoutDisplay.Type.BUILT_IN, size.width, size.height), null), fold,
)

@Composable
internal fun ProfileEditor(
    initial: LayoutConfiguration,
    inherited: UILayout?,
    independentPanels: Boolean,
    fold: Boolean = false,
    save: suspend (LayoutConfiguration, Boolean) -> Unit,
    done: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<com.seedlessds.app.emu.EmulatorActivity>().firstOrNull()
    }
    var frame by remember(activity) { mutableStateOf<com.seedlessds.app.emu.EditorLcdFrame?>(null) }
    var loading by remember(activity) { mutableStateOf(activity != null) }
    LaunchedEffect(activity) {
        if (activity != null) {
            frame = kotlinx.coroutines.withTimeoutOrNull(3000) {
                kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
                    activity.editorFrame { if (continuation.isActive) continuation.resumeWith(Result.success(it)) }
                }
            }
            loading = false
        }
    }
    if (loading) {
        androidx.activity.compose.BackHandler(onBack = done)
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    val backgrounds = remember(context) { LayoutBackgrounds(context) }
    val draft = remember(initial) { EditorDraft(initial) { id -> backgrounds.get(id)?.name } }
    var galleryTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(LayoutTarget.MAIN_SCREEN) }
    val displays = if (independentPanels) rememberEditorDisplays() else null
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            draft.setBackgroundPropertiesBackgroundId(galleryTarget,
                result.data?.getStringExtra("selected")?.let(UUID::fromString))
        }
    }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        if (size.width <= 0 || size.height <= 0) return@Box
        val variant = remember(size, displays, fold) { displays?.variant(size) ?: singlePanelVariant(size, fold) }
        val fallback = remember(inherited, variant, context) {
            (if (displays == null) inherited else null) ?: DefaultLayoutProvider(context, ScreenUnitsConverter(context)).buildDefaultLayout(variant)
        }
        LayoutEditorSurface(draft, displays?.secondary, variant, fallback, frame,
            onBackgroundPicker = { target, id -> galleryTarget = target; picker.launch(Intent(context, LayoutGalleryActivity::class.java).putExtra("selected", id?.toString())) },
            onSave = { copy ->
                if (!saving) {
                    saving = true
                    scope.launch {
                        try {
                            val layout = draft.currentLayoutConfiguration.value
                            val resolved = draft.resolvedLayout()
                            save(layout.copy(layoutVariants = layout.layoutVariants + (variant to resolved)), copy)
                            done()
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: LayoutNameExistsException) {
                            Toast.makeText(context, context.getString(R.string.layout_editor_layout_name) + ": " + context.getString(R.string.library_already_exists), Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                            Toast.makeText(context, R.string.layout_profile_storage_error, Toast.LENGTH_SHORT).show()
                        } finally {
                            saving = false
                        }
                    }
                }
            }, onExit = { if (!saving) done() })
    }
}
