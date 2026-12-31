package my.nighttalker.sidea

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Cream = Color(0xfffff8f3)
val TextInk = Color(0xff432e43)
val Muted = Color(0xff806374)
val Panel = Color(0xffffe5e5)
val Accent = Color(0xffb43860)

private val covers = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

@Composable
internal fun coverBitmap(id: String, pixels: Int): Bitmap? {
    val context = LocalContext.current
    val key = "$pixels/$id"
    val image by produceState(covers[key], key) {
        value = covers[key] ?: withContext(Dispatchers.IO) {
            runCatching {
                val uri = id.toUri()
                if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(uri, Size(pixels, pixels), null)
                } else {
                    val retriever = MediaMetadataRetriever()
                    val bytes = try {
                        retriever.setDataSource(context, uri)
                        retriever.embeddedPicture
                    } finally {
                        retriever.release()
                    }
                    bytes?.let {
                        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size, options)
                        options.inSampleSize = (maxOf(options.outWidth, options.outHeight) / pixels).coerceAtLeast(1)
                        options.inJustDecodeBounds = false
                        android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size, options)
                    }
                }
            }.getOrNull()?.also { covers.put(key, it) }
        }
    }
    return image
}

@Composable
fun Cover(id: String, modifier: Modifier) {
    val bitmap = coverBitmap(id, 180)
    Box(modifier.clip(RoundedCornerShape(16.dp))) {
        if (bitmap == null) CatCover(id.hashCode(), Modifier.fillMaxSize())
        else Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

