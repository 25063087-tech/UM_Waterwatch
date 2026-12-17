package my.edu.um.waterwatch.core.model.firestore

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.WireEnum
import my.edu.um.waterwatch.core.model.wireValueOf
import java.time.Instant
import java.util.Date

/** A stored document does not match the schema. The message names the document and field. */
class SchemaViolation(message: String) : IllegalArgumentException(message)

/** Turns one stored document into a model object. */
interface DocumentDecoder<T> {
    /**
     * Decodes [data], the fields of the document with id [id].
     *
     * @throws SchemaViolation when a field is missing, has the wrong type or holds an
     *   enum value this app does not know.
     */
    fun decode(id: String, data: Map<String, Any?>): T

    /**
     * Like [decode], but a document that breaks the schema reads as null. Use it for
     * lists, so one bad document cannot crash a whole screen.
     */
    fun decodeOrNull(id: String, data: Map<String, Any?>): T? =
        try {
            decode(id, data)
        } catch (e: SchemaViolation) {
            null
        }
}

/** Converts between the app's [Instant] and the time types Firestore accepts. */
object FirestoreTime {
    /** Firestore stores a [Date] as a timestamp. It does not accept [Instant]. */
    fun toFirestore(instant: Instant): Date = Date.from(instant)

    /**
     * Reads a stored time.
     *
     * Snapshots return com.google.firebase.Timestamp, which this module cannot see
     * because it does not depend on Firebase. Convert timestamps with toDate() before
     * decoding (docs/firestore-schema.md, "Reading documents"). Anything else fails
     * loudly instead of reading as null.
     */
    fun toInstant(value: Any?): Instant? =
        when (value) {
            null -> null
            is Instant -> value
            is Date -> value.toInstant()
            else -> error(
                "Unsupported time value ${value::class.java.name}. " +
                    "Convert Firestore Timestamps to java.util.Date before decoding.",
            )
        }
}

/** Reads typed fields from one document, or one map inside it, and reports problems with [path]. */
internal class DocReader(
    private val data: Map<String, Any?>,
    private val path: String,
) {
    fun string(key: String): String? =
        when (val value = data[key]) {
            null -> null
            is String -> value
            else -> throw wrongType(key, "a string", value)
        }

    fun requireString(key: String): String = string(key) ?: throw missing(key)

    /** Accepts any number: the seed script may store 3 as an integer where the app stores 3.0. */
    fun double(key: String): Double? =
        when (val value = data[key]) {
            null -> null
            is Number -> value.toDouble()
            else -> throw wrongType(key, "a number", value)
        }

    fun requireDouble(key: String): Double = double(key) ?: throw missing(key)

    fun int(key: String): Int? {
        val number = double(key) ?: return null
        val isWhole = number % 1.0 == 0.0
        val fits = number >= Int.MIN_VALUE.toDouble() && number <= Int.MAX_VALUE.toDouble()
        if (!isWhole || !fits) throw wrongType(key, "a whole number", number)
        return number.toInt()
    }

    fun requireInt(key: String): Int = int(key) ?: throw missing(key)

    /** A missing boolean reads as [default]. */
    fun boolean(key: String, default: Boolean = false): Boolean =
        when (val value = data[key]) {
            null -> default
            is Boolean -> value
            else -> throw wrongType(key, "true or false", value)
        }

    fun instant(key: String): Instant? = FirestoreTime.toInstant(data[key])

    fun requireInstant(key: String): Instant = instant(key) ?: throw missing(key)

    inline fun <reified E> enum(key: String): E? where E : Enum<E>, E : WireEnum {
        val stored = string(key) ?: return null
        return wireValueOf<E>(stored) ?: throw unknownValue(key, stored)
    }

    inline fun <reified E> requireEnum(key: String): E where E : Enum<E>, E : WireEnum =
        enum<E>(key) ?: throw missing(key)

    /** Latitude and longitude are stored as two numbers and must both be present or both absent. */
    fun position(latKey: String, lngKey: String): Coordinates? {
        val lat = double(latKey)
        val lng = double(lngKey)
        return when {
            lat == null && lng == null -> null
            lat == null || lng == null ->
                throw SchemaViolation("$path: $latKey and $lngKey must be stored together")
            else -> Coordinates(latitude = lat, longitude = lng)
        }
    }

    fun requirePosition(latKey: String, lngKey: String): Coordinates =
        position(latKey, lngKey) ?: throw missing(latKey)

    fun child(key: String): DocReader? =
        when (val value = data[key]) {
            null -> null
            is Map<*, *> -> DocReader(value.withStringKeys(), "$path.$key")
            else -> throw wrongType(key, "a map", value)
        }

    /** A missing list reads as empty. */
    fun children(key: String): List<DocReader> =
        when (val value = data[key]) {
            null -> emptyList()
            is List<*> -> value.mapIndexed { index, item ->
                if (item !is Map<*, *>) throw wrongType("$key[$index]", "a map", item)
                DocReader(item.withStringKeys(), "$path.$key[$index]")
            }
            else -> throw wrongType(key, "a list", value)
        }

    fun missing(key: String) = SchemaViolation("$path: $key is missing")

    fun unknownValue(key: String, stored: String) =
        SchemaViolation("$path: $key has unknown value \"$stored\"")

    private fun wrongType(key: String, expected: String, value: Any?) =
        SchemaViolation("$path: $key should be $expected but is ${value?.let { it::class.simpleName }}")

    private fun Map<*, *>.withStringKeys(): Map<String, Any?> =
        entries.associate { (key, value) -> key.toString() to value }
}
