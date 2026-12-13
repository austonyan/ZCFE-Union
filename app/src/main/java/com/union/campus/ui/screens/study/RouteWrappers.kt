package com.union.campus.ui.screens.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.CourseCell
import com.union.campus.domain.Exam
import com.union.campus.ui.common.launchUi

/** 课表路由包装（直接复用 TimetableScreen）。 */
@Composable
fun TimetableRoute(
    onOpenCourse: (CourseCell) -> Unit,
    onOpenTimetableSettings: () -> Unit,
    // 课表周页失败且会话失效时的“去登录”：登录回来仍落在课表 Tab。
    onOpenCredentials: () -> Unit = {},
) {
    TimetableScreen(
        onOpenCourse = onOpenCourse,
        onOpenTimetableSettings = onOpenTimetableSettings,
        onOpenCredentials = onOpenCredentials,
    )
}

/** 考试路由包装：负责拉取考试数据并传入 ExamsScreen。 */
@Composable
fun ExamsRoute(
    onOpenExam: (Exam) -> Unit,
    onBack: () -> Unit,
    // 考试页刷新失败且会话失效时的“去登录”：登录回来仍落在考试页。
    onOpenCredentials: () -> Unit = {},
) {
    val jw = ServiceLocator.jwRepository
    var exams by remember { mutableStateOf<List<Exam>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var isAuth by remember { mutableStateOf(false) }

    fun load(force: Boolean) {
        // 已有列表时按“刷新”处理：内容留在屏幕上，只在顶栏转圈。
        loading = exams.isEmpty()
        refreshing = exams.isNotEmpty()
        error = null
        // 每次加载先复位登录失效标记：只有本次请求确实鉴权失败才置真，普通断网不误报登录失效。
        isAuth = false
        launchUi {
            try {
                if (!jw.isBound()) {
                    error = "登录教务后查看考试安排"
                    isAuth = false
                } else {
                    val sem = jw.currentSemesterDm()
                    exams = jw.exams(sem, force).exams
                    error = null
                }
            } catch (e: AppError.AuthExpired) {
                error = e.userMessage
                isAuth = true
            } catch (e: AppError) {
                error = e.userMessage
                isAuth = false
            } catch (e: Exception) {
                error = "考试信息加载失败：${e.userFacingMessage()}"
                isAuth = false
            }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(Unit) { load(false) }

    ExamsScreen(
        exams = exams,
        loading = loading,
        error = error,
        isAuth = isAuth,
        onRetry = { load(true) },
        onOpenExam = onOpenExam,
        onBack = onBack,
        refreshing = refreshing,
        onOpenCredentials = onOpenCredentials,
    )
}
