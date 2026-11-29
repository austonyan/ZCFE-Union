package com.union.campus

import com.union.campus.data.remote.update.compareVersions
import com.union.campus.data.remote.update.normalizeVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 检查更新的版本比较：Release tag 与 versionName 的规范化、逐段比较。 */
class UpdateVersionTest {

    @Test
    fun `tag prefix and build suffix are ignored`() {
        assertEquals("0.2.55", normalizeVersion("v0.2.55"))
        assertEquals("0.2.56", normalizeVersion("0.2.56-debug"))
        assertEquals("1.0.0", normalizeVersion(" V1.0.0 "))
    }

    @Test
    fun `newer release wins on patch and minor`() {
        assertTrue(compareVersions("0.2.55", "0.2.54") > 0)
        assertTrue(compareVersions("0.3.0", "0.2.56") > 0)
        assertTrue(compareVersions("1.0.0", "0.9.9") > 0)
    }

    @Test
    fun `same version and shorter input compare equal`() {
        assertEquals(0, compareVersions("v0.2.55", "0.2.55-debug"))
        assertEquals(0, compareVersions("0.2", "0.2.0"))
        assertTrue(compareVersions("0.2.54", "0.2.55") < 0)
    }
}