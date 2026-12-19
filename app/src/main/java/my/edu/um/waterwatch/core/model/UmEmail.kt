package my.edu.um.waterwatch.core.model

import java.util.Locale

/**
 * FR1.1: only SiswaMail (`@siswa.um.edu.my`) and UMMail (`@um.edu.my`) accounts may
 * register and use Firebase data.
 *
 * The same rule is enforced in three places, which must agree:
 * - the sign-up and login forms (auth/AuthValidation.kt), before anything is sent;
 * - FirebaseSession, which only treats a verified UM user as a writer;
 * - firestore.rules `hasUmEmail()`, which the server enforces for every request.
 */
object UmEmail {
    val ALLOWED_DOMAINS: Set<String> = setOf("um.edu.my", "siswa.um.edu.my")

    /** Trimmed and lower-cased, so " Ali@SISWA.um.edu.my " and "ali@siswa.um.edu.my" are one account. */
    fun normalize(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    /** The part after the last @, lower-cased, or null when there is none. */
    fun domainOf(email: String?): String? {
        val normalized = email?.let(::normalize) ?: return null
        val at = normalized.lastIndexOf('@')
        if (at <= 0 || at == normalized.lastIndex) return null
        return normalized.substring(at + 1)
    }

    /** True only for an address whose domain is exactly one of [ALLOWED_DOMAINS]. */
    fun isAllowed(email: String?): Boolean = domainOf(email) in ALLOWED_DOMAINS
}
