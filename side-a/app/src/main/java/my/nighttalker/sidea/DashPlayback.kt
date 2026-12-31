package my.nighttalker.sidea

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

// The service and activity share the main looper in this app. Only the service
// owns the player. The UI supplies visibility and draws from the same clock.
@androidx.annotation.OptIn(UnstableApi::class)
internal object DashPlayback : Player.Listener {
    const val CELEBRATION_MS = 2200L
    private val handler = Handler(Looper.getMainLooper())
    private var engine: ExoPlayer? = null
    private var visible = false
    private var savedVolume: Float? = null
    var round by mutableIntStateOf(0)
        private set

    // Only attenuate this player. Preserve the existing gain and leave the
    // device's media volume, playWhenReady and playback clock untouched.
    fun muteForMiss(muted: Boolean) {
        val player = engine ?: return
        if (muted && visible && finishStarted == 0L) {
            if (savedVolume == null) savedVolume = player.volume
            player.volume = 0f
        } else {
            savedVolume?.let { player.volume = it }
            savedVolume = null
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        muteForMiss(false)
        round++
    }

    var finishStarted by mutableLongStateOf(0L)
        private set
    var advancing by mutableStateOf(false)
        private set

    private val resume = Runnable {
        val player = engine ?: return@Runnable
        if (advancing && player.playerError == null && player.playbackState == Player.STATE_READY) {
            clearFinish()
            // Resuming the held period preserves shuffle and repeat-one order.
            player.play()
        } else clearFinish()
    }

    fun attach(player: ExoPlayer) {
        engine = player
        player.pauseAtEndOfMediaItems = visible
        player.addListener(this)
    }

    fun detach() {
        muteForMiss(false)
        clearFinish()
        engine?.removeListener(this)
        engine = null
    }

    fun setDashVisible(show: Boolean) {
        visible = show
        engine?.pauseAtEndOfMediaItems = show
        if (!show) {
            muteForMiss(false)
            if (advancing) resume.run() else clearFinish()
        }
    }

    fun cancelAdvance() {
        handler.removeCallbacks(resume)
        advancing = false
    }

    private fun clearFinish() {
        cancelAdvance()
        finishStarted = 0L
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        val player = engine ?: return
        if (playWhenReady) {
            clearFinish()
        } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
            muteForMiss(false)
            if (!visible) {
                // Leaving Dash may coincide with an already queued pause event.
                if (player.playbackState == Player.STATE_READY) player.play()
                return
            }
            clearFinish()
            finishStarted = SystemClock.uptimeMillis()
            if (player.playbackState != Player.STATE_ENDED) {
                advancing = true
                handler.postAtTime(resume, finishStarted + CELEBRATION_MS)
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_IDLE -> {
                muteForMiss(false)
                clearFinish()
            }
            Player.STATE_READY, Player.STATE_BUFFERING -> Unit
            Player.STATE_ENDED -> {
                muteForMiss(false)
                cancelAdvance()
                if (visible && finishStarted == 0L) finishStarted = SystemClock.uptimeMillis()
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
    ) {
        val continuePlaying = advancing && reason == Player.DISCONTINUITY_REASON_SEEK
        clearFinish()
        if (continuePlaying) engine?.play()
    }
}
