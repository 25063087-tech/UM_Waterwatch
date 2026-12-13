package my.edu.um.waterwatch.observe.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.observe.ObservationForm

@Composable
fun PhotoAttachment(
    photoUri: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (photoUri != null) PhotoPreview(photoUri, onRemovePhoto, enabled)
        OutlinedButton(onClick = onPickPhoto, enabled = enabled) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(
                stringResource(if (photoUri == null) R.string.photo_add else R.string.photo_change),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun PhotoPreview(
    photoUri: String,
    onRemovePhoto: () -> Unit,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val preview by produceState<PreviewState>(initialValue = PreviewState.Loading, photoUri) {
        value = PreviewState.Loading
        val image = withContext(Dispatchers.IO) { decodePreview(context, photoUri.toUri()) }
        value = if (image != null) PreviewState.Ready(image) else PreviewState.Failed
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(shape),
    ) {
        when (val state = preview) {
            is PreviewState.Ready -> Image(
                bitmap = state.image,
                contentDescription = stringResource(R.string.photo_preview_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            PreviewState.Loading, PreviewState.Failed -> Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.matchParentSize(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state == PreviewState.Loading) {
                        CircularProgressIndicator()
                    } else {
                        Text(
                            stringResource(R.string.photo_preview_failed),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
        FilledTonalIconButton(
            onClick = onRemovePhoto,
            enabled = enabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
        ) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.photo_remove))
        }
    }
}

private sealed interface PreviewState {
    data object Loading : PreviewState

    data object Failed : PreviewState

    data class Ready(val image: ImageBitmap) : PreviewState
}

/** Decodes a downscaled preview. Returns null if the image cannot be read. Also used by the Me tab. */
internal fun decodePreview(
    context: Context,
    uri: Uri,
    maxEdgePx: Int = 1_024,
): ImageBitmap? = try {
    val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val largest = maxOf(info.size.width, info.size.height)
            if (largest > maxEdgePx) {
                val scale = maxEdgePx.toFloat() / largest
                decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdgePx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
    bitmap?.asImageBitmap()
} catch (_: Exception) {
    null
}

@Composable
fun NoteField(
    note: String,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        enabled = enabled,
        label = { Text(stringResource(R.string.note_label)) },
        placeholder = { Text(stringResource(R.string.note_placeholder)) },
        supportingText = {
            Text(stringResource(R.string.note_counter, note.length, ObservationForm.NOTE_MAX_LENGTH))
        },
        minLines = 3,
        maxLines = 6,
        modifier = modifier.fillMaxWidth(),
    )
}
