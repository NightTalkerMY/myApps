package my.nighttalker.sidea

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player

@Composable
private fun ImmersiveBars() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val bars = WindowCompat.getInsetsController(window, view)
        val previous = bars.systemBarsBehavior
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.systemBarsBehavior = previous
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
internal fun DashPlayer(
    player: Player, state: Playback, saved: Boolean, favorite: () -> Unit,
    openSound: () -> Unit, motion: DashMotion, exit: () -> Unit,
) {
    ImmersiveBars()
    var manual by rememberSaveable { mutableStateOf(false) }
    val game = if (manual) {
        rememberSaveable(state.id, DashPlayback.round, saver = CoinRun.saver) { CoinRun() }
    } else null
    val muted = game?.score?.muted == true && DashPlayback.finishStarted == 0L
    LifecycleResumeEffect(muted, game) {
        DashPlayback.muteForMiss(muted)
        onPauseOrDispose { DashPlayback.muteForMiss(false) }
    }
    val jumps = remember(player) { mutableStateOf<Jump?>(null) }
    fun jump(direction: Int, action: () -> Unit) {
        action()
        jumps.value = Jump(direction, player.currentPosition / 1000f)
    }
    fun seek(target: Long) {
        val direction = target.compareTo(player.currentPosition)
        if (direction != 0) jump(direction) { player.seekTo(target) }
    }
    val glass = Cream.copy(alpha = .94f)
    Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = TextInk) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth >= 490.dp
            val sliderOffset = with(LocalDensity.current) { (48.dp - 6.dp).toPx() }
            val scenery = Modifier.graphicsLayer {
                alpha = (motion.amount * 3f).coerceAtMost(1f)
            }.drawWithContent {
                val t = motion.amount
                if (t == 1f) {
                    drawContent()
                } else {
                    val screen = Rect(Offset.Zero, size)
                    val start = if (motion.cover.isEmpty) screen else motion.cover
                    val bounds = lerp(start, screen, t)
                    val mask = Path().apply {
                        addRoundRect(RoundRect(bounds, CornerRadius(36.dp.toPx() * (1f - t))))
                    }
                    clipPath(mask) {
                        val zoom = maxOf(bounds.width / size.width, bounds.height / size.height)
                        val shift = bounds.center - screen.center
                        withTransform({
                            translate(shift.x, shift.y)
                            scale(zoom, zoom, screen.center)
                        }) { this@drawWithContent.drawContent() }
                    }
                }
            }
            CatDash(player, state, jumps, game, wide, motion, scenery)
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(Modifier.align(Alignment.TopCenter).graphicsLayer {
                    alpha = ((motion.amount - .55f) * 2.5f).coerceIn(0f, 1f)
                    translationY = -size.height * (1f - motion.amount)
                }.widthIn(max = 580.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(exit, Modifier.background(glass, CircleShape)) {
                        Icon(Icons.Rounded.Close, "Exit Cat Dash")
                    }
                    Row(Modifier.weight(1f).background(glass, RoundedCornerShape(26.dp))
                        .padding(start = 14.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        SongLabel(state.title, if (state.error) "Can't play this file" else state.artist,
                            Modifier.weight(1f).padding(vertical = 5.dp))
                        Heart(saved, favorite)
                    }
                    IconButton(openSound, Modifier.background(glass, CircleShape)) {
                        Icon(Icons.Rounded.Equalizer, "PureSound")
                    }
                }
                DashModes(game, wide, { manual = it },
                    Modifier.align(Alignment.TopCenter).widthIn(max = 580.dp).fillMaxWidth()
                        .padding(top = 66.dp).graphicsLayer {
                            alpha = ((motion.amount - .6f) * 2.5f).coerceIn(0f, 1f)
                        })
                val deck = Modifier.align(Alignment.BottomCenter)
                    .widthIn(max = if (wide) 780.dp else 480.dp).fillMaxWidth()
                    .onGloballyPositioned { motion.deckTop = it.positionInRoot().y - sliderOffset }
                    .graphicsLayer {
                        translationY = -(1f - motion.amount) * motion.distance
                        alpha = ((motion.amount - .42f) * 5.5f).coerceIn(0f, 1f)
                    }
                    .background(glass, RoundedCornerShape(32.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
                val controls: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton({ jump(-1, player::seekToPrevious) }) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous song", Modifier.size(31.dp))
                        }
                        IconButton({ seek(jumpTarget(player.currentPosition, state.duration, -1)) },
                            enabled = state.duration > 0) {
                            Icon(Icons.Rounded.Replay10, "Back 10 seconds", Modifier.size(29.dp))
                        }
                        PlayButton(player, state)
                        IconButton({ seek(jumpTarget(player.currentPosition, state.duration, 1)) },
                            enabled = state.duration > 0) {
                            Icon(Icons.Rounded.Forward10, "Forward 10 seconds", Modifier.size(29.dp))
                        }
                        NextButton(player, state) { jump(1, player::seekToNextMediaItem) }
                    }
                }
                if (wide) {
                    Row(deck, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Timeline(player, state, ::seek, compact = true) }
                        Box(Modifier.width(272.dp)) { controls() }
                    }
                } else {
                    Column(deck) {
                        Timeline(player, state, ::seek, compact = true)
                        controls()
                    }
                }
            }
        }
    }
}
