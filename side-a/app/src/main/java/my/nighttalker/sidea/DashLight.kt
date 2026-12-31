package my.nighttalker.sidea

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// These are artistic local-clock cues. No location or network access is needed.
internal data class DashLight(
    val zenith: Color, val sky: Color, val horizon: Color,
    val distant: Color, val buildings: Color, val water: Color, val deepWater: Color,
    val roadFar: Color, val roadNear: Color,
    val night: Float, val sun: Float, val moon: Float,
    val sunX: Float = .5f, val sunY: Float = .6f,
    val moonX: Float = .5f, val moonY: Float = .6f,
) {
    val sidewalk = lerp(Color(0xffbc83ad), Color(0xff554983), night)
    val curb = lerp(Color(0xfffcd9b1), Color(0xffb393cb), night)
    val markings = lerp(Color(0xffcd7385), Color(0xff3f356c), night)
    val stripe = lerp(Color(0xfffff1ce), Color(0xffdfc9ff), night)
    val glass = lerp(horizon, sky, .34f)
    val reflections = lerp(sky, water, .55f)
    val canopy = lerp(Color(0xffff99ae), Color(0xff9067b4), night)
    val flower = lerp(Color(0xfffc86a2), Color(0xff704f9e), night)
    val petal = lerp(Color(0xffffb8c2), Color(0xffc78bce), night)
    val shade = lerp(Color(0xffc65c89), Color(0xff473976), night)
    val rail = lerp(Color(0xff8262b2), Color(0xffab94e8), night)

    fun blend(to: DashLight, t: Float): DashLight {
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return DashLight(
            lerp(zenith, to.zenith, t), lerp(sky, to.sky, t), lerp(horizon, to.horizon, t),
            lerp(distant, to.distant, t), lerp(buildings, to.buildings, t),
            lerp(water, to.water, t), lerp(deepWater, to.deepWater, t),
            lerp(roadFar, to.roadFar, t), lerp(roadNear, to.roadNear, t),
            mix(night, to.night), mix(sun, to.sun), mix(moon, to.moon),
            mix(sunX, to.sunX), mix(sunY, to.sunY),
            mix(moonX, to.moonX), mix(moonY, to.moonY),
        )
    }
}

private val midnight = DashLight(
    Color(0xff17183f), Color(0xff3e418e), Color(0xffbf87be),
    Color(0xff584e95), Color(0xff302960), Color(0xff443677), Color(0xff191c45),
    Color(0xff8069a1), Color(0xff403e79), 1f, 0f, 1f,
)
private val blueHour = DashLight(
    Color(0xff393b84), Color(0xff9167b4), Color(0xffffac9f),
    Color(0xff865197), Color(0xff533573), Color(0xff664784), Color(0xff2d275c),
    Color(0xffc784a5), Color(0xff654989), .74f, .15f, .32f,
)
private val dawn = DashLight(
    Color(0xff9588df), Color(0xffffb1c3), Color(0xffffe8a6),
    Color(0xffc48ab3), Color(0xff9166a5), Color(0xff996fae), Color(0xff61518b),
    Color(0xffffd7be), Color(0xffe68799), .17f, 1f, 0f,
)
private val morning = DashLight(
    Color(0xff77b8f3), Color(0xffade4fc), Color(0xffffeed1),
    Color(0xffa999ca), Color(0xff8079b3), Color(0xff79acce), Color(0xff52639c),
    Color(0xffffd9ad), Color(0xffe89084), 0f, 1f, 0f,
)
private val daylight = DashLight(
    Color(0xff4596ed), Color(0xff8addff), Color(0xffe9faff),
    Color(0xff81a9db), Color(0xff626eac), Color(0xff58b2cf), Color(0xff435d97),
    Color(0xffffd4aa), Color(0xffdc847d), 0f, 1f, 0f,
)
private val sunset = DashLight(
    Color(0xff9266c5), Color(0xffff8e97), Color(0xffffd679),
    Color(0xffb56191), Color(0xff774684), Color(0xff975885), Color(0xff513575),
    Color(0xffffad82), Color(0xffc66680), .28f, 1f, 0f,
)

private val schedule = listOf(
    0 to midnight, 285 to midnight, 335 to blueHour, 390 to dawn,
    480 to morning, 660 to daylight, 900 to daylight, 1005 to morning,
    1095 to sunset, 1155 to blueHour, 1215 to midnight, 1440 to midnight,
)

internal fun dashLightAt(time: LocalTime): DashLight {
    val minute = time.hour * 60 + time.minute
    val next = schedule.indexOfFirst { it.first > minute }
    val (start, from) = schedule[next - 1]
    val (end, to) = schedule[next]
    val light = if (from === to) from else from.blend(to, (minute - start).toFloat() / (end - start))
    val phase = (minute * PI / 720).toFloat()
    // Keep the highest point of each arc clear of the song title and mode switch.
    return light.copy(
        sunX = .57f - .21f * sin(phase),
        sunY = .80f + .19f * cos(phase),
        moonX = .60f + .15f * sin(phase),
        moonY = .75f - .14f * cos(phase),
    )
}

@Composable
internal fun rememberDashLight(): State<DashLight> {
    val context = LocalContext.current
    var target by remember { mutableStateOf(dashLightAt(LocalTime.now())) }
    val current = remember { mutableStateOf(target) }
    LifecycleResumeEffect(context) {
        fun refresh() { target = dashLightAt(LocalTime.now()) }
        val clock = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }
        val changes = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, clock, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
        onPauseOrDispose { context.unregisterReceiver(clock) }
    }
    // Animate the palette itself so a manual time change never winds through
    // an entire day. This also updates a paused scene without running its game clock.
    LaunchedEffect(target) {
        val start = current.value
        val end = target
        if (start != end) {
            animate(0f, 1f, animationSpec = tween(1450)) { t, _ -> current.value = start.blend(end, t) }
            current.value = end
        }
    }
    return current
}
