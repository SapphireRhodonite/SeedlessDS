package com.seedlessds.app.emu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.seedlessds.app.AppLog
import com.seedlessds.app.BuildConfig

internal enum class PokemonFamily(val unit: Int) {
    IV(0), V(2);

    companion object {
        fun of(code: String): PokemonFamily? {
            if (code.length != 4) return null
            return when (code.take(3)) {
                "ADA", "APA", "CPU", "IPK", "IPG" -> IV.takeIf { code[3] in "DEFIJKPS" }
                "IRA", "IRB", "IRD", "IRE" -> V.takeIf { code[3] in "DFIJKOS" }
                else -> null
            }
        }
    }
}

internal enum class TitleKind { EXACT, COMPATIBLE, EXPERIMENTAL }

private val cartridgeCode = Regex("[A-Z0-9]{4}")

internal fun titleKind(host: String, id: CartridgeId?): TitleKind? {
    if (id == null || id.revision !in 0..255 || (id.unitCode != 0 && id.unitCode != 2)) return null
    val family = PokemonFamily.of(id.gameCode)
    if (family != null && id.unitCode != family.unit) return null
    if (host.matches(cartridgeCode) && host == id.gameCode) return TitleKind.EXACT
    if (family != null && family == PokemonFamily.of(host)) return TitleKind.COMPATIBLE
    return TitleKind.EXPERIMENTAL
}

internal data class GuestKey(val room: String, val game: MultiplayerRoom.Game)

internal fun MultiplayerRoom.State?.guestKey(): GuestKey? {
    if (this == null || !linked || closed || role != MultiplayerRoom.Role.GUEST ||
        info?.play != MultiplayerRoom.Play.ROM) return null
    return GuestKey(info.code, info.game ?: return null)
}

internal enum class TitlePicker { COMPATIBLE, OTHER }

internal class GuestTitles(val key: GuestKey) {
    val host = key.game.code
    val pokemon = PokemonFamily.of(host) != null
    var selected by mutableStateOf<LibraryGame?>(null)
        private set
    var kind by mutableStateOf<TitleKind?>(null)
        private set
    var picker by mutableStateOf<TitlePicker?>(null)
        private set
    var pending by mutableStateOf<LibraryGame?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var error by mutableStateOf(false)
        private set
    private var launched = false
    private var generation: Int? = null
    private var serial = 0
    private var explicit = false

    val ready get() = selected != null && kind != TitleKind.EXPERIMENTAL && picker == null && !checking

    fun log(stage: String, game: LibraryGame? = selected, type: TitleKind? = kind) {
        if (!SettingsRepo.global.appLogFile) return
        fun code(value: String?) = value?.takeIf(cartridgeCode::matches) ?: "-"
        val id = game?.cartridge
        AppLog.i("GuestTitleDiag", "version=${BuildConfig.VERSION_NAME} mode=rom role=guest " +
            "host=${code(host)} local=${code(id?.gameCode)} rev=${id?.revision ?: "-"} " +
            "selection=${type?.name ?: "NONE"} stage=$stage")
    }

    fun open(list: TitlePicker) {
        if (launched || checking) return
        picker = list
        error = false
    }

    fun cancel() {
        if (picker == null) return
        log("cancel", pending ?: selected, if (pending != null) TitleKind.EXPERIMENTAL else kind)
        serial++
        checking = false
        if (pending != null) pending = null else picker = null
    }

    private fun invalidate(game: LibraryGame, type: TitleKind?) {
        log("file_unavailable_or_changed", game, type)
        error = true
        if (game.uri == selected?.uri) {
            selected = null
            kind = null
            explicit = true
        }
    }

    suspend fun refresh(games: List<LibraryGame>, valid: suspend (LibraryGame) -> Boolean) {
        val ticket = serial
        val previous = selected
        if (previous != null) {
            if (!valid(previous) && ticket == serial) invalidate(previous, kind)
        } else if (!explicit) {
            val exact = games.filter { titleKind(host, it.cartridge) == TitleKind.EXACT }
            for (game in exact.sortedBy { it.fileName != key.game.file }) {
                val ok = valid(game)
                if (ticket != serial || explicit) return
                if (ok) {
                    selected = game
                    kind = TitleKind.EXACT
                    log("default")
                    break
                }
            }
        }
    }

    suspend fun select(game: LibraryGame, confirm: Boolean, valid: suspend (LibraryGame) -> Boolean) {
        val list = picker ?: return
        if (checking || launched || (if (confirm) pending != game else pending != null)) return
        val actual = titleKind(host, game.cartridge) ?: return
        if (list == TitlePicker.COMPATIBLE && actual == TitleKind.EXPERIMENTAL) return
        val type = if (list == TitlePicker.OTHER) TitleKind.EXPERIMENTAL else actual
        val ticket = ++serial
        checking = true
        try {
            val ok = valid(game)
            if (ticket != serial) return
            if (!ok) {
                pending = null
                invalidate(game, type)
            } else if (type == TitleKind.EXPERIMENTAL && !confirm) {
                pending = game
                log("confirmation_required", game, type)
            } else {
                explicit = true
                selected = game
                kind = type
                pending = null
                picker = null
                error = false
                log(if (confirm) "confirmed" else "selected")
            }
        } finally {
            if (ticket == serial) checking = false
        }
    }

    fun resumed() { launched = false }

    suspend fun launch(remote: Int?, allowed: () -> Boolean, valid: suspend (LibraryGame) -> Boolean,
        open: (LibraryGame) -> Unit) {
        if (remote != null) {
            if (generation?.let { remote <= it } == true) return
            generation = remote
        }
        if (!allowed() || picker != null || checking || launched) {
            log("start_blocked")
            return
        }
        val game = selected
        if (game == null || (remote != null && kind == TitleKind.EXPERIMENTAL)) {
            log(if (game == null) "choice_required" else "manual_open_required")
            return
        }
        serial++
        checking = true
        try {
            if (!valid(game)) invalidate(game, kind)
            else if (allowed() && selected == game) {
                launched = true
                log("launch_requested")
                open(game)
            }
        } finally {
            checking = false
        }
    }
}
