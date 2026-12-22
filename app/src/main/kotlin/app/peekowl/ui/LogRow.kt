package app.peekowl.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Photos
import app.peekowl.data.UnlockEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val THUMBNAIL = 44.dp

private fun zoned(at: Long) = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())

fun dateOf(at: Long): LocalDate = zoned(at).toLocalDate()

fun timeOf(at: Long): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(zoned(at))

@Composable
fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.day_today)
        today.minusDays(1) -> stringResource(R.string.day_yesterday)
        else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).format(date)
    }
}

/** One unlock: time, a second line chosen by the caller plus the number of opened [apps], and its mode. */
@Composable
fun LogRow(
    event: UnlockEvent,
    caption: String,
    apps: Int,
    modifier: Modifier = Modifier,
    onOpenPhoto: (Long) -> Unit,
) {
    val context = LocalContext.current
    val signal = event.mode == Mode.SIGNAL.name
    val photoMode = event.takesPhoto
    val file = Photos.file(context, event.at)
    val thumbnail = with(LocalDensity.current) { THUMBNAIL.roundToPx() }
    val photo = if (photoMode) rememberPhoto(file, minSidePx = thumbnail) else null
    val (label, textColor, chipColor) = when {
        signal -> Triple(R.string.mode_signal, OwlColors.CoralText, OwlColors.Coral.copy(alpha = 0.18f))
        photoMode -> Triple(
            if (event.mode == Mode.SILENT_PHOTO.name) R.string.mode_silent_photo else R.string.mode_photo,
            OwlColors.Cyan,
            OwlColors.Cyan.copy(alpha = 0.18f),
        )
        else -> Triple(R.string.mode_silent, OwlColors.Muted, OwlColors.Raised)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OwlColors.Surface)
            .clickable(enabled = photo != null || apps > 0) { onOpenPhoto(event.at) }
            .heightIn(min = 64.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (photo != null) {
            Image(
                photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(THUMBNAIL).clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Box(Modifier.size(44.dp).background(OwlColors.Raised, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).background(if (signal) OwlColors.Coral else OwlColors.Muted, CircleShape))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(timeOf(event.at), style = MaterialTheme.typography.titleMedium, fontSize = 16.sp)
            val opened = if (apps > 0) pluralStringResource(R.plurals.apps, apps, apps) else null
            val details = listOfNotNull(caption.ifEmpty { null }, opened).joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = OwlColors.Muted)
        }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .background(chipColor, RoundedCornerShape(13.dp))
                .widthIn(min = 76.dp)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
