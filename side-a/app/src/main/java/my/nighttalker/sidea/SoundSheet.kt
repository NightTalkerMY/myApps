package my.nighttalker.sidea

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SoundProfile.icon
    get() = when (this) {
        SoundProfile.ORIGINAL -> Icons.Rounded.GraphicEq
        SoundProfile.BLUETOOTH -> Icons.Rounded.Earbuds
        SoundProfile.WIRED -> Icons.Rounded.Headset
        SoundProfile.OVER_EAR -> Icons.Rounded.Headphones
        SoundProfile.CAR -> Icons.Rounded.DirectionsCar
        SoundProfile.PHONE -> Icons.Rounded.PhoneAndroid
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSheet(current: SoundProfile, select: (SoundProfile) -> Unit, dismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = dismiss, containerColor = Cream, contentColor = TextInk,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("PureSound", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                TextButton(dismiss) { Text("Done", fontSize = 16.sp) }
            }
            Text("Choose a sound profile. Your audio output stays the same.",
                Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp), color = Muted, fontSize = 14.sp)
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SoundProfile.entries.forEach { profile ->
                    val selected = current == profile
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Accent.copy(alpha = 0.14f) else Panel)
                            .selectable(selected, role = Role.RadioButton) { select(profile) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(profile.icon, null, tint = if (selected) Accent else TextInk)
                        Column(Modifier.weight(1f)) {
                            Text(profile.title, fontWeight = FontWeight.Bold, color = if (selected) Accent else TextInk)
                            Text(profile.description, fontSize = 13.sp, lineHeight = 18.sp, color = Muted)
                        }
                        RadioButton(selected, onClick = null,
                            colors = RadioButtonDefaults.colors(unselectedColor = Muted))
                    }
                }
            }
        }
    }
}
