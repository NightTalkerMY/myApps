package my.nighttalker.sidea

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.isActive
import kotlin.math.*

private val cocoa = Color(0xff532f4b)
private val butter = Color(0xfffff1ce)
private val coral = Color(0xffff647b)
private data class RunFrame(
    val scene: Scene, val boost: Float = 0f, val turn: Float = 0f,
    val stride: Float = 0f, val rewinding: Boolean = false, val cheer: Float = -1f,
    val heading: Float = 0f, val manualLane: Float? = null, val pickup: Pickup? = null,
    val pickupAge: Float = 1f, val standby: Float = 0f, val glance: LookBack? = null,
    val trick: Trick? = null, val progress: Float = 0f,
) {
    val seconds get() = scene.seconds
    val reverse get() = turn >= .5f
}

private class RunMotion {
    var lastNanos = 0L
    var velocity = 0f
    var handled: Jump? = null
    var sprint: Sprint? = null
}

private const val cameraDistance = 1.38f
private const val laneSpacing = .205f

// A road cross-section in camera space. Its normal rotates with the course,
// so the inside and outside rails of a bend have different depths.
private class Section(
    val right: Float, val forward: Float, val cos: Float, val sin: Float,
) {
    fun scale(side: Float) = cameraDistance / (cameraDistance + forward - side * laneSpacing * sin)
}

private class RoadView(
    val frame: RunFrame, val width: Float, val height: Float,
    val horizon: Float, val feet: Float, val kitten: KittenSprite, val light: DashLight,
) {
    private val focal = min(width, 500f) * .234f / laneSpacing
    private val scene = frame.scene
    private val cameras = scene.layers.map { it.route.pose(frame.seconds + it.offset) }
    val shift = -focal * cameras.indices.sumOf { (cameras[it].dx * scene.layers[it].weight).toDouble() }.toFloat()
    val clock = scene.clock
    val duration = scene.duration

    fun section(ahead: Float): Section {
        var right = 0f
        var forward = 0f
        var cos = 0f
        var sin = 0f
        for (i in cameras.indices) {
            val origin = cameras[i]
            val layer = scene.layers[i]
            val p = layer.route.pose(frame.seconds + layer.offset + ahead)
            val x = p.x - origin.x
            val z = p.z - origin.z
            right += layer.weight * (x * origin.dz - z * origin.dx)
            forward += layer.weight * (x * origin.dx + z * origin.dz)
            cos += layer.weight * (p.dx * origin.dx + p.dz * origin.dz)
            sin += layer.weight * (p.dx * origin.dz - p.dz * origin.dx)
        }
        return Section(right, forward, cos, sin)
    }

    fun point(side: Float, row: Section, rise: Float = 0f): Offset {
        val scale = row.scale(side)
        return Offset(width / 2 + focal * (row.right + laneSpacing * side * row.cos) * scale,
            horizon + (feet - horizon - rise) * scale)
    }

    fun lane(seconds: Float) = scene.lane(seconds, frame.boost)
}

// Keep hit testing aligned with the moving character without recomposing on each frame.
private class KittenTarget(var bounds: Rect = Rect.Zero)

@Composable
internal fun CatDash(player: Player, state: Playback, jumps: State<Jump?>, game: CoinRun?,
    wideLayout: Boolean, transition: DashMotion, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val route = remember(state.id) { DashRoute(state.id.hashCode()) }
    var frame by remember {
        mutableStateOf(RunFrame(Scene(player.currentPosition / 1000f, route, state.duration / 1000f)))
    }
    var reaction by remember(game) { mutableStateOf<Reaction?>(null) }
    var trickIndex by remember { mutableIntStateOf(0) }
    val target = remember { KittenTarget() }
    val victory = DashPlayback.finishStarted
    fun pet() {
        if (transition.progress < 1f || frame.cheer >= 0f) return
        reaction = Reaction(Trick.entries[trickIndex], SystemClock.uptimeMillis())
        trickIndex = (trickIndex + 1) % Trick.entries.size
    }
    val motion = remember { RunMotion() }
    val kitten = remember { KittenSprite() }
    val light = rememberDashLight()
    // Read taps in the frame callback itself. Only an idle clock needs a wakeup.
    val wake = if (state.playing) null else jumps.value
    val steering = if (state.playing) null else game?.target
    LaunchedEffect(player, state.playing, wake, lifecycle, state.id, state.duration, victory, reaction, game, steering) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            game?.suspendScoring()
            while (isActive) {
                val nanos = withFrameNanos { it }
                val now = nanos / 1_000_000L
                val elapsed = (nanos - motion.lastNanos) * 1e-9f
                val dt = if (elapsed > .15f) 0f else elapsed.coerceIn(0f, .064f)
                motion.lastNanos = nanos
                if (victory != 0L) {
                    motion.sprint = null
                    motion.handled = jumps.value
                    motion.velocity = 0f
                    val end = state.duration / 1000f
                    frame = RunFrame(Scene(end, route, end), cheer = max(0L, now - victory) / 1000f)
                    if (now - victory >= DashPlayback.CELEBRATION_MS) break
                    continue
                }
                if (player.currentMediaItem?.mediaId != state.id) break
                val landed = transition.progress >= 1f
                val trick = reaction?.takeIf { it.progress(now) < 1f }
                val jump = jumps.value
                val previous = frame
                val clock = player.currentPosition / 1000f
                val duration = state.duration / 1000f
                if (jump != null && jump !== motion.handled) {
                    motion.handled = jump
                    motion.sprint = Sprint(previous.scene, jump, nanos, motion.velocity, previous.boost, state.playing)
                }
                val sprint = motion.sprint
                val t = sprint?.fraction(nanos) ?: 1f
                val scene = sprint?.sample(t, clock, route, duration) ?: Scene(clock, route, duration)
                val boost = sprint?.boost(t) ?: 0f
                if (t >= 1f) motion.sprint = null
                if (t > 0f && dt > 0f) motion.velocity = when {
                    sprint != null -> (scene.seconds - previous.seconds) / dt
                    state.playing -> 1f
                    else -> 0f
                }
                val reverse = sprint?.jump?.direction == -1 && t < .70f
                val turn = (previous.turn + (if (reverse) 1f else -1f) * dt / .30f).coerceIn(0f, 1f)
                val speed = if (landed && (state.playing || boost > 0f)) 15f + 10f * boost else 0f
                val stride = (previous.stride + speed * dt) % (2f * PI.toFloat())
                var manualLane: Float? = null
                if (game != null) {
                    game.move(dt)
                    if (player.isPlaying && landed && sprint == null && duration > 0f) {
                        game.advance(route, clock, duration, now)
                    } else game.suspendScoring()
                    val runIn = if (duration > 0f) ((duration - clock) / route.runIn(duration)).coerceIn(0f, 1f) else 1f
                    manualLane = game.lane * runIn * runIn * (3f - 2f * runIn)
                }
                val lane = manualLane ?: scene.lane(scene.seconds, boost)
                val previousLane = previous.manualLane ?: previous.scene.lane(previous.seconds, previous.boost)
                val yaw = if (dt > 0f && state.playing && previous.cheer < 0f)
                    ((previousLane - lane) * .21f / dt).coerceIn(-.52f, .52f) else 0f
                val heading = if (state.playing) previous.heading + (yaw - previous.heading) * (1f - exp(-12f * dt)) else 0f
                val glance = if (game == null || sprint != null) null else lookBack(game.missedFor)
                val standby = glance?.turn ?: (previous.standby - dt / .17f).coerceAtLeast(0f)
                val pickup = game?.last
                frame = RunFrame(scene, boost, turn, stride, rewinding = sprint?.jump?.direction == -1,
                    heading = heading, manualLane = manualLane, pickup = pickup, standby = standby, glance = glance,
                    pickupAge = if (pickup == null) 1f else ((now - pickup.time) / 360f).coerceIn(0f, 1f),
                    trick = trick?.trick, progress = trick?.progress(now) ?: 0f)
                if (!state.playing && motion.sprint == null && turn == 0f && landed && trick == null &&
                    (game == null || game.lane == game.target) && (glance != null || standby == 0f)) break
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        val input = if (game == null) {
            Modifier.pointerInput(Unit) {
                detectTapGestures { point -> if (target.bounds.contains(point)) pet() }
            }.semantics {
                onClick(label = "Play with the kitten") { pet(); true }
            }
        } else {
            Modifier.pointerInput(game) {
                val threshold = max(viewConfiguration.touchSlop * 2f, 18.dp.toPx())
                awaitEachGesture {
                    val down = awaitFirstDown()
                    while (true) {
                        val touch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (touch.isConsumed) break
                        val delta = touch.position - down.position
                        val direction = swipeDirection(delta.x, delta.y, threshold)
                        if (direction != 0) {
                            touch.consume()
                            game.swipe(direction)
                            // awaitEachGesture waits for release before accepting another swipe.
                            break
                        }
                        if (!touch.pressed || abs(delta.y) >= threshold) break
                    }
                }
            }.semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Move one lane left") { game.swipe(-1); true },
                    CustomAccessibilityAction("Move one lane right") { game.swipe(1); true },
                )
            }
        }
        fun DrawScope.paintRoad(background: Boolean) {
            val f = frame
            // One scale keeps the cat, lanterns and coins circular across aspect ratios.
            val px = min(size.width / 360f, size.height / 510f)
            val w = size.width / px
            val h = size.height / px
            val wide = size.width > size.height
            val deck = if (wide && size.width >= 490.dp.toPx()) 105.dp else 160.dp
            val feet = min(h * .76f, h - deck.toPx() / px).coerceAtLeast(h * .61f)
            val view = RoadView(f, w, h, h * (if (wide) .35f else .305f), feet, kitten, light.value)
            scale(px, Offset.Zero) {
                if (background) {
                    city(view)
                    track(view)
                    finishLine(view)
                    coins(view, route)
                } else if (transition.progress < 1f) {
                    if (transition.progress > 0f) launchKitten(view, transition, px)
                } else drawRunner(view, state.playing, target, px)
            }
        }
        // Only the street is clipped by the expanding cover. The kitten can
        // cross its edge and the launch arc plays backwards on exit.
        Canvas(Modifier.fillMaxSize().then(modifier)) { paintRoad(background = true) }
        Canvas(Modifier.fillMaxSize().then(input)) { paintRoad(background = false) }
        val label by remember {
            derivedStateOf {
                when {
                    frame.boost <= .05f -> null
                    frame.rewinding -> "‹‹  Rewind"
                    else -> "Fast forward  ››"
                }
            }
        }
        label?.let {
            Text(it, Modifier.align(Alignment.TopCenter).graphicsLayer {
                alpha = (frame.boost * 3f).coerceAtMost(1f)
            }.safeDrawingPadding().padding(top = if (wideLayout) 83.dp else if (game == null) 128.dp else 165.dp)
                .background(cocoa.copy(alpha = .87f), CircleShape).padding(horizontal = 14.dp, vertical = 5.dp),
                fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Cream)
        }
    }
}

private fun cycle(t: Float) = t - floor(t)

private fun DrawScope.drawRunner(view: RoadView, playing: Boolean, target: KittenTarget, px: Float) {
    val f = view.frame
    val lane = f.manualLane ?: view.lane(f.seconds)
    val x = view.point(lane, view.section(0f)).x
    if (f.cheer >= 0f) {
        celebrate(view, x, f.cheer)
        return
    }
    val collected = f.pickup?.hit == true && f.pickupAge < 1f
    val pop = if (collected) sin(f.pickupAge * PI.toFloat()) else 0f
    val y = view.feet - f.boost * 8f
    val running = playing || f.boost > 0f
    val bounce = if (running) abs(sin(f.stride)) * (6f + f.boost * 5f) else 0f
    val d = min(86f, (view.feet - view.horizon) * .36f) + f.boost * 5f
    val air = if (f.trick == Trick.FLIP) 4f * f.progress * (1f - f.progress) else 0f
    val shadow = d * .48f * (1f - .31f * air)
    contactShadow(x, y, shadow, air)
    val lift = d * 1.12f * air
    target.bounds = Rect((x - d * .76f) * px, (y - lift - d * 1.72f) * px,
        (x + d * .76f) * px, (y + d * .15f) * px)
    if (f.trick != null) {
        performTrick(view, x, y - bounce - lift, d, f.trick, f.progress)
        return
    }
    if (collected) pickupBurst(x, y, d, f.pickupAge)
    if (running) {
        for (i in 0..5) {
            val age = cycle(f.stride / (2f * PI.toFloat()) + i / 6f)
            val side = if (i % 2 == 0) 1 else -1
            drawCircle(butter.copy(alpha = 1f - age), 2f + 6f * age,
                Offset(x + side * d * (.22f + .45f * age), y + (if (f.reverse) -30f else 18f) * age))
        }
    }
    squareAt(x - d / 2, y - bounce - d * (1.42f + .19f * pop), d) {
        val facing = max(smoothTurn(f.turn), f.standby)
        val pose = f.glance
        view.kitten.draw(this, KittenPose(
            turn = facing, stride = f.stride, running = running,
            heading = f.heading * (1f - facing),
            bank = if (running) -.04f * lane - .34f * f.heading else 0f,
            mouth = if (pose == null) .55f else .15f,
            blink = pose?.blink == true, wave = pose?.wave ?: 0f,
            tilt = (pose?.tilt ?: 0f) * PI.toFloat() / 180f,
        ))
    }
}

private fun DrawScope.sky(view: RoadView) {
    val light = view.light
    val h = view.horizon
    val w = view.width
    val shift = view.shift
    drawRect(Brush.verticalGradient(listOf(light.zenith, light.sky, light.horizon),
        endY = h), size = Size(w, h + 2))
    val stars = light.night * light.night
    if (stars > .04f) {
        // Fixed positions keep stars anchored to the sky as the road turns.
        for (i in 0..(w * .22f).toInt()) {
            val x = (i * 137.71f + shift * .085f).mod(w)
            val y = h * (.03f + (i * i * 31 + i * 17).mod(181) / 230f)
            val color = Cream.copy(alpha = stars * (.38f + (i * 13 % 62) * .01f))
            if (i % 8 == 0) spark(x, y, 3.5f + i % 3, color)
            else drawCircle(color, .65f + i % 4 * .29f, Offset(x, y))
        }
    }
    val radius = min(35f, h * .14f)
    if (light.sun > 0f) {
        val sun = Offset(w * light.sunX + shift * .14f, h * light.sunY)
        glow(sun, radius * 2.7f, Color(0xffffe391), light.sun * .78f)
        drawCircle(butter.copy(alpha = .25f * light.sun), radius * 1.22f, sun)
        drawCircle(Color(0xfffff9ce).copy(alpha = light.sun), radius, sun)
    }
    if (light.moon > 0f) {
        val center = Offset(w * light.moonX + shift * .12f, h * light.moonY)
        val r = radius * .88f
        glow(center, r * 2.35f, Color(0xffa5d8ff), light.moon * .42f)
        val cutout = Path().apply { addOval(Rect(center + Offset(r * .46f, -r * .35f), r * .92f)) }
        clipPath(cutout, ClipOp.Difference) {
            drawCircle(Color(0xfffff1c4).copy(alpha = light.moon), r, center)
        }
        spark(center.x + r * .56f, center.y - r * .27f, r * .24f, butter.copy(alpha = light.moon))
    }
    val cloud = Cream.copy(alpha = .91f - .82f * light.night)
    val clouds = Path()
    for (i in 0..(w / 83).toInt() + 1) {
        val x = i * 83f - 14f + shift * .23f
        val y = h * (.40f + (i * 41 % 65) * .004f)
        val d = 8f + (i * 17 % 7)
        clouds.addOval(Rect(Offset(x, y), d))
        clouds.addOval(Rect(Offset(x + d, y + 3f), d * .65f))
        clouds.addRoundRect(RoundRect(Rect(Offset(x - 2 * d, y + 2), Size(4.8f * d, 8f)), CornerRadius(4f)))
    }
    drawPath(clouds, cloud)
}

private fun DrawScope.glow(at: Offset, radius: Float, color: Color, alpha: Float) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha), color.copy(0f)), at, radius), radius, at)
}

private fun DrawScope.city(view: RoadView) {
    val h = view.horizon
    val w = view.width
    val shift = view.shift
    val light = view.light
    sky(view)
    for (layer in 0..1) {
        for (i in -3..(w / 23).toInt() + 3) {
            val x = i * 23f + shift * (.2f + .25f * layer)
            val height = 22f + min(38f, abs(x - w / 2) * .19f) + abs(i * 31 + layer * 17) % 23 - layer * 16
            val top = h - height
            val block = if (layer == 0) light.distant else light.buildings
            drawRoundRect(block, Offset(x, top), Size(24f, height + 1), CornerRadius(3f))
            if (layer == 0 && i.mod(9) == 3) {
                drawPath(Path().apply {
                    moveTo(x, top + 6f); lineTo(x, top - 11f); lineTo(x + 12, top)
                    lineTo(x + 24, top - 11f); lineTo(x + 24, top + 6f); close()
                }, block)
            }
            for (j in 0..2) {
                val pane = if ((i + j) % 3 == 0) butter else light.glass
                drawRoundRect(pane, Offset(x + 4 + j * 6, top + 7), Size(3f, 6f), CornerRadius(1f))
                if (light.night > 0f && height > 27f && (j + i).mod(3) != 1) {
                    drawRoundRect(butter.copy(alpha = .9f * light.night),
                        Offset(x + 4 + j * 6, top + 18), Size(3f, 5f), CornerRadius(1f))
                }
            }
        }
    }
    drawRect(Brush.verticalGradient(listOf(light.water, light.deepWater), h, view.height),
        Offset(0f, h), Size(w, view.height - h))
    for (i in 0..48) {
        val x = (i * 67f % w) + shift * .38f
        val y = h + 4f + (i * 17 % 144)
        drawLine(if (i % 4 == 0) light.horizon.copy(.64f) else light.reflections,
            Offset(x, y), Offset(x + 14 + i % 16, y), 2.5f, StrokeCap.Round)
    }
}

private fun DrawScope.track(view: RoadView) {
    val time = view.frame.seconds
    val light = view.light
    // Sample densely near the camera and progressively farther apart in depth.
    val rows = Array(82) { i -> view.section(cameraDistance * (1f / (.035f + i * .025f) - 1f)) }
    fun band(left: Float, right: Float, rise: Float = 0f): Path = Path().apply {
        for (i in rows.indices) {
            val p = view.point(left, rows[i], rise)
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        for (i in rows.lastIndex downTo 0) {
            val p = view.point(right, rows[i], rise)
            lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(band(-2.76f, 2.76f), Color(0xff72538e))
    drawPath(band(-2.66f, 2.66f), light.sidewalk)
    drawPath(band(-1.88f, 1.88f), light.curb)
    drawPath(band(-1.58f, 1.58f), Brush.verticalGradient(
        listOf(light.roadFar, light.roadNear), view.horizon, view.height))
    for (sign in -1..1 step 2) {
        drawPath(band(sign * 1.54f, sign * 1.6f), light.stripe)
        drawPath(band(sign * 1.71f, sign * 1.86f), Color(0xffac6093))
    }
    val first = floor(time * 3f).toInt()
    for (i in first + 42 downTo first - 2) {
        val ahead = i / 3f - time
        if (ahead < -.72f) continue
        val row = view.section(ahead)
        val end = view.section(ahead + .16f)
        drawLine(light.markings.copy(alpha = .58f), view.point(-1.54f, row),
            view.point(1.54f, row), row.scale(0f) * 1.9f)
        for (side in -1..1 step 2) {
            val z = row.scale(side * 1.78f)
            val lane = .52f * side
            drawLine(light.stripe, view.point(lane, row), view.point(lane, end), z * 4f, StrokeCap.Round)
            val post = view.point(1.78f * side, row)
            val top = view.point(1.78f * side, row, 36f)
            drawLine(Color(0xff854777), post, top, z * 6f, StrokeCap.Round)
            if (light.night > 0f && z > .25f) glow(top, 13f * z, butter, .74f * light.night)
            drawCircle(butter, 5f * z, top)
            val petal = view.point(side * 2.12f, row)
            drawCircle(Color(0xffffb8c2), 4f * z, petal)
            drawCircle(Color(0xffffdfc4), 2.5f * z, petal + Offset(8f * z, 4f * z))
        }
    }
    for (side in -1..1 step 2) {
        drawPath(band(side * 1.75f, side * 1.81f, 36f), light.rail)
    }
    for (i in first + 42 downTo first - 2) {
        if (i.mod(2) != 0) continue
        val ahead = i / 3f - time
        if (ahead < -.72f) continue
        val row = view.section(ahead)
        for (side in -1..1 step 2) {
            val z = row.scale(side * 2.33f)
            val base = view.point(side * 2.33f, row)
            if (base.x !in -80f..view.width + 80f) continue
            drawOval(cocoa.copy(.21f), base - Offset(20 * z, 5 * z), Size(40 * z, 10 * z))
            translate(base.x, base.y) {
                scale(z * .9f, Offset.Zero) {
                    if ((i / 2 + side).mod(3) == 0) lantern(light) else blossom(light)
                }
            }
        }
    }
    val haze = (view.feet - view.horizon) * .20f
    drawRect(Brush.verticalGradient(listOf(light.water, light.water, light.water.copy(alpha = 0f)),
        view.horizon - haze * .4f, view.horizon + haze), Offset(0f, view.horizon), Size(view.width, haze))
    if (view.frame.boost > 0) {
        val vanishing = view.point(0f, view.section(9f))
        for (i in 0..25) {
            val z = .14f + cycle(time * .75f + i * .237f) * .86f
            val side = (if (i % 2 == 0) 1 else -1) * (136f + (i * 81 % 280))
            val end = Offset(view.width / 2 + side, view.height * ((i * 73 % 400) / 400f))
            val from = vanishing + (end - vanishing) * z
            val to = vanishing + (end - vanishing) * (z + if (view.frame.rewinding) -.1f else .1f)
            drawLine(butter.copy(alpha = view.frame.boost * .8f), from, to, z * 4f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.finishLine(view: RoadView) {
    val remaining = view.duration - view.clock
    if (view.duration <= 0 || remaining !in -.1f..9f) return
    val visibility = (9f - remaining).coerceIn(0f, 1f)
    val row = view.section(remaining)
    for (j in -1..0) {
        val a = view.section(remaining + .067f * j)
        val b = view.section(remaining + .067f * (j + 1))
        for (i in -6..5) {
            val left = i * .25f
            val right = left + .255f
            val tile = Path().apply {
                val p = view.point(left, a)
                moveTo(p.x, p.y)
                for (v in listOf(view.point(right, a), view.point(right, b), view.point(left, b))) lineTo(v.x, v.y)
                close()
            }
            drawPath(tile, (if ((i + j).mod(2) == 0) cocoa else Cream).copy(alpha = visibility))
        }
    }
    for (sign in -1..1 step 2) {
        val side = sign * 1.48f
        val z = row.scale(side)
        val top = view.point(side, row, 164f)
        drawLine(cocoa.copy(alpha = visibility), view.point(side, row), top, 6f * z, StrokeCap.Round)
        drawCircle(butter.copy(alpha = visibility), 8f * z, top)
        val flag = top + Offset(-sign * 23f * z, 34f * z)
        drawRoundRect(coral.copy(alpha = visibility), flag - Offset(22f, 23f) * z,
            Size(44f * z, 46f * z), CornerRadius(6f * z))
        squareAt(flag.x - 17f * z, flag.y - 17f * z, 34f * z) { paw(butter.copy(alpha = visibility)) }
    }
}

private fun DrawScope.coins(view: RoadView, route: DashRoute) {
    val seconds = view.frame.seconds
    val start = route.coinGroupStart(seconds)
    for (index in start + 24 downTo start - 1) {
        val arrival = route.coinTime(index)
        val ahead = arrival - seconds
        if (ahead !in -.22f..5.9f) continue
        if (!route.hasCoin(view.clock + ahead, view.duration)) continue
        val row = view.section(ahead)
        val side = if (view.frame.manualLane == null) view.lane(arrival)
            else view.frame.scene.mix { it.route.playLane(arrival + it.offset) }
        val z = row.scale(side)
        val point = view.point(side, row)
        if (ahead < 0f && view.frame.manualLane != null) {
            val pickup = view.frame.pickup
            // Missed coins pass the kitten. Only a real pickup gets a burst.
            if (pickup == null || pickup.hit || index != pickup.index) continue
        } else if (ahead < 0f) {
            val pulse = -ahead / .22f
            for (side in -1..1 step 2) {
                spark(point.x + side * (34 + pulse * 36), view.feet - 55 - 46 * pulse,
                    (1 - pulse) * 13, butter)
            }
            continue
        }
        val radius = 19f * z
        val coin = point - Offset(0f, view.frame.scene.coinHeight(index) * z)
        drawOval(cocoa.copy(.18f), point - Offset(radius, radius * .22f), Size(2 * radius, radius * .44f))
        val angle = 1.16f * sin(index.mod(10) * .91f + seconds.mod(4f) * PI.toFloat() / 2f)
        dashCoin(coin, radius, angle, index.mod(5) == 0)
    }
}

// An angled cylinder projects to two elliptical faces and a strip of rim.
// Limit the tilt so the emblem remains legible as a coin approaches.
private fun DrawScope.dashCoin(center: Offset, r: Float, angle: Float, isPaw: Boolean) {
    val halfEdge = sin(angle) * r * .16f
    val face = center + Offset(halfEdge, 0f)
    val thickness = abs(halfEdge)
    val width = cos(angle)
    val edge = Brush.verticalGradient(listOf(Color(0xfffaae38), Color(0xffe98425),
        Color(0xff9e4433)), center.y - r, center.y + r)
    drawOval(edge, center - Offset(halfEdge + r * width, r), Size(2 * r * width, 2 * r))
    drawRect(edge, center - Offset(thickness, r), Size(2 * thickness, 2 * r))
    scale(width, 1f, face) {
        val shine = Brush.linearGradient(listOf(butter, Color(0xffffdb56), Color(0xffed9523)),
            face - Offset(.42f * r, r), face + Offset(.42f * r, r))
        drawCircle(Color(0xffb4582e), r, face)
        drawCircle(shine, r * .93f, face)
        drawCircle(Color(0xffdf8229), r * .74f, face)
        drawCircle(shine, r * .66f, face)
        if (isPaw) squareAt(face.x - r, face.y - r, r * 2) { paw(cocoa) }
        else note(face.x, face.y, r * .98f, cocoa, 12f)
    }
    spark(face.x - r * width * .63f, face.y - r * .7f, r * .37f, Cream)
}

private fun DrawScope.blossom(light: DashLight) {
    drawLine(cocoa, Offset.Zero, Offset(0f, -115f), 16f)
    drawCircle(light.shade, 53f, Offset(0f, -115f))
    drawCircle(light.canopy, 43f, Offset(-23f, -134f))
    drawCircle(light.flower, 43f, Offset(25f, -125f))
    drawCircle(light.petal, 45f, Offset(0f, -164f))
    spark(-16f, -161f, 13f, butter)
    spark(31f, -127f, 8f, Cream)
}

private fun DrawScope.lantern(light: DashLight) {
    if (light.night > 0f) glow(Offset(0f, -170f), 85f, Color(0xffffcb75), .75f * light.night)
    drawLine(cocoa, Offset.Zero, Offset(0f, -180f), 10f)
    drawRoundRect(cocoa, Offset(-29f, -203f), Size(58f, 65f), CornerRadius(19f))
    drawRoundRect(butter, Offset(-25f, -199f), Size(50f, 56f), CornerRadius(16f))
    squareAt(-26f, -197f, 52f) { paw(coral) }
    drawRoundRect(cocoa, Offset(-7f, -213f), Size(14f, 14f), CornerRadius(5f))
}

private fun DrawScope.contactShadow(x: Float, y: Float, radius: Float, height: Float) {
    val center = Offset(x, y - 2f)
    scale(1f, .26f, center) {
        drawCircle(Brush.radialGradient(listOf(cocoa.copy(.46f - .2f * height),
            cocoa.copy(.24f - .12f * height), cocoa.copy(0f)), center, radius * 1.22f),
            radius * 1.22f, center)
    }
}

private val confetti = listOf(coral, butter, Color(0xff8eebd5), Color(0xffffd458), Color(0xffab83ff))

private fun DrawScope.celebrate(view: RoadView, x: Float, age: Float) {
    val d = min(96f, (view.feet - view.horizon) * .37f)
    val step = (age / .62f).coerceAtMost(3f)
    val t = cycle(step)
    val jump = 4 * t * (1 - t) * (1f - floor(step) * .16f)
    val y = view.feet - d * .85f * jump
    val shadow = d * (.44f - jump * .14f)
    contactShadow(x, view.feet, shadow, jump)
    for (i in 0 until 68) {
        val side = if (i % 2 == 0) 1 else -1
        val life = (age - (i % 9) * .065f) / 1.6f
        if (life !in 0f..1f) continue
        val u = x + side * (d * .48f + life * (i * 83 % 310 - 65)) + sin(10 * life + i) * 15
        val v = view.feet - d * .6f - 4 * life * (1 - life) * d * (1f + i * 37 % 31 / 10f) + life * 90
        rotate(i * 17f + life * 620f, Offset(u, v)) {
            drawRoundRect(confetti[i % confetti.size].copy(alpha = min(1f, 4 * (1f - life))),
                Offset(u, v), Size(6f, 12f), CornerRadius(2f))
        }
    }
    for (side in -1..1 step 2) {
        spark(x + side * d * .76f, y - d * 1.1f, 9f + 7f * jump, butter)
        spark(x + side * d * .54f, y - d * 1.52f, 6f + 4f * jump, Cream)
    }
    squareAt(x - d / 2, y - d * 1.42f, d) {
        view.kitten.draw(this, KittenPose(
            turn = smoothTurn(age / .38f), jump = jump,
            bank = .16f * sin(PI.toFloat() * step),
        ))
    }
}

private fun DrawScope.launchKitten(view: RoadView, motion: DashMotion, px: Float) {
    val t = motion.progress
    val pose = landingAt((t * 1280).toLong()) ?: return
    val lane = view.frame.manualLane ?: view.lane(view.frame.seconds)
    val x = view.point(lane, view.section(0f)).x
    val d = min(86f, (view.feet - view.horizon) * .36f)
    val cover = motion.cover
    val start = cover.width / px
    val lift = smoothTurn(t / .33f)
    val shrink = smoothTurn(t / .56f)
    val fall = 1f - pose.height
    val origin = (cover.top + cover.width * DJ_CENTER) / px
    val peak = min(origin, view.height * .24f)
    val center = origin + (peak - origin) * lift + (view.feet - d * .72f - peak) * fall
    val middle = cover.center.x / px + (x - cover.center.x / px) * smoothTurn((t - .14f) / .60f)
    val width = start * DJ_SIZE * (1f - shrink) + d * shrink
    val feet = center + .72f * width
    if (t > .42f) contactShadow(x, view.feet, d * .48f * (1f - .66f * pose.height), pose.height)
    if (motion.entering && pose.dust > 0f) {
        for (side in -1..1 step 2) for (i in 0..4) {
            val t = pose.dust
            val dust = Offset(x + side * d * (.22f + (.42f + i * .11f) * t),
                view.feet - d * (.14f + .14f * i) * t * (1 - t))
            drawCircle(Cream.copy(alpha = 1f - t), d * (.08f + .055f * t), dust)
        }
    }
    scale(1f + .23f * pose.squash, 1f - .27f * pose.squash, Offset(middle, feet)) {
        squareAt(middle - width / 2, center - width * .70f, width) {
            val sprite = if (t < .43f) motion.portrait else view.kitten
            sprite.draw(this, motion.music.pose(t, pose.height))
        }
    }
}

private fun DrawScope.performTrick(view: RoadView, x: Float, feet: Float, d: Float, trick: Trick, t: Float) {
    val wave = sin(PI.toFloat() * t)
    val flipping = trick == Trick.FLIP
    val turn = if (flipping) 0f else smoothTurn(min(t, 1 - t) / .30f)
    val bank = when (trick) {
        Trick.HEARTS -> -.22f * wave
        Trick.FLIP -> .17f * wave
        Trick.SING -> sin(t * 4 * PI.toFloat()) * .22f
    }
    squareAt(x - d / 2, feet - d * 1.42f, d) {
        view.kitten.draw(this, KittenPose(
            turn = turn, bank = bank, jump = wave,
            flip = if (flipping) smoothTurn((t - .06f) / .88f) else 0f,
            mouth = if (trick == Trick.SING) .2f + .8f * abs(sin(t * 11f)) else .55f,
        ))
    }
    for (side in -1..1 step 2) for (i in 0..1) {
        val cx = x + side * d * (.45f + t * .4f - .24f * i)
        val cy = feet - d * (1.1f + .4f * i + t * .66f)
        val radius = d * wave * (.16f - .04f * i)
        when (trick) {
            Trick.HEARTS -> heart(cx, cy, radius)
            Trick.FLIP -> spark(cx, cy, radius, butter)
            Trick.SING -> note(cx, cy, radius * 2.2f, cocoa, side * 18f)
        }
    }
}

private fun DrawScope.pickupBurst(x: Float, feet: Float, d: Float, t: Float) {
    val center = Offset(x, feet - d * .68f)
    val radius = d * (.45f + .6f * t)
    drawCircle(butter.copy(alpha = (1f - t) * .77f), radius, center, style = Stroke(4f * (1f - t)))
    for (i in 0..7) {
        val angle = i * PI.toFloat() / 4f + t * .4f
        val p = center + Offset(cos(angle), sin(angle)) * radius
        spark(p.x, p.y, (1f - t) * d * .16f, if (i % 2 == 0) butter else Color(0xffffce3e))
    }
    val coin = Offset(x, feet - d * (1.52f + t * .6f))
    val r = d * .18f * (1f - t * t)
    drawCircle(cocoa, r, coin)
    drawCircle(Color(0xffffdf76), r * .89f, coin)
    squareAt(coin.x - r * .67f, coin.y - r * .67f, r * 1.34f) { paw(cocoa) }
}
