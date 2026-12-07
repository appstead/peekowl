package app.peekowl.ui

import android.os.CancellationSignal
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.peekowl.R
import app.peekowl.data.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val PIN_LENGTH = 4

/** Keypad shared by every screen that asks for or sets the PIN. */
@Composable
fun PinScreen(
    title: String,
    hint: String,
    filled: Int,
    error: Boolean,
    footer: String,
    onFooter: () -> Unit,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    keysEnabled: Boolean = true,
    onFingerprint: (() -> Unit)? = null,
) {
    // LockActivity has no Scaffold above, so the text colour must come from here.
    Surface(color = OwlColors.Background, contentColor = OwlColors.Primary, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(120.dp), contentAlignment = Alignment.BottomCenter) {
                Image(painterResource(R.drawable.owl_awake), contentDescription = null, modifier = Modifier.fillMaxSize())
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, OwlColors.Background))),
                )
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 24.sp, textAlign = TextAlign.Center)
            Text(hint, color = if (error) OwlColors.CoralText else OwlColors.Muted, textAlign = TextAlign.Center)
            Row(Modifier.padding(vertical = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(PIN_LENGTH) { index ->
                    val color = if (error) OwlColors.Coral else OwlColors.Cyan
                    Box(
                        if (index < filled || error) {
                            Modifier.size(16.dp).background(color, CircleShape)
                        } else {
                            Modifier.size(16.dp).border(2.dp, OwlColors.Muted, CircleShape)
                        },
                    )
                }
            }
            listOf("123", "456", "789", " 0<").forEach { row ->
                Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    row.forEach { key ->
                        when (key) {
                            ' ' -> if (onFingerprint == null) {
                                Spacer(Modifier.size(76.dp))
                            } else {
                                val label = stringResource(R.string.use_fingerprint)
                                Key("☝", Color.Transparent, Modifier.semantics { contentDescription = label }, true, onFingerprint)
                            }
                            '<' -> {
                                val label = stringResource(R.string.pin_delete)
                                Key("⌫", Color.Transparent, Modifier.semantics { contentDescription = label }, keysEnabled, onDelete)
                            }
                            else -> Key(key.toString(), OwlColors.Surface, Modifier, keysEnabled) { onDigit(key) }
                        }
                    }
                }
            }
            TextButton(onClick = onFooter) { Text(footer) }
        }
    }
}

/** Asks for the existing PIN: after an unlock, to open the app, and before deleting or changing it. */
@Composable
fun EnterPinScreen(
    hint: String,
    footer: String,
    onFooter: () -> Unit,
    onCorrect: () -> Unit,
    allowFingerprint: Boolean = false,
) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var pauseLeft by remember { mutableLongStateOf(settings.pinPauseLeft()) }
    val paused = pauseLeft > 0
    val scope = rememberCoroutineScope()

    var fingerprint by remember {
        mutableStateOf(allowFingerprint && settings.fingerprint && Fingerprint.isAvailable(context))
    }
    var fingerprintRequest by remember { mutableIntStateOf(0) }
    val confirmed by rememberUpdatedState(onCorrect)
    DisposableEffect(fingerprintRequest) {
        val cancel = CancellationSignal()
        // The prompt opens by itself once; the key opens it again.
        if (fingerprint) fingerprint = Fingerprint.ask(context, cancel) { confirmed() }
        onDispose { cancel.cancel() }
    }

    LaunchedEffect(paused) {
        while (pauseLeft > 0) {
            delay(250)
            pauseLeft = settings.pinPauseLeft()
        }
        if (paused) wrong = false
    }

    PinScreen(
        title = stringResource(
            when {
                paused -> R.string.pin_paused
                wrong -> R.string.pin_wrong
                else -> R.string.pin_enter
            },
        ),
        hint = when {
            pauseLeft > 60_000 -> stringResource(R.string.pin_paused_hint_minutes, (pauseLeft + 59_999) / 60_000)
            paused -> stringResource(R.string.pin_paused_hint, (pauseLeft + 999) / 1000)
            wrong -> stringResource(R.string.pin_wrong_hint)
            else -> hint
        },
        filled = pin.length,
        error = wrong || paused,
        footer = footer,
        onFooter = onFooter,
        // A full PIN is being checked: further keys are ignored until the answer.
        onDigit = { digit ->
            if (pin.length < PIN_LENGTH) {
                wrong = false
                pin += digit
                if (pin.length == PIN_LENGTH) {
                    scope.launch {
                        if (settings.checkPin(pin)) {
                            onCorrect()
                        } else {
                            wrong = true
                            pauseLeft = settings.pinPauseLeft()
                        }
                        pin = ""
                    }
                }
            }
        },
        onDelete = { if (pin.length < PIN_LENGTH) pin = pin.dropLast(1) },
        keysEnabled = !paused,
        onFingerprint = if (fingerprint) ({ fingerprintRequest++ }) else null,
    )
}

@Composable
private fun Key(label: String, color: Color, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(76.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(color)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontSize = 26.sp)
    }
}
