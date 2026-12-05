package my.edu.um.waterwatch.core.model

import kotlin.enums.enumEntries

/**
 * An enum stored in Firestore as a lowercase string.
 *
 * [wire] is the stored value. It must never change once data exists, because the
 * app, the Cloud Functions and the seed script all match on it. The Kotlin constant
 * name can be renamed freely.
 */
interface WireEnum {
    val wire: String
}

/**
 * Returns the constant stored as [wire], or null when this version of the app does
 * not know the value.
 */
inline fun <reified E> wireValueOf(wire: String): E? where E : Enum<E>, E : WireEnum =
    enumEntries<E>().firstOrNull { it.wire == wire }
