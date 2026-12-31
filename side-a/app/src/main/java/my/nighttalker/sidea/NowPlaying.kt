package my.nighttalker.sidea

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import kotlinx.coroutines.delay

@Composable
fun MiniPlayer(player: Player, state: Playback, modifier: Modifier = Modifier, expand: () -> Unit) {
    Surface(
        onClick = expand, modifier = Modifier.fillMaxWidth().padding(12.dp).then(modifier),
        shape = RoundedCornerShape(20.dp), color = Panel,
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(state.id.orEmpty(), Modifier.size(48.dp))
            SongLabel(state.title, if (state.error) "Can't play this file" else state.artist,
                Modifier.weight(1f).padding(horizontal = 12.dp))
            PlayButton(player, state)
            NextButton(player, state)
        }
    }
}

@Composable
internal fun NextButton(player: Player, state: Playback, next: () -> Unit = player::seekToNextMediaItem) {
    IconButton(next, enabled = state.hasNext) {
        Icon(Icons.Rounded.SkipNext, "Next song", Modifier.size(32.dp))
    }
}

@Composable
internal fun PlayButton(player: Player, state: Playback, large: Boolean = false) {
    val pending = DashPlayback.advancing
    val playing = state.playing || pending
    FilledIconButton({
        if (pending) DashPlayback.cancelAdvance() else player.togglePlayback()
    }, Modifier.size(if (large) 76.dp else 48.dp)) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (playing) "Pause" else "Play", Modifier.size(if (large) 42.dp else 28.dp))
    }
}

@Composable
fun NowPlaying(
    player: Player, state: Playback, saved: Boolean, favorite: () -> Unit,
    profile: SoundProfile, openSound: () -> Unit, collapse: () -> Unit,
) {
    var dash by rememberSaveable { mutableStateOf(false) }
    if (dash) {
        LifecycleResumeEffect(player) {
            DashPlayback.setDashVisible(true)
            onPauseOrDispose { DashPlayback.setDashVisible(false) }
        }
    }
    BackHandler(dash) { dash = false }
    val zoom = remember { Animatable(if (dash) 1f else 0f) }
    val motion = remember { DashMotion(zoom.asState()) }
    LaunchedEffect(dash) {
        motion.entering = dash
        // A back press during takeoff only retraces the distance already covered.
        val duration = if (dash) 1200 * (1f - zoom.value) else 840 * zoom.value
        if (duration > 0f) zoom.animateTo(if (dash) 1f else 0f,
            tween(duration.toInt(), easing = LinearEasing))
    }
    val scroll = rememberScrollState()
    val albumVisible by remember { derivedStateOf { zoom.value < 1f } }
    val dashVisible by remember { derivedStateOf { zoom.value > 0f } }
    Box(Modifier.fillMaxSize().background(Cream)) {
        if (!dash || albumVisible) {
            AlbumPlayer(player, state, saved, favorite, profile, openSound, collapse, motion, scroll) {
                dash = true
            }
        }
        if (dash || dashVisible) {
            DashPlayer(player, state, saved, favorite, openSound, motion) { dash = false }
        }
    }
}

// Measure the two layouts before applying any transforms. Both versions of
// the paw slider follow the same path, even on devices with tall system bars.
internal class DashMotion(private val zoom: State<Float>) {
    val progress get() = zoom.value
    val amount get() = smoothTurn(progress / .69f)
    // The close-up fills the cover. Keep the smaller render target for the run.
    val portrait by lazy { KittenSprite(720) }
    var entering by mutableStateOf(false)
    var music by mutableStateOf(DjBeat())
    var cover by mutableStateOf(Rect.Zero)
    var albumSlider by mutableFloatStateOf(0f)
    var deckTop by mutableFloatStateOf(0f)
    val distance get() = deckTop - albumSlider
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun AlbumPlayer(
    player: Player, state: Playback, saved: Boolean, favorite: () -> Unit,
    profile: SoundProfile, openSound: () -> Unit, collapse: () -> Unit, motion: DashMotion,
    scroll: ScrollState, openDash: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = Cream) {
        BoxWithConstraints(
            Modifier.windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                .background(Brush.verticalGradient(listOf(Color(0xffffe2e6), Cream, Cream))),
            contentAlignment = Alignment.TopCenter,
        ) {
            val slide = Modifier.graphicsLayer {
                translationY = motion.distance * motion.amount
                alpha = (1.65f - motion.amount * 3.6f).coerceIn(0f, 1f)
            }
            val artSize = minOf(370.dp, maxWidth - 70.dp, (maxHeight - 420.dp).coerceAtLeast(140.dp))
            Column(Modifier.widthIn(max = 500.dp).fillMaxWidth().verticalScroll(scroll)
                .heightIn(min = maxHeight).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth().graphicsLayer {
                    translationY = -size.height * motion.amount
                    alpha = (1f - 2.8f * motion.amount).coerceAtLeast(0f)
                }, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(collapse) { Icon(Icons.Rounded.KeyboardArrowDown, "Back to library", Modifier.size(30.dp)) }
                    Spacer(Modifier.weight(1f))
                    Text("✦   Now playing   ✦", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.weight(1f))
                    Heart(saved, favorite)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.size(artSize + 12.dp).graphicsLayer {
                    alpha = (1f - motion.amount * 2f).coerceAtLeast(0f)
                }.background(Color.White, RoundedCornerShape(38.dp))
                    .padding(6.dp).onGloballyPositioned {
                        motion.cover = Rect(it.positionInRoot(), it.size.toSize())
                    }.clip(RoundedCornerShape(32.dp))) {
                    DjBooth(state, motion)
                }
                Row(slide.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(openSound, Modifier.weight(1f, fill = false), contentPadding = PaddingValues(5.dp)) {
                        Icon(Icons.Rounded.Equalizer, "PureSound", Modifier.size(20.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(profile.title, Modifier.weight(1f, fill = false), maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp))
                    }
                    FilledTonalButton(
                        onClick = openDash,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null,
                            Modifier.size(19.dp), tint = Accent)
                        Spacer(Modifier.width(5.dp))
                        Text("Cat Dash", fontWeight = FontWeight.Bold)
                    }
                }
                SongLabel(state.title, state.artist, slide.fillMaxWidth().padding(horizontal = 8.dp), large = true)
                if (state.error) Text("Can't play this file. Try another song.", color = Accent)
                Box(Modifier.onGloballyPositioned {
                    motion.albumSlider = it.positionInRoot().y
                }.graphicsLayer {
                    translationY = motion.distance * motion.amount
                    alpha = ((.57f - motion.amount) * 7f).coerceIn(0f, 1f)
                }) { Timeline(player, state, player::seekTo) }
                Row(slide.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ player.shuffleModeEnabled = !state.shuffle }) {
                        Icon(Icons.Rounded.Shuffle, if (state.shuffle) "Turn shuffle off" else "Turn shuffle on",
                            tint = if (state.shuffle) Accent else Muted)
                    }
                    IconButton(player::seekToPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous song", Modifier.size(32.dp))
                    }
                    PlayButton(player, state, large = true)
                    NextButton(player, state)
                    IconButton({
                        player.repeatMode = when (state.repeat) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    }) {
                        Icon(if (state.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            when (state.repeat) {
                                Player.REPEAT_MODE_ALL -> "Repeat one song"
                                Player.REPEAT_MODE_ONE -> "Turn repeat off"
                                else -> "Repeat all songs"
                            }, tint = if (state.repeat == Player.REPEAT_MODE_OFF) Muted else Accent)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Timeline(player: Player, state: Playback, seek: (Long) -> Unit, compact: Boolean = false) {
    var position by remember(state.id) { mutableLongStateOf(player.currentPosition) }
    var dragging by remember(state.id) { mutableStateOf<Float?>(null) }
    DisposableEffect(player, state.id) {
        val observer = object : Player.Listener {
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
            ) {
                position = newPosition.positionMs
            }
        }
        player.addListener(observer)
        onDispose { player.removeListener(observer) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(player, state.id, state.playing, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                position = player.currentPosition
                delay(if (state.playing) 50L else 500L)
            }
        }
    }
    val time = dragging ?: position.toFloat()
    Column {
        ChoirSlider(time, state.duration, compact = compact, playing = state.playing && player.isPlaying && dragging == null,
            onSeek = { dragging = it },
            onSeekFinished = {
                dragging?.let { position = it.toLong(); seek(position) }
                dragging = null
            },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(time.toLong()), color = Muted, fontSize = 13.sp)
            Text(formatTime(state.duration), color = Muted, fontSize = 13.sp)
        }
    }
}
