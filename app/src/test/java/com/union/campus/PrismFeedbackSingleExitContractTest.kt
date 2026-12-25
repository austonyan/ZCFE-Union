package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 结果反馈只能从 PrismMessenger 发出；页面层不能再为同一结果直接播放 success/warning/error 触觉。
 */
class PrismFeedbackSingleExitContractTest {

    private val sources = listOf(
        "ui/screens/life/LifeScreen.kt",
        "ui/screens/life/ShowerScreens.kt",
        "ui/screens/life/ShowerDeviceScreens.kt",
        "ui/screens/life/ShowerSessionScreens.kt",
        "ui/screens/homework/HomeworkLoginScreen.kt",
        "ui/screens/onboarding/LoginAcademicScreen.kt",
        "ui/screens/onboarding/LoginShowerScreen.kt",
    )

    @Test
    fun selectedResultScreensDoNotCallResultHapticsDirectly() {
        sources.forEach { path ->
            val source = source(path)
            assertFalse("$path 不得直接调用结果触觉", RESULT_HAPTICS.containsMatchIn(source))
        }
    }

    @Test
    fun resultBranchesStillUseMessengerOrSharedLoginRunner() {
        val life = source("ui/screens/life/LifeScreen.kt")
        assertTrue(life.contains("messenger.success(\"已刷新\")"))
        assertTrue(life.contains("messenger.warning(\"部分数据未更新\")"))
        assertTrue(life.contains("messenger.error(\"刷新失败："))

        val shower = source("ui/screens/life/ShowerScreens.kt")
        assertTrue(shower.contains("messenger.success(\"已加入排队，到号后可在本页预约设备\")"))
        assertTrue(shower.contains("messenger.warning(\"已加入排队，后台提醒未能开启，请在本页查看进度\")"))

        val session = source("ui/screens/life/ShowerSessionScreens.kt")
        assertTrue(session.contains("messenger.success(\"已结束洗浴\")"))
        assertTrue(session.contains("messenger.success(\"已确认结束洗浴\")"))

        listOf(
            "ui/screens/homework/HomeworkLoginScreen.kt",
            "ui/screens/onboarding/LoginAcademicScreen.kt",
            "ui/screens/onboarding/LoginShowerScreen.kt",
        ).forEach { path ->
            assertTrue("$path 应通过统一登录提交运行器", source(path).contains("runLoginSubmit("))
        }
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }

    private companion object {
        val RESULT_HAPTICS = Regex("\\bhaptics\\.(success|warning|error)\\s*\\(")
    }
}
