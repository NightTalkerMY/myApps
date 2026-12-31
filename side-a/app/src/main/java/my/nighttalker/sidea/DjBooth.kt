package my.nighttalker.sidea

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import kotlin.math.*

internal const val DJ_SIZE = .64f
internal const val DJ_CENTER = .52f

internal data class DjPose(
    val reach: Float, val nod: Float, val sway: Float, val scratch: Float, val desk: Float,
)

// Reuse one pose function on both canvases. At progress zero the hands are
// on the vinyl, at the other end the kitten faces down the road.
internal data class DjBeat(
    val seconds: Float = 0f, val level: Float = 0f, val mood: Int = -1, val reaction: Float = 0f,
) {
    val pulse = sin(seconds * 10f)
    val scratch = sin(seconds * 5f) * .75f + reaction * sin(reaction * 11f)
    fun pose(progress: Float = 0f, height: Float = 1f): KittenPose {
        if (progress >= .54f) return KittenPose(jump = min(1f, height * 4f))
        val reach = 1f - smoothTurn(progress / .19f)
        val jump = (1f - reach) * min(1f, height * 4f)
        val turn = 1f - smoothTurn((progress - .12f) / .42f)
        val bob = pulse * (1.7f + 1.4f * level) - reaction * 4f
        return KittenPose(
            turn = turn, jump = jump, bank = -.14f * sin(PI.toFloat() * turn),
            tilt = (.105f * cos(seconds * 5f) - .26f * reaction) * reach,
            blink = seconds % 3.4f in 2.96f..3.09f || reaction > .45f,
            mouth = .55f + reach * (-.18f + .11f * pulse + .22f * level + .27f * reaction),
            dj = if (reach == 0f) null else DjPose(reach, bob * reach,
                .15f * sin(seconds * 2.5f) * reach, scratch, 20f + (1f - reach) * 80f),
        )
    }
}

@Composable
internal fun DjBooth(state: Playback, motion: DashMotion) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val id = state.id.orEmpty()
    val art = key(id) { coverBitmap(id, 960)?.asImageBitmap() }
    var showArt by remember(id) { mutableStateOf(false) }
    val atDeck by remember { derivedStateOf { motion.progress == 0f } }
    LaunchedEffect(state.playing, lifecycle, atDeck, showArt) {
        if (!state.playing || !atDeck || showArt) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (isActive) {
                val now = withFrameMillis { it }
                if (last == 0L) last = now
                val elapsed = now - last
                if (elapsed < 28L) continue
                last = now
                val beat = motion.music
                motion.music = beat.copy(seconds = beat.seconds + min(elapsed, 64L) * .001f,
                    level = beat.level + (CatChoir.voice.energy - beat.level) * .28f)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        PlayfulCats(Modifier.fillMaxSize()) { mood, reaction ->
            val beat = motion.music.copy(mood = mood, reaction = reaction)
            scale(size.width / 200f, Offset.Zero) {
                studio(id.hashCode(), beat)
                if (motion.progress == 0f) dj(motion.portrait, beat)
            }
        }
        if (art != null) {
            val cover = Modifier.clip(RoundedCornerShape(9.dp))
            Image(art, "View album artwork", Modifier.align(Alignment.TopEnd).padding(11.dp)
                .size(46.dp).then(cover).background(Cream).padding(2.dp).then(cover)
                .clickable { showArt = true }, contentScale = ContentScale.Crop)
            AnimatedVisibility(showArt && atDeck, enter = fadeIn(), exit = fadeOut()) {
                Image(art, "Return to the DJ", Modifier.fillMaxSize().background(Cream)
                    .clickable { showArt = false }, contentScale = ContentScale.Fit)
            }
        }
    }
}

// Reuse a small set of still renders across the library without a clock per row.
private val thumbnails by lazy {
    listOf(0f, .58f, 3.04f).map { KittenSprite(240) to DjBeat(seconds = it) }
}

@Composable
internal fun CatCover(seed: Int, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        scale(size.width / 200f, Offset.Zero) {
            val (thumbnail, beat) = thumbnails[seed.mod(thumbnails.size)]
            studio(seed, beat, small = true)
            dj(thumbnail, beat)
        }
    }
}

private fun DrawScope.dj(sprite: KittenSprite, beat: DjBeat) {
    val width = DJ_SIZE * 200f
    squareAt(100f - width * .5f, DJ_CENTER * 200f - width * .70f, width) {
        sprite.draw(this, beat.pose())
    }
    if (beat.reaction > 0f) for (side in -1..1 step 2) {
        val x = 100f + side * 76f
        val y = 48f - 19f * beat.reaction
        when (beat.mood) {
            0 -> heart(x, y, 10f * beat.reaction)
            1 -> note(x, y, 18f * beat.reaction, Accent, side * 24f)
            else -> spark(x, y, 13f * beat.reaction, Color.White)
        }
    }
}

private val plum = Color(0xff432e61)
private val neon = Color(0xffff6391)
private val lemon = Color(0xffffdf73)
private val mint = Color(0xff8cffe4)
private val lavender = Color(0xff926dd9)
private val skies = listOf(Color(0xffffc0cf), Color(0xffc0ece4), Color(0xffd7c6ff),
    Color(0xffffd7a3), Color(0xffc1e1ff))

private fun gradient(y: Float, height: Float, a: Color, b: Color, c: Color? = null) =
    Brush.verticalGradient(listOfNotNull(a, b, c), y, y + height)

private fun DrawScope.studio(seed: Int, beat: DjBeat, small: Boolean = false) {
    val sky = skies[seed.mod(skies.size)]
    drawRect(gradient(0f, 180f, sky, Color(0xffffe7d8), Color(0xffb984df)), size = Size(200f, 200f))
    drawCircle(Cream.copy(.46f), 82f, Offset(100f, 90f))
    drawCircle(Color.White.copy(.75f), 85f, Offset(100f, 90f), style = Stroke(1f))
    for (s in -1..1 step 2) {
        val x = 100f + s * 82f
        val dy = 3f * sin(beat.seconds * 3f + s)
        note(x, 43f + dy, 14f, plum, s * 18f)
        spark(x - s * 15f, 17f - dy, 6f, Color.White)
        spark(x + s * 5f, 60f - dy, 4.5f, Color.White)
        if (!small) {
            translate(x - 21f, 86f) {
                drawRoundRect(plum, size = Size(42f, 65f), cornerRadius = CornerRadius(9f))
                drawRoundRect(gradient(0f, 55f, lavender, plum), Offset(2f, 2f), Size(38f, 60f), CornerRadius(8f))
                val cone = Offset(21f, 30f)
                drawCircle(plum, 16f, cone)
                drawCircle(mint, 13f + beat.pulse * .7f, cone, style = Stroke(1.4f))
                drawCircle(Brush.radialGradient(listOf(lavender, plum), cone, 11f), 11f, cone)
                drawCircle(neon, 5.5f + beat.level, cone)
                drawCircle(Cream, 1.4f, cone - Offset(2f, 2f))
                for (i in 0..2) drawCircle(lemon, 1.4f, Offset(16f + i * 5f, 8f))
            }
            for (i in 0..6) {
                val h = 5f + (7f + 5f * beat.level) * (1f + sin(i * 1.32f + beat.seconds * 8f))
                drawRoundRect(if (i % 2 == 0) neon else lavender,
                    Offset(x - 16f + i * 5f, 85f - h), Size(3.4f, h), CornerRadius(2f))
            }
        }
    }
    drawRoundRect(gradient(130f, 70f, Color(0xffffbdd0), neon, Color(0xffbe488f)),
        Offset(-4f, 130f), Size(208f, 80f), CornerRadius(14f))
    drawRoundRect(gradient(130f, 53f, Color(0xffffeff3), Color(0xffffa4bd)),
        Offset(-3f, 130f), Size(206f, 57f), CornerRadius(12f))
    drawLine(Cream, Offset(8f, 186f), Offset(192f, 186f), 1.6f, StrokeCap.Round)
    for (i in 0..4) drawCircle(if (i % 2 == 0) lemon else mint, 1.65f, Offset(86f + i * 7f, 193f))
    platter(beat)
    if (!small) controls(beat)
}

private fun DrawScope.platter(beat: DjBeat) {
    val center = Offset(96f, 157f)
    drawOval(plum.copy(.28f), Offset(33f, 138f), Size(126f, 48f))
    drawOval(plum, Offset(35f, 138f), Size(122f, 45f))
    scale(1f, .37f, center) {
        drawCircle(Cream, 61f, center)
        drawCircle(Brush.sweepGradient(listOf(plum, lavender, plum, Color(0xff211e3c),
            plum, lavender, plum, Color(0xff211e3c), plum), center), 58f, center)
        for (r in 26..56 step 5) drawCircle(Color.White.copy(.21f), r.toFloat(), center, style = Stroke(.85f))
        rotate(beat.seconds * 154f + beat.scratch * 65f, center) {
            for (s in -1..1 step 2) {
                drawArc(Cream.copy(.65f), 90f * s, 21f, false, center - Offset(50f, 50f),
                    Size(100f, 100f), style = Stroke(2f))
            }
            drawCircle(neon, 23f, center)
            drawCircle(lemon, 20f, center)
            squareAt(center.x - 18f, center.y - 18f, 36f) { paw(Accent) }
        }
    }
    drawCircle(Cream, 2.2f, center - Offset(0f, 1f))
    for (side in -1..1 step 2) {
        val slide = if (side < 0) beat.scratch else 0f
        val contact = Offset(100f + side * 39f + slide * 13f, 152f - slide * 6f)
        scale(1f, .55f, contact) {
            drawCircle(Brush.radialGradient(listOf(Color(0x990f081a), Color.Transparent), contact, 20f),
                20f, contact)
        }
    }
}

private fun DrawScope.controls(beat: DjBeat) {
    for (i in 0..2) for (j in 0..1) {
        val at = Offset(6f + 12f * j, 148f + i * 10f)
        drawRoundRect(plum, at + Offset(0f, 1.6f), Size(10f, 7f), CornerRadius(2f))
        val bright = (beat.seconds * 6f).toInt() % 6 == i * 2 + j
        drawRoundRect(if (bright) Cream else if (j == 1) mint else lemon, at, Size(10f, 7f), CornerRadius(2f))
    }
    for (i in 0..2) {
        val x = 165f + 11f * i
        drawLine(plum, Offset(x, 152f), Offset(x, 178f), 2f, StrokeCap.Round)
        val y = 162f + 7f * sin(beat.seconds * 3f + i * 2f)
        drawRoundRect(plum, Offset(x - 4f, y), Size(8f, 6f), CornerRadius(2f))
        drawRoundRect(Cream, Offset(x - 4f, y), Size(8f, 4f), CornerRadius(2f))
    }
    val base = Offset(173f, 141f)
    drawCircle(plum, 7f, base)
    drawCircle(lavender, 5f, base)
    for ((color, width) in listOf(plum to 5f, Cream to 2.7f)) {
        drawLine(color, base, Offset(154f, 161f), width, StrokeCap.Round)
        drawLine(color, Offset(154f, 161f), Offset(139f, 165f), width, StrokeCap.Round)
    }
    drawRoundRect(Accent, Offset(131f, 162f), Size(11f, 7f), CornerRadius(3f))
}
