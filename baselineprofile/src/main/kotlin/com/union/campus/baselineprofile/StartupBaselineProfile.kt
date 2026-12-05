package com.union.campus.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 冷启动场景的 Baseline Profile 生成测试。
 *
 * 不直接单独运行：由 `./gradlew :app:generateBaselineProfile` 在连接设备/模拟器上执行
 * （本机 MUMU：`adb connect 127.0.0.1:7555`；CI：`.github/workflows/baseline-profile.yml`
 * 手动 dispatch，android-emulator-runner 起模拟器）。插件采集完成后把 human-readable
 * profile 回写到 `app/src/release/generated/baselineProfiles/`，随仓库提交，之后
 * release 构建自动编译进 APK 的 `assets/dexopt/baseline.prof`。
 *
 * 场景刻意保持最小——pressHome 后冷启动 MainActivity、等首帧内容：startup profile 只
 * 希望覆盖启动路径（Application / Splash / 首个 Composable），把次要页面也塞进来会让
 * 启动 profile 膨胀、dex 布局优化收益摊薄。后续若要覆盖「课表 / 电费」等页面的滚动
 * 场景，另起 collect 块并以 `includeInStartupProfile = false` 采集。
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class StartupBaselineProfile {

    /** 采集目标是 :app 的 nonMinifiedRelease 变体——没有 applicationIdSuffix，包名即正式包名。 */
    private companion object {
        const val TARGET_PACKAGE = "com.union.campus"
    }

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun coldStart() {
        rule.collect(TARGET_PACKAGE, includeInStartupProfile = true) {
            // 回到桌面再启动，保证这一轮是完整的冷启动（进程从零拉起）
            pressHome()
            startActivityAndWait()
        }
    }
}
