package app.peekowl.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.data.UnlockEvent
import app.peekowl.monitor.AppLog
import app.peekowl.monitor.Health
import app.peekowl.monitor.MonitorService
import app.peekowl.monitor.PhotoGuard
import app.peekowl.monitor.Problem
import app.peekowl.monitor.ProtectionTile
import app.peekowl.monitor.Siren
import kotlinx.coroutines.delay

private const val RECENT_COUNT = 3

@Composable
fun HomeScreen(
    events: List<UnlockEvent>,
    appCounts: Map<Long, Int>,
    summary: Summary?,
    onDismissSummary: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onSetUpPhoto: (Mode) -> Unit,
    onOpenSettings: () -> Unit,
    onSetPin: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    val siren = remember { Siren() }
    DisposableEffect(siren) { onDispose { siren.stop() } }

    var enabled by remember { mutableStateOf(settings.enabled) }
    var mode by remember { mutableStateOf(settings.mode) }
    var logApps by remember { mutableStateOf(settings.logApps) }

    fun setProtection(on: Boolean) {
        enabled = on
        MonitorService.setProtection(context, on)
    }

    // Protection starts even if notifications are refused; only the status notification is hidden.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        setProtection(true)
    }

    fun toggleProtection() {
        if (!enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setProtection(!enabled)
        }
    }

    LifecycleResumeEffect(Unit) {
        if (ProtectionTile.takeToggleRequest()) toggleProtection()
        onPauseOrDispose { }
    }

    // Permissions change outside of Compose, so they are read again on every return.
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    val problems = remember(revision, enabled, mode, logApps) { if (enabled) Health.problems(context) else emptyList() }

    var pauseLeft by remember { mutableLongStateOf(PhotoGuard.ownerPauseLeft()) }
    LaunchedEffect(revision) {
        do {
            pauseLeft = PhotoGuard.ownerPauseLeft()
            delay(1_000)
        } while (pauseLeft > 0)
    }

    fun openSystemScreen(intent: Intent) {
        AppLock.expectReturn()
        context.startActivity(intent)
    }

    fun openAppDetails() = openSystemScreen(
        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )

    fun openUsageAccess() = try {
        openSystemScreen(Intent(SystemSettings.ACTION_USAGE_ACCESS_SETTINGS))
    } catch (error: ActivityNotFoundException) {
        Log.w("PeekOwl", "No usage access settings", error)
        openAppDetails()
    }

    val activity = LocalActivity.current
    val askPhone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        revision++
        // After two refusals Android stops asking; only the settings page is left.
        if (!granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE) == false) {
            openAppDetails()
        }
    }

    fun fix(problem: Problem) {
        when (problem) {
            Problem.STOPPED -> {
                Health.foundStopped = false
                revision++
            }
            Problem.CAMERA, Problem.OVERLAY -> onSetUpPhoto(mode)
            Problem.PIN -> onSetPin()
            Problem.CALLS -> askPhone.launch(Manifest.permission.READ_PHONE_STATE)
            Problem.NOTIFICATIONS -> openSystemScreen(
                Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName),
            )
            Problem.BATTERY -> openAppDetails()
            Problem.USAGE -> openUsageAccess()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 26.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
            }
        }
        if (problems.isNotEmpty()) {
            item { HealthCard(problems, onFix = ::fix) }
        }
        if (summary != null) {
            item { SummaryCard(summary, onOpen = onOpenJournal, onDismiss = onDismissSummary) }
        }
        if (enabled && !settings.isScheduledNow()) {
            item {
                Text(
                    stringResource(R.string.schedule_outside),
                    style = MaterialTheme.typography.bodySmall,
                    color = OwlColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (enabled && mode != Mode.SILENT && pauseLeft > 0) {
            item {
                OwnerPauseBanner(minutesLeft = ((pauseLeft + 59_999) / 60_000).toInt()) {
                    PhotoGuard.endOwnerPause()
                    pauseLeft = 0
                }
            }
        }
        item {
            StatusCard(
                enabled = enabled,
                onToggle = ::toggleProtection,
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
                    if (it.takesPhoto && !PhotoGuard.isReady(context)) {
                        onSetUpPhoto(it)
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
                        Mode.SILENT_PHOTO -> R.string.mode_silent_photo_hint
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
                val photoMode = mode.takesPhoto
                OutlineAction(
                    stringResource(if (photoMode) R.string.test_camera else R.string.test_signal),
                    Modifier.weight(1.7f),
                ) {
                    when {
                        !photoMode -> siren.play(context.applicationContext, settings.sirenSound, durationMs = 3_000)
                        !PhotoGuard.isReady(context) -> onSetUpPhoto(mode) // a permission was taken back
                        mode == Mode.SILENT_PHOTO ->
                            PhotoGuard.takeSilently(context, System.currentTimeMillis(), rehearsal = true)
                        else -> {
                            AppLock.expectReturn()
                            PhotoGuard.rehearse(context)
                        }
                    }
                }
                OutlineAction(stringResource(R.string.battery_settings), Modifier.weight(1f)) { openAppDetails() }
            }
        }
        item {
            SettingCard(title = stringResource(R.string.app_log), hint = stringResource(R.string.app_log_hint)) {
                Switch(
                    checked = logApps,
                    onCheckedChange = { on ->
                        logApps = on
                        AppLog.setEnabled(context, on)
                        if (on && !AppLog.hasAccess(context)) openUsageAccess()
                    },
                )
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
            LogRow(
                event,
                caption = dayLabel(dateOf(event.at)),
                apps = appCounts[event.at] ?: 0,
                onOpenPhoto = onOpenPhoto,
            )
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
    SegmentedSelector(
        options = Mode.entries,
        selected = selected,
        label = {
            stringResource(
                when (it) {
                    Mode.SILENT -> R.string.mode_silent
                    Mode.SIGNAL -> R.string.mode_signal
                    Mode.PHOTO -> R.string.mode_photo
                    Mode.SILENT_PHOTO -> R.string.mode_silent_photo
                },
            )
        },
        onSelect = onSelect,
    )
}

@Composable
private fun SummaryCard(summary: Summary, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(OwlColors.Surface, RoundedCornerShape(22.dp))
            .padding(start = 18.dp, end = 6.dp, top = 12.dp),
    ) {
        Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.titleMedium)
        Text(
            pluralStringResource(R.plurals.unlocks, summary.unlocks, summary.unlocks) + ", " +
                pluralStringResource(R.plurals.photos, summary.photos, summary.photos),
            style = MaterialTheme.typography.bodyMedium,
            color = OwlColors.Muted,
        )
        Row {
            TextButton(onClick = onOpen) { Text(stringResource(R.string.log_title)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        }
    }
}

@Composable
private fun HealthCard(problems: List<Problem>, onFix: (Problem) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(OwlColors.Surface, RoundedCornerShape(22.dp))
            .border(1.dp, OwlColors.Coral, RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            stringResource(R.string.health_title),
            style = MaterialTheme.typography.titleMedium,
            color = OwlColors.CoralText,
        )
        problems.forEach { problem ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        when (problem) {
                            Problem.STOPPED -> R.string.problem_stopped
                            Problem.CAMERA -> R.string.problem_camera
                            Problem.OVERLAY -> R.string.problem_overlay
                            Problem.PIN -> R.string.problem_pin
                            Problem.CALLS -> R.string.problem_calls
                            Problem.NOTIFICATIONS -> R.string.problem_notifications
                            Problem.BATTERY -> R.string.problem_battery
                            Problem.USAGE -> R.string.problem_usage
                        },
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { onFix(problem) }) {
                    Text(stringResource(if (problem == Problem.STOPPED) R.string.ok else R.string.fix))
                }
            }
        }
    }
}

@Composable
private fun OwnerPauseBanner(minutesLeft: Int, onEnd: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(OwlColors.Raised, CircleShape)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.owner_pause_left, minutesLeft),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onEnd) { Text(stringResource(R.string.owner_pause_end)) }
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
