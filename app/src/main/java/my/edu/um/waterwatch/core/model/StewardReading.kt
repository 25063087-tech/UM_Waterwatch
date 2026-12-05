package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * Test-kit readings entered by a steward (FR4.3). Stored at `stewardReadings/{id}`.
 *
 * Each parameter is optional because a kit may not measure all four. Units are part
 * of the field names: degrees Celsius, NTU and mg/L. [method] names the kit or meter.
 */
data class StewardReading(
    val id: String,
    val siteId: String,
    val uid: String,
    val method: String,
    val deviceTime: Instant,
    val ph: Double? = null,
    val tempC: Double? = null,
    val turbidityNtu: Double? = null,
    val doMgL: Double? = null,
    val createdAt: Instant? = null,
    val demo: Boolean = false,
)

/**
 * Valid ranges for steward readings, shared by the form and the tests (TC-24).
 *
 * Draft values from the work division, used until the test kits are confirmed.
 */
object StewardReadingRanges {
    val PH = 0.0..14.0
    val TEMP_C = 15.0..40.0
    val TURBIDITY_NTU = 0.0..1000.0
    val DO_MG_L = 0.0..20.0
}

/** True when every parameter that was entered is inside its range. */
fun StewardReading.isWithinRanges(): Boolean =
    ph.isWithin(StewardReadingRanges.PH) &&
        tempC.isWithin(StewardReadingRanges.TEMP_C) &&
        turbidityNtu.isWithin(StewardReadingRanges.TURBIDITY_NTU) &&
        doMgL.isWithin(StewardReadingRanges.DO_MG_L)

private fun Double?.isWithin(range: ClosedFloatingPointRange<Double>): Boolean =
    this == null || this in range
