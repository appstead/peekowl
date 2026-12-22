package app.peekowl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Photos
import app.peekowl.data.UnlockEvent

@Composable
fun JournalScreen(
    events: List<UnlockEvent>,
    appCounts: Map<Long, Int>,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    // One directory listing for the whole list; null until it has been read.
    val withPhoto by produceState<Set<Long>?>(null, events) { value = Photos.times(context) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TopBar(stringResource(R.string.log_title), onBack) {
                if (appCounts.isNotEmpty()) {
                    TextButton(onClick = onOpenApps) { Text(stringResource(R.string.apps_open)) }
                }
                TextButton(onClick = onClear, enabled = events.isNotEmpty()) {
                    Text(stringResource(R.string.log_clear))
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
        // Events arrive newest first, so the groups keep that order.
        events.groupBy { dateOf(it.at) }.forEach { (date, ofDay) ->
            item(key = date.toString()) {
                Text(
                    dayLabel(date),
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 13.sp,
                    color = OwlColors.Muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(ofDay, key = { it.id }) { event ->
                val caption = when {
                    event.mode == Mode.SIGNAL.name -> R.string.log_caption_signal
                    !event.takesPhoto -> R.string.log_caption_silent
                    withPhoto == null -> null
                    event.at in withPhoto.orEmpty() -> R.string.log_caption_photo
                    event.photoDeleted -> R.string.log_caption_photo_deleted
                    else -> R.string.log_caption_no_photo
                }
                LogRow(
                    event,
                    caption = caption?.let { stringResource(it) }.orEmpty(),
                    apps = appCounts[event.at] ?: 0,
                    onOpenPhoto = onOpenPhoto,
                )
            }
        }
    }
}
