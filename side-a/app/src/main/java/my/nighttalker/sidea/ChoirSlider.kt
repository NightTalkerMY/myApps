package my.nighttalker.sidea

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import kotlin.math.*

private data class Pose(val phase: Float = 0f, val pitch: Float = 0f, val level: Float = 0f)

@Composable
private fun rememberPose(playing: Boolean): State<Pose> {
    val pose = remember { mutableStateOf(Pose()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing, lifecycle) {
        pose.value = Pose()
        if (!playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            while (isActive) {
                val now = withFrameMillis { it }
                if (now - last < 30) continue
                val dt = (now - last).coerceAtMost(60) / 1000f
                last = now
                val input = CatChoir.voice
                val old = pose.value
                if (input.register == Register.REST && old.level < .02f) {
                    if (old.level != 0f) pose.value = Pose()
                    continue
                }
                val register = when (input.register) {
                    Register.LOW -> 0f
                    Register.MIDDLE -> 1f
                    Register.HIGH -> 2f
                    Register.REST -> old.pitch
                }
                val pitch = old.pitch + (register - old.pitch) * (1 - exp(-dt * 13))
                val level = old.level + (input.energy - old.level) * (1 - exp(-dt * 16))
                pose.value = Pose(old.phase + dt * (6f + 3f * pitch), pitch, level)
            }
        }
    }
    return pose
}

@Composable
private fun Singers(playing: Boolean, time: Float, duration: Long) {
    val pose by rememberPose(playing)
    Canvas(Modifier.fillMaxSize()) {
        val (phase, pitch, level) = pose
        val high = (pitch - 1f).coerceIn(0f, 1f)
        val mid = 1f - abs(pitch - 1f)
        val low = (1f - pitch).coerceIn(0f, 1f)
        val singing = level > .04f
        val inset = 14.dp.toPx()
        val lineY = size.height - 24.dp.toPx()
        val d = min(46.dp.toPx(), size.width * .19f)
        for (i in 0..2) {
            val offset = greetingOffset(i, time, duration)
            val stage = greetingAt(offset)
            val waiting = stage == Greeting.WAITING
            val arriving = stage == Greeting.ARRIVING
            val cheering = stage == Greeting.CHEERING
            val jump = if (arriving) 1f - offset * offset else 0f
            val t = phase + i * .85f
            val beat = .5f + .5f * sin(t)
            val emphasis = 1f - .3f * abs(pitch - i)
            val amount = level * emphasis
            val center = inset + (size.width - 2 * inset) * catMarker(i)
            val sway = if (waiting) -.05f else mid * .14f
            val cx = center + d * sway * sin(t) * amount
            val hop = if (arriving) .42f * jump else
                (.08f + high * .25f) * beat * amount * (if (waiting) .32f else 1f)
            val top = lineY - d * (1f + hop) + low * d * .07f * beat * amount
            val tilt = when (stage) {
                Greeting.WAITING -> -6f + sin(t * .6f) * amount * 9f
                Greeting.ARRIVING -> offset * 14f
                Greeting.CHEERING -> (6f + mid * 13f + low * 5f) * sin(t) * amount
            }
            val eyes = when {
                !playing -> Eyes.ASLEEP
                arriving -> Eyes.HAPPY
                !singing -> Eyes.ASLEEP
                waiting -> if (low > .6f && beat > .8f) Eyes.ASLEEP else Eyes.ROUND
                else -> Eyes.HAPPY
            }
            val mouth = if (singing) (.3f + .7f * beat) * sqrt(amount) else 0f
            val lift = if (arriving) 20f * jump else if (cheering) 16f * beat * amount else 0f
            squareAt(cx - d / 2, top, d) {
                kitten(i, eyes, mouth, headphones = cheering, tilt = tilt, lift = lift)
            }
            val direction = if (i == 2) -1 else 1
            if (arriving) {
                // The paw passes underneath while the cat springs up to greet it.
                for (side in -1..1 step 2) {
                    spark(cx + side * d * (.48f + jump * .2f), top + d * .34f,
                        d * (.06f + jump * .13f), Color(0xffed9841))
                }
                val r = d * (.065f + jump * .07f)
                val y = top - r * .66f
                drawCircle(Accent, r * .57f, Offset(cx - r * .43f, y))
                drawCircle(Accent, r * .57f, Offset(cx + r * .43f, y))
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * .91f, y + r * .3f)
                    lineTo(cx, y + r * 1.23f)
                    lineTo(cx + r * .91f, y + r * .3f)
                    close()
                }, Accent)
            } else if (singing) {
                val noteX = cx + direction * d * (.69f + .06f * sin(t))
                val noteY = top + d * (.46f - .48f * beat)
                val color = if (i == 1) Color(0xff7356a3) else Accent
                note(noteX, noteY, d * (if (waiting) .17f else .25f + .09f * amount),
                    color.copy(alpha = (.4f + level).coerceAtMost(1f)), direction * (12f + 12f * cos(t)))
                if (cheering) spark(cx - direction * d * .63f, top + d * .27f,
                    d * (.09f + .09f * beat), Color(0xffed9841))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoirSlider(
    time: Float, duration: Long, playing: Boolean, compact: Boolean = false,
    onSeek: (Float) -> Unit, onSeekFinished: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(if (compact) 48.dp else 96.dp), contentAlignment = Alignment.BottomCenter) {
        if (!compact) Singers(playing, time, duration)
        // Leave gestures, keyboard navigation and accessibility actions to the native slider.
        Slider(value = time, onValueChange = onSeek, onValueChangeFinished = onSeekFinished,
            enabled = duration > 0, valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            modifier = Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = "Seek" },
            thumb = {
                Canvas(Modifier.size(28.dp)) {
                    drawCircle(Cream)
                    drawCircle(Accent, radius = size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                    squareAt(0f, 0f, size.width) { paw(Accent) }
                }
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val start = Offset(0f, center.y)
                    val fraction = (time / duration.coerceAtLeast(1)).coerceIn(0f, 1f)
                    drawLine(Color(0xffe9c9d3), start, Offset(size.width, center.y), size.height, StrokeCap.Round)
                    drawLine(Accent, start, Offset(size.width * fraction, center.y), size.height, StrokeCap.Round)
                }
            })
    }
}
