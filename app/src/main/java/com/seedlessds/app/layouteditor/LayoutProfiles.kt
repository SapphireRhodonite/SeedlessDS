package com.seedlessds.app.layouteditor

import android.content.Context
import com.seedlessds.app.emu.OptionalLayoutTemplate
import com.google.gson.Gson
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutComponent
import com.seedlessds.app.layouteditor.domain.model.layout.LayoutConfiguration
import com.seedlessds.app.layouteditor.impl.dtos.layout.LayoutConfigurationDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

internal class LayoutNameExistsException : IllegalArgumentException()

internal class LayoutProfiles(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("layout_profiles", Context.MODE_PRIVATE)

    data class Selection(val layouts: List<LayoutConfiguration>, val selected: UUID?, val effective: LayoutConfiguration?, val template: Int?, val ownTemplate: Int?)

    private fun key(game: String?) = game?.let { "game:$it" } ?: "global"

    private fun slot(game: String?, dual: Boolean, fold: Boolean = false) = (if (fold) "fold:" else if (dual) "dual:" else "single:") + key(game)

    suspend fun selection(game: String? = null, dual: Boolean? = null, fold: Boolean = false): Selection = withContext(Dispatchers.IO) {
        lock.withLock {
            val layouts = read().filter { layout ->
                dual == null || when (layout.panelMode) {
                    "FOLD" -> fold
                    "DUAL" -> dual && !fold
                    "SINGLE" -> !dual && !fold
                    null -> layout.layoutVariants.keys.any { (it.displays.secondaryScreenDisplay != null) == dual && (dual || it.foldInterior == fold) }
                    else -> false
                }
            }
            fun id(scope: String?): UUID? {
                val field = if (dual == null) key(scope) else slot(scope, dual, fold)
                val name = if (fold || prefs.contains(field)) field else key(scope)
                return prefs.getString(name, null)?.let { value ->
                    if (value == LayoutConfiguration.DEFAULT_ID.toString()) LayoutConfiguration.DEFAULT_ID
                    else layouts.firstOrNull { it.id.toString() == value }?.id
                }
            }
            fun template(scope: String?) = if (fold || dual != null && prefs.contains(slot(scope, dual, fold))) null else prefs.getInt("template:" + key(scope), -1).takeIf { it in 0..2 || it == 4 }
            val localTemplate = template(game)
            val chosen = id(game)
            val effective = chosen ?: id(null)
            val activeTemplate = localTemplate ?: if (chosen == null) template(null) else null
            Selection(layouts, chosen, layouts.firstOrNull { it.id == effective }.takeIf { activeTemplate == null },
                activeTemplate, localTemplate)
        }
    }

    suspend fun select(game: String?, id: UUID?, dual: Boolean, fold: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            require(id == null || id == LayoutConfiguration.DEFAULT_ID || read().any { it.id == id })
            commit(prefs.edit().putString(slot(game, dual, fold), id?.toString().orEmpty()))
        }
    }

    suspend fun selectTemplate(game: String?, value: Int) = withContext(Dispatchers.IO) {
        require(OptionalLayoutTemplate.supports(value))
        lock.withLock {
            commit(prefs.edit().putInt("template:" + key(game), value).remove(key(game)))
        }
    }

    suspend fun save(layout: LayoutConfiguration, copy: Boolean, game: String?, select: Boolean, dual: Boolean, isolateGame: Boolean = false, fold: Boolean = false): UUID =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val shared = isolateGame && layout.id != null && prefs.all.any { (owner, value) ->
                    owner != slot(game, dual, fold) && owner != "profiles" && value == layout.id.toString()
                }
                val id = if (copy || shared) UUID.randomUUID() else layout.id ?: UUID.randomUUID()
                val layouts = read().associateByTo(LinkedHashMap()) { it.id }
                require(layout.panelMode == null || layout.panelMode == (if (fold) "FOLD" else if (dual) "DUAL" else "SINGLE"))
                val saved = layout.copy(id = id, panelMode = if (fold) "FOLD" else layout.panelMode)
                if (layouts[id]?.name != saved.name || !layouts.containsKey(id)) requireUniqueName(layouts.values, saved)
                layouts[id] = saved
                val editor = prefs.edit().putString("profiles", encode(layouts.values))
                if (select) editor.putString(slot(game, dual, fold), id.toString())
                commit(editor)
                id
            }
        }

    suspend fun remove(id: UUID) = withContext(Dispatchers.IO) {
        lock.withLock { commit(prefs.edit().putString("profiles", encode(read().filterNot { it.id == id }))) }
    }

    suspend fun merge(incoming: List<LayoutConfiguration>, restoreConflicts: Set<UUID> = emptySet()) = withContext(Dispatchers.IO) {
        lock.withLock {
            val layouts = read().associateByTo(LinkedHashMap()) { it.id }
            for (item in incoming) {
                require(item.id != null && item.id != LayoutConfiguration.DEFAULT_ID)
                val existing = layouts[item.id]
                require(existing == null || existing == item)
                if (existing == null) requireUniqueName(layouts.values, item, restoreConflicts)
                layouts[item.id] = item
            }
            commit(prefs.edit().putString("profiles", encode(layouts.values)))
        }
    }

    private fun requireUniqueName(layouts: Collection<LayoutConfiguration>, item: LayoutConfiguration, allowed: Set<UUID> = emptySet()) {
        val name = item.name ?: return
        if (layouts.any { it.id != item.id && it.id !in allowed && it.name == name }) throw LayoutNameExistsException()
    }

    private fun commit(editor: android.content.SharedPreferences.Editor) {
        if (!editor.commit()) throw IOException("Unable to save layout")
    }

    private fun read() = decode(prefs.getString("profiles", "[]") ?: "[]")

    companion object {
        private val gson = Gson()
        private val lock = Mutex()

        fun encode(layouts: Collection<LayoutConfiguration>): String =
            gson.toJson(layouts.map(LayoutConfigurationDto::fromModel))

        fun decode(json: String): List<LayoutConfiguration> {
            val layouts = requireNotNull(gson.fromJson(json, Array<LayoutConfigurationDto>::class.java)).map { it.toModel() }
            require(layouts.all { it.id != null } && layouts.distinctBy { it.id }.size == layouts.size)
            for (layout in layouts) {
                require(layout.opacity in 0..100)
                for ((variant, panels) in layout.layoutVariants) {
                    require(variant.uiSize.x > 0 && variant.uiSize.y > 0)
                    for (panel in listOf(panels.mainScreenLayout, panels.secondaryScreenLayout)) {
                        val components = panel.components.orEmpty()
                        require(components.size <= LayoutComponent.entries.size && components.distinctBy { it.component }.size == components.size)
                        require(components.all { it.rect.width > 0 && it.rect.height > 0 && it.alpha in 0f..1f })
                    }
                }
            }
            return layouts
        }
    }
}
