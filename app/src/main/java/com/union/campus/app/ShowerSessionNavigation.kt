package com.union.campus.app

import androidx.navigation.NavHostController
import com.union.campus.navigation.Screen

/** 会话清空与结束回调共享的幂等出口；旧页面不能继续弹出来源页或新的会话。 */
internal fun finishShowerSession(navController: NavHostController, entryId: String) {
    val current = navController.currentBackStackEntry ?: return
    if (current.id != entryId || current.destination.route != Screen.ShowerSession.route) return
    if (!navController.popBackStack()) {
        // 进程恢复/直接进入会话时可能没有来源页，不能留下一个空 NavHost。
        navController.navigate(Screen.Life.route) { launchSingleTop = true }
    }
}
