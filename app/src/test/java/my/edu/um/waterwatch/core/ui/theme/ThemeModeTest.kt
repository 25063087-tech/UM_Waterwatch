package my.edu.um.waterwatch.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun `system follows the device setting`() {
        assertTrue(ThemeMode.System.isDark(systemIsDark = true))
        assertFalse(ThemeMode.System.isDark(systemIsDark = false))
    }

    @Test
    fun `light and dark ignore the device setting`() {
        assertFalse(ThemeMode.Light.isDark(systemIsDark = true))
        assertTrue(ThemeMode.Dark.isDark(systemIsDark = false))
    }

    @Test
    fun `stored names round trip`() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStored(it.name)) }
    }

    @Test
    fun `missing or unknown stored value falls back to system`() {
        assertEquals(ThemeMode.System, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.System, ThemeMode.fromStored("Sepia"))
    }
}
