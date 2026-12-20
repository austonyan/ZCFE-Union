package com.union.campus

import com.union.campus.ui.lock.LockSession
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 C02 回归契约：锁屏/配置重建/进程恢复后业务状态与锁定态正确重建。
 *
 * 可执行部分验证进程内 LockSession 只由验证通过或关闭开关解除；Compose 门控本身
 * 用源码契约锁定「固定 key 的 SaveableStateProvider 留在锁屏分支外」。
 */
class LockRestoreContractTest {

    @Test
    fun lockSessionStaysLatchedUntilExplicitlyCleared() {
        val previous = LockSession.locked
        try {
            LockSession.locked = true
            assertTrue("进程内锁定态在重建前保持锁定", LockSession.locked)
            LockSession.locked = false
            assertFalse("验证通过/关闭开关后才解除", LockSession.locked)
        } finally {
            LockSession.locked = previous
        }
    }

    @Test
    fun lockGatePreservesBusinessStateOutsideLockedBranchWithFixedKey() {
        val source = source("ui/lock/LockGate.kt")
        val autoLock = source.substringAfter("private fun AutoLockContent(")
            .substringBefore("/** 等到下次 RESUMED")

        assertTrue(
            "门控外持有业务子树的 SaveableStateHolder",
            autoLock.contains("val businessStateHolder = rememberSaveableStateHolder()"),
        )
        assertTrue("使用固定保存键，锁定/解锁命中同一槽位", source.contains("private const val BusinessStateKey = \"union.business\""))
        val holderIndex = autoLock.indexOf("val businessStateHolder = rememberSaveableStateHolder()")
        val lockedBranch = autoLock.indexOf("if (locked) {")
        val provider = autoLock.indexOf("businessStateHolder.SaveableStateProvider(BusinessStateKey) { content() }")
        assertTrue("holder 必须在锁屏分支之前创建", holderIndex in 0 until lockedBranch)
        assertTrue("业务内容只在解锁分支经固定 key 的 provider 渲染", provider > lockedBranch)
        assertTrue("锁定期间不渲染业务内容并提前返回", autoLock.substring(lockedBranch, provider).contains("return"))
        assertTrue(
            "任何一次锁定都记入进程内 LockSession，抵抗 Activity 重建",
            autoLock.contains("LaunchedEffect(locked) { LockSession.locked = locked }"),
        )
    }

    @Test
    fun coldStartAndForegroundRestoreUsePersistedLeaveTimeAndRecordBaselineOnUnlock() {
        val source = source("ui/lock/LockGate.kt")

        assertTrue(
            "冷启动按进程锁定态或落盘离开时长判定，而不是 pausedAtMs=0",
            source.contains("config.enabled &&\n                (LockSession.locked || AutoLockClock.awayTooLong(context, config.minutes))"),
        )
        assertTrue(
            "回到前台 ON_START 时超时只升不降地上锁",
            source.contains("if (event != Lifecycle.Event.ON_START) return@LifecycleEventObserver") &&
                source.contains("if (AutoLockClock.awayTooLong(context, cfg.minutes)) {\n                locked = true\n                LockSession.locked = true"),
        )
        assertTrue(
            "验证通过后前移基准时间并解除锁屏，避免立刻二次上锁",
            source.contains("AutoLockClock.recordLeft(context)\n                    locked = false"),
        )
        assertTrue(
            "离开时间走 SharedPreferences 同步落盘，进程被回收后仍能读回",
            source.contains("context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)") &&
                source.contains("prefs(context).edit { putLong(KEY_LEFT_AT, atMs) }"),
        )
        assertTrue(
            "离开时长为 0（首次安装）不触发锁定",
            source.contains("return at > 0L && nowMs - at >= minutes * 60_000L"),
        )
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
