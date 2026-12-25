package app.noctorium.tv

import app.noctorium.language.t
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import app.noctorium.domain.Track
import app.noctorium.domain.isArtistPage
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import app.noctorium.playback.RepeatMode
import app.noctorium.settings.AccentPreset
import app.noctorium.radio.Mood
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.FontChoice
import app.noctorium.settings.nowPlayingBackdrop
import app.noctorium.settings.SetupStep
import app.noctorium.settings.ThemePreset
import app.noctorium.settings.onAccent
import app.noctorium.settings.resolvedAccent
import app.noctorium.settings.themeColours
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** The pages a TV moves between, in the order the side of the screen lists them. */
enum class TvPage(label: String, val icon: ImageVector) {
    NOW_PLAYING("Now playing", Icons.Filled.MusicNote),
    HOME("Home", Icons.Filled.Home),
    SEARCH("Search", Icons.Filled.Search),
    LIBRARY("Library", Icons.Filled.LibraryMusic),
    QUEUE("Queue", Icons.AutoMirrored.Filled.QueueMusic),
    RADIO("Radio", Icons.Filled.Radio),
    TOGETHER("Listen together", Icons.Filled.Groups),
    SETTINGS("Settings", Icons.Filled.Settings),
    ;

    private val labelInEnglish = label
    val label: String get() = t(labelInEnglish)
}

/** A list of songs opened from a card -- a playlist -- with what playing one of them does. */
private class OpenedList(
    val title: String,
    val subtitle: String?,
    val load: suspend () -> List<Track>,
    val play: (startAt: Track?, songs: List<Track>) -> Unit,
    /** Rows of cards under the songs, once they are read: an artist's albums and playlists. */
    val rows: (suspend (List<Track>) -> List<TvRow>)? = null,
)

/** The TV's colours: the theme's, or with Noctorium's first theme on as it comes, the ones the TV has always had. */
internal class TvColours(val page: Color, val raised: Color, val accent: Color, val onAccent: Color, val quiet: Color, val ink: Color) {
    companion object {
        val OWN = TvColours(Color(0xFF08070C), Color(0xFF16141F), Color(0xFF9D7BFF), Color.Black, Color(0xFFB4AFC4), Color.White)

        fun of(preferences: NoctoriumPreferences): TvColours {
            if (preferences.theme == ThemePreset.NOCTORIUM_NIGHT && preferences.accent == AccentPreset.THEME) return OWN
            val theme = preferences.themeColours()
            // No cover's colour here: an accent that follows the artwork is the theme's own.
            val accent = preferences.resolvedAccent(null)
            return TvColours(Color(theme.background), Color(theme.card), Color(accent), Color(onAccent(accent)), Color(theme.subtext), Color(theme.text))
        }
    }
}

private val LocalColours = staticCompositionLocalOf { TvColours.OWN }
private val Page: Color @Composable get() = LocalColours.current.page
private val Raised: Color @Composable get() = LocalColours.current.raised
private val Accent: Color @Composable get() = LocalColours.current.accent
private val OnAccent: Color @Composable get() = LocalColours.current.onAccent
private val Quiet: Color @Composable get() = LocalColours.current.quiet
private val Ink: Color @Composable get() = LocalColours.current.ink

@Composable
private fun TvTheme(colours: TvColours, font: FontChoice = FontChoice.DEFAULT, content: @Composable () -> Unit) = CompositionLocalProvider(LocalColours provides colours) { MaterialTheme(
    typography = remember(font) { tvTypography(font) },
    colorScheme = darkColorScheme(
        primary = Accent,
        onPrimary = OnAccent,
        surface = Raised,
        onSurface = Ink,
        background = Page,
        onBackground = Ink,
        border = Accent,
    ),
    content = content,
) }

/**
 * Noctorium on a television: a list of pages down the left, moved through with the remote's arrows, and the page on
 * the right. Back goes from an opened playlist to its page, and from any page to Home.
 *
 * @param openPhoneScreens Noctorium's own screens, for what a TV page does not do: signing in to the services, and
 * settings.
 */
@Composable
fun NoctoriumTv(music: TvMusic, openPhoneScreens: () -> Unit, modifier: Modifier = Modifier) {
    val preferences by music.look.collectAsState(NoctoriumPreferences())
    TvTheme(TvColours.of(preferences), preferences.font) {
        if (preferences.setupDone) TvScreens(music, openPhoneScreens, modifier) else TvSetup(music, preferences, modifier)
    }
}

/** The first-time setup on a TV: the quick way only (look, moods, done), each step's choices moved through with the remote. */
@Composable
private fun TvSetup(music: TvMusic, preferences: NoctoriumPreferences, modifier: Modifier) {
    val steps = listOf(SetupStep.LOOK, SetupStep.TASTE, SetupStep.DONE)
    var at by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[at]
    val first = remember(step) { FocusRequester() }
    LaunchedEffect(step) { withFrameNanos { }; runCatching { first.requestFocus() } }
    BackHandler(enabled = at > 0) { at-- }
    Column(modifier.fillMaxSize().background(Page).padding(horizontal = 96.dp, vertical = 56.dp)) {
        Text(t("Step {0} of {1}", at + 1, steps.size).uppercase(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Accent)
        Spacer(Modifier.height(8.dp))
        Text(step.title, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(step.about, fontSize = 19.sp, color = Quiet, modifier = Modifier.width(820.dp).padding(top = 8.dp, bottom = 28.dp))
        val choice: @Composable (String, Boolean, String, Modifier, () -> Unit) -> Unit = { text, on, tag, extra, onClick ->
            Surface(
                onClick = onClick,
                modifier = extra.testTag(tag),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (on) Accent else Raised,
                    contentColor = if (on) OnAccent else Ink,
                    focusedContainerColor = Ink,
                    focusedContentColor = Page,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            ) { Text(text, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            when (step) {
                SetupStep.LOOK -> items(SetupStep.themes) { theme ->
                    choice(theme.displayName, preferences.theme == theme, "setup-theme:${theme.name}", if (theme == SetupStep.themes.first()) Modifier.focusRequester(first) else Modifier) {
                        music.setTheme(theme)
                    }
                }
                SetupStep.TASTE -> items(Mood.entries) { mood ->
                    choice(mood.label, mood in preferences.taste.moods, "setup-mood:${mood.name}", if (mood == Mood.entries.first()) Modifier.focusRequester(first) else Modifier) {
                        music.toggleTasteMood(mood)
                    }
                }
                else -> {}
            }
        }
        Spacer(Modifier.height(36.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (step == SetupStep.DONE) {
                val label = if (preferences.taste.isEmpty) t("Start listening") else t("Play my first mix")
                choice(label, true, "setup-next", Modifier.focusRequester(first)) { music.startFirstMix() }
            } else {
                choice(t("Next"), true, "setup-next", Modifier) { at++ }
                choice(t("Skip setup"), false, "setup-skip", Modifier) { music.finishSetup() }
            }
        }
    }
}

@Composable
private fun TvScreens(music: TvMusic, openPhoneScreens: () -> Unit, modifier: Modifier) {
    var page by rememberSaveable { mutableStateOf(TvPage.HOME) }
    var opened by remember { mutableStateOf<OpenedList?>(null) }
    val playback by music.playback.collectAsState()
    val search = remember { TvSearchState() }

    BackHandler(enabled = opened != null || page != TvPage.HOME) {
        if (opened != null) opened = null else page = TvPage.HOME
    }

    val go: (TvPage) -> Unit = { page = it; opened = null }
    val played: () -> Unit = { go(TvPage.NOW_PLAYING) }
    val openTile: (TvTile, (TvTile.Song) -> Unit) -> Unit = { tile, playSong ->
        when (tile) {
            is TvTile.Song -> { playSong(tile); played() }
            is TvTile.ServicePlaylist -> opened = OpenedList(
                tile.title,
                tile.subtitle,
                { music.playlistTracks(tile.playlist) },
                { start, songs -> music.playPlaylist(tile.playlist, songs, start) },
                rows = if (tile.playlist.isArtistPage()) {
                    { songs -> music.artistSections(tile.playlist, songs).map { section -> TvRow(section.title, null, section.playlists.map { TvTile.ServicePlaylist(it) }) } }
                } else {
                    null
                },
            )
            is TvTile.LocalList -> opened = OpenedList(tile.title, tile.subtitle, { tile.playlist.tracks }, play = { start, _ ->
                music.playLocalPlaylist(tile.playlist, start)
            })
        }
    }

    Row(modifier.fillMaxSize().background(Page)) {
        SideList(page, playback, go)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val list = opened
            if (list != null) {
                SongListPage(list, { tile -> openTile(tile) { music.playFromHome(it.track, it.among) } }) { start, songs -> list.play(start, songs); played() }
            } else {
                when (page) {
                    TvPage.NOW_PLAYING -> NowPlayingPage(music, go) { track ->
                        music.artistPage(track)?.let { page -> openTile(TvTile.ServicePlaylist(page)) {} }
                    }
                    TvPage.HOME -> HomePage(music) { tile -> openTile(tile) { music.playFromHome(it.track, it.among) } }
                    TvPage.SEARCH -> SearchPage(music, search, played) { tile -> openTile(tile) { music.playFromSearch(it.track, it.among) } }
                    TvPage.LIBRARY -> LibraryPage(music) { tile -> openTile(tile) { music.playRecent(it.track, it.among) } }
                    TvPage.QUEUE -> QueuePage(music, played)
                    TvPage.RADIO -> RadioPage(music) { station -> music.playStation(station); played() }
                    TvPage.TOGETHER -> TogetherPage(music)
                    TvPage.SETTINGS -> SettingsPage(openPhoneScreens)
                }
            }
        }
    }
}

// --- The side ---

@Composable
private fun SideList(page: TvPage, playback: PlaybackState, go: (TvPage) -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(
        Modifier.width(232.dp).fillMaxHeight().background(Raised.copy(alpha = .55f)).padding(horizontal = 16.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Noctorium", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(start = 12.dp, bottom = 20.dp))
        val pages = TvPage.entries.filter { it != TvPage.NOW_PLAYING || playback.track != null }
        pages.forEach { entry ->
            Surface(
                onClick = { go(entry) },
                modifier = Modifier.fillMaxWidth().testTag("page:${entry.name}").let { if (entry == TvPage.HOME) it.focusRequester(first) else it },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (entry == page) Accent.copy(alpha = .22f) else Color.Transparent,
                    contentColor = if (entry == page) Ink else Quiet,
                    focusedContainerColor = Ink,
                    focusedContentColor = Page,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(entry.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(entry.label, fontSize = 17.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        playback.track?.let { track ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
                Cover(track.artworkUrl, Modifier.size(44.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(track.title, fontSize = 13.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(statusLine(playback), fontSize = 12.sp, color = Quiet, maxLines = 1)
                }
            }
        }
    }
}

internal fun statusLine(playback: PlaybackState): String = when (playback.status) {
    PlaybackStatus.PLAYING -> t("Playing")
    PlaybackStatus.PAUSED -> t("Paused")
    PlaybackStatus.RESOLVING -> t("Loading…")
    PlaybackStatus.ERROR -> t("Couldn't play")
    PlaybackStatus.IDLE -> t("Stopped")
}

// --- Pieces ---

@Composable
private fun Cover(url: String?, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Raised), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Quiet.copy(alpha = .5f))
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun PageTitle(text: String, subtitle: String? = null) {
    Column(Modifier.padding(bottom = 18.dp)) {
        Text(text, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Ink)
        subtitle?.let { Text(it, fontSize = 16.sp, color = Quiet) }
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 18.sp, color = Quiet, modifier = Modifier.padding(vertical = 12.dp))

@Composable
private fun TileCard(tile: TvTile, onClick: () -> Unit, size: Int = 176, modifier: Modifier = Modifier) {
    Column(Modifier.width(size.dp)) {
        Card(
            onClick = onClick,
            modifier = modifier.size(size.dp).testTag("tile:${tile.key}"),
            shape = CardDefaults.shape(RoundedCornerShape(14.dp)),
            scale = CardDefaults.scale(focusedScale = 1.08f),
            border = CardDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Ink), shape = RoundedCornerShape(14.dp))),
        ) {
            Cover(tile.artworkUrl, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(10.dp))
        Text(tile.title, fontSize = 15.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        tile.subtitle?.let { Text(it, fontSize = 13.sp, color = Quiet, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun TileRow(row: TvRow, onTile: (TvTile) -> Unit) {
    Column(Modifier.padding(bottom = 26.dp)) {
        Text(row.title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        row.subtitle?.let { Text(it, fontSize = 14.sp, color = Quiet) }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)) {
            items(row.tiles, key = { it.key }) { tile -> TileCard(tile, { onTile(tile) }) }
        }
    }
}

@Composable
private fun RowsPage(title: String, rows: List<TvRow>, empty: String, onTile: (TvTile) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 48.dp)) {
        item { PageTitle(title) }
        if (rows.isEmpty()) item { Note(empty) }
        items(rows, key = { it.title }) { row -> TileRow(row, onTile) }
    }
}

@Composable
private fun SongLine(number: String, track: Track, note: String?, highlighted: Boolean, onClick: () -> Unit, tag: String) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (highlighted) Accent.copy(alpha = .18f) else Color.Transparent,
            contentColor = Ink,
            focusedContainerColor = Ink,
            focusedContentColor = Page,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(number, fontSize = 15.sp, modifier = Modifier.width(36.dp))
            Cover(track.artworkUrl, Modifier.size(48.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(note, track.artistLine.ifBlank { null }).joinToString(" · "), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            track.durationMs?.let { Text(clock(it), fontSize = 14.sp) }
        }
    }
}

// --- Pages ---

@Composable
private fun HomePage(music: TvMusic, onTile: (TvTile) -> Unit) {
    val ui by music.ui.collectAsState()
    LaunchedEffect(Unit) { if (ui.homeSections.isEmpty() && !ui.homeLoading) music.refreshHome() }
    val rows = homeRows(ui)
    RowsPage(
        t("Home"),
        rows,
        if (ui.homeLoading) t("Loading Home…") else t("Nothing on Home yet. Sign in to a service under Settings, and Home fills with its music."),
        onTile,
    )
}

@Composable
private fun LibraryPage(music: TvMusic, onTile: (TvTile) -> Unit) {
    val ui by music.ui.collectAsState()
    val library by music.library.collectAsState()
    RowsPage(t("Library"), libraryRows(ui, library), t("Nothing here yet: songs you play, and your playlists, show here."), onTile)
}

@Composable
private fun SongListPage(list: OpenedList, onTile: (TvTile) -> Unit, play: (Track?, List<Track>) -> Unit) {
    val songs by produceState<List<Track>?>(null, list) { value = runCatching { list.load() }.getOrDefault(emptyList()) }
    val rows by produceState(emptyList<TvRow>(), list, songs) {
        val loaded = songs ?: return@produceState
        value = list.rows?.let { read -> runCatching { read(loaded) }.getOrDefault(emptyList()) }.orEmpty()
    }
    val first = remember { FocusRequester() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { PageTitle(list.title, list.subtitle) }
        val loaded = songs
        when {
            loaded == null -> item { Note(t("Loading…")) }
            loaded.isEmpty() -> item { Note(t("No songs in this playlist could be read.")) }
            else -> {
                item {
                    Surface(
                        onClick = { play(null, loaded) },
                        modifier = Modifier.padding(bottom = 14.dp).focusRequester(first).testTag("play-all"),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = Accent, contentColor = OnAccent, focusedContainerColor = Ink, focusedContentColor = Page),
                    ) {
                        Row(Modifier.padding(horizontal = 22.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(t("Play"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
                }
                items(loaded.withIndex().toList(), key = { (i, t) -> "$i:${t.queueKey}" }) { (i, track) ->
                    SongLine("${i + 1}", track, null, false, { play(track, loaded) }, "song:${track.queueKey}")
                }
            }
        }
        // An artist's albums and playlists, under their songs.
        items(rows, key = { "row:" + it.title }) { row ->
            Box(Modifier.padding(top = 22.dp)) { TileRow(row, onTile) }
        }
    }
}

/** What was searched for and found, kept while the TV moves to other pages and back. */
internal class TvSearchState {
    var query by mutableStateOf("")
    var searched by mutableStateOf<String?>(null)
    var results by mutableStateOf<List<Track>>(emptyList())
    var artists by mutableStateOf<List<app.noctorium.domain.Playlist>>(emptyList())
    var playlists by mutableStateOf<List<app.noctorium.domain.Playlist>>(emptyList())
    var loading by mutableStateOf(false)

    /** Counts the searches, so the first result is given the remote's focus once for each, when it arrives. */
    var runs by mutableStateOf(0)
    var focusedRun = 0
}

@Composable
private fun SearchPage(music: TvMusic, search: TvSearchState, played: () -> Unit, onTile: (TvTile) -> Unit) {
    val scope = rememberCoroutineScope()
    val field = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val run = {
        val text = search.query.trim()
        if (text.isNotEmpty()) {
            // Out of the way of what was found: the TV's keyboard covers half the screen.
            keyboard?.hide()
            if (music.playsAsLink(text)) {
                // A link, played at once when the listener has said so in Settings: no Link page in between.
                music.playLink(text)
                played()
            } else {
                search.loading = true
                search.searched = text
                scope.launch {
                    val artists = async { runCatching { music.searchArtists(text) }.getOrDefault(emptyList()) }
                    val playlists = async { runCatching { music.searchPlaylists(text) }.getOrDefault(emptyList()) }
                    search.results = runCatching { music.search(text) }.getOrDefault(emptyList())
                    search.artists = artists.await()
                    search.playlists = playlists.await()
                    search.loading = false
                    search.runs++
                }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 32.dp)) {
        PageTitle(t("Search"))
        BasicTextField(
            value = search.query,
            onValueChange = { search.query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Ink),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { run() }),
            modifier = Modifier.fillMaxWidth().focusRequester(field).testTag("search-field"),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Raised).padding(horizontal = 20.dp, vertical = 16.dp)) {
                    if (search.query.isEmpty()) Text(t("Songs, artists…"), color = Quiet, style = MaterialTheme.typography.titleLarge)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(24.dp))
        // The artists first, as cards that open their songs, then the songs, then playlists.
        val artistKeys = search.artists.map { it.playlistKey }.toSet()
        val tiles = search.artists.take(8).map { TvTile.ServicePlaylist(it) } +
            search.results.map { TvTile.Song(it, search.results) } +
            search.playlists.filter { it.playlistKey !in artistKeys }.take(12).map { TvTile.ServicePlaylist(it) }
        when {
            search.loading -> Note(t("Searching…"))
            search.searched != null && tiles.isEmpty() -> Note(t("Nothing found for “{0}”.", search.searched))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(176.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(4.dp, 8.dp, 4.dp, 48.dp),
            ) {
                itemsIndexed(tiles, key = { _, tile -> tile.key }) { i, tile ->
                    TileCard(tile, { onTile(tile) }, modifier = if (i == 0) Modifier.focusRequester(firstResult) else Modifier)
                }
            }
        }
    }
    LaunchedEffect(Unit) { if (search.query.isEmpty()) runCatching { field.requestFocus() } }
    // The remote's focus onto what was found: hiding the keyboard leaves it nowhere, and the arrows with it.
    LaunchedEffect(search.runs) {
        if (search.runs != search.focusedRun && (search.results.isNotEmpty() || search.artists.isNotEmpty())) {
            search.focusedRun = search.runs
            withFrameNanos { }
            runCatching { firstResult.requestFocus() }
        }
    }
}

@Composable
private fun QueuePage(music: TvMusic, played: () -> Unit) {
    val queue by music.queue.collectAsState()
    val lines = queueLines(queue)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { PageTitle(t("Queue")) }
        if (lines.isEmpty()) item { Note(t("Nothing queued. Pick a song from Home, Search or your Library.")) }
        var headed = false
        lines.forEachIndexed { n, line ->
            if (line.suggestion && !headed) {
                headed = true
                item(key = "autoplay") {
                    Text(t("Autoplay{0}", (queue.suggestionsFrom?.let { t(" · from {0}", it) } ?: "")), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                }
            }
            item(key = "${line.suggestion}:${line.index}:${line.track.queueKey}") {
                SongLine(
                    if (line.nowPlaying) "▶" else "${n + 1}",
                    line.track,
                    if (line.nowPlaying) t("Playing now") else null,
                    line.nowPlaying,
                    {
                        if (line.suggestion) music.playSuggestion(line.index) else music.jumpToQueueItem(line.index)
                        played()
                    },
                    "queue:${line.suggestion}:${line.index}",
                )
            }
        }
    }
}

@Composable
private fun RadioPage(music: TvMusic, play: (Track) -> Unit) {
    val stations by produceState<List<Track>?>(null) { value = runCatching { music.stations() }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 32.dp)) {
        PageTitle(t("Radio"), t("The most listened-to stations where you are"))
        val list = stations
        when {
            list == null -> Note(t("Finding stations…"))
            list.isEmpty() -> Note(t("No stations could be found. Is the TV online?"))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(176.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(4.dp, 8.dp, 4.dp, 48.dp),
            ) {
                items(list, key = { it.queueKey }) { station -> TileCard(TvTile.Song(station, list), { play(station) }) }
            }
        }
    }
}

@Composable
private fun NowPlayingPage(music: TvMusic, go: (TvPage) -> Unit, openArtist: (Track) -> Unit) {
    val playback by music.playback.collectAsState()
    val queue by music.queue.collectAsState()
    val track = playback.track
    val playButton = remember { FocusRequester() }
    val backdrop = music.look.collectAsState(NoctoriumPreferences()).value.nowPlayingBackdrop
    Box(Modifier.fillMaxSize()) {
        if (track?.artworkUrl != null && backdrop.onTv) {
            TvMovingBackdrop(track.artworkUrl!!, backdrop, Page, Accent)
        } else if (track?.artworkUrl != null) {
            AsyncImage(model = track.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, alpha = .16f, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Page.copy(alpha = .4f), Page))))
        }
        if (track == null) {
            Column(Modifier.padding(40.dp)) {
                PageTitle(t("Now playing"))
                Note(t("Nothing is playing."))
            }
            return@Box
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.artworkUrl, Modifier.size(260.dp))
            Spacer(Modifier.width(36.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                // The artist's name opens their page on the song's service, as their songs.
                Surface(
                    onClick = { openArtist(track) },
                    modifier = Modifier.testTag("artist"),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = Quiet, focusedContainerColor = Ink, focusedContentColor = Page),
                ) {
                    Text(track.artistLine, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                track.album?.title?.let { Text(it, fontSize = 17.sp, color = Quiet.copy(alpha = .8f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.height(30.dp))
                Progress(playback)
                if (playback.status == PlaybackStatus.ERROR) {
                    Text(playback.errorMessage ?: t("This song couldn't be played."), fontSize = 15.sp, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.Filled.Shuffle, t("Shuffle"), lit = queue.shuffleEnabled) { music.toggleShuffle() }
                    RoundButton(Icons.Filled.SkipPrevious, t("Previous")) { music.previous() }
                    RoundButton(
                        if (playback.status == PlaybackStatus.PLAYING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playback.status == PlaybackStatus.PLAYING) t("Pause") else t("Play"),
                        big = true,
                        modifier = Modifier.focusRequester(playButton),
                    ) { music.togglePlayback() }
                    RoundButton(Icons.Filled.SkipNext, t("Next")) { music.next() }
                    RoundButton(
                        if (queue.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        when (queue.repeatMode) { RepeatMode.OFF -> t("Repeat"); RepeatMode.ALL -> t("Repeating all"); RepeatMode.ONE -> t("Repeating this song") },
                        lit = queue.repeatMode != RepeatMode.OFF,
                    ) { music.cycleRepeat() }
                }
                Spacer(Modifier.height(24.dp))
                queueLines(queue).firstOrNull { !it.nowPlaying }?.let { next ->
                    Surface(
                        onClick = { go(TvPage.QUEUE) },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = Quiet, focusedContainerColor = Ink, focusedContentColor = Page),
                    ) {
                        Text(t("Up next: {0} · {1}", next.track.title, next.track.artistLine), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
    LaunchedEffect(track != null) { if (track != null) runCatching { playButton.requestFocus() } }
}

@Composable
private fun Progress(playback: PlaybackState) {
    val duration = playback.durationMs.takeIf { it > 0 } ?: playback.track?.durationMs ?: 0
    val fraction = if (duration > 0) (playback.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ink.copy(alpha = .18f))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Accent))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(if (playback.status == PlaybackStatus.RESOLVING) t("Loading…") else clock(playback.positionMs), fontSize = 14.sp, color = Quiet)
        Spacer(Modifier.weight(1f))
        if (duration > 0) Text(clock(duration), fontSize = 14.sp, color = Quiet)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, big: Boolean = false, lit: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(if (big) 66.dp else 50.dp).testTag("button:$label"),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (big) Accent else Ink.copy(alpha = .1f),
            contentColor = if (big) OnAccent else if (lit) Accent else Ink,
            focusedContainerColor = Ink,
            focusedContentColor = Page,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(if (big) 34.dp else 24.dp))
        }
    }
}

/** A room with other people: made here or joined by its code, and, in one, who is there. */
@Composable
private fun TogetherPage(music: TvMusic) {
    val together by music.together.collectAsState()
    val account by music.account.collectAsState()
    var code by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 32.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { PageTitle(t("Listen together"), together.says) }
        together.message?.let { item { Text(it, fontSize = 18.sp, color = Accent) } }
        val view = together.view
        if (view == null && !account.signedIn) {
            item { Note(t("Rooms are for people with a Noctorium account. Sign in under Settings.")) }
        } else if (view == null) {
            item { PillButton(t("Start a room"), "together:start") { if (!together.busy) music.startRoom() } }
            item {
                BasicTextField(
                    value = code,
                    onValueChange = { code = it.take(12) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = Ink),
                    cursorBrush = SolidColor(Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { music.joinRoom(code) }),
                    modifier = Modifier.width(420.dp).testTag("together:code"),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Raised).padding(horizontal = 20.dp, vertical = 16.dp)) {
                            if (code.isEmpty()) Text(t("Room code"), color = Quiet, style = MaterialTheme.typography.titleLarge)
                            inner()
                        }
                    },
                )
            }
            item { PillButton(t("Join"), "together:join") { if (!together.busy) music.joinRoom(code) } }
        } else {
            item { Text(view.code, fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Accent) }
            item { Note(t("Join at listen.noctorium.xyz or in any Noctorium, with this code.")) }
            items(view.members, key = { it.id }) { member ->
                Text(if (member.host) t("{0} (host)", member.name) else member.name, fontSize = 20.sp, color = Ink)
            }
            if (together.isHost) item {
                PillButton(if (view.room.everyone) t("Keep the controls to yourself") else t("Give everyone the controls"), "together:everyone") { music.setRoomForEveryone(!view.room.everyone) }
            }
            item { PillButton(t("Leave"), "together:leave", music::leaveRoom) }
        }
    }
}

@Composable
private fun PillButton(text: String, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(containerColor = Accent, contentColor = OnAccent, focusedContainerColor = Ink, focusedContentColor = Page),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}

@Composable
private fun SettingsPage(openPhoneScreens: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 32.dp)) {
        PageTitle(t("Settings"))
        Text(
            t("Signing in to your services, and Noctorium's settings, are on Noctorium's full screens. They work with the remote too."),
            fontSize = 18.sp, color = Quiet, modifier = Modifier.width(720.dp),
        )
        Spacer(Modifier.height(20.dp))
        Surface(
            onClick = openPhoneScreens,
            modifier = Modifier.testTag("open-phone-screens"),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
            colors = ClickableSurfaceDefaults.colors(containerColor = Accent, contentColor = OnAccent, focusedContainerColor = Ink, focusedContentColor = Page),
        ) {
            Text(t("Open sign-in and settings"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
        }
        Spacer(Modifier.height(36.dp))
        Text(t("From your phone"), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Text(
            t("Noctorium on a phone or computer on the same network finds this TV under Connect, and can play on it and drive it from there."),
            fontSize = 16.sp, color = Quiet, modifier = Modifier.width(720.dp).padding(top = 6.dp),
        )
    }
}
