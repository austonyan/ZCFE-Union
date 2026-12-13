package com.union.campus

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.LowElectricMode
import com.union.campus.domain.LowElectricSettings
import com.union.campus.ui.screens.me.RemindersCenterScreen
import com.union.campus.ui.theme.UnionTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 开关行内的数值胶囊直接反映已保存的课前时间与低电费阈值。 */
@RunWith(AndroidJUnit4::class)
class RemindersSelectionTest {
    @get:Rule val composeRule = createComposeRule()

    private fun chip(purpose: String, value: String) = with(composeRule) {
        val matcher = hasContentDescription(purpose) and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)
        waitUntil(5_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        onNode(matcher).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun inlineChips_matchPersistedReminderSettings() {
        val settings = ServiceLocator.settings
        val originalLead = runBlocking { settings.remindClassLead.first() }
        val originalElectric = runBlocking { settings.lowElectricSettings.first() }
        val originalEnabled = runBlocking { settings.remindEnabled.first() }
        val originalClassOn = runBlocking { settings.remindClass.first() }
        val originalElectricOn = runBlocking { settings.remindLowElectric.first() }
        try {
            runBlocking {
                settings.setRemindEnabled(true)
                settings.setRemindClass(true)
                settings.setRemindLowElectric(true)
                settings.setRemindClassLead(5)
                settings.setLowElectricMode(LowElectricMode.KWH)
                settings.setLowElectricThreshold(10)
                settings.setLowElectricDaysThreshold(3)
            }
            composeRule.setContent {
                UnionTheme { RemindersCenterScreen(onBack = {}) }
            }
            chip("课前提醒时间", "5 分钟")
            chip("低电量阈值", "10 度")
            composeRule.onNode(hasText("按剩余度数")).assertIsSelected()
            composeRule.onNode(hasText("按预计天数")).performScrollTo().performClick()
            chip("预计可用天数阈值", "3 天").performClick()
            composeRule.onNode(hasContentDescription("数值滚轮"))
                .performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
            composeRule.onNode(hasText("保存")).performClick()
            chip("预计可用天数阈值", "6 天")
            composeRule.onNode(hasText("按剩余度数")).performScrollTo().performClick()
            chip("低电量阈值", "10 度")
            assertEquals(LowElectricSettings(LowElectricMode.KWH, 10, 6), runBlocking { settings.lowElectricSettings.first() })
        } finally {
            runBlocking {
                settings.setRemindClassLead(originalLead)
                settings.setLowElectricThreshold(originalElectric.kwhThreshold)
                settings.setLowElectricDaysThreshold(originalElectric.daysThreshold)
                settings.setLowElectricMode(originalElectric.mode)
                settings.setRemindClass(originalClassOn)
                settings.setRemindLowElectric(originalElectricOn)
                settings.setRemindEnabled(originalEnabled)
            }
        }
    }
}
