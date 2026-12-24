package my.edu.um.waterwatch.core.photos

// Keep in sync with tools/drive-photos/Code.gs and isSignedPhotoLink in firestore.rules.
private const val THUMBNAIL = "https://drive[.]google[.]com/thumbnail[?]id=[A-Za-z0-9_-]+&sz=w1600"
private const val SIGNATURE = "#[0-9a-f]{64}"
private val signedLink = Regex(THUMBNAIL + SIGNATURE)
private val driveThumbnailLink = Regex("$THUMBNAIL($SIGNATURE)?")

/** A new link from the photo service. Only the rules can check that the signature is right. */
internal fun isSignedPhotoLink(url: String): Boolean = signedLink.matches(url)

/**
 * A URL that the app can load from a stored report. Links saved before signatures were added
 * have none. Local attachments have a separate flow.
 */
internal fun isDriveThumbnailLink(url: String): Boolean =
    url.length <= 2048 && driveThumbnailLink.matches(url)
