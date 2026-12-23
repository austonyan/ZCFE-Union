package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 与现有 source-substring 契约一致：防止无意重新吞掉空表单手势或漏接宿主预测规格。 */
class PredictiveBackContractTest {
    private fun source(path: String): String {
        val root = if (File("src/main").exists()) File(".") else File("app")
        return File(root, "src/main/java/com/union/campus/$path").readText()
    }

    @Test
    fun onlyDirtyFormConsumesSystemBackButToolbarStillGuardsBothCases() {
        val guard = source("ui/common/DiscardInputGuard.kt")
        assertTrue(guard.contains("BackHandler(enabled = hasInput) { guardedBack() }"))
        assertTrue(guard.contains("if (hasInput) confirmDiscard = true else onBack()"))
        assertTrue(guard.contains("return guardedBack"))
        assertFalse(guard.contains("BackHandler {"))
        assertTrue(guard.contains("onConfirm = {\n                confirmDiscard = false\n                onBack()"))
    }

    @Test
    fun navHostExplicitlyOverridesBothIndependentPredictiveCallbacks() {
        val app = source("app/UnionApp.kt")
        val host = app.substringAfter("        NavHost(").substringBefore(") {")
        assertTrue(host.contains("predictivePopEnterTransition = { _ -> PrismSpec.predictivePopEnter(motion) }"))
        assertTrue(host.contains("predictivePopExitTransition = { _ -> PrismSpec.predictivePopExit(motion) }"))
        assertTrue(app.contains("popEnterTransition = { if (motion.enabled) PrismSpec.popEnter(motion) else EnterTransition.None }"))
        assertTrue(app.contains("popExitTransition = { if (motion.enabled) PrismSpec.tabExit(motion) else ExitTransition.None }"))
    }

    @Test
    fun previewTabReservesItsOwnDockSpaceBeforeCommit() {
        val app = source("app/UnionApp.kt")
        val dock = source("ui/prism/PrismDock.kt")
        val tab = app.substringAfter("private fun NavGraphBuilder.tabRoute(").substringBefore("private fun NavGraphBuilder.pushRoute(")
        assertTrue(tab.contains("LocalPrismBottomInset provides LocalPrismTabBottomInset.current"))
        assertTrue(dock.contains("LocalPrismTabBottomInset provides if (useRail) navBottom else 96.dp + navBottom"))
        assertTrue(dock.contains("val showNavigation = current in tabs"))
    }
}
