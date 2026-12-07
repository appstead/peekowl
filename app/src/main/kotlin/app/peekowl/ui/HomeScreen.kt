package app.peekowl.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.data.UnlockEvent
import app.peekowl.monitor.MonitorService
import app.peekowl.monitor.PhotoGuard
import app.peekowl.monitor.Siren

private const val RECENT_COUNT = 3

@Composable
fun HomeScreen(
    events: List<UnlockEvent>,
    onOpenJournal: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onSetUpPhoto: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    val siren = remember { Siren(context.applicationContext) }
    DisposableEffect(siren) { onDispose { siren.stop() } }

    var enabled by remember { mutableStateOf(settings.enabled) }
    var mode by remember { mutableStateOf(settings.mode) }

    fun setProtection(on: Boolean) {
        settings.enabled = on
        enabled = on
        if (on) MonitorService.start(context) else MonitorService.stop(context)
    }

    // Protection starts even if notifications are refused; only the status notification is hidden.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        setProtection(true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 26.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        item {
            StatusCard(
                enabled = enabled,
                onToggle = {
                    if (!enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        setProtection(!enabled)
                    }
                },
            )
        }
        item {
            Text(
                stringResource(R.string.mode_title),
                style = MaterialTheme.typography.labelMedium,
                fontSize = 13.sp,
                color = OwlColors.Muted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        item {
            ModeSelector(
                selected = mode,
                onSelect = {
                    if (it == Mode.PHOTO && !PhotoGuard.isReady(context)) {
                        onSetUpPhoto()
                    } else {
                        settings.mode = it
                        mode = it
                        if (enabled) MonitorService.start(context)
                    }
                },
            )
        }
        item {
            Text(
                stringResource(
                    when (mode) {
                        Mode.SILENT -> R.string.mode_silent_hint
                        Mode.SIGNAL -> R.string.mode_signal_hint
                        Mode.PHOTO -> R.string.mode_photo_hint
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                fontSize = 13.sp,
                color = OwlColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val photoMode = mode == Mode.PHOTO
                OutlineAction(
                    stringResource(if (photoMode) R.string.test_camera else R.string.test_signal),
                    Modifier.weight(1.7f),
                ) {
                    when {
                        !photoMode -> siren.play()
                        PhotoGuard.isReady(context) -> PhotoGuard.rehearse(context)
                        else -> onSetUpPhoto() // a permission was taken back
                    }
                }
                OutlineAction(stringResource(R.string.battery_settings), Modifier.weight(1f)) {
                    context.startActivity(
                        Intent(
                            SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }
            }
        }
        item {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.log_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1f),
                )
                if (events.isNotEmpty()) {
                    TextButton(onClick = onOpenJournal) { Text(stringResource(R.string.log_all)) }
                }
            }
        }
        if (events.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.log_empty),
                    color = OwlColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                )
            }
        }
        items(events.take(RECENT_COUNT), key = { it.id }) { event ->
            LogRow(event, caption = dayLabel(dateOf(event.at)), onOpenPhoto = onOpenPhoto)
        }
    }
}

@Composable
private fun StatusCard(enabled: Boolean, onToggle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OwlColors.Surface, RoundedCornerShape(28.dp))
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(214.dp), contentAlignment = Alignment.BottomCenter) {
            Image(
                painterResource(if (enabled) R.drawable.owl_awake else R.drawable.owl_asleep),
                contentDescription = null, // the title below says the same
                modifier = Modifier.fillMaxSize(),
            )
            // The render is cut at the chest; fade it into the card.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, OwlColors.Surface))),
            )
        }
        Text(
            stringResource(if (enabled) R.string.protection_on else R.string.protection_off),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (enabled) R.string.protection_on_hint else R.string.protection_off_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = OwlColors.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Button(
            onClick = onToggle,
            colors = if (enabled) {
                ButtonDefaults.buttonColors(containerColor = OwlColors.Raised, contentColor = OwlColors.Primary)
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp)
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(if (enabled) R.string.protection_turn_off else R.string.protection_turn_on), fontSize = 15.sp)
        }
    }
}

@Composable
private fun ModeSelector(selected: Mode, onSelect: (Mode) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(OwlColors.Surface, CircleShape)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        Mode.entries.forEach { mode ->
            val active = mode == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) OwlColors.Cyan else Color.Transparent)
                    .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(
                        when (mode) {
                            Mode.SILENT -> R.string.mode_silent
                            Mode.SIGNAL -> R.string.mode_signal
                            Mode.PHOTO -> R.string.mode_photo
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 15.sp,
                    color = if (active) OwlColors.Surface else OwlColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun OutlineAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OwlColors.Primary),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(label, textAlign = TextAlign.Center)
    }
}
