package my.edu.um.waterwatch.sites.admin

import my.edu.um.waterwatch.core.location.GeoDistance
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.firestore.SiteCodec

const val SITE_NAME_LIMIT = 100
const val SITE_DESCRIPTION_LIMIT = 1_000

/** The site form as typed (FR6.1). These are all the fields the schema lets an admin edit, except demo. */
data class SiteForm(
    val name: String,
    val waterBodyId: String,
    val latitude: String,
    val longitude: String,
    val description: String,
    val active: Boolean,
) {
    val nameValid: Boolean get() = name.trim().length in 1..SITE_NAME_LIMIT
    val latitudeValid: Boolean get() = degrees(latitude, 90.0) != null
    val longitudeValid: Boolean get() = degrees(longitude, 180.0) != null
    val descriptionValid: Boolean get() = description.trim().length <= SITE_DESCRIPTION_LIMIT

    /** [original] with these values, or null when something is invalid. */
    fun applyTo(original: Site): Site? {
        val latitude = degrees(latitude, 90.0) ?: return null
        val longitude = degrees(longitude, 180.0) ?: return null
        if (!nameValid || !descriptionValid || waterBodyId.isBlank()) return null
        return original.copy(
            name = name.trim(),
            waterBodyId = waterBodyId,
            position = Coordinates(latitude, longitude),
            description = description.trim(),
            active = active,
        )
    }

    companion object {
        fun of(site: Site) = SiteForm(
            name = site.name,
            waterBodyId = site.waterBodyId,
            latitude = site.position.latitude.toString(),
            longitude = site.position.longitude.toString(),
            description = site.description,
            active = site.active,
        )

        private val decimal = Regex("^-?[0-9]{1,3}([.,][0-9]+)?$")

        /** Accepts a decimal comma. */
        private fun degrees(text: String, limit: Double): Double? =
            text.trim().takeIf(decimal::matches)?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in -limit..limit }
    }
}

/** Only the fields that differ, so a save never touches anything the admin did not change. */
internal fun changedFields(before: Site, after: Site): Map<String, Any?> {
    val old = SiteCodec.encodeEditableFields(before)
    return SiteCodec.encodeEditableFields(after).filter { (key, value) -> old[key] != value }
}

/** How far a save would move the pin, in whole metres. */
internal fun metresMoved(before: Site, after: Site): Int =
    Math.round(GeoDistance.metresBetween(before.position, after.position)).toInt()
