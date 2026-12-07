package app.peekowl.ui

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.peekowl.R
import app.peekowl.data.Photos

@Composable
fun PhotoScreen(at: Long, onBack: () -> Unit, onDelete: () -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val file = Photos.file(context, at)
    // The photo fills the width of the window; a full-size 12 MP bitmap would take about 48 MB.
    val image = rememberPhoto(file, minSidePx = LocalWindowInfo.current.containerSize.width)
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TopBar(stringResource(R.string.photo_title), onBack)
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(shape).background(OwlColors.Surface)) {
            if (image != null) {
                Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.fillMaxWidth().background(OwlColors.Surface, RoundedCornerShape(24.dp)).padding(20.dp)) {
            Text("${dayLabel(dateOf(at))}, ${timeOf(at)}", style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.photo_info), style = MaterialTheme.typography.bodySmall, color = OwlColors.Muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("image/jpeg")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = ClipData.newRawUri(null, uri)
                    AppLock.expectReturn()
                    context.startActivity(Intent.createChooser(send, null))
                },
                colors = ButtonDefaults.buttonColors(containerColor = OwlColors.Raised, contentColor = OwlColors.Primary),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.share)) }
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OwlColors.CoralText),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.delete)) }
        }
    }
}
