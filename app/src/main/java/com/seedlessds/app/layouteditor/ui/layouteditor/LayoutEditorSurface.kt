package com.seedlessds.app.layouteditor.ui.layouteditor

import android.view.ContextThemeWrapper
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.seedlessds.app.layouteditor.layoutForDisplays
import com.seedlessds.app.R
import com.seedlessds.app.emu.MenuKeyRouter
import com.seedlessds.app.layouteditor.domain.model.layout.*
import com.seedlessds.app.layouteditor.ui.layouteditor.model.LayoutTarget
import java.util.UUID

@Composable
internal fun LayoutEditorSurface(
    draft: EditorDraft,
    secondaryDisplay: android.view.Display?,
    variant: UILayoutVariant,
    inherited: UILayout,
    frame: com.seedlessds.app.emu.EditorLcdFrame?,
    onBackgroundPicker: (LayoutTarget, UUID?) -> Unit,
    onSave: (copy: Boolean) -> Unit,
    onExit: () -> Unit,
) {
    val save by rememberUpdatedState(onSave)
    val exit by rememberUpdatedState(onExit)
    val picker by rememberUpdatedState(onBackgroundPicker)
    var manager by remember { mutableStateOf<LayoutEditorManagerView?>(null) }
    val owner = androidx.compose.ui.platform.LocalView.current
    var secondary by remember { mutableStateOf<LayoutEditorManagerView?>(null) }
    key(draft) {
        AndroidView(factory = { context ->
            LayoutEditorManagerView(LayoutTarget.MAIN_SCREEN, draft, context = ContextThemeWrapper(context, R.style.LayoutEditorTheme)).also { manager = it }
        }, modifier = Modifier.fillMaxSize())
    }

    DisposableEffect(manager, secondaryDisplay, variant, inherited) {
        val main = manager ?: return@DisposableEffect onDispose {}
        val presentation = secondaryDisplay?.takeIf { it.isValid }?.let { SecondaryEditorPresentation(owner, it, draft) }
        val panels = listOfNotNull(LayoutTarget.MAIN_SCREEN to main,
            presentation?.let { LayoutTarget.SECONDARY_SCREEN to it.manager })
        fun flush() {
            for ((target, view) in panels) {
                val canvas = view.layoutEditorView
                if (canvas.isModifiedByUser()) draft.storeComponents(target, canvas.buildCurrentLayout())
            }
        }
        fun restore() {
            val layout = draft.activate(variant, inherited)
            for ((target, view) in panels) view.layoutEditorView.instantiateLayout(layout, target)
        }
        val actions = object : LayoutEditorManagerView.LayoutEditorManagerListener {
            override fun openBackgroundPicker(layoutTarget: LayoutTarget, selectedBackgroundId: UUID?) = picker(layoutTarget, selectedBackgroundId)
            override fun onStoreLayoutChanges() = flush()
            override fun onSaveLayoutAndExit() { flush(); save(false) }
            override fun onSaveLayoutAsNewAndExit() { flush(); save(true) }
            override fun onExit() = exit()
        }
        panels.forEach { (_, view) -> view.listener = actions }
        if (presentation != null) com.seedlessds.app.emu.ExternalInfoController.reservePanel(presentation, secondaryDisplay.displayId)
        try { presentation?.show() } catch (_: android.view.WindowManager.InvalidDisplayException) {
            presentation?.dismiss()
        }
        secondary = presentation?.takeIf { it.isShowing }?.manager
        restore()
        draft.onLayoutRestored = ::restore
        onDispose {
            flush()
            draft.onLayoutRestored = null
            panels.forEach { (_, view) -> view.listener = null }
            secondary = null
            presentation?.dismiss()
            if (presentation != null) com.seedlessds.app.emu.ExternalInfoController.reservePanel(presentation, null)
        }
    }
    SideEffect {
        manager?.layoutEditorView?.setFrame(frame)
        secondary?.layoutEditorView?.setFrame(frame)
    }
    val config by draft.currentLayoutConfiguration.collectAsState()
    val layout = config.layoutForDisplays(variant)
    EditorBackground(manager, layout?.mainScreenLayout)
    EditorBackground(secondary, layout?.secondaryScreenLayout)
    DisposableEffect(manager) {
        val view = manager ?: return@DisposableEffect onDispose {}
        val route: (Int) -> Boolean = { key ->
            if (key == KeyEvent.KEYCODE_BACK) {
                view.handleBackNavigation()
                true
            } else {
                view.handleControllerKeyDown(KeyEvent(KeyEvent.ACTION_DOWN, key))
            }
        }
        MenuKeyRouter.handler = route
        onDispose { if (MenuKeyRouter.handler === route) MenuKeyRouter.handler = null }
    }
    BackHandler { manager?.handleBackNavigation() }
}

@Composable
private fun EditorBackground(view: LayoutEditorManagerView?, panel: ScreenLayout?) {
    LaunchedEffect(view, panel?.backgroundId, panel?.backgroundMode) {
        if (view == null) return@LaunchedEffect
        val store = com.seedlessds.app.layouteditor.backgrounds.LayoutBackgrounds(view.context)
        val image = panel?.backgroundId?.let { store.get(it) }
        if (image == null) view.imageBackground.setImageDrawable(null)
        else view.updateBackground(com.seedlessds.app.layouteditor.domain.model.RuntimeBackground(image, panel.backgroundMode))
    }
}
