package my.nighttalker.sidea

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

enum class WelcomeState(val heading: String, val detail: String, val action: String) {
    Permission("Your music, offline.", "Allow access to music and audio to find songs on this phone. Your files stay here.", "Find my music"),
    Settings("Music access is off", "Open Permissions in app settings and allow access to music and audio.", "Open settings"),
    Empty("No songs yet", "Copy audio files into your phone’s Music folder, then scan again.", "Scan again"),
    Error("Couldn't open your library", "Check your music access and try again.", "Try again"),
}

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CatLogo(Modifier.size(42.dp))
        Column {
            Text(stringResource(R.string.app_name), fontWeight = FontWeight.Black, fontSize = 23.sp,
                lineHeight = 25.sp, letterSpacing = (-.8).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.app_version), color = Muted, fontSize = 11.sp,
                lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = .45.sp)
        }
    }
}

@Composable
fun Welcome(state: WelcomeState, onClick: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val height = maxHeight
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = height).fillMaxWidth().padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.align(Alignment.Start)) { Brand() }
            Column(Modifier.padding(vertical = 46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                RecordArt()
                Spacer(Modifier.height(28.dp))
                Text(state.heading, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-1).sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text(state.detail, Modifier.widthIn(max = 316.dp), color = Muted, textAlign = TextAlign.Center)
            }
            Button(onClick, Modifier.widthIn(max = 380.dp).fillMaxWidth().heightIn(min = 58.dp)) {
                Icon(Icons.Rounded.LibraryMusic, null)
                Spacer(Modifier.width(10.dp))
                Text(state.action, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LibraryScreen(
    tracks: List<Track>, player: Player, state: Playback, favorites: Set<String>,
    toggleFavorite: (String) -> Unit, modifier: Modifier,
    profile: SoundProfile, openSound: () -> Unit,
) {
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(tracks, favorites, onlyFavorites, query) {
        tracks.matching(query, favorites, onlyFavorites)
    }
    val list = rememberLazyListState()
    LaunchedEffect(query, onlyFavorites) { list.scrollToItem(0) }
    fun closeSearch() { searching = false; query = "" }
    BackHandler(searching) { closeSearch() }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                    singleLine = true, placeholder = { Text("Song, artist or album") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(16.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ))
                IconButton(::closeSearch) { Icon(Icons.Rounded.Close, "Close search") }
            } else {
                Brand(Modifier.weight(1f))
                Row {
                    IconButton(openSound) {
                        Icon(Icons.Rounded.Equalizer, "PureSound, ${profile.title}",
                            tint = if (profile == SoundProfile.ORIGINAL) TextInk else Accent)
                    }
                    IconButton({ searching = true }) { Icon(Icons.Rounded.Search, "Search songs") }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    if (!searching) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                            .background(Brush.linearGradient(listOf(Color(0xffffdfce), Color(0xffffd3e3)))),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(0.43f).padding(start = 18.dp, top = 14.dp, bottom = 14.dp)) {
                                Text("My music", fontWeight = FontWeight.ExtraBold, fontSize = 23.sp,
                                    lineHeight = 26.sp, letterSpacing = (-.7).sp)
                                Text(if (tracks.size == 1) "1 song" else "${tracks.size} songs",
                                    fontSize = 14.sp, color = TextInk.copy(alpha = .79f))
                            }
                            CatParade(Modifier.weight(.57f).height(95.dp).padding(end = 12.dp)
                                .align(Alignment.Bottom))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        listOf("Songs", "Favorites").forEachIndexed { index, name ->
                            val selected = onlyFavorites == (index == 1)
                            Row(Modifier.clickable { onlyFavorites = index == 1 }.heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (selected) {
                                    Canvas(Modifier.size(24.dp)) { squareAt(0f, 0f, size.width) { paw(Accent) } }
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(name, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp,
                                    color = if (selected) Accent else Muted)
                            }
                        }
                    }
                    if (results.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button({ player.startQueue(results) }, Modifier.weight(1f).heightIn(min = 50.dp),
                                contentPadding = PaddingValues(8.dp)) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Text("Play all", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                            FilledTonalButton({ player.startQueue(results, shuffled = true) },
                                Modifier.weight(1f).heightIn(min = 50.dp), contentPadding = PaddingValues(8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(Panel, TextInk)) {
                                Icon(Icons.Rounded.Shuffle, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
            if (results.isEmpty()) item {
                Text(when {
                    query.isNotBlank() -> "No matches. Try another song, artist or album."
                    onlyFavorites -> "Tap the heart beside a song to save it here."
                    else -> "No songs found on this phone."
                }, Modifier.fillMaxWidth().padding(36.dp), color = Muted, textAlign = TextAlign.Center)
            }
            itemsIndexed(results, key = { _, song -> song.uri }) { index, song ->
                Row(Modifier.fillMaxWidth().clickable { player.startQueue(results, index) }
                    .padding(start = 22.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Cover(song.uri, Modifier.size(58.dp))
                    SongLabel(song.title, song.artist, Modifier.weight(1f).padding(horizontal = 14.dp), state.id == song.uri)
                    Text(formatTime(song.durationMs), color = Muted, fontSize = 13.sp)
                    Heart(song.uri in favorites) { toggleFavorite(song.uri) }
                }
            }
        }
    }
}

@Composable
fun Heart(saved: Boolean, onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (saved) "Remove from favorites" else "Add to favorites",
            tint = if (saved) Accent else Muted)
    }
}

@Composable
fun SongLabel(title: String, artist: String, modifier: Modifier, active: Boolean = false, large: Boolean = false) {
    Column(modifier) {
        Text(title, fontWeight = FontWeight.Bold, maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (large) 26.sp else 16.sp, lineHeight = if (large) 30.sp else 21.sp,
            color = if (active) Accent else TextInk)
        Text(artist, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = if (large) 17.sp else 14.sp)
    }
}
