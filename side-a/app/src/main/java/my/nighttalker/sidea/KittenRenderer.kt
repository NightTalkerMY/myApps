package my.nighttalker.sidea

import kotlin.math.*

// Cat-local axes, with positive Y down and positive Z toward the viewer.
internal data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(v: V3) = V3(x + v.x, y + v.y, z + v.z)
    operator fun times(s: Float) = V3(x * s, y * s, z * s)
}

internal data class Rig(
    val origin: V3 = V3(0f, 0f, 0f),
    val x: V3 = V3(1f, 0f, 0f), val y: V3 = V3(0f, 1f, 0f), val z: V3 = V3(0f, 0f, 1f),
) {
    fun at(a: Float, b: Float, c: Float) = copy(origin = origin + x * a + y * b + z * c)
    fun yaw(a: Float) = copy(x = x * cos(a) + z * -sin(a), z = x * sin(a) + z * cos(a))
    fun pitch(a: Float) = copy(y = y * cos(a) + z * sin(a), z = z * cos(a) + y * -sin(a))
    fun roll(a: Float) = copy(x = x * cos(a) + y * sin(a), y = y * cos(a) + x * -sin(a))
}

// Shade each material once, from a plum shadow to a soft sunlit highlight.
internal class Paint3D(rgb: Int) {
    val colors = IntArray(256) { i ->
        val t = i / 200f
        fun channel(c: Int, shade: Int): Int {
            val dark = c * .45f + shade * .55f
            return (dark + (c - dark) * min(1f, t) + max(0f, t - 1f) * (255 - c) * 2.2f)
                .roundToInt().coerceIn(0, 255)
        }
        (255 shl 24) or (channel(rgb shr 16 and 255, 73) shl 16) or
            (channel(rgb shr 8 and 255, 22) shl 8) or channel(rgb and 255, 65)
    }
}

// Orthographic renderer for a single character. Intersect each camera ray
// with a rotated ellipsoid, keeping the nearest surface in a depth buffer.
// The small, fixed render target bounds work independently of phone resolution.
internal class KittenRenderer(val size: Int = 360) {
    val pixels = IntArray(size * size)
    private val depth = FloatArray(pixels.size)
    private val scale = size / 180f
    private val unit = 1f / scale

    fun clear() {
        pixels.fill(0)
        depth.fill(Float.NEGATIVE_INFINITY)
    }

    fun hideBelow(y: Float) {
        val first = ((y * scale + size * .5f).toInt().coerceIn(0, size)) * size
        pixels.fill(0, first)
        depth.fill(Float.NEGATIVE_INFINITY, first)
    }

    fun solid(rig: Rig, rx: Float, ry: Float, rz: Float, paint: Paint3D, tabby: Paint3D? = null) {
        val o = rig.origin
        val cx = o.x * scale + size * .5f
        val cy = o.y * scale + size * .5f
        val a = rig.x * (1f / rx)
        val b = rig.y * (1f / ry)
        val c = rig.z * (1f / rz)
        // Q = R diag(1/r²) Rᵀ. Complete the square in Z to get the
        // projected ellipse, then solve only the covered span of each row.
        val zz = a.z * a.z + b.z * b.z + c.z * c.z
        val xz = a.x * a.z + b.x * b.z + c.x * c.z
        val yz = a.y * a.z + b.y * b.z + c.y * c.z
        val xx = a.x * a.x + b.x * b.x + c.x * c.x - xz * xz / zz
        val yy = a.y * a.y + b.y * b.y + c.y * c.y - yz * yz / zz
        val xy = a.x * a.y + b.x * b.y + c.x * c.y - xz * yz / zz
        val span = yy - xy * xy / xx
        val height = scale / sqrt(span)
        val top = max(0, ceil(cy - height).toInt())
        val bottom = min(size - 1, floor(cy + height).toInt())
        val invZZ = 1f / zz
        for (row in top..bottom) {
            val y = (row - cy) * unit
            val remainder = 1f - span * y * y
            if (remainder <= 0f) continue
            val mid = cx - scale * xy * y / xx
            val width = scale * sqrt(remainder / xx)
            val left = max(0, ceil(mid - width).toInt())
            val right = min(size - 1, floor(mid + width).toInt())
            var index = row * size + left
            for (column in left..right) {
                val x = (column - cx) * unit
                val d = (column - mid) * unit
                val h = sqrt(max(0f, (remainder - d * d * xx) * invZZ))
                val z = h - (xz * x + yz * y) * invZZ
                val surface = z + o.z
                if (surface > depth[index]) {
                    depth[index] = surface
                    val nx = xx * x + xy * y + xz * h
                    val ny = yy * y + xy * x + yz * h
                    val nz = zz * h
                    val invLength = 1f / sqrt(max(1e-10f, nx * nx + ny * ny + nz * nz))
                    val light = (-.46f * nx - .71f * ny + .53f * nz) * invLength
                    val rim = (nz * invLength).coerceIn(0f, 1f)
                    val shine = max(0f, (-.24f * nx - .42f * ny + .875f * nz) * invLength)
                    val s4 = shine * shine * shine * shine
                    val tone = (110f + light * 90f + 47f * s4 * s4 * s4 -
                        max(0f, .42f - rim) * 176f).toInt().coerceIn(0, 255)
                    var material = paint
                    if (tabby != null) {
                        // The three markings wrap around the crown in model space.
                        val u = abs(a.x * x + a.y * y + a.z * z)
                        val v = b.x * x + b.y * y + b.z * z
                        val w = c.x * x + c.y * y + c.z * z
                        val edge = if (w > 0f) .08f else .42f
                        val center = if (u < .16f) 0f else .31f
                        if (v < -edge - center * .6f - (u - center) * (u - center) * 43f) material = tabby
                    }
                    pixels[index] = material.colors[tone]
                }
                index++
            }
        }
    }
}
