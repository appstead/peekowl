package app.peekowl.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.monitor.PhotoGuard
import kotlinx.coroutines.launch

/** Permissions of the two photo modes. Camera and overlay are required, the others are advice. */
@Composable
fun PhotoSetupScreen(mode: Mode, onBack: () -> Unit, onNext: () -> Unit, contentPadding: PaddingValues) {
    val silent = mode == Mode.SILENT_PHOTO
    val context = LocalContext.current
    val activity = LocalActivity.current
    // Permissions change outside of Compose, so they are read again on every return.
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }

    val packageUri = "package:${context.packageName}".toUri()
    fun openSystemScreen(action: String) {
        AppLock.expectReturn()
        context.startActivity(Intent(action, packageUri))
    }

    fun openAppSettings() = openSystemScreen(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS)

    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        revision++
        // After two refusals Android stops asking; only the settings page is left.
        if (!granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false) {
            openAppSettings()
        }
    }
    val askPhone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        revision++
        if (!granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE) == false) {
            openAppSettings()
        }
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        revision++
        if (!granted) openAppSettings()
    }

    val state = remember(revision) {
        Grants(
            camera = PhotoGuard.hasCamera(context),
            overlay = SystemSettings.canDrawOverlays(context),
            phone = PhotoGuard.seesCalls(context),
            notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
            battery = context.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(context.packageName),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(stringResource(if (silent) R.string.setup_title_silent else R.string.setup_title), onBack)
        Text(stringResource(if (silent) R.string.setup_intro_silent else R.string.setup_intro), color = OwlColors.Muted)
        PermissionCard(R.string.perm_camera, R.string.perm_camera_hint, state.camera) {
            askCamera.launch(Manifest.permission.CAMERA)
        }
        PermissionCard(
            R.string.perm_overlay,
            if (silent) R.string.perm_overlay_hint_silent else R.string.perm_overlay_hint,
            state.overlay,
        ) {
            openSystemScreen(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION)
        }
        if (!silent) {
            PermissionCard(R.string.perm_phone, R.string.perm_phone_hint, state.phone) {
                askPhone.launch(Manifest.permission.READ_PHONE_STATE)
            }
        }
        PermissionCard(R.string.perm_notifications, R.string.perm_notifications_hint, state.notifications) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        PermissionCard(R.string.perm_battery, R.string.perm_battery_hint, state.battery) { openAppSettings() }
        Button(
            onClick = onNext,
            enabled = state.camera && state.overlay,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.next)) }
    }
}

private data class Grants(
    val camera: Boolean,
    val overlay: Boolean,
    val phone: Boolean,
    val notifications: Boolean,
    val battery: Boolean,
)

@Composable
private fun PermissionCard(title: Int, hint: Int, granted: Boolean, onGrant: () -> Unit) {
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
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = OwlColors.Muted)
        }
        if (granted) {
            Text(
                stringResource(R.string.perm_granted),
                style = MaterialTheme.typography.labelLarge,
                color = OwlColors.Cyan,
            )
        } else {
            Button(
                onClick = onGrant,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OwlColors.Raised,
                    contentColor = OwlColors.Primary,
                ),
            ) { Text(stringResource(R.string.perm_grant)) }
        }
    }
}

/** Asks for the new PIN twice, so a typo cannot lock the owner out. */
@Composable
fun CreatePinScreen(onDone: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val (title, hint) = when {
        mismatch -> R.string.pin_mismatch to R.string.pin_mismatch_hint
        first != null -> R.string.pin_repeat to R.string.pin_repeat_hint
        else -> R.string.pin_create to R.string.pin_create_hint
    }
    PinScreen(
        title = stringResource(title),
        hint = stringResource(hint),
        filled = pin.length,
        error = mismatch,
        footer = stringResource(R.string.cancel),
        onFooter = onCancel,
        onDigit = { digit ->
            if (pin.length < PIN_LENGTH) {
                mismatch = false
                pin += digit
                if (pin.length == PIN_LENGTH) {
                    when (first) {
                        null -> {
                            first = pin
                            pin = ""
                        }
                        // The dots stay full while the PIN is being saved.
                        pin -> scope.launch {
                            Settings(context).setPin(pin)
                            onDone()
                        }
                        else -> {
                            mismatch = true
                            first = null
                            pin = ""
                        }
                    }
                }
            }
        },
        onDelete = { if (pin.length < PIN_LENGTH) pin = pin.dropLast(1) },
    )
}
