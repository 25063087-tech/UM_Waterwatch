package my.edu.um.waterwatch.events

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import my.edu.um.waterwatch.R

/** Render the exact private event code locally. No code is sent to an image service. */
@Composable
fun EventQr(code: String) {
    val image = remember(code) {
        runCatching {
            BarcodeEncoder().encodeBitmap(code, BarcodeFormat.QR_CODE, 512, 512).asImageBitmap()
        }.getOrNull()
    }
    if (image == null) {
        Text(stringResource(R.string.event_qr_unavailable))
    } else {
        Image(
            bitmap = image,
            contentDescription = stringResource(R.string.event_qr_description),
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            filterQuality = FilterQuality.None,
        )
    }
}

/** CaptureActivity requests camera access on demand. Cancelling never writes a check-in. */
@Composable
fun ScanCheckInButton(onCode: (String) -> Unit) {
    val prompt = stringResource(R.string.event_scan_prompt)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.takeIf { it.isNotBlank() }?.let(onCode)
    }
    Button(
        onClick = {
            scanner.launch(
                ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt(prompt)
                    .setBeepEnabled(false)
                    .setOrientationLocked(false),
            )
        },
    ) {
        Text(stringResource(R.string.event_scan_action))
    }
}
