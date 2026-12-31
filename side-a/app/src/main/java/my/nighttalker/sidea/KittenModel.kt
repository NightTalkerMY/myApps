package my.nighttalker.sidea

import kotlin.math.*

private val fur = Paint3D(0xffb254)
private val caramel = Paint3D(0xde7137)
private val milk = Paint3D(0xfff0d4)
private val pink = Paint3D(0xff8c9a)
private val ink = Paint3D(0x422338)
private val berry = Paint3D(0xef4669)
private val gold = Paint3D(0xffdb67)
private val grape = Paint3D(0x8451bc)
private val lilac = Paint3D(0xc8a6ff)
private val band = Paint3D(0x55385e)
private val white = Paint3D(0xffffff)
private const val halfTurn = PI.toFloat()

internal data class KittenPose(
    val turn: Float = 0f, val stride: Float = 0f, val running: Boolean = false,
    val bank: Float = 0f, val heading: Float = 0f, val jump: Float = 0f, val tilt: Float = 0f,
    val wave: Float = 0f, val blink: Boolean = false, val mouth: Float = .55f,
    val flip: Float = 0f, val dj: DjPose? = null,
)

private fun KittenRenderer.ball(rig: Rig, x: Float, y: Float, z: Float, radius: Float, paint: Paint3D) {
    solid(rig.at(x, y, z), radius, radius, radius, paint)
}

private fun KittenRenderer.paw(rig: Rig, radius: Float, paint: Paint3D) {
    solid(rig.at(0f, .26f * radius, 0f), radius * .57f, radius * .44f, radius * .18f, paint)
    for (i in -1..1) {
        ball(rig, i * radius * .51f, radius * (if (i == 0) -.51f else -.28f), 0f, radius * .23f, paint)
    }
}

private fun KittenRenderer.head(rig: Rig, pose: KittenPose) {
    solid(rig, 44f, 36f, 36f, fur, caramel)
    // Arched headband behind the ears, with a bright seam.
    for (i in -19..19) {
        val a = i * .08f
        val link = rig.at(46f * sin(a), -43f * cos(a) + 4f, 5f).roll(a)
        solid(link, 9.8f, 3.8f, 6.2f, band)
        solid(link.at(0f, -1.3f, 0f), 8.4f, 3f, 5f, berry)
    }
    for (s in listOf(-1f, 1f)) {
        // Nested cross sections form rounded triangular ears.
        val ear = rig.at(s * 26f, -22f, -5f).roll(s * .32f)
        for (i in 0..17) {
            val t = i / 17f
            solid(ear.at(0f, -20f * t, 0f), 15f - 12f * t, 8f - 4.5f * t, 11f - 8f * t, fur)
            if (t < .82f) solid(ear.at(0f, -17f * t, -9f + 6f * t), 8f - 7f * t, 5f, 2.3f, pink)
        }
        val cup = rig.at(43f * s, 6f, 1f).yaw(s * halfTurn / 2)
        solid(cup, 17f, 20f, 7.5f, band)
        solid(cup.at(0f, 0f, 4.5f), 15f, 17f, 7f, grape)
        solid(cup.at(0f, 0f, 8f), 12f, 14f, 5.5f, lilac)
        paw(cup.at(0f, 0f, 13f), 9f, band)

        // Cheeks and eyes follow the rounded face instead of a flat decal.
        solid(rig.at(s * 8f, 16f, -30f), 15f, 12f, 6f, milk)
        solid(rig.at(s * 25f, 9f, -27.8f).yaw(-s * .54f), 6.3f, 3.1f, 2f, pink)
        if (pose.dj != null && pose.dj.reach > .55f && !pose.blink) {
            val eye = rig.at(s * 17f, 1f, -33f).yaw(-s * .32f)
            solid(eye, 5.9f, 7.3f, 3.2f, ink)
            ball(eye, 1.6f, -2.6f, -3f, 1.85f, white)
            ball(eye, -1.9f, 2f, -3f, .9f, milk)
        } else for (i in -5..5) {
            val x = s * 17f + i
            val y = if (pose.blink) 2f + (25f - i * i) * .06f else 3f - (25f - i * i) * .17f
            val z = -36f * sqrt(1f - x * x / (44f * 44f) - y * y / (36f * 36f))
            ball(rig, x, y, z - .45f, 1.85f, ink)
        }
    }
    solid(rig.at(0f, 7.5f, -36f), 3.4f, 2.4f, 2f, ink)
    val opening = 2f + 6f * pose.mouth
    val smile = pose.dj?.reach ?: 0f
    solid(rig.at(0f, 12f + opening, -35.4f), 5.4f + smile, opening, 2f, ink)
    solid(rig.at(0f, 12f + 1.45f * opening, -37f), 3.7f, opening * .48f, .85f, pink)
    if (smile > 0f) for (s in listOf(-1f, 1f)) {
        for (i in 0..8) {
            val u = i / 8f
            ball(rig, s * 8f * u, 10f + 3.8f * sin(u * 2.7f), -37f, 1.02f * smile, ink)
        }
        for (i in -1..1 step 2) {
            solid(rig.at(32f * s, 14f + i * 3f, -23f).yaw(-s * .62f).roll(.17f * s * i),
                7f * smile, .66f * smile, .7f * smile, ink)
        }
    }
}

// An articulated model, shared by running, the landing, tricks and the finish.
// Yaw turns around the spine. A somersault pitches around the center of mass.
internal fun KittenRenderer.render(p: KittenPose) {
    clear()
    val swing = if (p.running) sin(p.stride) else 0f
    val lift = if (p.running) cos(p.stride) else 0f
    val angle = halfTurn * p.turn + p.heading
    val root = Rig().pitch(-.105f).roll(p.bank + .035f * lift)
        .pitch(2f * halfTurn * p.flip).yaw(angle).at(0f, -70f, 0f)
    val torso = root.at(0f, 94f, 0f).yaw(.115f * swing)
    // Swing the tail out behind the bag, alternating with the gait.
    val curl = 14f + 7f * swing - 7f * (p.dj?.reach ?: 0f)
    for (i in 0..19) {
        val t = i / 19f
        val x = (42f + 4f * lift) * sin(t * 1.59f) * t
        val y = 115f + sin(t * 3.85f) * 9f - t * t * curl
        val z = 11f + 19f * sin(2.4f * t)
        // Orient overlapping sections along the local curve tangent.
        val dx = (42f + 4f * lift) * (sin(t * 1.59f) + 1.59f * t * cos(t * 1.59f))
        val dy = 34.65f * cos(t * 3.85f) - 2f * t * curl
        val dz = 45.6f * cos(t * 2.4f)
        val joint = root.at(x, y, z).roll(atan2(-dx, dy)).pitch(atan2(dz, hypot(dx, dy)))
        val r = 6.6f - 1.35f * t
        solid(joint, r, if (i == 19) r else 10f, r, when (i) {
            in 16..19 -> milk
            9, 10, 13 -> caramel
            else -> fur
        })
    }
    for (s in listOf(-1f, 1f)) {
        val leg = root.at(s * 12f, 109f, 0f).roll(-s * (.1f + p.jump * .41f))
            .pitch(.68f * swing * s + p.jump * .2f)
        solid(leg.at(0f, 10f, 0f), 8.6f, 15f, 8.6f, fur)
        val foot = leg.at(0f, 22f - max(0f, lift * s) * 4f, -2f).pitch(.32f * max(0f, swing * s))
        solid(foot, 10.5f, 10.3f, 12.8f, milk)
        paw(foot.at(0f, 9.5f, 0f).pitch(-halfTurn / 2f), 8f, pink)

    }
    solid(torso, 26f, 26f, 21f, berry)
    paw(torso.at(0f, 1f + (p.dj?.reach ?: 0f) * 3f, -20.6f).yaw(halfTurn), 12f, milk)
    for (s in listOf(-1f, 1f)) {
        solid(torso.at(s * 17, -4f, 9f), 5f, 20f, 12f, band)
    }
    val bag = torso.at(0f, 0f, 19f)
    solid(bag, 21f, 20f, 10f, band)
    solid(bag.at(0f, .5f, 3.5f), 19f, 17f, 10f, grape)
    solid(bag.at(0f, 1f, 9f), 15f, 13f, 6f, lilac)
    paw(bag.at(0f, 1f, 14.6f), 11f, gold)
    val dj = p.dj
    val neck = root.at(0f, 44f + (dj?.nod ?: 0f), -2f)
        .yaw(.28f * sin(angle) + .035f * swing + (dj?.sway ?: 0f))
        .roll(p.tilt).pitch(.045f * lift + .08f * p.jump + (dj?.nod ?: 0f) * .035f)
    head(neck, p)
    // The console occludes the torso and legs, while the paws reach over it.
    if (dj != null) hideBelow(dj.desk)
    for (s in listOf(-1f, 1f)) {
        val raised = if (s < 0f) max(p.wave, p.jump) else p.jump
        val reach = dj?.reach ?: 0f
        val slide = if (s > 0f) dj?.scratch ?: 0f else 0f
        val spread = .55f + 1.51f * raised
        val arm = torso.at(s * 18f, -6f, 0f)
            .roll(-s * (spread + ((if (s > 0f) .54f - slide * .64f else .95f) - spread) * reach))
            .pitch(-s * .94f * swing * (1f - raised) - (1.04f + .34f * slide) * reach)
        val length = 25f + 10f * raised + 13f * reach
        solid(arm.at(0f, 11f + reach * 7, 0f), 8f, 16f + reach * 6, 8f, fur)
        val hand = arm.at(0f, length, -2f)
        ball(hand, 0f, 0f, 0f, 9.4f, milk)
        if (raised > .1f) paw(hand.at(0f, 0f, -8.7f).yaw(halfTurn), 6.5f, pink)
    }
}
