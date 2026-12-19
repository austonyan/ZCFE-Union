package com.union.campus

import com.union.campus.data.remote.update.AppRelease
import com.union.campus.data.remote.update.DefaultUpdateCheckIntervalHours
import com.union.campus.data.remote.update.UpdateCheckDecision
import com.union.campus.data.remote.update.UpdateCheckResult
import com.union.campus.data.remote.update.decideUpdateCheck
import com.union.campus.data.remote.update.normalizeUpdateIntervalHours
import com.union.campus.data.remote.update.shouldNotifyUpdateVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 自动检查更新的纯策略单测：间隔归一、通知去重与检查决策。
 * 不依赖 WorkManager / Android，只覆盖可测的纯逻辑。
 */
class UpdateCheckPolicyTest {

    // ---------------- 间隔归一 ----------------

    @Test
    fun `legal intervals are kept as is`() {
        listOf(6, 12, 24, 72).forEach { hours ->
            assertEquals(hours, normalizeUpdateIntervalHours(hours))
        }
    }

    @Test
    fun `illegal intervals fall back to daily`() {
        listOf(0, -1, 1, 5, 7, 8, 23, 25, 48, 100, Int.MIN_VALUE, Int.MAX_VALUE).forEach { hours ->
            assertEquals(
                "期望 $hours 归一为 $DefaultUpdateCheckIntervalHours",
                DefaultUpdateCheckIntervalHours,
                normalizeUpdateIntervalHours(hours),
            )
        }
    }

    @Test
    fun `default interval is a full day`() {
        assertEquals(24, DefaultUpdateCheckIntervalHours)
        assertEquals(DefaultUpdateCheckIntervalHours, normalizeUpdateIntervalHours(-1))
    }

    // ---------------- 通知去重 ----------------

    @Test
    fun `same version is not notified twice`() {
        assertFalse(shouldNotifyUpdateVersion("0.7.0", "0.7.0"))
    }

    @Test
    fun `new version is notified`() {
        assertTrue(shouldNotifyUpdateVersion("0.7.1", "0.7.0"))
        assertTrue(shouldNotifyUpdateVersion("0.7.1", ""))
    }

    @Test
    fun `blank version is never notified`() {
        assertFalse(shouldNotifyUpdateVersion("", ""))
        assertFalse(shouldNotifyUpdateVersion("", "0.7.0"))
        assertFalse(shouldNotifyUpdateVersion("   ", ""))
    }

    // ---------------- 检查决策 ----------------

    private fun release(version: String) = AppRelease(
        version = version,
        notes = "",
        publishedAt = "",
    )

    @Test
    fun `up to date decision`() {
        val decision = decideUpdateCheck(UpdateCheckResult.UpToDate("0.7.0"), lastNotifiedVersion = "0.7.0")
        assertEquals(UpdateCheckDecision.UpToDate, decision)
    }

    @Test
    fun `newer version that was never notified needs notify`() {
        val decision = decideUpdateCheck(
            UpdateCheckResult.NewerAvailable(release("0.7.1")),
            lastNotifiedVersion = "0.7.0",
        )
        assertEquals(UpdateCheckDecision.Notify("0.7.1"), decision)
    }

    @Test
    fun `newer version already notified is skipped`() {
        val decision = decideUpdateCheck(
            UpdateCheckResult.NewerAvailable(release("0.7.1")),
            lastNotifiedVersion = "0.7.1",
        )
        assertEquals(UpdateCheckDecision.AlreadyNotified("0.7.1"), decision)
    }

    @Test
    fun `newer release with blank version is treated as already notified`() {
        val decision = decideUpdateCheck(
            UpdateCheckResult.NewerAvailable(release("")),
            lastNotifiedVersion = "",
        )
        assertEquals(UpdateCheckDecision.AlreadyNotified(""), decision)
    }
}
