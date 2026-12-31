package my.nighttalker.sidea

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val plum = Color(0xff532f4b)

@Composable
internal fun DashModes(game: CoinRun?, wide: Boolean, select: (Boolean) -> Unit, modifier: Modifier) {
    val manual = game != null
    val score = game?.score
    val finished = DashPlayback.finishStarted != 0L
    val muted = score?.muted == true && !finished
    var hint by remember(manual) { mutableStateOf(manual && score?.attempts == 0) }
    LaunchedEffect(manual) {
        if (manual) {
            delay(3200)
            hint = false
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.clip(CircleShape).background(Cream.copy(.96f)).padding(3.dp).selectableGroup()) {
                for (play in listOf(false, true)) {
                    val active = manual == play
                    val ink = if (active) Cream else plum
                    Row(Modifier.clip(CircleShape).background(if (active) Accent else Color.Transparent)
                        .selectable(active, role = Role.RadioButton, onClick = { select(play) })
                        .height(38.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (play) Icons.Rounded.SportsEsports else Icons.Rounded.AutoAwesome,
                            null, Modifier.size(17.dp), tint = ink)
                        Spacer(Modifier.width(5.dp))
                        Text(if (play) "Play" else "Auto", fontWeight = FontWeight.Bold,
                            color = ink, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            if (score != null) {
                Row(Modifier.background(plum.copy(.96f), CircleShape)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Canvas(Modifier.size(21.dp)) {
                        drawCircle(Color(0xffffad38))
                        drawCircle(Color(0xffffdf76), size.width * .41f)
                        squareAt(size.width * .16f, size.height * .16f, size.width * .68f) { paw(plum) }
                    }
                    Text(if (finished) "${score.caught}/${score.attempts}" else score.caught.toString(),
                        fontSize = 15.sp, color = Cream, fontWeight = FontWeight.Black, maxLines = 1)
                    Icon(when {
                        finished -> Icons.Rounded.EmojiEvents
                        muted -> Icons.AutoMirrored.Rounded.VolumeOff
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    }, when {
                        finished -> "Final score"
                        muted -> "Muted. Catch a coin to hear the music."
                        else -> "Music on"
                    }, Modifier.size(21.dp), tint = if (muted) Color(0xffff9ba8) else Color(0xffaaf5d5))
                }
            }
        }
        if (!wide && !finished && game != null) {
            AnimatedVisibility(hint || game.waiting || (score?.streak ?: 0) >= 3) {
                val message = when {
                    game.waiting -> "Swipe to catch a coin and unmute"
                    hint -> "Swipe left or right to change lanes"
                    else -> "${score?.streak} in a row!"
                }
                Text(message, Modifier.padding(top = 7.dp).background(plum.copy(.9f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Cream)
            }
        }
    }
}
