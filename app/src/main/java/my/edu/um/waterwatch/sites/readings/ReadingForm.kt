package my.edu.um.waterwatch.sites.readings

import my.edu.um.waterwatch.core.model.StewardReading
import my.edu.um.waterwatch.core.model.StewardReadingRanges
import my.edu.um.waterwatch.core.model.UserRole
import java.time.Instant

internal enum class ReadingField(val range: ClosedFloatingPointRange<Double>) {
    PH(StewardReadingRanges.PH),
    TEMPERATURE(StewardReadingRanges.TEMP_C),
    TURBIDITY(StewardReadingRanges.TURBIDITY_NTU),
    OXYGEN(StewardReadingRanges.DO_MG_L),
}

internal data class ReadingForm(val values: Map<ReadingField, String> = emptyMap(), val method: String = "") {
    private fun number(field: ReadingField): Double? =
        values[field]?.trim()?.takeIf { it.matches(decimal) }?.replace(',', '.')?.toDoubleOrNull()

    fun invalid(field: ReadingField): Boolean =
        !values[field].isNullOrBlank() && number(field)?.let { it in field.range } != true

    val hasMeasurement: Boolean get() = ReadingField.entries.any { !values[it].isNullOrBlank() }

    val methodValid: Boolean get() = method.trim().length in 1..100

    fun toReading(id: String, siteId: String, uid: String, now: Instant): StewardReading? {
        if (!methodValid || !hasMeasurement || ReadingField.entries.any(::invalid)) return null
        return StewardReading(
            id = id,
            siteId = siteId,
            uid = uid,
            method = method.trim(),
            deviceTime = now,
            ph = number(ReadingField.PH),
            tempC = number(ReadingField.TEMPERATURE),
            turbidityNtu = number(ReadingField.TURBIDITY),
            doMgL = number(ReadingField.OXYGEN),
        )
    }

    private companion object {
        val decimal = Regex("^[0-9]+([.,][0-9]+)?$")
    }
}

internal fun canRecordReadings(role: String?): Boolean =
    role == UserRole.STEWARD.wire || role == UserRole.ADMIN.wire
