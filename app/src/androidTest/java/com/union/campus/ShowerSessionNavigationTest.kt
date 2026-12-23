package com.union.campus

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.app.finishShowerSession
import com.union.campus.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 不连接设备或提交洗浴请求，只重放清会话、成功回调与转场重组的导航时序。 */
@RunWith(AndroidJUnit4::class)
class ShowerSessionNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun setContent(start: Screen = Screen.Life) {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = start.route) {
                composable(Screen.Life.route) { Text("生活内容") }
                composable(Screen.Shower.route) { Text("洗浴内容") }
                composable(Screen.ShowerSession.route) { Text("会话内容") }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun repeatedCompletion_doesNotPopSourceOrLife() {
        setContent()
        composeRule.runOnIdle {
            navController.navigate(Screen.Shower.route)
            navController.navigate(Screen.ShowerSession.route)
            val entryId = navController.currentBackStackEntry!!.id
            repeat(3) { finishShowerSession(navController, entryId) }
            assertEquals(Screen.Shower.route, navController.currentDestination?.route)
        }
        composeRule.onNodeWithText("洗浴内容").assertIsDisplayed()
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.onNodeWithText("生活内容").assertIsDisplayed()
    }

    @Test
    fun sessionWithoutSource_fallsBackToVisibleLife() {
        setContent(Screen.ShowerSession)
        composeRule.runOnIdle {
            val entryId = navController.currentBackStackEntry!!.id
            repeat(3) { finishShowerSession(navController, entryId) }
            assertEquals(Screen.Life.route, navController.currentDestination?.route)
        }
        composeRule.onNodeWithText("生活内容").assertIsDisplayed()
    }

    @Test
    fun staleCompletion_doesNotPopNewSessionWithSameRoute() {
        setContent()
        composeRule.runOnIdle {
            navController.navigate(Screen.ShowerSession.route)
            val oldEntryId = navController.currentBackStackEntry!!.id
            finishShowerSession(navController, oldEntryId)
            navController.navigate(Screen.ShowerSession.route)
            val newEntryId = navController.currentBackStackEntry!!.id
            finishShowerSession(navController, oldEntryId)
            assertEquals(newEntryId, navController.currentBackStackEntry?.id)
        }
        composeRule.onNodeWithText("会话内容").assertIsDisplayed()
    }
}
