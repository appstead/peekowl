package app.peekowl.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Photos
import app.peekowl.data.Settings
import app.peekowl.data.UnlockDatabase
import app.peekowl.monitor.MonitorService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light system bar icons: the app is dark whatever the system theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { PeekOwlTheme { PeekOwlApp() } }
    }

    override fun onResume() {
        super.onResume()
        // Starting from a visible activity is what allows the alarm to be heard on Android 17.
        if (Settings(this).enabled) MonitorService.start(this)
    }
}

private enum class Screen { HOME, JOURNAL, PHOTO, PHOTO_SETUP, CREATE_PIN, CONFIRM_DELETE_PHOTO, CONFIRM_CLEAR }

@Composable
private fun PeekOwlApp() {
    val context = LocalContext.current
    val dao = remember { UnlockDatabase.get(context).events() }
    val events by remember { dao.latest() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var photoAt by rememberSaveable { mutableLongStateOf(0L) }
    var photoFrom by rememberSaveable { mutableStateOf(Screen.HOME) }

    fun back() {
        screen = when (screen) {
            Screen.PHOTO -> photoFrom
            Screen.CONFIRM_DELETE_PHOTO -> Screen.PHOTO
            Screen.CONFIRM_CLEAR -> Screen.JOURNAL
            else -> Screen.HOME
        }
    }

    fun openPhoto(at: Long) {
        photoAt = at
        photoFrom = screen
        screen = Screen.PHOTO
    }

    fun enablePhotoMode() {
        val settings = Settings(context)
        settings.mode = Mode.PHOTO
        if (settings.enabled) MonitorService.start(context)
        screen = Screen.HOME
    }

    BackHandler(enabled = screen != Screen.HOME) { back() }

    Scaffold { insets ->
        when (screen) {
            Screen.HOME -> HomeScreen(
                events = events,
                onOpenJournal = { screen = Screen.JOURNAL },
                onOpenPhoto = ::openPhoto,
                onSetUpPhoto = { screen = Screen.PHOTO_SETUP },
                contentPadding = insets,
            )
            Screen.JOURNAL -> JournalScreen(
                events = events,
                onBack = ::back,
                // A log without photos is cleared at once; photos need the PIN.
                onClear = {
                    scope.launch {
                        if (Photos.times(context).isEmpty()) dao.clear() else screen = Screen.CONFIRM_CLEAR
                    }
                },
                onOpenPhoto = ::openPhoto,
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
                onBack = ::back,
                onNext = { if (Settings(context).hasPin) enablePhotoMode() else screen = Screen.CREATE_PIN },
                contentPadding = insets,
            )
            Screen.CREATE_PIN -> CreatePinScreen(onDone = ::enablePhotoMode, onCancel = ::back)
        }
    }
}
