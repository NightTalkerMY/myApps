package my.nighttalker.sidea

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.BLACK),
        )
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Accent, onPrimary = Cream, background = Cream,
                surface = Panel, onSurface = TextInk, onBackground = TextInk,
                onSurfaceVariant = Muted, secondaryContainer = Panel,
            )) {
                Surface(Modifier.fillMaxSize(), color = Cream) {
                    Box(Modifier.fillMaxSize()) { MusicApp() }
                }
            }
        }
    }

    @Composable
    private fun MusicApp() {
        val prefs = remember { getSharedPreferences("library", Context.MODE_PRIVATE) }
        var favorites by remember {
            mutableStateOf(prefs.getStringSet("favorites", null).orEmpty().toSet())
        }
        val toggleFavorite: (String) -> Unit = { uri ->
            favorites = if (uri in favorites) favorites - uri else favorites + uri
            prefs.edit { putStringSet("favorites", favorites) }
        }
        fun hasAccess() = checkSelfPermission(musicPermission) == PackageManager.PERMISSION_GRANTED
        var allowed by remember { mutableStateOf(hasAccess()) }
        var denied by rememberSaveable { mutableStateOf(false) }
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            allowed = it
            denied = !it
        }
        var revision by remember { mutableIntStateOf(0) }
        LifecycleResumeEffect(allowed) {
            allowed = hasAccess()
            revision++
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { revision++ }
            }
            if (allowed) contentResolver.registerContentObserver(musicCollection, true, observer)
            onPauseOrDispose { contentResolver.unregisterContentObserver(observer) }
        }
        if (!allowed) {
            val settings = denied && !shouldShowRequestPermissionRationale(musicPermission)
            Welcome(if (settings) WelcomeState.Settings else WelcomeState.Permission) {
                if (settings) startActivity(Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri(),
                )) else request.launch(musicPermission)
            }
            return
        }

        var tracks by remember { mutableStateOf<List<Track>?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(revision) {
            // The first resume schedules the initial scan.
            if (revision == 0) return@LaunchedEffect
            if (tracks != null) delay(200)
            failed = false
            try {
                tracks = readLibrary(contentResolver)
            } catch (cancelled: CancellationException) {
                // A newer MediaStore update superseded this scan.
                throw cancelled
            } catch (_: SecurityException) {
                allowed = false
                denied = true
            } catch (_: IllegalStateException) {
                failed = true
            }
        }

        var controller by remember { mutableStateOf<MediaController?>(null) }
        var connectionFailed by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        DisposableEffect(attempt) {
            connectionFailed = false
            val token = SessionToken(this@MainActivity, ComponentName(this@MainActivity, PlaybackService::class.java))
            var active = true
            val future = MediaController.Builder(this@MainActivity, token)
                .setListener(object : MediaController.Listener {
                    override fun onDisconnected(controller: MediaController) {
                        if (active) connectionFailed = true
                    }
                })
                .buildAsync()
            future.addListener({
                if (active) {
                    controller = runCatching { future.get() }.getOrNull()
                    connectionFailed = controller == null
                }
            }, androidx.core.content.ContextCompat.getMainExecutor(this@MainActivity))
            onDispose {
                active = false
                MediaController.releaseFuture(future)
            }
        }
        val player = controller
        val songs = tracks
        when {
            failed || connectionFailed -> Welcome(WelcomeState.Error) {
                if (failed) revision++
                if (connectionFailed) attempt++
            }
            songs == null || player == null -> Box(Modifier.fillMaxSize(), androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator()
            }
            songs.isEmpty() && player.mediaItemCount == 0 -> Welcome(WelcomeState.Empty) { revision++ }
            else -> PlayerScreens(songs, player, favorites, toggleFavorite)
        }
    }
}

data class Playback(
    val id: String?,
    val title: String,
    val artist: String,
    val playing: Boolean,
    val repeat: Int,
    val shuffle: Boolean,
    val hasNext: Boolean,
    val duration: Long,
    val error: Boolean,
)

private fun Player.snapshot() = Playback(
    currentMediaItem?.mediaId, mediaMetadata.title?.toString().orEmpty(),
    mediaMetadata.artist?.toString().orEmpty(),
    playWhenReady && playbackState != Player.STATE_ENDED && playerError == null,
    repeatMode, shuffleModeEnabled, hasNextMediaItem(), duration.coerceAtLeast(0), playerError != null,
)

@Composable
private fun PlayerScreens(
    tracks: List<Track>, player: Player, favorites: Set<String>, toggleFavorite: (String) -> Unit,
) {
    var state by remember(player) { mutableStateOf(player.snapshot()) }
    val context = LocalContext.current
    val settings = remember(context) { context.soundSettings() }
    var profile by remember(settings) { mutableStateOf(settings.profile()) }
    var showSound by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { state = player.snapshot() }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val open = animateFloatAsState(if (expanded) 1f else 0f, tween(if (expanded) 460 else 380),
        label = "Expand mini player")
    val visible by remember { derivedStateOf { open.value > 0f } }
    var mini by remember { mutableStateOf(Rect.Zero) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        val library = Modifier.weight(1f).graphicsLayer {
            scaleX = 1f - .04f * open.value
            scaleY = scaleX
            alpha = 1f - .32f * open.value
        }
        LibraryScreen(tracks, player, state, favorites, toggleFavorite, library,
            profile, openSound = { showSound = true })
        if (state.id != null) MiniPlayer(player, state,
            Modifier.onGloballyPositioned { mini = it.boundsInRoot() }) { expanded = true }
    }
    if ((expanded || visible) && state.id != null) {
        BackHandler { expanded = false }
        // Keep the library and its scroll position alive until the sheet settles.
        // Only transform drawing so the Dash launch point stays in screen coordinates.
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = (open.value * 4f).coerceAtMost(1f)
        }.drawWithContent {
            val t = open.value
            if (t >= 1f || mini.isEmpty) {
                drawContent()
            } else {
                val card = lerp(mini, Rect(Offset.Zero, size), t)
                val outline = Path().apply {
                    addRoundRect(RoundRect(card, CornerRadius(24.dp.toPx() * (1f - t))))
                }
                clipPath(outline) {
                    translate(top = card.top) { this@drawWithContent.drawContent() }
                }
            }
        }) {
            NowPlaying(player, state, state.id in favorites, { state.id?.let(toggleFavorite) },
                profile, openSound = { showSound = true }, collapse = { expanded = false })
        }
    }
    if (showSound) {
        SoundSheet(profile, select = {
            profile = it
            settings.edit { putString(PROFILE_KEY, profile.name) }
        }, dismiss = { showSound = false })
    }
}
