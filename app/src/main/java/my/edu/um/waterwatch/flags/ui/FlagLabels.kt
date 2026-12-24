package my.edu.um.waterwatch.flags.ui

import androidx.annotation.StringRes
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.photos.isDriveThumbnailLink
import my.edu.um.waterwatch.observe.toForm
import my.edu.um.waterwatch.profile.ObservationHistoryItem

@StringRes
internal fun FlagReason.labelRes(): Int = when (this) {
    FlagReason.INCORRECT -> R.string.flag_reason_incorrect
    FlagReason.WRONG_PLACE -> R.string.flag_reason_place
    FlagReason.INAPPROPRIATE -> R.string.flag_reason_inappropriate
    FlagReason.OTHER -> R.string.flag_reason_other
}

@StringRes
internal fun FlagStatus.labelRes(): Int = when (this) {
    FlagStatus.OPEN -> R.string.flags_status_open
    FlagStatus.UPHELD -> R.string.flags_status_upheld
    FlagStatus.DISMISSED -> R.string.flags_status_dismissed
}

/** For the Me tab's observation card. A stored link must never make the app open a file on the phone. */
internal fun Observation.toHistoryItem(siteName: String?): ObservationHistoryItem = ObservationHistoryItem(
    localId = id,
    deviceTime = deviceTime,
    siteName = siteName,
    checklist = toForm().checklist,
    offSite = offSiteFlag,
    waitingToSync = createdAt == null,
    photoUri = photoUrl?.takeIf(::isDriveThumbnailLink),
)
