package my.nighttalker.sidea

import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private lateinit var session: MediaSession
    private lateinit var profileListener: SharedPreferences.OnSharedPreferenceChangeListener

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val settings = soundSettings()
        val processor = SoundProcessor().apply { selected = settings.profile() }
        profileListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == PROFILE_KEY) processor.selected = prefs.profile()
        }
        settings.registerOnSharedPreferenceChangeListener(profileListener)
        val player = ExoPlayer.Builder(this, SoundRenderers(this, processor))
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        DashPlayback.attach(player)
        // A random starting index can land halfway through ExoPlayer's shuffled queue.
        player.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED &&
                    player.shuffleModeEnabled && !timeline.isEmpty
                ) {
                    player.seekToDefaultPosition(timeline.getFirstWindowIndex(true))
                }
            }
        })
        val openPlayer = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player).setSessionActivity(openPlayer).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        soundSettings().unregisterOnSharedPreferenceChangeListener(profileListener)
        DashPlayback.detach()
        session.player.release()
        session.release()
        super.onDestroy()
    }
}

fun Player.startQueue(tracks: List<Track>, index: Int = 0, shuffled: Boolean = false) {
    if (tracks.isEmpty()) return
    shuffleModeEnabled = shuffled
    setMediaItems(tracks.map(Track::asMediaItem), index, 0L)
    prepare()
    play()
}

fun Player.togglePlayback() {
    when {
        playbackState == Player.STATE_ENDED -> {
            seekToDefaultPosition(if (shuffleModeEnabled) currentTimeline.getFirstWindowIndex(true) else 0)
            play()
        }
        playbackState == Player.STATE_IDLE -> {
            prepare()
            play()
        }
        playWhenReady -> pause()
        else -> play()
    }
}
