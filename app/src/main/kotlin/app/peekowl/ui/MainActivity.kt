package app.peekowl.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Photos
import app.peekowl.data.Settings
import app.peekowl.data.UnlockDatabase
import app.peekowl.monitor.AppLog
import app.peekowl.monitor.Health
import app.peekowl.monitor.MonitorService
import app.peekowl.monitor.PhotoGuard
import app.peekowl.monitor.ProtectionTile
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = AppLock.close()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not left to the service: with protection off it is not running, and a trip keeps the app open.
        ContextCompat.registerReceiver(
            this,
            screenOff,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Light system bar icons: the app is dark whatever the system theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // The recents thumbnail would show photos without the PIN; before API 33 only FLAG_SECURE hides it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Settings(this).enabled && !MonitorService.isRunning) Health.foundStopped = true
        setContent { PeekOwlTheme { PeekOwlApp() } }
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        AppLock.onReturned()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.onLeft()
    }

    override fun onResume() {
        super.onResume()
        // Starting from a visible activity is what allows the alarm to be heard on Android 17.
        if (Settings(this).enabled) MonitorService.start(this)
    }
}

/** What happened since the app was last opened. */
data class Summary(val unlocks: Int, val photos: Int)

private enum class Screen {
    HOME, JOURNAL, APPS, PHOTO, PHOTO_SETUP, CREATE_PIN, CONFIRM_DELETE_PHOTO, CONFIRM_CLEAR, SETTINGS, CURRENT_PIN, NEW_PIN
}

@Composable
private fun PeekOwlApp() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val dao = remember { UnlockDatabase.get(context).events() }
    val events by remember { dao.latest() }.collectAsStateWithLifecycle(emptyList())
    val counts by remember { dao.appCounts() }.collectAsStateWithLifecycle(emptyList())
    val appCounts = remember(counts) { counts.associate { it.unlockAt to it.apps } }
    val apps by remember { dao.recentApps() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var photoAt by rememberSaveable { mutableLongStateOf(0L) }
    var photoFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
    var setupMode by rememberSaveable { mutableStateOf(Mode.PHOTO) }
    var missedUnlocks by rememberSaveable { mutableIntStateOf(0) }
    var missedPhotos by rememberSaveable { mutableIntStateOf(0) }

    fun back() {
        screen = when (screen) {
            Screen.PHOTO -> photoFrom
            Screen.CONFIRM_DELETE_PHOTO -> Screen.PHOTO
            Screen.APPS -> Screen.JOURNAL
            Screen.CONFIRM_CLEAR -> Screen.JOURNAL
            Screen.CURRENT_PIN, Screen.NEW_PIN -> Screen.SETTINGS
            else -> Screen.HOME
        }
    }

    fun openPhoto(at: Long) {
        photoAt = at
        photoFrom = screen
        screen = Screen.PHOTO
    }

    fun setUp(mode: Mode) {
        setupMode = mode
        screen = Screen.PHOTO_SETUP
    }

    fun enablePhotoMode() {
        val settings = Settings(context)
        settings.mode = setupMode
        if (settings.enabled) MonitorService.start(context)
        screen = Screen.HOME
    }

    // With a PIN set, nothing in the app is reachable without it.
    if (!AppLock.isOpen && Settings(context).hasPin) {
        EnterPinScreen(
            allowFingerprint = true,
            hint = stringResource(R.string.pin_confirm_open),
            footer = stringResource(R.string.close),
            onFooter = { activity?.finish() },
            onCorrect = {
                // The summary belongs to one visit; this one counts afresh.
                missedUnlocks = 0
                missedPhotos = 0
                PhotoGuard.unlock(context)
                AppLock.open()
            },
        )
        return
    }

    // The service copies the apps when the screen goes off; this adds what came after, or while it was dead.
    LaunchedEffect(Unit) { AppLog.sync(context) }
    LaunchedEffect(Unit) {
        val settings = Settings(context)
        val since = settings.lastSeenAt
        settings.lastSeenAt = System.currentTimeMillis()
        if (since == 0L) return@LaunchedEffect
        val unlocks = dao.countSince(since)
        val photos = Photos.times(context).count { it > since }
        // A single unlock without a photo is the one that brought the owner here.
        if (unlocks > 1 || photos > 0) {
            missedUnlocks = unlocks
            missedPhotos = photos
        }
    }
    // The tile toggles on the home screen.
    LifecycleResumeEffect(Unit) {
        if (ProtectionTile.hasToggleRequest()) screen = Screen.HOME
        onPauseOrDispose { }
    }

    BackHandler(enabled = screen != Screen.HOME) { back() }

    Scaffold { insets ->
        when (screen) {
            Screen.HOME -> HomeScreen(
                events = events,
                appCounts = appCounts,
                summary = if (missedUnlocks > 0 || missedPhotos > 0) Summary(missedUnlocks, missedPhotos) else null,
                onDismissSummary = {
                    missedUnlocks = 0
                    missedPhotos = 0
                },
                onOpenJournal = { screen = Screen.JOURNAL },
                onOpenPhoto = ::openPhoto,
                onSetUpPhoto = ::setUp,
                onOpenSettings = { screen = Screen.SETTINGS },
                onSetPin = { screen = Screen.NEW_PIN },
                contentPadding = insets,
            )
            Screen.JOURNAL -> JournalScreen(
                events = events,
                appCounts = appCounts,
                onBack = ::back,
                onClear = {
                    scope.launch {
                        if (Photos.clearNeedsPin(context)) screen = Screen.CONFIRM_CLEAR else dao.clear()
                    }
                },
                onOpenApps = { screen = Screen.APPS },
                onOpenPhoto = ::openPhoto,
                contentPadding = insets,
            )
            Screen.APPS -> AppsScreen(
                apps = apps,
                onBack = ::back,
                onOpenUnlock = ::openPhoto,
                contentPadding = insets,
            )
            Screen.PHOTO -> PhotoScreen(
                at = photoAt,
                onBack = ::back,
                onDelete = { screen = Screen.CONFIRM_DELETE_PHOTO },
                contentPadding = insets,
            )
            Screen.CONFIRM_DELETE_PHOTO -> EnterPinScreen(
                hint = stringResource(R.string.pin_confirm_photo),
                onCorrect = {
                    scope.launch {
                        Photos.delete(context, photoAt)
                        dao.markPhotoDeleted(photoAt)
                        screen = photoFrom
                    }
                },
                footer = stringResource(R.string.cancel),
                onFooter = ::back,
            )
            Screen.CONFIRM_CLEAR -> EnterPinScreen(
                hint = stringResource(R.string.pin_confirm_clear),
                onCorrect = {
                    scope.launch {
                        Photos.clear(context)
                        dao.clear()
                        screen = Screen.JOURNAL
                    }
                },
                footer = stringResource(R.string.cancel),
                onFooter = ::back,
            )
            Screen.PHOTO_SETUP -> PhotoSetupScreen(
                mode = setupMode,
                onBack = ::back,
                onNext = { if (Settings(context).hasPin) enablePhotoMode() else screen = Screen.CREATE_PIN },
                contentPadding = insets,
            )
            Screen.CREATE_PIN -> CreatePinScreen(
                onDone = {
                    AppLock.open()
                    enablePhotoMode()
                },
                onCancel = ::back,
            )
            Screen.SETTINGS -> SettingsScreen(
                onBack = ::back,
                onSetPin = { screen = if (Settings(context).hasPin) Screen.CURRENT_PIN else Screen.NEW_PIN },
                contentPadding = insets,
            )
            Screen.CURRENT_PIN -> EnterPinScreen(
                hint = stringResource(R.string.pin_confirm_change),
                footer = stringResource(R.string.cancel),
                onFooter = ::back,
                onCorrect = { screen = Screen.NEW_PIN },
            )
            Screen.NEW_PIN -> CreatePinScreen(
                onDone = {
                    AppLock.open()
                    screen = Screen.SETTINGS
                },
                onCancel = ::back,
            )
        }
    }
}
