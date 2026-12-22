package app.peekowl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.peekowl.R
import app.peekowl.data.AppOpen

/** Every opened app across recent unlocks, grouped by day; a row opens its unlock. */
@Composable
fun AppsScreen(
    apps: List<AppOpen>,
    onBack: () -> Unit,
    onOpenUnlock: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { TopBar(stringResource(R.string.opened_apps), onBack) }
        if (apps.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.apps_empty),
                    color = OwlColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 12.dp),
                )
            }
        }
        apps.groupBy { dateOf(it.at) }.forEach { (date, ofDay) ->
            item(key = date.toString()) {
                Text(
                    dayLabel(date),
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 13.sp,
                    color = OwlColors.Muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(ofDay, key = { "${it.at}:${it.packageName}" }) { app -> AppRow(app, onOpenUnlock) }
        }
    }
}

@Composable
private fun AppRow(app: AppOpen, onOpenUnlock: (Long) -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OwlColors.Surface)
            .clickable { onOpenUnlock(app.unlockAt) }
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp)
            Text(
                stringResource(R.string.apps_unlock_at, timeOf(app.unlockAt)),
                style = MaterialTheme.typography.bodySmall,
                color = OwlColors.Muted,
            )
        }
        Text(timeOf(app.at), style = MaterialTheme.typography.bodyMedium, color = OwlColors.Muted)
    }
}
