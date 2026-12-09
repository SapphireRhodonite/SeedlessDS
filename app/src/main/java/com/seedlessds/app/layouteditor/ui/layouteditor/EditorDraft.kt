package com.seedlessds.app.layouteditor.ui.layouteditor

import com.seedlessds.app.layouteditor.domain.model.layout.*
import com.seedlessds.app.layouteditor.layoutForDisplays
import com.seedlessds.app.layouteditor.ui.layouteditor.model.LayoutBackgroundProperties
import com.seedlessds.app.layouteditor.ui.layouteditor.model.LayoutTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

internal class EditorDraft(
    private val original: LayoutConfiguration,
    private val backgroundName: suspend (UUID) -> String?,
) {
    var onLayoutRestored: (() -> Unit)? = null
        internal set

    private val configuration = MutableStateFlow(original)
    val currentLayoutConfiguration = configuration.asStateFlow()
    private val mainBackground = MutableStateFlow<LayoutBackgroundProperties?>(null)
    private val secondaryBackground = MutableStateFlow<LayoutBackgroundProperties?>(null)
    val mainScreenBackgroundProperties = mainBackground.asStateFlow()
    val secondaryScreenBackgroundProperties = secondaryBackground.asStateFlow()
    private var variant: UILayoutVariant? = null
    private var inherited: UILayout? = null

    fun activate(key: UILayoutVariant, default: UILayout): UILayout {
        variant = key
        inherited = default
        val layout = resolvedLayout()
        resetBackgroundProperties(LayoutTarget.MAIN_SCREEN)
        resetBackgroundProperties(LayoutTarget.SECONDARY_SCREEN)
        return layout
    }

    fun resolvedLayout(): UILayout {
        val fallback = checkNotNull(inherited)
        val stored = variant?.let(configuration.value::layoutForDisplays) ?: return fallback
        return UILayout(
            stored.mainScreenLayout.let { it.copy(components = it.components ?: fallback.mainScreenLayout.components) },
            stored.secondaryScreenLayout.let { it.copy(components = it.components ?: fallback.secondaryScreenLayout.components) },
        )
    }

    fun storeComponents(target: LayoutTarget, components: List<PositionedLayoutComponent>) =
        editPanel(target) { it.copy(components = components) }

    private fun editPanel(target: LayoutTarget, change: (ScreenLayout) -> ScreenLayout) {
        val key = variant ?: return
        val config = configuration.value
        val layout = config.layoutForDisplays(key) ?: UILayout(ScreenLayout(), ScreenLayout())
        val updated = when (target) {
            LayoutTarget.MAIN_SCREEN -> layout.copy(mainScreenLayout = change(layout.mainScreenLayout))
            LayoutTarget.SECONDARY_SCREEN -> layout.copy(secondaryScreenLayout = change(layout.secondaryScreenLayout))
        }
        configuration.value = config.copy(layoutVariants = config.layoutVariants + (key to updated))
    }

    private fun background(target: LayoutTarget) = when (target) {
        LayoutTarget.MAIN_SCREEN -> mainBackground
        LayoutTarget.SECONDARY_SCREEN -> secondaryBackground
    }

    fun resetBackgroundProperties(target: LayoutTarget) {
        val layout = resolvedLayout()
        val panel = if (target == LayoutTarget.MAIN_SCREEN) layout.mainScreenLayout else layout.secondaryScreenLayout
        background(target).value = LayoutBackgroundProperties(panel.backgroundId, panel.backgroundMode)
    }

    fun setBackgroundPropertiesBackgroundMode(target: LayoutTarget, mode: BackgroundMode) {
        val state = background(target)
        state.value = state.value?.copy(backgroundMode = mode)
    }

    fun setBackgroundPropertiesBackgroundId(target: LayoutTarget, id: UUID?) {
        val state = background(target)
        state.value = state.value?.copy(backgroundId = id)
    }

    fun saveBackgroundToCurrentConfiguration(target: LayoutTarget) {
        val state = background(target).value ?: return
        editPanel(target) { it.copy(backgroundId = state.backgroundId, backgroundMode = state.backgroundMode) }
    }

    fun revertLayoutChanges() {
        configuration.value = original
        onLayoutRestored?.invoke()
    }
    fun resetLayout() {
        configuration.value = configuration.value.copy(
            orientation = LayoutConfiguration.LayoutOrientation.FOLLOW_SYSTEM,
            opacity = 50, useCustomOpacity = false, layoutVariants = emptyMap(),
        )
        onLayoutRestored?.invoke()
    }

    fun setCurrentLayoutName(name: String) { configuration.value = configuration.value.copy(name = name) }
    fun getCurrentLayoutName() = configuration.value.name
    fun currentLayoutHasName() = !configuration.value.name.isNullOrEmpty()
    fun canSaveLayoutAsNew() = original.id != null
    suspend fun getBackgroundName(id: UUID) = backgroundName(id)
    fun savePropertiesToCurrentConfiguration(name: String?, orientation: LayoutConfiguration.LayoutOrientation, custom: Boolean, opacity: Int) {
        configuration.value = configuration.value.copy(name = name, orientation = orientation, useCustomOpacity = custom, opacity = opacity)
    }
}
