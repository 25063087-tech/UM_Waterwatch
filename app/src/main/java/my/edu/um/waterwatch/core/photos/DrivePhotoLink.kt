package my.edu.um.waterwatch.core.photos

// Keep in sync with tools/drive-photos/Code.gs and isPhotoLink in firestore.rules.
private val driveThumbnailLink = Regex("https://drive[.]google[.]com/thumbnail[?]id=[A-Za-z0-9_-]+&sz=w1600")

/** A URL that the app can load from a stored report. Local attachments have a separate flow. */
internal fun isDriveThumbnailLink(url: String): Boolean =
    url.length <= 2048 && driveThumbnailLink.matches(url)
