package my.nighttalker.sidea

data class Track(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
)

fun List<Track>.matching(query: String, favorites: Set<String>, onlyFavorites: Boolean): List<Track> {
    val term = query.trim()
    return filter {
        (!onlyFavorites || it.uri in favorites) &&
            (it.title.contains(term, ignoreCase = true) ||
                it.artist.contains(term, ignoreCase = true) ||
                it.album.contains(term, ignoreCase = true))
    }
}

fun formatTime(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / 1000
    val minutes = seconds / 60
    val prefix = if (minutes >= 60) "${minutes / 60}:" + (minutes % 60).toString().padStart(2, '0')
        else minutes.toString()
    return "$prefix:" + (seconds % 60).toString().padStart(2, '0')
}
