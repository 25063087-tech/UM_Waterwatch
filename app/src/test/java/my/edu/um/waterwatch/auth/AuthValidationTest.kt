package my.edu.um.waterwatch.auth

import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.core.model.UmEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    // ---------- Email domain (FR1.1) ----------

    @Test
    fun `accepts both UM domains`() {
        assertNull(AuthValidation.validateEmail("aisyah@siswa.um.edu.my"))
        assertNull(AuthValidation.validateEmail("lecturer@um.edu.my"))
        assertNull(AuthValidation.validateEmail("first.last+tag@siswa.um.edu.my"))
    }

    @Test
    fun `normalises case and spaces before checking`() {
        assertNull(AuthValidation.validateEmail("  Aisyah@SISWA.UM.EDU.MY  "))
        assertEquals("aisyah@siswa.um.edu.my", UmEmail.normalize("  Aisyah@SISWA.UM.EDU.MY  "))
    }

    @Test
    fun `rejects every other domain, including look-alikes`() {
        listOf(
            "ali@gmail.com",
            "ali@um.edu",
            "ali@student.um.edu.my",
            "ali@um.edu.my.evil.com",
            "ali@fakeum.edu.my",
            "ali@siswa-um.edu.my",
            "ali@umedu.my",
            "ali@siswaum.edu.my",
        ).forEach { email ->
            assertEquals(email, EmailError.NotUmEmail, AuthValidation.validateEmail(email))
        }
    }

    @Test
    fun `rejects malformed addresses`() {
        listOf(
            "aisyah",
            "aisyah@",
            "@siswa.um.edu.my",
            "ai syah@siswa.um.edu.my",
            "aisyah@@siswa.um.edu.my",
            "ai..syah@siswa.um.edu.my",
            ".aisyah@siswa.um.edu.my",
            "aisyah.@siswa.um.edu.my",
            "aisyah@siswa..um.edu.my",
        ).forEach { email ->
            assertEquals(email, EmailError.InvalidFormat, AuthValidation.validateEmail(email))
        }
    }

    @Test
    fun `empty email`() {
        assertEquals(EmailError.Empty, AuthValidation.validateEmail("   "))
    }

    @Test
    fun `UmEmail matches only the exact domains`() {
        assertTrue(UmEmail.isAllowed("x@um.edu.my"))
        assertTrue(UmEmail.isAllowed("x@Siswa.UM.edu.my"))
        assertFalse(UmEmail.isAllowed("x@gmail.com"))
        assertFalse(UmEmail.isAllowed("x@sub.siswa.um.edu.my"))
        assertFalse(UmEmail.isAllowed(null))
        assertFalse(UmEmail.isAllowed("um.edu.my"))
        assertFalse(UmEmail.isAllowed("x@"))
    }

    // ---------- FirebaseSession.canWrite: verified AND UM ----------

    @Test
    fun `only a verified UM email may write to Firestore`() {
        assertTrue(FirebaseSession.canWrite("a@siswa.um.edu.my", emailVerified = true))
        assertTrue(FirebaseSession.canWrite("a@um.edu.my", emailVerified = true))
        assertFalse(FirebaseSession.canWrite("a@siswa.um.edu.my", emailVerified = false))
        assertFalse(FirebaseSession.canWrite("a@gmail.com", emailVerified = true))
        assertFalse(FirebaseSession.canWrite(null, emailVerified = true))
    }

    // ---------- Password ----------

    @Test
    fun `a password meeting every rule is accepted`() {
        assertEquals(emptySet<PasswordRule>(), AuthValidation.unmetPasswordRules("Water2026!"))
        assertEquals(emptySet<PasswordRule>(), AuthValidation.unmetPasswordRules("abcdefg1#"))
    }

    @Test
    fun `needs more than 8 characters`() {
        assertEquals(setOf(PasswordRule.MinLength), AuthValidation.unmetPasswordRules("abcdef1#"))
        assertEquals(emptySet<PasswordRule>(), AuthValidation.unmetPasswordRules("abcdefg1#"))
    }

    @Test
    fun `needs a letter, a number and a special character`() {
        assertEquals(setOf(PasswordRule.Letter), AuthValidation.unmetPasswordRules("123456789!"))
        assertEquals(setOf(PasswordRule.Digit), AuthValidation.unmetPasswordRules("abcdefghi!"))
        assertEquals(setOf(PasswordRule.Special), AuthValidation.unmetPasswordRules("abcdefgh1"))
    }

    @Test
    fun `uppercase or lowercase letters both count`() {
        assertEquals(emptySet<PasswordRule>(), AuthValidation.unmetPasswordRules("ABCDEFG1!"))
    }

    @Test
    fun `a space is not a special character`() {
        assertTrue(PasswordRule.Special in AuthValidation.unmetPasswordRules("abcd efg1"))
    }

    @Test
    fun `empty password fails every rule`() {
        assertEquals(PasswordRule.entries.toSet(), AuthValidation.unmetPasswordRules(""))
    }

    @Test
    fun `password confirmation must match exactly`() {
        assertTrue(AuthValidation.passwordsMatch("Water2026!", "Water2026!"))
        assertFalse(AuthValidation.passwordsMatch("Water2026!", "water2026!"))
        assertFalse(AuthValidation.passwordsMatch("Water2026!", "Water2026! "))
        assertFalse(AuthValidation.passwordsMatch("Water2026!", ""))
    }

    // ---------- Name, age, bio ----------

    @Test
    fun `name is required and at most 100 characters`() {
        assertEquals(NameError.Empty, AuthValidation.validateName("   "))
        assertEquals(NameError.TooLong, AuthValidation.validateName("a".repeat(101)))
        assertNull(AuthValidation.validateName("a".repeat(100)))
        assertNull(AuthValidation.validateName("  Aisyah binti Ahmad "))
    }

    @Test
    fun `age must be a whole number from 13 to 120`() {
        assertEquals(AgeResult.Valid(21), AuthValidation.parseAge(" 21 "))
        assertEquals(AgeResult.Valid(13), AuthValidation.parseAge("13"))
        assertEquals(AgeResult.Valid(120), AuthValidation.parseAge("120"))
        assertEquals(AgeResult.Invalid(AgeError.OutOfRange), AuthValidation.parseAge("12"))
        assertEquals(AgeResult.Invalid(AgeError.OutOfRange), AuthValidation.parseAge("121"))
        assertEquals(AgeResult.Invalid(AgeError.NotANumber), AuthValidation.parseAge("21.5"))
        assertEquals(AgeResult.Invalid(AgeError.NotANumber), AuthValidation.parseAge("abc"))
        assertEquals(AgeResult.Invalid(AgeError.Empty), AuthValidation.parseAge(""))
    }

    @Test
    fun `bio is optional, blank means none, and at most 500 characters`() {
        assertNull(AuthValidation.normalizeBio("   "))
        assertEquals("Hi", AuthValidation.normalizeBio("  Hi "))
        assertNull(AuthValidation.validateBio("a".repeat(500)))
        assertEquals(BioError.TooLong, AuthValidation.validateBio("a".repeat(501)))
    }
}
