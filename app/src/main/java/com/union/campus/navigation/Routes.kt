package com.union.campus.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.union.campus.domain.HomeworkReminder
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * 当前页面的路由标题。
 *
 * 导航层（[com.union.campus.app.UnionApp] 的 pushRoute / tabRoute）在每条路由
 * 渲染时按目标 [Screen] 注入其 [Screen.title]；页面脚手架可据此默认取标题，
 * 显式传入的 title 仍优先。默认空串：脱离导航层渲染（预览/测试）时不臆造标题。
 */
val LocalScreenTitle = staticCompositionLocalOf { "" }

/** 沿用待办的 homework 页面名。参数只经系统通知 extra 和目标页的 SavedStateHandle 传递。 */
internal sealed interface HomeworkTarget {
    data class Notice(val id: String) : HomeworkTarget
    data class Assignment(val key: String) : HomeworkTarget

    companion object {
        const val Route = "homework"
        const val StateKey = "homework_target"

        fun link(reminder: HomeworkReminder): String {
            if (reminder.key.isBlank()) return Route
            val name = if (reminder.tag == "notice") "noticeId" else "homeworkKey"
            return "$Route?$name=${URLEncoder.encode(reminder.key, "UTF-8")}"
        }

        fun parse(link: String?): HomeworkTarget? {
            if (link == null || !link.startsWith("$Route?")) return null
            val param = link.substringAfter('?').substringBefore('&')
            val id = runCatching { URLDecoder.decode(param.substringAfter('=', ""), "UTF-8") }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: return null
            return when (param.substringBefore('=')) {
                "noticeId" -> Notice(id)
                "homeworkKey" -> Assignment(id)
                else -> null
            }
        }
    }
}

/**
 * 完整路由表。
 * tab 图标两套：未选中用描边，选中用实心（P4 图标语言）。
 */
enum class Screen(
    val route: String,
    val title: String,
    val tabIcon: ImageVector? = null,
    val tabIconOutlined: ImageVector? = null,
) {
    // 绑定流程
    Welcome("welcome", "欢迎"),
    LoginAcademic("login-academic", "登录教务"),
    LoginHomework("login-homework", "登录学习通"),
    LoginShower("login-shower", "登录洗浴"),
    BindElectric("bind-electric", "绑定电费"),
    BindElectricAdd("bind-electric-add", "添加电费房间"),
    BindDone("bind-done", "账号设置"),

    // 学习
    Today("today", "今天", Icons.Rounded.Home, Icons.Outlined.Home),
    Timetable(
        "timetable",
        "课表",
        Icons.AutoMirrored.Rounded.MenuBook,
        Icons.AutoMirrored.Outlined.MenuBook,
    ),
    Academics("academics", "教务", Icons.Rounded.School, Icons.Outlined.School),
    TimetableSettings("timetable-settings", "课表设置"),
    CourseDetail("course-detail", "课程详情"),
    Grades("grades", "成绩"),
    GradeDetail("grade-detail", "成绩详情"),
    Progress("academic-progress", "学业进展"),
    SchoolCalendar("school-calendar", "校历"),
    Exams("exams", "考试安排"),
    ExamDetail("exam-detail", "考试详情"),
    CourseSelect("course-select", "选课预览"),
    ConfirmSelection("confirm-selection", "课程信息"),
    Evaluation("evaluation", "教学评价"),
    AcademicAffairs("academic-affairs", "教务事务"),
    StudentRecord("student-record", "学籍档案"),
    Notices("notices", "教务通知"),
    Homework(HomeworkTarget.Route, "学习通作业"),
    HomeworkLogin("homework-login", "登录学习通"),
    NoticeDetail("notice-detail", "通知详情"),

    // 生活
    Life("life", "生活", Icons.Rounded.WaterDrop, Icons.Outlined.WaterDrop),
    Shower("shower", "洗浴"),
    ShowerSession("shower-session", "洗浴中"),
    DeviceDetail("device-detail", "设备详情"),
    Wallet("wallet", "钱包与账单"),
    ShowerBalanceLog("shower-balance-log", "余额流水"),
    ShowerOrders("shower-orders", "消费记录"),
    ShowerOrderDetail("shower-order-detail", "订单详情"),
    Electric("electric", "电费"),
    UsageDetail("usage-detail", "用量明细"),
    FreeClassrooms("free-classrooms", "空闲教室"),

    // 我的
    Profile("profile", "我的", Icons.Rounded.Person, Icons.Outlined.Person),
    Credentials("credentials", "凭证中心"),
    Reminders("reminders", "提醒中心"),
    Settings("settings", "设置"),
    Privacy("privacy", "隐私与安全"),
    About("about", "关于"),
    Licenses("licenses", "开源许可"),
    Help("help", "帮助与常见问题"),
    ;

    companion object {
        val Tabs = listOf(Today, Timetable, Academics, Life, Profile)

        fun fromRoute(route: String?): Screen? = entries.firstOrNull { it.route == route }
    }
}
