package my.edu.um.waterwatch.auth

import my.edu.um.waterwatch.core.model.UmEmail

/**
 * Checks the sign-up, login and profile forms before anything is sent to Firebase.
 *
 * Pure Kotlin so it is unit tested. The limits match firestore.rules (`users/{uid}`):
 * name up to 100 characters, age 13–120, bio up to 500 characters.
 */
object AuthValidation {
    const val PASSWORD_MIN_LENGTH = 9
    const val NAME_MAX_LENGTH = 100
    const val AGE_MIN = 13
    const val AGE_MAX = 120
    const val BIO_MAX_LENGTH = 500

    // local@domain.tld: no spaces, one @, a dot in the domain, no empty labels.
    private val EMAIL_FORMAT = Regex("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)+$")

    /** Validates an email typed into a form. Normalise it with [UmEmail.normalize] before sending. */
    fun validateEmail(raw: String): EmailError? {
        val email = UmEmail.normalize(raw)
        return when {
            email.isEmpty() -> EmailError.Empty
            !EMAIL_FORMAT.matches(email) || email.contains("..") ||
                email.startsWith('.') || email.substringBefore('@').endsWith('.') -> EmailError.InvalidFormat
            !UmEmail.isAllowed(email) -> EmailError.NotUmEmail
            else -> null
        }
    }

    /** Every password rule [password] does not meet yet. Empty means the password is acceptable. */
    fun unmetPasswordRules(password: String): Set<PasswordRule> = buildSet {
        if (password.length < PASSWORD_MIN_LENGTH) add(PasswordRule.MinLength)
        if (password.none { it.isLetter() }) add(PasswordRule.Letter)
        if (password.none { it.isDigit() }) add(PasswordRule.Digit)
        if (password.none { !it.isLetterOrDigit() && !it.isWhitespace() }) add(PasswordRule.Special)
    }

    fun passwordsMatch(password: String, confirmation: String): Boolean = password == confirmation

    fun validateName(raw: String): NameError? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> NameError.Empty
            name.length > NAME_MAX_LENGTH -> NameError.TooLong
            else -> null
        }
    }

    /** The age as a number, or the reason it is not acceptable. */
    fun parseAge(raw: String): AgeResult {
        val text = raw.trim()
        if (text.isEmpty()) return AgeResult.Invalid(AgeError.Empty)
        val age = text.toIntOrNull() ?: return AgeResult.Invalid(AgeError.NotANumber)
        if (age !in AGE_MIN..AGE_MAX) return AgeResult.Invalid(AgeError.OutOfRange)
        return AgeResult.Valid(age)
    }

    /** A blank bio is stored as no bio (null). */
    fun normalizeBio(raw: String): String? = raw.trim().ifEmpty { null }

    fun validateBio(raw: String): BioError? =
        if (raw.trim().length > BIO_MAX_LENGTH) BioError.TooLong else null
}

enum class EmailError { Empty, InvalidFormat, NotUmEmail }

enum class PasswordRule { MinLength, Letter, Digit, Special }

enum class NameError { Empty, TooLong }

enum class AgeError { Empty, NotANumber, OutOfRange }

enum class BioError { TooLong }

sealed interface AgeResult {
    data class Valid(val age: Int) : AgeResult
    data class Invalid(val error: AgeError) : AgeResult
}
