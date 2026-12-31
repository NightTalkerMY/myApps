package my.nighttalker.sidea

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import kotlin.math.min

// All character art uses a 100-unit square with the paws at its lower edge.
private val outline = Color(0xff492f46)
private val milk = Color(0xfffffaf0)
private val blush = Color(0xffff9eaa)
private val lilac = Color(0xffbbaff3)
private val melon = Color(0xffff90a6)
private val gold = Color(0xffffcc59)
private val furs = listOf(Color(0xffffb774), milk, Color(0xffaea3cc))

internal fun DrawScope.squareAt(x: Float, y: Float, d: Float, block: DrawScope.() -> Unit) {
    translate(x, y) { scale(d / 100f, Offset.Zero, block) }
}

private fun DrawScope.oval(color: Color, x: Float, y: Float, rx: Float, ry: Float, edge: Float = 0f) {
    val origin = Offset(x - rx, y - ry)
    val extent = Size(rx * 2, ry * 2)
    drawOval(color, origin, extent)
    if (edge > 0) drawOval(outline, origin, extent, style = Stroke(edge))
}

internal fun DrawScope.spark(x: Float, y: Float, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(x, y - r)
        quadraticTo(x + r * .15f, y - r * .1f, x + r * .84f, y)
        quadraticTo(x + r * .15f, y + r * .1f, x, y + r)
        quadraticTo(x - r * .15f, y + r * .1f, x - r * .84f, y)
        quadraticTo(x - r * .15f, y - r * .1f, x, y - r)
        close()
    }
    drawPath(path, color)
}

internal fun DrawScope.note(x: Float, y: Float, d: Float, color: Color, tilt: Float = 8f) {
    rotate(tilt, Offset(x, y)) {
        oval(color, x - d * .15f, y + d * .35f, d * .28f, d * .21f)
        drawLine(color, Offset(x + d * .06f, y + d * .3f), Offset(x + d * .06f, y - d * .49f),
            d * .15f, StrokeCap.Round)
        drawLine(color, Offset(x + d * .06f, y - d * .45f), Offset(x + d * .4f, y - d * .29f),
            d * .21f, StrokeCap.Round)
    }
}

internal fun DrawScope.paw(color: Color) {
    oval(color, 50f, 64f, 22f, 17f)
    oval(color, 50f, 56f, 14f, 12f)
    oval(color, 21f, 44f, 8f, 10f)
    oval(color, 39f, 29f, 8f, 11f)
    oval(color, 61f, 29f, 8f, 11f)
    oval(color, 79f, 44f, 8f, 10f)
}

internal val face = Path().apply {
    moveTo(10f, 41f)
    cubicTo(9f, 31f, 9f, 7f, 15f, 6f)
    cubicTo(20f, 5f, 32f, 16f, 36f, 20f)
    quadraticTo(50f, 16f, 64f, 20f)
    cubicTo(68f, 16f, 80f, 5f, 85f, 6f)
    cubicTo(91f, 7f, 91f, 31f, 90f, 41f)
    cubicTo(108f, 77f, 83f, 91f, 50f, 91f)
    cubicTo(17f, 91f, -8f, 77f, 10f, 41f)
    close()
}

internal enum class Eyes { ROUND, HAPPY, ASLEEP }

internal fun DrawScope.kitten(
    kind: Int, eyes: Eyes = Eyes.ROUND, mouth: Float = 0f, headphones: Boolean = false,
    paws: Boolean = true, tilt: Float = 0f, lift: Float = 0f,
) {
    val fur = furs[kind]
    val line = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    rotate(tilt, Offset(50f, 76f)) {
        if (headphones) {
            drawArc(outline, 180f, 180f, false, Offset(1f, -3f), Size(98f, 120f), style = Stroke(11f))
            drawArc(melon, 180f, 180f, false, Offset(1f, -3f), Size(98f, 120f), style = Stroke(6f))
        }
        drawPath(face, fur)
        clipPath(face) {
            if (kind == 1) {
                oval(Color(0xffffb878), 21f, 12f, 22f, 29f)
                oval(Color(0xff78728b), 87f, 10f, 23f, 33f)
            } else {
                oval(milk, 50f, 88f, 35f, 23f)
                for (i in -1..1) oval(if (kind == 0) Color(0xffd97c49) else Color(0xff7d70a1),
                    50f + 10f * i, 20f, 3.2f, if (i == 0) 13f else 9f)
            }
        }
        drawPath(face, outline, style = line)
        for (side in -1..1 step 2) {
            scale(side.toFloat(), 1f, Offset(50f, 50f)) {
                val ear = Path().apply {
                    moveTo(16f, 35f)
                    quadraticTo(14f, 11f, 19f, 16f)
                    lineTo(29f, 25f)
                    close()
                }
                drawPath(ear, blush)
                oval(blush, 23f, 65f, 7.4f, 3.9f)
                if (eyes == Eyes.ROUND) {
                    oval(outline, 31f, 53f, 5.6f, 7.1f)
                    drawCircle(Color.White, 2f, Offset(30f, 50f))
                } else {
                    val awake = eyes == Eyes.HAPPY
                    drawPath(Path().apply {
                        moveTo(24f, if (awake) 55f else 52f)
                        quadraticTo(31f, if (awake) 43f else 61f, 38f, if (awake) 55f else 52f)
                    }, outline, style = line)
                }
                for (y in 0..1) drawLine(outline, Offset(1f, 59f + y * 12), Offset(13f, 61f + y * 6),
                    2.6f, StrokeCap.Round)
                if (headphones) {
                    val corner = CornerRadius(7f)
                    drawRoundRect(lilac, Offset(-6f, 41f), Size(16f, 32f), corner)
                    drawRoundRect(outline, Offset(-6f, 41f), Size(16f, 32f), corner, style = line)
                    drawLine(milk, Offset(-1f, 49f), Offset(-1f, 59f), 2f, StrokeCap.Round)
                }
            }
        }
        oval(outline, 50f, 58f, 3.3f, 2.3f)
        if (mouth > .06f) {
            val h = 2f + 9f * mouth
            oval(outline, 50f, 61f + h, 6f + 3f * mouth, h)
            oval(blush, 50f, 61f + h * 1.48f, 4.4f, h * .34f)
        } else {
            drawPath(Path().apply {
                moveTo(41f, 64f)
                quadraticTo(46f, 71f, 50f, 62f)
                quadraticTo(54f, 71f, 59f, 64f)
            }, outline, style = Stroke(2.9f, cap = StrokeCap.Round))
        }
    }
    if (paws) for (x in 28..72 step 44) {
        val y = 90f - if (x > 50) lift else 0f
        oval(milk, x.toFloat(), y, 11f, 8.4f, 3.2f)
        for (dx in -3..3 step 6) drawLine(outline, Offset((x + dx).toFloat(), y + 4f),
            Offset((x + dx).toFloat(), y + 7f), 1.7f, StrokeCap.Round)
    }
}

@Composable
internal fun PlayfulCats(
    modifier: Modifier, parade: Boolean = false,
    draw: DrawScope.(Int, Float) -> Unit,
) {
    var selected by remember { mutableIntStateOf(-1) }
    var taps by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(850, easing = LinearEasing))
        selected = -1
    }
    fun greet(index: Int) {
        selected = index
        taps++
    }
    Canvas(modifier.pointerInput(parade) {
        detectTapGestures { pos ->
            greet(if (parade) (3f * pos.x / size.width).toInt().coerceIn(0, 2) else taps % 3)
        }
    }.semantics {
        onClick(label = if (parade) "Greet the cats" else "Play with the DJ kitten") {
            greet(taps % 3)
            true
        }
    }) {
        draw(selected, if (selected < 0) 0f else sin(progress.value * PI.toFloat()).coerceAtLeast(0f))
    }
}

@Composable
fun CatLogo(modifier: Modifier) {
    Canvas(modifier) {
        squareAt(size.width * .08f, size.height * .14f, size.minDimension * .84f) {
            kitten(1, Eyes.HAPPY, headphones = true, paws = false)
        }
    }
}

@Composable
fun CatParade(modifier: Modifier) {
    PlayfulCats(modifier, parade = true) { selected, amount ->
        val d = min(size.height * .76f, size.width / 2.85f)
        val middle = size.width / 2
        for (i in 0..2) {
            val s = if (i == 1) d else d * .8f
            val bounce = if (i == selected) amount else 0f
            val x = middle + (i - 1) * d * .9f
            squareAt(x - s / 2, size.height - s * (.95f + .17f * bounce), s) {
                kitten(i, if (i == 1 || i == selected) Eyes.HAPPY else Eyes.ROUND,
                    if (i == 1) .6f + .4f * bounce else .7f * bounce,
                    headphones = i == 1, tilt = (i - 1) * 8f - 10f * bounce, lift = 16f * bounce)
            }
            if (bounce > 0f) heart(x + s * .4f, size.height - s * 1.06f, s * .13f * bounce)
        }
        note(middle - d * .87f, size.height - d * .99f, d * .21f, outline, -14f)
        note(middle + d * .75f, size.height - d * 1.07f, d * .22f, Accent, 16f)
        spark(middle + d * 1.21f, size.height - d * .92f, d * .13f, gold)
    }
}

@Composable
fun RecordArt() {
    Box(Modifier.widthIn(max = 246.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(44.dp))) {
        CatCover(10, Modifier.fillMaxSize())
    }
}

internal fun DrawScope.heart(x: Float, y: Float, radius: Float) {
    if (radius <= 0f) return
    val shape = Path().apply {
        moveTo(x, y + radius)
        cubicTo(x - radius * 2f, y - radius * .15f, x - radius * .7f, y - radius * 1.5f, x, y - radius * .55f)
        cubicTo(x + radius * .7f, y - radius * 1.5f, x + radius * 2f, y - radius * .15f, x, y + radius)
        close()
    }
    drawPath(shape, milk, style = Stroke(radius * .29f))
    drawPath(shape, Accent)
}
