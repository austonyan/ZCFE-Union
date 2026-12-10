package com.union.campus

import com.union.campus.domain.ThemePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferencesTest {

    @Test
    fun knownPresetIdsResolveToThemselves() {
        ThemePreferences.presetIds.forEach { id ->
            assertTrue(ThemePreferences.isKnownPresetId(id))
            assertEquals(id, ThemePreferences.resolvePresetId(id))
            assertEquals(id, ThemePreferences.normalizePresetWrite(id))
        }
    }

    @Test
    fun unknownOrBlankPresetFallsBackWithoutPretendingItWasKnown() {
        listOf(null, "", " ", "future-theme").forEach { raw ->
            assertFalse(ThemePreferences.isKnownPresetId(raw))
            assertEquals("teal", ThemePreferences.resolvePresetId(raw))
            assertEquals("teal", ThemePreferences.normalizePresetWrite(raw))
        }
    }

    @Test
    fun modeResolutionAndSystemDarkFollowMode() {
        assertEquals("system", ThemePreferences.resolveMode(null))
        assertEquals("system", ThemePreferences.resolveMode("sepia"))

        val forcedLight = ThemePreferences.resolve("light", "blue", false, true, systemDark = true)
        assertFalse(forcedLight.resolvedDark)

        val forcedDark = ThemePreferences.resolve("dark", "blue", false, true, systemDark = false)
        assertTrue(forcedDark.resolvedDark)

        val systemDark = ThemePreferences.resolve("system", "blue", false, true, systemDark = true)
        assertTrue(systemDark.resolvedDark)
    }

    @Test
    fun wallpaperOnlyBecomesEffectiveWhenRequestedAndSupported() {
        val supported = ThemePreferences.resolve("system", "pink", true, true, systemDark = false)
        assertTrue(supported.usesWallpaperColor)
        assertEquals("pink", supported.resolvedPresetId)

        val unsupported = ThemePreferences.resolve("system", "pink", true, false, systemDark = false)
        assertFalse(unsupported.usesWallpaperColor)
        assertTrue(unsupported.wallpaperRequestedButUnsupported)
        assertEquals("pink", unsupported.resolvedPresetId)
    }
}
