package com.union.campus

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.screens.me.RemindersCenterScreen
import com.union.campus.ui.theme.UnionTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 开关行内的数值胶囊直接反映已保存的课前时间与低电费阈值。 */
@RunWith(AndroidJUnit4::class)
class RemindersSelectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun inlineChips_matchPersistedReminderSettings() {
        val settings = ServiceLocator.settings
        val originalLead = runBlocking { settings.remindClassLead.first() }
        val originalThreshold = runBlocking { settings.lowElectricThreshold.first() }
        try {
            runBlocking {
                settings.setRemindClass(true)
                settings.setRemindLowElectric(true)
                settings.setRemindClassLead(5)
                settings.setLowElectricThreshold(10)
            }
            composeRule.setContent {
                UnionTheme { RemindersCenterScreen(onBack = {}) }
            }
            composeRule.onNode(hasText("5 分钟"))
                .performScrollTo().assertIsDisplayed()
            composeRule.onNode(hasText("10 度"))
                .performScrollTo().assertIsDisplayed()
        } finally {
            runBlocking {
                settings.setRemindClassLead(originalLead)
                settings.setLowElectricThreshold(originalThreshold)
            }
        }
    }
}