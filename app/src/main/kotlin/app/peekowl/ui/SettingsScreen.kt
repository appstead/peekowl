package app.peekowl.ui

import android.app.Activity
import android.app.LocaleManager
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings as SystemSettings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import app.peekowl.R
import app.peekowl.data.Settings
import app.peekowl.monitor.PhotoGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val PAUSE_CHOICES = listOf(0, 1, 5, 15)
private val DELAY_CHOICES = listOf(0, 5, 10)
private val DURATION_CHOICES = listOf(3, 10, 30)

@Composable
fun SettingsScreen(onBack: () -> Unit, onSetPin: () -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var pause by remember { mutableIntStateOf(settings.ownerPauseMinutes) }
    var fingerprint by remember { mutableStateOf(settings.fingerprint) }
    val hasPin = settings.hasPin

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(stringResource(R.string.settings_title), onBack)
        SettingCard(
            title = stringResource(R.string.pin_card),
            hint = stringResource(if (hasPin) R.string.pin_card_hint else R.string.problem_pin),
        ) {
            CardButton(stringResource(if (hasPin) R.string.pin_change else R.string.pin_set), onClick = onSetPin)
        }
        if (hasPin && Fingerprint.isAvailable(context)) {
            SettingCard(
                title = stringResource(R.string.fingerprint),
                hint = stringResource(R.string.fingerprint_hint),
            ) {
                Switch(
                    checked = fingerprint,
                    onCheckedChange = { on ->
                        fingerprint = on && Fingerprint.enable(context)
                        if (!on) settings.fingerprint = false
                    },
                )
            }
        }
        SectionTitle(stringResource(R.string.owner_pause))
        SegmentedSelector(
            options = PAUSE_CHOICES,
            selected = pause,
            label = {
                if (it == 0) stringResource(R.string.owner_pause_off) else stringResource(R.string.minutes, it)
            },
            onSelect = {
                pause = it
                settings.ownerPauseMinutes = it
                PhotoGuard.endOwnerPause()
            },
        )
        Hint(stringResource(R.string.owner_pause_hint))
        AlarmSettings()
        ScheduleSettings()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LanguageSettings()
    }
}

private enum class Language(val tag: String) { SYSTEM(""), UKRAINIAN("uk"), ENGLISH("en") }

/** Android itself keeps the language of one app from API 33; older phones follow the system. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LanguageSettings() {
    val manager = LocalContext.current.getSystemService(LocaleManager::class.java)
    val tag = manager.applicationLocales.toLanguageTags().substringBefore('-')
    SectionTitle(stringResource(R.string.language))
    SegmentedSelector(
        options = Language.entries,
        selected = Language.entries.firstOrNull { it.tag == tag } ?: Language.SYSTEM,
        label = {
            stringResource(
                when (it) {
                    Language.SYSTEM -> R.string.language_system
                    Language.UKRAINIAN -> R.string.language_uk
                    Language.ENGLISH -> R.string.language_en
                },
            )
        },
        // The system recreates the activity with the new language.
        onSelect = { manager.applicationLocales = LocaleList.forLanguageTags(it.tag) },
    )
}

@Composable
private fun AlarmSettings() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var delay by remember { mutableIntStateOf(settings.sirenDelaySeconds) }
    var duration by remember { mutableIntStateOf(settings.sirenSeconds) }
    var sound by remember { mutableStateOf(settings.sirenSound) }
    // Null for the default sound, or for one that is gone.
    val chosenName by produceState<String?>(null, sound) {
        value = withContext(Dispatchers.IO) {
            sound?.let { RingtoneManager.getRingtone(context, it.toUri())?.getTitle(context) }
        }
    }
    val soundName = chosenName ?: stringResource(R.string.sound_default)
    val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) return@rememberLauncherForActivityResult
        val picked = IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        sound = picked?.takeUnless { it == SystemSettings.System.DEFAULT_ALARM_ALERT_URI }?.toString()
        settings.sirenSound = sound
    }

    SectionTitle(stringResource(R.string.alarm_delay))
    SegmentedSelector(
        options = DELAY_CHOICES,
        selected = delay,
        label = {
            if (it == 0) stringResource(R.string.alarm_delay_none) else stringResource(R.string.seconds, it)
        },
        onSelect = {
            delay = it
            settings.sirenDelaySeconds = it
        },
    )
    // The countdown screen needs the PIN and "display over other apps", granted in photo mode setup.
    val blocked = delay > 0 && !PhotoGuard.canAskForPin(context)
    Hint(stringResource(if (blocked) R.string.alarm_delay_blocked else R.string.alarm_delay_hint))
    if (blocked) {
        CardButton(stringResource(R.string.perm_overlay)) {
            AppLock.expectReturn()
            context.startActivity(
                Intent(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()),
            )
        }
    }

    SectionTitle(stringResource(R.string.alarm_duration))
    SegmentedSelector(
        options = DURATION_CHOICES,
        selected = duration,
        label = { stringResource(R.string.seconds, it) },
        onSelect = {
            duration = it
            settings.sirenSeconds = it
        },
    )
    SettingCard(title = stringResource(R.string.alarm_sound), hint = soundName) {
        CardButton(stringResource(R.string.pin_change)) {
            AppLock.expectReturn()
            pickSound.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(
                        RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        sound?.toUri() ?: SystemSettings.System.DEFAULT_ALARM_ALERT_URI,
                    ),
            )
        }
    }
}

@Composable
private fun ScheduleSettings() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var enabled by remember { mutableStateOf(settings.scheduleEnabled) }
    var from by remember { mutableIntStateOf(settings.scheduleFrom) }
    var to by remember { mutableIntStateOf(settings.scheduleTo) }

    fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(hour * 60 + minute) },
            current / 60,
            current % 60,
            DateFormat.is24HourFormat(context),
        ).show()
    }

    SettingCard(title = stringResource(R.string.schedule), hint = stringResource(R.string.schedule_hint)) {
        Switch(
            checked = enabled,
            onCheckedChange = {
                enabled = it
                settings.scheduleEnabled = it
            },
        )
    }
    if (enabled) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardButton(stringResource(R.string.schedule_from, clock(from)), Modifier.weight(1f)) {
                pickTime(from) {
                    from = it
                    settings.scheduleFrom = it
                }
            }
            CardButton(stringResource(R.string.schedule_to, clock(to)), Modifier.weight(1f)) {
                pickTime(to) {
                    to = it
                    settings.scheduleTo = it
                }
            }
        }
    }
}

private fun clock(minutes: Int): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(LocalTime.of(minutes / 60, minutes % 60))

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontSize = 13.sp,
        color = OwlColors.Muted,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = OwlColors.Muted)
}

@Composable
private fun SettingCard(title: String, hint: String, control: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OwlColors.Surface, RoundedCornerShape(22.dp))
            .heightIn(min = 88.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Hint(hint)
        }
        control()
    }
}

@Composable
private fun CardButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = OwlColors.Raised, contentColor = OwlColors.Primary),
        modifier = modifier.heightIn(min = 48.dp),
    ) { Text(label) }
}
