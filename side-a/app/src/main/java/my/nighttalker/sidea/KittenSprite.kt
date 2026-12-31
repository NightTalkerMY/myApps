package my.nighttalker.sidea

import androidx.core.graphics.createBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale

// Bridge the model's depth-buffered image to the same canvas as the scenery.
internal class KittenSprite(resolution: Int = 360) {
    private val model = KittenRenderer(resolution)
    private val buffer = createBitmap(model.size, model.size)
    private val image = buffer.asImageBitmap()
    private var lastPose: KittenPose? = null

    fun draw(canvas: DrawScope, pose: KittenPose) {
        if (pose != lastPose) {
            model.render(pose)
            buffer.setPixels(model.pixels, 0, model.size, 0, 0, model.size, model.size)
            lastPose = pose
        }
        with(canvas) {
            scale(180f / model.size, Offset(50f, 70f)) {
                drawImage(image, Offset(50f - model.size / 2f, 70f - model.size / 2f))
            }
        }
    }
}

internal fun smoothTurn(t: Float): Float {
    val progress = t.coerceIn(0f, 1f)
    return progress * progress * (3f - 2f * progress)
}
