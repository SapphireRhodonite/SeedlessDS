package com.seedlessds.app.emu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seedlessds.app.R
import java.util.Locale

@Composable
internal fun titleLabel(kind: TitleKind?) = stringResource(when (kind) {
    TitleKind.EXACT -> R.string.mp_exact_title
    TitleKind.COMPATIBLE -> R.string.mp_compatible_title
    TitleKind.EXPERIMENTAL -> R.string.mp_experimental_title
    null -> R.string.mp_missing_game
})

@Composable
private fun edition(game: LibraryGame): String {
    val id = game.cartridge ?: return ""
    val region = if (PokemonFamily.of(id.gameCode) != null) when (id.gameCode.last()) {
        'D' -> Locale.GERMAN.displayLanguage
        'F' -> Locale.FRENCH.displayLanguage
        'I' -> Locale.ITALIAN.displayLanguage
        'J' -> Locale.JAPANESE.displayLanguage
        'K' -> Locale.KOREAN.displayLanguage
        'S' -> Locale.forLanguageTag("es").displayLanguage
        'P' -> "EUR"
        else -> Locale.ENGLISH.displayLanguage
    } else null
    return listOfNotNull(region, id.gameCode, stringResource(R.string.mp_revision, id.revision)).joinToString(" · ")
}

@Composable
internal fun GuestTitleActions(titles: GuestTitles, primary: FocusRequester, stack: Boolean, buttonWidth: Dp) {
    val choose = remember { FocusRequester() }
    val other = remember { FocusRequester() }
    var source by remember(titles) { mutableStateOf<FocusRequester?>(null) }
    var before by remember(titles) { mutableStateOf<LibraryGame?>(null) }
    val interactive = LocalMultiplayerInteractive.current
    LaunchedEffect(titles, interactive, titles.selected, stack) {
        if (interactive) {
            withFrameNanos { }
            val target = source?.takeIf { titles.selected == before } ?: if (titles.selected != null) primary else if (titles.pokemon) choose else other
            target.requestFocus()
            source = null
        }
    }
    val buttons: @Composable () -> Unit = {
        val button = Modifier.width(buttonWidth).heightIn(min = 48.dp)
        if (titles.pokemon) {
            MenuTile({ before = titles.selected; source = choose; titles.open(TitlePicker.COMPATIBLE) },
                button.focusRequester(choose), label = stringResource(R.string.mp_choose_compatible)) {
                TileTitle(stringResource(R.string.mp_compatible_short), Modifier.clearAndSetSemantics { },
                    size = 13.sp, lines = Int.MAX_VALUE)
            }
        }
        MenuTile({ before = titles.selected; source = other; titles.open(TitlePicker.OTHER) },
            button.focusRequester(other), label = stringResource(R.string.mp_other_games)) {
            TileTitle(stringResource(R.string.mp_other_games), Modifier.clearAndSetSemantics { },
                size = 13.sp, lines = Int.MAX_VALUE)
        }
    }
    if (stack) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { buttons() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { buttons() }
    }
}

@Composable
internal fun GuestTitlePicker(titles: GuestTitles, games: List<LibraryGame>, select: (LibraryGame, Boolean) -> Unit) {
    val picker = titles.picker ?: return
    val pending = titles.pending
    val other = picker == TitlePicker.OTHER
    val listState = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    var last by remember { mutableStateOf<LibraryGame?>(null) }
    if (pending != null) {
        ConfirmOverlay(
            stringResource(R.string.mp_try_title),
            pending.name + "\n" + edition(pending) + "\n\n" + stringResource(R.string.mp_try_warning),
            listOf(stringResource(R.string.mp_cancel) to titles::cancel,
                stringResource(R.string.mp_try_game) to { select(pending, true) }),
            titles::cancel,
        )
        return
    }
    val options = remember(games, titles, other) {
        games.filter {
            val kind = titleKind(titles.host, it.cartridge)
            kind != null && (other || kind != TitleKind.EXPERIMENTAL)
        }.sortedBy { it.cartridge?.gameCode != titles.host }
    }
    val visible = remember(options, query) {
        options.filter { it.name.contains(query, true) || it.cartridge!!.gameCode.contains(query, true) }
    }
    val focus = remember { FocusRequester() }
    val target = last?.takeIf { it in visible } ?: visible.firstOrNull()
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(options) {
        if (!searching) {
            if (target != null) listState.scrollToItem(visible.indexOf(target))
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val limit = (maxHeight - 212.dp).coerceAtLeast(86.dp)
        MultiplayerSheet(titles::cancel, Modifier.widthIn(max = 560.dp)) {
            TileTitle(stringResource(if (other) R.string.mp_other_games else R.string.mp_choose_compatible), lines = 3)
            if (titles.error) Text(stringResource(R.string.mp_selection_changed), color = seedless.goldText)
            if (options.size > 6) SearchField(query, { query = it }, options.size, searching,
                Modifier.fillMaxWidth().onFocusChanged { searching = it.isFocused })
            if (visible.isEmpty()) Text(stringResource(R.string.mp_no_local_titles), color = seedless.text2)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = limit), state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(visible, key = { it.uri.toString() }) { game ->
                    MenuTile({ last = game; select(game, false) },
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).then(if (game == target) Modifier.focusRequester(focus) else Modifier),
                        selected = titles.selected?.uri == game.uri) {
                        Column(Modifier.weight(1f)) {
                            TileTitle(game.name, size = 15.sp, lines = 3)
                            Text(edition(game), fontSize = 13.sp, color = seedless.text2)
                            if (!other) Text(titleLabel(titleKind(titles.host, game.cartridge)), fontSize = 12.sp, color = seedless.goodText)
                        }
                    }
                }
            }
            MenuTile(titles::cancel, Modifier.fillMaxWidth().heightIn(min = 44.dp)
                .then(if (target == null) Modifier.focusRequester(focus) else Modifier)) {
                TileTitle(stringResource(R.string.mp_cancel))
            }
        }
    }
}
