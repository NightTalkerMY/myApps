package my.nighttalker.sidea

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media as Audio
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val musicPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

val musicCollection = Audio.EXTERNAL_CONTENT_URI

suspend fun readLibrary(resolver: ContentResolver): List<Track> = withContext(Dispatchers.IO) {
    val columns = arrayOf(
        Audio._ID, Audio.TITLE, Audio.ARTIST, Audio.ALBUM, Audio.DURATION, Audio.DISPLAY_NAME,
    )
    val cursor = checkNotNull(resolver.query(
        musicCollection, columns, "${Audio.IS_MUSIC} != 0", null, "${Audio.TITLE} COLLATE NOCASE ASC",
    ))
    cursor.use {
        fun tag(index: Int) = it.getString(index)?.takeUnless { value ->
            value.isBlank() || value == MediaStore.UNKNOWN_STRING
        }
        buildList {
            while (it.moveToNext()) {
                add(Track(
                    uri = ContentUris.withAppendedId(musicCollection, it.getLong(0)).toString(),
                    title = tag(1) ?: tag(5)?.substringBeforeLast('.') ?: "Untitled",
                    artist = tag(2) ?: "Unknown artist",
                    album = tag(3).orEmpty(),
                    durationMs = it.getLong(4),
                ))
            }
        }
    }
}

fun Track.asMediaItem(): MediaItem = MediaItem.Builder()
    .setUri(uri)
    .setMediaId(uri)
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build(),
    )
    .build()
