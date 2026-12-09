package com.seedlessds.app.layouteditor.ui.layouteditor

import android.app.Presentation
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.KeyEvent
import android.view.View
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.seedlessds.app.R
import com.seedlessds.app.layouteditor.ui.layouteditor.model.LayoutTarget

internal class SecondaryEditorPresentation(owner: View, display: Display, draft: EditorDraft) :
    Presentation(owner.context, display) {
    val manager = LayoutEditorManagerView(LayoutTarget.SECONDARY_SCREEN, draft,
        context = ContextThemeWrapper(context, R.style.LayoutEditorTheme))

    init {
        setCancelable(false)
        manager.setViewTreeLifecycleOwner(owner.findViewTreeLifecycleOwner())
        manager.setViewTreeViewModelStoreOwner(owner.findViewTreeViewModelStoreOwner())
        manager.setViewTreeSavedStateRegistryOwner(owner.findViewTreeSavedStateRegistryOwner())
        setContentView(manager)
        window?.let {
            WindowCompat.setDecorFitsSystemWindows(it, false)
            WindowCompat.getInsetsController(it, manager).hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private var releaseBackCallback: (() -> Unit)? = null

    override fun onStart() {
        super.onStart()
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val dispatcher = onBackInvokedDispatcher
            val callback = android.window.OnBackInvokedCallback { manager.handleBackNavigation() }
            dispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            releaseBackCallback = { dispatcher.unregisterOnBackInvokedCallback(callback) }
        }
    }

    override fun onStop() {
        releaseBackCallback?.invoke()
        releaseBackCallback = null
        super.onStop()
    }

    @android.annotation.SuppressLint("GestureBackNavigation")
    @Deprecated("Platform Dialog fallback; API 33 uses OnBackInvokedDispatcher")
    override fun onBackPressed() = manager.handleBackNavigation()

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        manager.handleControllerKeyDown(event) || super.onKeyDown(keyCode, event)
}
