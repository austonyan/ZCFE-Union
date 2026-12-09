package com.union.campus.ui.screens.study

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.Semester
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.buttonLabelStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.followDragFloat
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.prismCoursePalette
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.settleTarget
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.theme.PrismFontScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs

/** 课表：页头、周次切换、网格课表；作息在右上角设置，空教室入口留在生活与教务页。 */
@Suppress("UnusedContentLambdaTargetStateParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    onOpenCourse: (CourseCell) -> Unit,
    onOpenTimetableSettings: () -> Unit,
    modifier: Modifier = Modifier,
    // 会话失效时的“去登录”：从凭证中心回来仍落回课表，不把用户扔到别的 Tab。
    onOpenCredentials: () -> Unit = {},
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val settings = ServiceLocator.settings
    val haptics = rememberPrismHaptics()
    val messenger = LocalPrismMessenger.current

    var semesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
    // 学期/周次用 rememberSaveable：进入课程详情再返回时，恢复用户翻到的那一周。
    var semesterDm by rememberSaveable { mutableStateOf("") }
    var week by rememberSaveable { mutableIntStateOf(1) }
    var maxWeek by rememberSaveable { mutableIntStateOf(25) }
    // 按周保存的页状态：Loading / Ready(周数据) / Failed(原因 + 是否鉴权失效)。
    // 当前周 + 前后邻周都在这里。横向拖动的 3 页带直接读它，邻周提前备好，
    // 滑动过程中就能看见下一周的课，而不是等松手动画结束后才出现。
    // 关键点：未缓存的周请求失败后停在这里的 Failed，页面显示原因与重试，
    // 不再把异常吞掉后永久显示“课表加载中”（A11）。
    val weekPages = remember { mutableStateMapOf<Int, WeekPage>() }
    // 正在请求中的周，避免同周被拖动/预取重复打网络。
    val weekLoading = remember { mutableStateMapOf<Int, Boolean>() }
    // 每周缓存 entry 的 updatedAt：只给页头“xx 更新”用，不参与加载判断。
    val weekUpdatedAt = remember { mutableStateMapOf<Int, Long>() }
    // 教务口径的当前周：`week=0` 响应里的周次是权威值，拿到就记在这里；
    // 没有权威值时按开学日估算，开学日被教务校正后重算（A12）。
    var serverCurrentWeek by remember { mutableIntStateOf(0) }
    // 开学日：DataStore 的内存镜像。周次计算只读这个值，不在组合/点击里同步读盘（A16）。
    val firstWeekStartMs by settings.firstWeekStart.collectAsState(initial = 0L)
    // 是否已登录教务（含 Cookie 恢复与 Keystore 解密）：IO 预读一次放进内存，
    // 组合分支与点击处理都只读内存值，不再同步读凭证（A16）。null = 还没读出来。
    var bound by remember { mutableStateOf<Boolean?>(null) }
    // 视图模式：网格（默认）与按天议程。7 列在 360dp 下每列只有约 41dp，
    // 按天给的是一条 ≥48dp 的逐日入口，读屏和键盘都能逐日查看课程（C25）。
    var agendaMode by rememberSaveable { mutableStateOf(false) }
    var agendaDay by rememberSaveable { mutableIntStateOf(0) }
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 顶栏刷新与下拉刷新共用同一个标记：页面只出现一种刷新进度。
    var refreshing by remember { mutableStateOf(false) }
    // 横向拖动位移：0 表示当前周居中，-一页宽表示已滑到下一周。放在这里是因为
    // 标题栏的周次和日期也要跟着它走，不能藏在拖动区内部。
    // 用普通 float 状态而不是 Animatable：翻页提交时 week 和位移必须在同一帧一起写，
    // Animatable.snapTo 是挂起函数，归零跨帧会闪一下旧页。
    // 读写一律走 floatValue（原生 float）：滑动动画热路径每帧都在读写，
    // 走 value 的泛型接口会引入自动装箱。（状态对象还要整体传给 followDragFloat，
    // 所以不用 `by` 委托姿势，保留命名引用。）
    val weekOffsetState = remember { mutableFloatStateOf(0f) }
    // 回位 / 翻页用的弹簧动画器，每帧把值同步进 weekOffsetState。
    val weekSlide = remember { Animatable(0f) }
    // 按钮翻周的动画任务槽：普通字段，任务起停不触发整屏重组。
    // 新手势一按下就取消它，旧动画不会继续写位移或提交换周（拖动/吸附互斥）。
    val weekSlideJob = remember { WeekSlideSlot() }
    // 松手吸附、按钮翻周都从这里取弹簧规格：减少动效时位移直接落位。
    val motion = rememberPrismMotion()
    var pageWidthPx by remember { mutableIntStateOf(0) }
    // 动画必须跑在带 MonotonicFrameClock 的组合作用域里；launchUi 是普通作用域，
    // Animatable.animateTo 在里面会抛「A MonotonicFrameClock is not available」。
    val uiScope = rememberCoroutineScope()

    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val scheduleConfig = TimetableScheduleConfig(
        j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
        fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6,
    )

    /** 当前周：教务权威周次优先；没有权威值时才按开学日估算（两者都夹进 1..maxWeek）。 */
    val currentWeek: Int =
        (if (serverCurrentWeek > 0) serverCurrentWeek else SemesterCalc.currentWeek(semesterDm, firstWeekStartMs))
            .coerceIn(1, maxWeek.coerceAtLeast(1))

    /** 命令式路径（点击、加载）里的当前周：每次调用都读最新状态，不吃组合期的旧快照。 */
    fun localCurrentWeek(): Int =
        SemesterCalc.currentWeek(semesterDm, firstWeekStartMs).coerceIn(1, maxWeek.coerceAtLeast(1))

    /** 当前周的数据；页头副标题、周末列数等都以它为准。 */
    val pageOf: (Int) -> TimetableData? = { w -> weekPages[w].readyData }

    /**
     * 从本地缓存捞一周：文件读取 + JSON 解码放在 IO 调度器上，组合与点击都不再同步读盘（A16）。
     * 只写内存状态，下一位读它的人（页头、网格）都拿得到。
     */
    suspend fun preloadCachedWeek(w: Int): TimetableData? {
        (weekPages[w] as? WeekPage.Ready)?.let { return it.data }
        if (semesterDm.isBlank() || w < 1) return null
        val entry = withContext(Dispatchers.IO) {
            entities.read("jw.timetable.$semesterDm.w$w", TimetableData.serializer())
        } ?: return null
        // 缓存不覆盖更新的网络结果；之前失败（或还没取到）的周才吃这一份。
        if (weekPages[w] !is WeekPage.Ready) weekPages[w] = WeekPage.Ready(entry.data)
        weekUpdatedAt[w] = entry.updatedAt
        if (w == week) maxWeek = entry.data.maxWeek.coerceAtLeast(1)
        return entry.data
    }

    /** 网络/缓存结果落进周页，并把页头“xx 更新”对齐到落盘条目。 */
    suspend fun storeWeekPage(data: TimetableData) {
        val w = data.week.coerceAtLeast(1)
        weekPages[w] = WeekPage.Ready(data)
        if (data.maxWeek >= 1) maxWeek = data.maxWeek
        // 服务端写回的周缓存 key 用的是它自己给的周次，读回来就是这次拉取时间。
        withContext(Dispatchers.IO) {
            entities.read("jw.timetable.$semesterDm.w$w", TimetableData.serializer())
        }?.let { weekUpdatedAt[w] = it.updatedAt }
    }

    /**
     * 拉一周的数据：先吃缓存，缓存未命中才走网络。同一周不会并发重复请求。
     * 这就是邻周预取和翻页共用的入口。
     */
    suspend fun fetchWeek(w: Int, forceRefresh: Boolean = false) {
        if (semesterDm.isBlank() || w !in 1..maxWeek) return
        // 不强制刷新时缓存优先；强制刷新则绕过缓存直接打网络。
        if (!forceRefresh && preloadCachedWeek(w) != null) return
        if (weekLoading[w] == true) return
        if (bound != true) {
            // 未登录不是网络失败：直接给出登录指引，别让页面转圈到天荒地老。
            if (weekPages[w] !is WeekPage.Ready) weekPages[w] = WeekPage.Failed(UNBOUND_MESSAGE, isAuth = true)
            return
        }
        val hadPage = weekPages[w] is WeekPage.Ready
        // 没有可显示的课时才盖掉内容换骨架；已有课在屏上就保留，重取只是更新。
        if (!hadPage) weekPages[w] = WeekPage.Loading
        weekLoading[w] = true
        try {
            // 请求里还有缓存读取与 H5 解码，整段放到 IO，主线程只等结果（A16）。
            val data = withContext(Dispatchers.IO) {
                jw.timetable(semesterDm, w, forceRefresh = forceRefresh)
            }
            storeWeekPage(data)
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 被取消不是失败：没内容就退回“未开始”，有内容就继续显示。
            if (!hadPage && weekPages[w] is WeekPage.Loading) weekPages.remove(w)
            throw e
        } catch (e: Exception) {
            // 已缓存/已在屏上的周继续保留；只有空白周才落到失败态，页面据它显示原因与重试。
            if (!hadPage) weekPages[w] = weekFailureOf(e)
        } finally {
            weekLoading.remove(w)
        }
    }

    /** 预取当前周两侧的邻周：拖到一半时邻页已经有课，不用等松手。 */
    suspend fun prefetchNeighbors() {
        listOf(week - 1, week + 1)
            .filter { it in 1..maxWeek && weekPages[it] !is WeekPage.Ready }
            .forEach { fetchWeek(it) }
    }

    /** 失败页的“重试”：只重取这一周，不影响其它已就绪的周。 */
    fun retryWeek(w: Int) {
        if (bound != true) {
            messenger.info("登录教务后才能加载课表")
            return
        }
        launchUi {
            fetchWeek(w, forceRefresh = true)
            prefetchNeighbors()
        }
    }

    /**
     * 加载学期课表。keepWeek = true 用于从课程详情返回：沿用 rememberSaveable 里的周次，
     * 不把 week 重置成教务返回的当前周；换学期/首次加载仍以 data.week 为准。
     */
    suspend fun loadSemester(dm: String, force: Boolean = false, keepWeek: Boolean = false) {
        if (dm.isBlank()) return
        if (!force && dm == semesterDm && weekPages.containsKey(week)) return
        if (dm != semesterDm) {
            // 换学期：权威周次作废，先按开学日算一个，“本周”按钮和今天高亮先有个落点。
            serverCurrentWeek = 0
            semesterDm = dm
            // 换学期 = 换整套周页，旧学期的邻页不能留着。
            weekPages.clear()
            weekUpdatedAt.clear()
            weekLoading.clear()
        }
        val requestWeek = if (keepWeek) week else 0
        if (bound != true) {
            // 未登录：本地缓存里有什么就显示什么，页面顶部另有登录引导。
            if (!keepWeek) week = localCurrentWeek()
            preloadCachedWeek(week)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            return
        }
        val result = try {
            Result.success(withContext(Dispatchers.IO) { jw.timetable(dm, requestWeek) })
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        val data = result.getOrNull()
        if (data != null) {
            storeWeekPage(data)
            if (requestWeek == 0) {
                // 教务 `week=0` 的响应是权威周次：同步当前周，本地与教务不一致时以教务为准（A12）。
                if (data.week in 1..data.maxWeek.coerceAtLeast(1)) serverCurrentWeek = data.week
            }
            if (!keepWeek) week = data.week.coerceIn(1, data.maxWeek.coerceAtLeast(1))
        } else {
            if (!keepWeek) week = localCurrentWeek()
            // 缓存兜底：拿不到网络时至少把这一周的本地缓存放进来。
            preloadCachedWeek(week)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            // 空白周要能看到失败原因与重试，而不是永远“加载中”（A11）。
            if (weekPages[week] !is WeekPage.Ready) weekPages[week] = weekFailureOf(result.exceptionOrNull())
        }
        prefetchNeighbors()
    }

    LaunchedEffect(Unit) {
        // 绑定状态要读凭证并解密 Keystore：先放到 IO 预读成内存值，组合里只读它（A16）。
        bound = withContext(Dispatchers.IO) { jw.isBound() }
        if (bound == true) {
            semesters = withContext(Dispatchers.IO) { runCatching { jw.semesterList() }.getOrDefault(emptyList()) }
        }
        if (semesterDm.isBlank()) {
            // 首次进入：学期以设置为准。
            val saved = withContext(Dispatchers.IO) { settings.timetableSemesterDm.first() }
            loadSemester(saved.ifBlank { withContext(Dispatchers.IO) { jw.currentSemesterDm() } }, force = true)
        } else {
            // 从课程详情返回：先用缓存恢复用户翻到的那一周，缓存命中就不再走网络。
            preloadCachedWeek(week)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            loadSemester(semesterDm, keepWeek = true)
        }
        // 学期选择在「课程表设置」里完成；设置保存后这里立刻跟着换学期（周次归到 data.week）。
        settings.timetableSemesterDm.collect { next ->
            val target = next.ifBlank { withContext(Dispatchers.IO) { jw.currentSemesterDm() } }
            if (target.isNotBlank() && target != semesterDm) loadSemester(target)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowTick = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000L)
        }
    }

    fun changeWeek(delta: Int) {
        val newWeek = (week + delta).coerceIn(1, maxWeek)
        if (newWeek == week) return
        haptics.select()
        // 点击处理只切周次，缓存预读与网络都在协程里异步做（A16），
        // 页面这一帧先显示占位，读到缓存/网络回来后自然换成课表。
        week = newWeek
        launchUi {
            // 这一页多半已在 prefetch 里取过，缓存优先，不再每次翻页强刷一遍网络。
            fetchWeek(newWeek)
            prefetchNeighbors()
        }
    }

    /**
     * 把位移从当前位置弹簧滑到 [dest]，每帧同步进 weekOffsetState。
     * 位移才是屏幕上真正动的东西，weekOffsetState 只是它的可读镜像。
     *
     * 弹簧规格取自 [rememberPrismMotion]：系统关闭过渡动画时不再播弹簧，位移直接落到目标。
     *
     * @return true 滑到位；false 说明被新的手势/按钮动画打断（此时不应提交换页）。
     *   动画器是共用的，后来者会 cancel 前者，这里把取消当成「让位」而不是异常。
     */
    suspend fun animateSlideTo(dest: Float, stiffness: Float = Spring.StiffnessMediumLow): Boolean {
        if (!motion.enabled) {
            // 减少动效：停掉可能还在跑的旧动画，位移与页号直接落位。
            weekSlide.stop()
            weekOffsetState.floatValue = dest
            return true
        }
        return try {
            weekSlide.snapTo(weekOffsetState.floatValue)
            weekSlide.animateTo(dest, motion.springSmooth(stiffness)) {
                weekOffsetState.floatValue = value
            }
            // 动画跑完但本次任务已被取消（新手势/按钮接管）：不能再把这一页当成它的结果提交。
            currentCoroutineContext().ensureActive()
            weekOffsetState.floatValue = dest
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            false
        }
    }

    /** 取消还在跑的按钮翻周动画：新手势接管、回到本周时都要先停手，免得两套写入互相覆盖。 */
    fun cancelWeekSlide() {
        weekSlideJob.job?.cancel()
        weekSlideJob.job = null
    }

    /**
     * 按钮翻周：和拖动手势走同一条路径——先把 3 页带滑一页，滑到位再提交 week。
     * 这样按钮和拖动的手感、动画完全一致（跨多周时也只滑一页再直接切）。
     */
    fun animateToWeek(target: Int) {
        val dest = target.coerceIn(1, maxWeek)
        if (dest == week) return
        if (abs(dest - week) > 1 || pageWidthPx <= 0) {
            changeWeek(dest - week)
            return
        }
        val direction = dest - week
        // 同一时刻只允许一个翻周动画：后一次操作取消前一次，避免两套动画交替写位移。
        cancelWeekSlide()
        weekSlideJob.job = uiScope.launch {
            if (animateSlideTo(-direction * pageWidthPx.toFloat())) {
                // 和拖动一样：滑到位后同一帧换页 + 归零。
                weekOffsetState.floatValue = 0f
                changeWeek(direction)
            }
        }
    }

    // 预取邻周：进入这一周就备好前后两页，滑动时才有东西可看。
    LaunchedEffect(week, semesterDm, maxWeek) {
        prefetchNeighbors()
    }

    val currentPage = pageOf(week)
    // 周末不设开关：哪边有课就显示到哪一列，周六没课时不硬留一个空列。
    // 列数按周各自算——3 页同时画，邻周有周六课时不能被当前周的 5 列裁掉。
    fun dayCountOf(data: TimetableData?): Int {
        if (data == null) return 5
        fun has(day: Int) = data.days.firstOrNull { it.day == day }?.cells
            ?.any { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
            ?: false
        return when {
            has(7) -> 7
            has(6) -> 6
            else -> 5
        }
    }

    val semesterLabel = currentPage?.semesterName?.takeIf { it.isNotBlank() }
        ?: semesters.firstOrNull { it.dm == semesterDm }?.name
        ?: semesterDm
    // 拖动时手指停在哪一周：周次和日期跟着它换，不用等松手动画。
    // 只在跨过半页那一刻求值变化，不会每帧重组标题栏。
    val liveWeek by remember {
        derivedStateOf {
            val width = pageWidthPx.toFloat()
            if (width <= 0f) {
                week
            } else {
                when {
                    weekOffsetState.floatValue <= -width * 0.5f -> (week + 1).coerceAtMost(maxWeek)
                    weekOffsetState.floatValue >= width * 0.5f -> (week - 1).coerceAtLeast(1)
                    else -> week
                }
            }
        }
    }
    // 副标题日期取 liveWeek 那一页：拖到一半周次和日期就已经是目标周了。
    val livePage = pageOf(liveWeek) ?: currentPage
    val weekStartDate = runCatching { LocalDate.parse(livePage?.weekStart.orEmpty()) }.getOrNull()
    val weekRange = weekStartDate?.let {
        "${TimeText.monthDay(it)} - ${TimeText.monthDay(it.plusDays(4))}"
    }.orEmpty()
    // 当前显示那一周的缓存更新时间；没有缓存条目不显示，也不随时钟刷新。
    val weekUpdatedText = weekUpdatedAt[liveWeek]?.takeIf { it > 0 }?.let { formatUpdatedAt(it) }.orEmpty()

    /**
     * 返回本周：向教务要一次 `week = 0`。响应里的周次是权威值，用它校正“当前周”，
     * 于是“返回本周”落到的周和今天高亮、本周标记永远一致（A12）。
     * 拿不到权威响应（断网 / 会话失效）时退回本地估算的一周，至少能离开当前页。
     */
    fun goThisWeek() {
        haptics.select()
        // 归位立即生效：先停掉按钮动画，再停掉同一个动画器上的松手吸附，
        // 否则它们会在下一帧把位移写回去、甚至替用户提交一次翻周。
        cancelWeekSlide()
        uiScope.launch { weekSlide.stop() }
        weekOffsetState.floatValue = 0f
        val fallbackWeek = localCurrentWeek()
        if (bound != true) {
            week = fallbackWeek
            launchUi { fetchWeek(week) }
            return
        }
        launchUi {
            val result = try {
                Result.success(withContext(Dispatchers.IO) { jw.timetable(semesterDm, 0, forceRefresh = true) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            val data = result.getOrNull()
            if (data == null) {
                messenger.error(
                    "返回本周失败：" + (result.exceptionOrNull()?.userFacingMessage() ?: "请稍后重试"),
                )
                week = fallbackWeek
                fetchWeek(week)
                return@launchUi
            }
            storeWeekPage(data)
            if (data.week in 1..data.maxWeek.coerceAtLeast(1)) serverCurrentWeek = data.week
            week = data.week.coerceIn(1, data.maxWeek.coerceAtLeast(1))
            prefetchNeighbors()
        }
    }

    /** 顶栏与下拉共用的刷新：强制重取当前周，失败时保留已显示的周页。 */
    fun refresh() {
        if (refreshing) return
        if (bound != true) {
            messenger.info("登录教务后才能刷新课表")
            return
        }
        if (semesterDm.isBlank()) return
        refreshing = true
        launchUi {
            try {
                val result = try {
                    Result.success(withContext(Dispatchers.IO) { jw.timetable(semesterDm, week, forceRefresh = true) })
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                val data = result.getOrNull()
                if (data == null) {
                    messenger.error(
                        "刷新失败：" + (result.exceptionOrNull()?.userFacingMessage() ?: "请稍后重试"),
                    )
                    // 空白周刷新失败也要落到失败态，页面才有重试入口，而不是停在骨架（A11）。
                    if (weekPages[week] !is WeekPage.Ready) weekPages[week] = weekFailureOf(result.exceptionOrNull())
                    return@launchUi
                }
                storeWeekPage(data)
                messenger.success("已刷新")
                prefetchNeighbors()
            } finally {
                refreshing = false
            }
        }
    }

    PrismRefreshContainer(
        refreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier,
    ) {
        // 页面滚动是唯一的纵向滚动主人：页头、周切换、视图切换、课表依次排进去，
        // 顶栏不再固定在外层，滚动时自然让位给内容（A15）。
        BoxWithConstraints(
            Modifier
                .pageWidth()
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        ) {
            val density = LocalDensity.current
            val pageGap = 8.dp
            val gapPx = with(density) { pageGap.toPx() }
            // 页头 + 周切换 + 视图切换的实测高度：量到之前按 0 算，由网格自然高度兜住。
            var chromePx by remember { mutableIntStateOf(0) }
            val pageScroll = rememberScrollState()
            val gridScale = density.fontScale.coerceIn(PrismFontScale.Min, PrismFontScale.Grid)
            // 3 页带给一个可测量高度：视口减掉页头那一段；不够时退到内容自然高度，
            // 多出来的部分交给页面滚动，网格不再自己憋着滚（A15）。
            val readyPages = listOf(week, week - 1, week + 1).mapNotNull { pageOf(it) }
            val naturalPx = with(density) {
                (readyPages.maxOfOrNull { naturalGridHeight(it, dayCountOf(it), gridScale) }
                    ?: naturalGridHeight(null, 5, gridScale)).toPx()
            }
            val viewportPx = with(density) { maxHeight.toPx() }
            val availablePx = (viewportPx - chromePx - gapPx).coerceAtLeast(0f)
            val bandHeight = with(density) { maxOf(availablePx, naturalPx).toDp() }

            Column(
                Modifier
                    .fillMaxSize()
.clipToBounds()
                    .followDragFloat(
                        offset = weekOffsetState,
                        axis = Orientation.Horizontal,
                        bounds = dragBounds,
                        onDragStart = {
                            // 新拖动接管：先取消还在跑的按钮翻周动画，别让旧动画和手指抢位移。
                            cancelWeekSlide()
                            // 手指一按下就开始备邻周：多数情况滑到一半数据已经回来了。
                            launchUi { prefetchNeighbors() }
                        },
                        onCommit = { velocity ->
                            val target = settleTarget(weekOffsetState.floatValue, widthPx, velocity)
                            val canMove = when (target) {
                                1 -> hasNext
                                -1 -> hasPrev
                                else -> false
                            }
                            // 回位/翻页都走同一条弹簧，手感和 NumberWheel 一致。
                            val settled = animateSlideTo(if (canMove) -target * widthPx else 0f)
                            if (settled && canMove) {
                                // 动画正好停在一页边界：这一帧把 week 和位移一起改掉，
                                // 屏幕上连续，看不出换页。同帧写入是关键。
                                weekOffsetState.floatValue = 0f
                                changeWeek(target)
                            }
                        },
                    ),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { chromePx = it.height },
                    verticalArrangement = Arrangement.spacedBy(pageGap),
                ) {
                    PrismPageHeader(
                        title = "课程表",
                        // 副标题按信息优先级排成一行：学期 → 周次日期 → 上次更新。
                        // 学期名太长时最多换一行，先保住前两项。
                        subtitle = listOfNotNull(
                            semesterLabel.takeIf { it.isNotBlank() },
                            weekRange.takeIf { it.isNotBlank() },
                            weekUpdatedText.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        actions = {
                            PrismRefreshButton(
                                refreshing = refreshing,
                                contentDescription = "刷新课表",
                                onClick = { refresh() },
                            )
                            PrismIconButton(
                                icon = Icons.Outlined.Settings,
                                contentDescription = "课表设置",
                                onClick = onOpenTimetableSettings,
                            )
                        },
                    )

                    WeekSwitcher(
                        // 拖动过程中就显示目标周，松手后 week 才真正切过去。
                        week = liveWeek,
                        maxWeek = maxWeek,
                        currentWeek = currentWeek,
                        onPrevious = { animateToWeek(week - 1) },
                        onNext = { animateToWeek(week + 1) },
                        onThisWeek = { goThisWeek() },
                    )

                    TimetableModeRow(
                        agendaMode = agendaMode,
                        onModeChange = { agendaMode = it },
                    )
                }

                Spacer(Modifier.height(pageGap))

                if (agendaMode) {
                    // 逐日议程：网格窄列之外的一条 ≥48dp 可达路径（C25）。
                    TimetableAgenda(
                        week = week,
                        page = weekPages[week],
                        config = scheduleConfig,
                        selectedDay = agendaDay,
                        onSelectDay = { agendaDay = it },
                        isCurrentWeek = week == currentWeek,
                        // 与网格周页同一个判定：未登录且没有本地缓存就没东西可显示，
                        // 这里也要给登录入口，不能只转圈（A11）。
                        isUnbound = bound == false && pageOf(week) == null,
                        nowTick = nowTick,
                        onRetry = { retryWeek(week) },
                        onOpenCredentials = onOpenCredentials,
                        onOpenCourse = onOpenCourse,
                    )
                } else {
                    // 左右拖动切周：3 页横排（上一周 / 当前周 / 下一周），位移只走绘制阶段。
                    // 拖动过程中邻页已经在画面边缘，滑到哪就能看到哪一周的课——不再等松手动画。
                    // 横向 draggable 只认横向手势，越界交给页面竖向滚动，两者在同一区域共存。
                    BoxWithConstraints(
                        Modifier
                            .height(bandHeight)
                            .fillMaxWidth(),
                    ) {
                        val widthPx = with(density) { maxWidth.toPx() }
                        val hasPrev = week > 1
                        val hasNext = week < maxWeek
                        // 位移范围：有邻周的一侧可以拖到整页宽（那一页正好居中），
                        // 首末周没有邻居，那一侧直接锁 0，拖不出空气。
                        val dragBounds = (if (hasNext) -widthPx else 0f)..(if (hasPrev) widthPx else 0f)

                        // 宽度写进状态供标题栏的 derivedStateOf 用；只在真变了才写，避免每帧打脏。
                        val widthInt = widthPx.toInt()
                        SideEffect { if (pageWidthPx != widthInt) pageWidthPx = widthInt }

                        Box(
                            Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .followDragFloat(
                                    offset = weekOffsetState,
                                    axis = Orientation.Horizontal,
                                    bounds = dragBounds,
                                    // 手指一按下就开始备邻周：多数情况滑到一半数据已经回来了。
                                    onDragStart = { launchUi { prefetchNeighbors() } },
                                    onCommit = { velocity ->
                                        val target = settleTarget(weekOffsetState.floatValue, widthPx, velocity)
                                        val canMove = when (target) {
                                            1 -> hasNext
                                            -1 -> hasPrev
                                            else -> false
                                        }
                                        // 回位/翻页都走同一条弹簧，手感和 NumberWheel 一致。
                                        val settled = animateSlideTo(if (canMove) -target * widthPx else 0f)
                                        if (settled && canMove) {
                                            // 动画正好停在一页边界：这一帧把 week 和位移一起改掉，
                                            // 屏幕上连续，看不出换页。同帧写入是关键。
                                            weekOffsetState.floatValue = 0f
                                            changeWeek(target)
                                        }
                                    },
                                ),
                        ) {
                            when {
                                // 绑定状态还在 IO 预读：先给骨架，别闪一下“登录后查看课表”。
                                bound == null -> TimetablePagePlaceholder(week = week)
                                // 未登录且本地也没有这一周的缓存：一步到凭证中心。
                                // 有缓存仍照常显示（A11「已缓存周页继续保留」），
                                // 缺的那一周会落成带“去登录”的失败页。
                                bound == false && pageOf(week) == null ->
                                    TimetableUnbound(onOpenCredentials = onOpenCredentials)
                                else -> {
                                    // 三页各占满容器，靠各自的 graphicsLayer 平移排开：
                                    //   page-1 → -一屏、page → 0、page+1 → +一屏。
                                    // 不用「超宽 Row」——超宽内容会被父级居中，位置算不准，容易差一页。
                                    // 平移只在绘制阶段读 weekOffsetState，拖动时三个网格都不重组。
                                    listOf(week - 1, week, week + 1).forEachIndexed { index, pageWeek ->
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    translationX = (index - 1) * widthPx + weekOffsetState.floatValue
                                                },
                                        ) {
                                            when {
                                                pageWeek !in 1..maxWeek -> Unit
                                                else -> when (val state = weekPages[pageWeek]) {
                                                    // 邻周还没就位：给一块轻骨架，别拿上一周的课顶替。
                                                    null, WeekPage.Loading -> TimetablePagePlaceholder(week = pageWeek)
                                                    // 请求失败且本地也没有这一周：原因 + 重试 + 登录（A11）。
                                                    is WeekPage.Failed -> TimetablePageFailure(
                                                        week = pageWeek,
                                                        message = state.message,
                                                        isAuth = state.isAuth,
                                                        onRetry = { retryWeek(pageWeek) },
                                                        onOpenCredentials = onOpenCredentials,
                                                    )
                                                    is WeekPage.Ready -> TimetableGrid(
                                                        timetable = state.data,
                                                        dayCount = dayCountOf(state.data),
                                                        config = scheduleConfig,
                                                        nowTick = nowTick,
                                                        isCurrentWeek = pageWeek == currentWeek,
                                                        onOpenCourse = onOpenCourse,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 单周页面状态：有没有可显示的课；没有时是还在取，还是取失败了。 */
private sealed interface WeekPage {
    /** 这一周还没有任何可显示的内容，请求在途（或刚切过来还没开始取）。 */
    data object Loading : WeekPage

    /** 这一周已就绪（网络结果或本地缓存），页面直接显示课表。 */
    data class Ready(val data: TimetableData) : WeekPage

    /** 请求失败且本地也没有这一周：显示原因与重试，鉴权失效再给登录入口。 */
    data class Failed(val message: String, val isAuth: Boolean = false) : WeekPage
}

/** 这一周可显示的课表；没有就返回 null。 */
private val WeekPage?.readyData: TimetableData?
    get() = (this as? WeekPage.Ready)?.data

/** 未登录教务的统一文案：页头引导与周页失败态共用一句。 */
private const val UNBOUND_MESSAGE = "登录教务后查看课表"

/**
 * 异常 → 周页失败态。异常不再被 `getOrNull()` 吞掉：
 * 网络、上游、鉴权失效各自留下可读原因，鉴权失效还要能一步去登录（A11）。
 */
private fun weekFailureOf(error: Throwable?): WeekPage.Failed {
    val message = error?.userFacingMessage()?.takeIf { it.isNotBlank() } ?: "课表加载失败，请稍后重试"
    return WeekPage.Failed(message, isAuth = error is AppError.AuthExpired)
}

/** 网格自然高度：按最大行高把每一节和两次课间都算进去，多出来的交给页面滚动（A15）。 */
private fun naturalGridHeight(data: TimetableData?, dayCount: Int, gridScale: Float): Dp {
    val visibleEnd = visibleEndOf(data, dayCount)
    val breakCount = (if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) 1 else 0) +
        (if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) 1 else 0)
    return 8.dp + 40.dp * gridScale + 4.dp +
        (56.dp * gridScale) * visibleEnd + (18.dp * gridScale) * breakCount
}

/** 这一周实际画到第几节：有晚课就画满 10 节，否则画到晚饭前。 */
private fun visibleEndOf(data: TimetableData?, dayCount: Int): Int {
    val cells = data?.days.orEmpty()
        .filter { it.day in 1..dayCount }
        .flatMap { it.cells }
        .filter { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
    return if (cells.any { it.endSection >= TimetableSchedule.EVENING_START_SECTION }) {
        TimetableSchedule.MAX_SECTION
    } else {
        TimetableSchedule.DINNER_AFTER_SECTION
    }
}

/** 某一时刻的本地日期：今天高亮要和列上的实际日期核对，不只看星期几（A12）。 */
private fun localDateOf(now: Long): LocalDate =
    java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

/** 未登录：一步到凭证中心，登录回来还是这一页（A11）。 */
@Composable
private fun TimetableUnbound(onOpenCredentials: () -> Unit, modifier: Modifier = Modifier) {
    PrismCard(modifier = modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimetableUnboundContent(onOpenCredentials)
        }
    }
}

/** 未登录的正文：网格周页与按天议程共用，两个视图都留登录入口（A11）。 */
@Composable
private fun TimetableUnboundContent(onOpenCredentials: () -> Unit) {
    NullStatus(
        icon = Icons.AutoMirrored.Rounded.MenuBook,
        title = UNBOUND_MESSAGE,
        subtitle = "到「我的 → 凭证中心」登录教务",
        action = { GoLoginButton(onClick = onOpenCredentials) },
    )
}

/** 某周失败页：原因 + 重试，会话失效时再来一个“去登录”；其它已就绪的周不受影响（A11）。 */
@Composable
private fun TimetablePageFailure(
    week: Int,
    message: String,
    isAuth: Boolean,
    onRetry: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PrismCard(modifier = modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            TimetableFailureContent(
                week = week,
                message = message,
                isAuth = isAuth,
                onRetry = onRetry,
                onOpenCredentials = onOpenCredentials,
            )
        }
    }
}

/** 失败态的正文：网格周页与按天议程共用，省得两处文案走散。 */
@Composable
private fun TimetableFailureContent(
    week: Int,
    message: String,
    isAuth: Boolean,
    onRetry: () -> Unit,
    onOpenCredentials: () -> Unit,
) {
    val authAction: (@Composable () -> Unit)? =
        if (isAuth) ({ GoLoginButton(onClick = onOpenCredentials) }) else null
    PrismErrorState(
        message = message,
        hint = if (isAuth) {
            "第 $week 周 · 会话已失效，重新登录后再重试"
        } else {
            "第 $week 周 · 本地也没有这一周的缓存"
        },
        retryText = "重试",
        onRetry = onRetry,
        action = authAction,
    )
}

/** 网格 / 按天 视图切换：排进页面滚动内容，按钮本身占满 48dp（C25）。 */
@Composable
private fun TimetableModeRow(
    agendaMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ModeChoice("网格", isSelected = !agendaMode) { onModeChange(false) }
        ModeChoice("按天", isSelected = agendaMode) { onModeChange(true) }
    }
}

@Composable
private fun RowScope.ModeChoice(label: String, isSelected: Boolean, onClick: () -> Unit) {
    PrismButton(
        onClick = onClick,
        filled = isSelected,
        modifier = Modifier
            .weight(1f)
            // 两个选项是一组单选：读屏要能听出当前选中的是哪个。
            .semantics { this.selected = isSelected },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, maxLines = 1)
    }
}

/**
 * 按天议程：360dp 下七列网格每列只有约 41dp，这里给一条真正的 48dp 路径——
 * 逐日选择条（每格 ≥48dp）+ 整行课程（≥56dp），读屏一次读完星期、日期、节次、
 * 时段、地点、教师，并保留“查看课程”动作（C25）。
 */
@Composable
private fun TimetableAgenda(
    week: Int,
    page: WeekPage?,
    config: TimetableScheduleConfig,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    isCurrentWeek: Boolean,
    // 未登录且这一周没有本地缓存：和网格页一样直接给登录入口，而不是永远停在「加载中」（A11）。
    isUnbound: Boolean,
    nowTick: Long,
    onRetry: () -> Unit,
    onOpenCredentials: () -> Unit,
    onOpenCourse: (CourseCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    val data = page.readyData
    val weekStart = remember(data?.weekStart) {
        runCatching { LocalDate.parse(data?.weekStart.orEmpty()) }.getOrNull()
    }
    fun dateOf(day: Int): LocalDate? = weekStart?.plusDays((day - 1).toLong())

    fun hasCourses(day: Int): Boolean = data?.days?.firstOrNull { it.day == day }?.cells
        ?.any { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
        ?: false
    // 议程不受网格列宽限制：周末有课就把周末也列出来。
    val dayCount = when {
        hasCourses(7) -> 7
        hasCourses(6) -> 6
        else -> 5
    }
    // 今天：只有列上的实际日期就是今天才算，与网格里的高亮同一套核对（A12）。
    val today = if (!isCurrentWeek) {
        0
    } else if (weekStart != null) {
        val todayDate = localDateOf(nowTick)
        (1..dayCount).firstOrNull { dateOf(it) == todayDate } ?: 0
    } else {
        SemesterCalc.dayOfWeek(nowTick)
    }
    val day = selectedDay.takeIf { it in 1..dayCount }
        ?: today.takeIf { it in 1..dayCount }
        ?: 1

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 有数据才出逐日入口：加载中 / 失败 / 未登录时格子后面没有内容，
        // 出来只会把「不知道」说成「没课」并多一排点了没反应的靶子。
        if (data != null) {
            // 逐日入口：横排放不下时自己横滚，每个格子都是独立的 ≥48dp 触控目标。
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (1..dayCount).forEach { d ->
                    val count = data.days.firstOrNull { it.day == d }?.cells
                        ?.count { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
                    DayEntryChip(
                        day = d,
                        date = dateOf(d),
                        isToday = d == today,
                        isSelected = d == day,
                        courseCount = count,
                        onClick = { onSelectDay(d) },
                    )
                }
            }
        }

        when {
            // 未登录 + 无本地缓存：与网格周页同一处登录入口（A11）。
            isUnbound -> PrismCard(Modifier.fillMaxWidth()) {
                TimetableUnboundContent(onOpenCredentials)
            }

            page == null || page is WeekPage.Loading -> PrismCard(Modifier.fillMaxWidth()) {
                PrismLoadingBlock(label = "第 $week 周课表加载中")
            }

            page is WeekPage.Failed -> PrismCard(Modifier.fillMaxWidth()) {
                TimetableFailureContent(
                    week = week,
                    message = page.message,
                    isAuth = page.isAuth,
                    onRetry = onRetry,
                    onOpenCredentials = onOpenCredentials,
                )
            }

            else -> {
                val cells = data?.days?.firstOrNull { it.day == day }?.cells
                    ?.filter { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
                    ?.sortedBy { it.startSection }
                    .orEmpty()
                PrismCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = buildString {
                                append(dayName(day))
                                dateOf(day)?.let { append(" · ${TimeText.monthDay(it)}") }
                                append(if (cells.isEmpty()) " · 没有课" else " · 共 ${cells.size} 门课")
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (cells.isEmpty()) {
                            Text(
                                "第 $week 周的这一天没有课",
                                style = footnoteStyle(),
                                color = prismTextMuted(),
                            )
                        } else {
                            cells.forEach { cell ->
                                AgendaCourseRow(
                                    cell = cell,
                                    day = day,
                                    date = dateOf(day),
                                    config = config,
                                    onOpenCourse = onOpenCourse,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 逐日入口格子：宽高都不小于 48dp，选中 / 今天 / 有课数量都读得出来（C25）。 */
@Composable
private fun DayEntryChip(
    day: Int,
    date: LocalDate?,
    isToday: Boolean,
    isSelected: Boolean,
    // null = 这一周的数据还没到（加载中 / 失败），此时不显示“没课”。
    courseCount: Int?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = prismShape(14f)
    val container = when {
        isSelected -> colors.primaryContainer
        isToday -> colors.secondaryContainer
        else -> colors.surfaceContainerHighest
    }
    val content = when {
        isSelected -> colors.onPrimaryContainer
        isToday -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(container)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            dayName(day),
            style = caption1Style().copy(fontWeight = FontWeight(600)),
            color = content,
            maxLines = 1,
        )
        date?.let {
            Text(TimeText.monthDay(it), style = caption2Style(), color = content, maxLines = 1)
        }
        courseCount?.let { count ->
            Text(
                if (count > 0) "$count 门" else "没课",
                style = caption2Style(),
                color = content,
                maxLines = 1,
            )
        }
    }
}

/** 议程里的一门课：整行 ≥56dp，一句话读完星期、日期、节次、时段、地点、教师（C25）。 */
@Composable
private fun AgendaCourseRow(
    cell: CourseCell,
    day: Int,
    date: LocalDate?,
    config: TimetableScheduleConfig,
    onOpenCourse: (CourseCell) -> Unit,
) {
    val info = TimetableSchedule.courseSchedule(cell, config)
    val shownLocation = displayLocation(cell.location)
    val rangeLabel = if (cell.endSection > cell.startSection) {
        "${cell.startSection}-${cell.endSection}"
    } else {
        "${cell.startSection}"
    }
    val (bg, onBg) = prismCoursePalette(cell.name)
    val dateText = date?.let { TimeText.monthDay(it) }
    val spoken = listOfNotNull(
        cell.name.takeIf { it.isNotBlank() },
        dayName(day) + (dateText?.let { " $it" } ?: ""),
        "第 $rangeLabel 节",
        info?.let { "${it.start} 至 ${it.end}" },
        shownLocation.takeIf { it.isNotBlank() }?.let { "地点 $it" },
        cell.teacher.takeIf { it.isNotBlank() }?.let { "教师 $it" },
    ).joinToString("，")
    Surface(
        shape = prismShape(14f),
        color = bg,
        contentColor = onBg,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // 整行合成一条语义：读屏一句话读完，动作仍是“查看课程”。
            .clearAndSetSemantics {
                contentDescription = spoken
                onClick(label = "查看课程") {
                    onOpenCourse(cell)
                    true
                }
            }
            // 按钮角色与动作标签挂在 clickable 上：读屏会念“按钮”并保留“查看课程”动作（C25）。
            .clickable(role = Role.Button, onClickLabel = "查看课程") { onOpenCourse(cell) },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.width(52.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    rangeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = onBg,
                    maxLines = 1,
                )
                info?.let {
                    Text(it.start, style = caption2Style(), color = prismTextMuted(onBg), maxLines = 1)
                    Text(it.end, style = caption2Style(), color = prismTextMuted(onBg), maxLines = 1)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    cell.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = onBg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    shownLocation.takeIf { it.isNotBlank() }?.let { "@$it" },
                    cell.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = footnoteStyle(),
                        color = prismTextMuted(onBg),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 邻周数据未就位时的占位：给出周次和加载提示，不显示不属于这一周的课。 */
@Composable
private fun TimetablePagePlaceholder(week: Int, modifier: Modifier = Modifier) {
    PrismCard(modifier = modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "第 $week 周",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "课表加载中",
                style = caption2Style(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 周切换：方向按钮围绕周次，本周状态和返回动作占用同一位置。 */
@Composable
internal fun WeekSwitcher(
    week: Int,
    maxWeek: Int,
    currentWeek: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
) {
    val density = LocalDensity.current
    val pill = remember(density.density) { PrismShape(64f * density.density) }
    val labelWidth = rememberTextMeasurer().measure("返回本周", style = buttonLabelStyle(), maxLines = 1, softWrap = false).size.width
    val returnWidth = maxOf(88.dp, with(density) { labelWidth.toDp() } + 26.dp)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = pill,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PrismIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "上一周",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onPrevious,
                    enabled = week > 1,
                )
                Column(
                    Modifier.weight(1f).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "第 $week 周",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Text(
                        text = "共 $maxWeek 周",
                        style = caption2Style(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                    )
                }
                PrismIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "下一周",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNext,
                    enabled = week < maxWeek,
                )
            }
        }
        Box(Modifier.width(returnWidth), contentAlignment = Alignment.Center) {
            if (week == currentWeek) {
                Text(
                    "本周",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                PrismTextButton(onClick = onThisWeek) {
                    Text("返回本周", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    timetable: TimetableData?,
    dayCount: Int,
    config: TimetableScheduleConfig,
    nowTick: Long,
    isCurrentWeek: Boolean,
    onOpenCourse: (CourseCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (timetable == null) {
        Box(modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            PrismLoadingBlock(label = "课表加载中")
        }
        return
    }

    val density = LocalDensity.current
    // 课表是固定网格例外：字号按 dp 锁死，除以实际 fontScale（主题已夹到 Min..Body），
    // 不跟着系统字号一起放大；行高/留白只放大到 [PrismFontScale.Grid]，否则 2.0 倍字号下网格被撑破。
    val fontScale = density.fontScale.coerceAtLeast(0.01f)
    val gridScale = density.fontScale.coerceIn(PrismFontScale.Min, PrismFontScale.Grid)
    // 6/7 列时每列只剩约 44dp，字号和留白都要跟着收，否则课名只能看到两三个字。
    val isCompact = dayCount > 5
    val dayShape = remember(density.density) { PrismShape(8f * density.density) }
    val blockShape = remember(density.density) { PrismShape(10f * density.density) }
    val tagShape = remember(density.density) { PrismShape(4f * density.density) }
    fun fixedSp(dp: Float): TextUnit = (dp / fontScale).sp
    val timeStyle = caption2Style().copy(
        fontSize = fixedSp(if (isCompact) 9f else 9.5f),
        lineHeight = fixedSp(if (isCompact) 10f else 10.5f),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val sectionStyle = footnoteStyle().copy(
        fontSize = fixedSp(12f),
        lineHeight = fixedSp(14f),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val headerStyle = footnoteStyle().copy(
        fontSize = fixedSp(if (isCompact) 11.5f else 13f),
        lineHeight = fixedSp(if (isCompact) 14f else 16f),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    // 课名 12.5dp、地点/教师 10dp，与参考图一致；7 列时各降 1dp。
    val nameLineDp = if (isCompact) 12.5f else 13.5f
    val metaLineDp = if (isCompact) 10f else 11f
    val cellNameStyle = caption1Style().copy(
        fontSize = fixedSp(if (isCompact) 11.5f else 12.5f),
        lineHeight = fixedSp(nameLineDp),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val cellMetaStyle = caption2Style().copy(
        fontSize = fixedSp(if (isCompact) 9f else 10f),
        lineHeight = fixedSp(metaLineDp),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    // 只有显示本周时才有「今天」；翻到其他周不沿用今天的列高亮。
    // 高亮还要和列上的实际日期核对：开学日/周次被教务校正后，星期几可能已经对不上（A12）。
    val weekStart = runCatching { LocalDate.parse(timetable.weekStart) }.getOrNull()
    val today = if (!isCurrentWeek) {
        0
    } else if (weekStart != null) {
        val todayDate = localDateOf(nowTick)
        (1..dayCount).firstOrNull { weekStart.plusDays((it - 1).toLong()) == todayDate } ?: 0
    } else {
        SemesterCalc.dayOfWeek(nowTick).takeIf { it <= dayCount } ?: 0
    }
    val nowMinutes = minutesOfDay(nowTick)
    val maxSection = TimetableSchedule.MAX_SECTION

    BoxWithConstraints(modifier.fillMaxSize()) {
        val displayedDays = timetable.days.filter { it.day in 1..dayCount }
        // 画到第几节由同一处规则算：页面给的高度也用它，两边不会算叉（A15）。
        val visibleEnd = visibleEndOf(timetable, dayCount)
        // 第 3、4 节 J 组和 S 组差 20 分钟。时间栏只显示一套：看这一节本周实际有课的楼栋，
        // 两种楼都出现时取占多数的那套，这一节没课就用设置里的默认组。
        fun groupForSection(section: Int): BuildingGroup {
            val counts = displayedDays.asSequence()
                .flatMap { it.cells.asSequence() }
                .filter { it.startSection == section }
                .mapNotNull { TimetableSchedule.buildingGroupOf(it.location) }
                .groupingBy { it }
                .eachCount()
            return counts.maxByOrNull { it.value }?.key ?: config.fallbackGroup
        }
        val times = (1..visibleEnd).associateWith { section ->
            TimetableSchedule.sectionTimes(config.slotFor(groupForSection(section)))
                .first { it.section == section }
        }

        val breakHeight = 18.dp * gridScale
        val headerHeight = 40.dp * gridScale
        val gridPadding = 4.dp
        val timeWidth = if (isCompact) 33.dp else 38.dp
        val breakCount = (if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) 1 else 0) +
            (if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) 1 else 0)
        val rowsRoom = maxHeight - gridPadding * 2 - headerHeight - 4.dp - breakHeight * breakCount
        // 8 节以内按可用高度均分；有 9、10 节或大字号时保底行高，卡片内部滚动。
        val minRowHeight = 42.dp * gridScale
        val rowHeight = (rowsRoom / visibleEnd).coerceIn(minRowHeight, 56.dp * gridScale)

        fun isBreakAfter(section: Int): Boolean =
            section == TimetableSchedule.LUNCH_AFTER_SECTION ||
                section == TimetableSchedule.DINNER_AFTER_SECTION

        fun sectionTop(section: Int): Dp {
            var y = 0.dp
            for (i in 1 until section) {
                y += rowHeight
                if (isBreakAfter(i)) y += breakHeight
            }
            return y
        }

        fun blockHeight(start: Int, end: Int): Dp {
            var h = 0.dp
            for (i in start..end) {
                h += rowHeight
                if (i < end && isBreakAfter(i)) h += breakHeight
            }
            return maxOf(h - 2.dp, 1.dp)
        }

        val totalHeight = sectionTop(visibleEnd) + rowHeight
        var nowY: Dp? = null
        // 只有列上的实际日期就是今天时才画“现在”：周次估算偏了一周时不能把线画在别的周里。
        if (today > 0) {
            for (section in 1..visibleEnd) {
                val time = times[section] ?: continue
                val start = parseMinutesOfDay(time.start) ?: continue
                val end = parseMinutesOfDay(time.end) ?: continue
                if (nowMinutes in start..end) {
                    val fraction = (nowMinutes - start).toFloat() / (end - start).coerceAtLeast(1)
                    nowY = sectionTop(section) + rowHeight * fraction
                    break
                }
                if (nowMinutes < start) {
                    nowY = sectionTop(section)
                    break
                }
            }
        }

        PrismCard(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (isCompact) 3.dp else 4.dp,
                vertical = gridPadding,
            ),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(timeWidth))
                (1..dayCount).forEach { day ->
                    val isToday = day == today
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = if (isCompact) 1.dp else 2.dp)
                            .clip(dayShape)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primaryContainer.withAlpha(PrismAlpha.ContainerTint)
                                else Color.Transparent,
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            dayName(day),
                            style = headerStyle,
                            fontWeight = if (isToday) FontWeight(700) else FontWeight(500),
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val date = weekStart?.plusDays((day - 1).toLong())
                        if (date != null) {
                            Text(
                                TimeText.monthDay(date),
                                style = headerStyle,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))

            Box(Modifier.fillMaxWidth().height(totalHeight)) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(timeWidth).fillMaxHeight()) {
                        for (section in 1..visibleEnd) {
                            Column(
                                Modifier
                                    .offset(y = sectionTop(section))
                                    .height(rowHeight)
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.dp)
                                    .clearAndSetSemantics { },
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "$section",
                                    style = sectionStyle,
                                    fontWeight = FontWeight(700),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                times[section]?.let { time ->
                                    Text(
                                        time.start,
                                        style = timeStyle,
                                        color = prismTextMuted(),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        time.end,
                                        style = timeStyle,
                                        color = prismTextFaint(),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    Row(Modifier.weight(1f).fillMaxHeight()) {
                        (1..dayCount).forEach { day ->
                            val cells = displayedDays.firstOrNull { it.day == day }?.cells.orEmpty()
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (day == today) {
                                            MaterialTheme.colorScheme.primaryContainer.withAlpha(PrismAlpha.ContainerTint)
                                        } else {
                                            Color.Transparent
                                        },
                                    ),
                            ) {
                                for (section in 1..visibleEnd) {
                                    Box(
                                        Modifier
                                            .offset(y = sectionTop(section))
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Divider)),
                                    )
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Border)),
                                )
                                cells.forEach { cell ->
                                    if (cell.startSection > maxSection || cell.endSection < 1) return@forEach
                                    if (cell.startSection > visibleEnd) return@forEach
                                    val start = cell.startSection.coerceIn(1, visibleEnd)
                                    val end = cell.endSection.coerceIn(start, visibleEnd)
                                    val blockH = blockHeight(start, end)
                                    val (bg, onBg) = prismCoursePalette(cell.name)
                                    val scheduleInfo = TimetableSchedule.courseSchedule(cell, config)
                                    val sectionLabel = if (end > start) "第 $start–$end 节" else "第 $start 节"
                                    val shownLocation = displayLocation(cell.location)
                                    // 列窄到 41dp 时块里只能读到课名，读屏必须补上“哪一天、哪一周的哪一号”：
                                    // 星期几 + 该周实际日期 + 非空教师，跨日同名课程才分得清（C25）。
                                    val dayLabel = dayName(day) +
                                        (weekStart?.plusDays((day - 1).toLong())
                                            ?.let { " ${TimeText.monthDay(it)}" } ?: "")
                                    val spoken = listOfNotNull(
                                        cell.name.takeIf { it.isNotBlank() },
                                        dayLabel,
                                        sectionLabel,
                                        scheduleInfo?.let { "${it.start} 至 ${it.end}" },
                                        shownLocation.takeIf { it.isNotBlank() }?.let { "地点 $it" },
                                        cell.teacher.takeIf { it.isNotBlank() }?.let { "教师 $it" },
                                    ).joinToString("，")
                                    Box(
                                        Modifier
                                            .offset(y = sectionTop(start))
                                            .height(blockH)
                                            .fillMaxWidth()
                                            .padding(horizontal = 0.5.dp, vertical = 1.dp)
                                            .clip(blockShape)
                                            .background(bg)
                                            // 先清空内部所有语义，再挂一条完整描述；触摸仍由 clickable 处理。
                                            .clearAndSetSemantics {
                                                contentDescription = spoken
                                                onClick(label = "查看课程") {
                                                    onOpenCourse(cell)
                                                    true
                                                }
                                            }
                                            // 按钮角色与动作标签挂在 clickable 上：读屏念“按钮”，
                                            // 并保留“查看课程”这一条动作（C25）。
                                            .clickable(role = Role.Button, onClickLabel = "查看课程") {
                                                onOpenCourse(cell)
                                            },
                                    ) {
                                        // 行数按块高算：先保证课名，再依次给地点、教师、时间留位，
                                        // 短块不硬塞三行元信息，长块也不会只显示两行课名。
                                        val innerVertical = 2.dp
                                        val usable = blockH.value - innerVertical.value * 2
                                        // 系统字号放大后行高按 dp 一起涨，行数要按缩放后的行高算。
                                        
                                        // 先给教室/教师留位，课名最多 4 行：超长课名一律省略号，不能把下面信息挤出去。
                                        val wantMeta = (if (shownLocation.isNotBlank()) 1 else 0) +
                                            (if (cell.teacher.isNotBlank()) 1 else 0)
                                        val metaRows = when {
                                            usable >= wantMeta * metaLineDp + nameLineDp -> wantMeta
                                            usable >= metaLineDp + nameLineDp -> 1
                                            else -> 0
                                        }
                                        val showLocationRow = metaRows >= 1 && shownLocation.isNotBlank()
                                        val showTeacherRow = metaRows >= 2 && cell.teacher.isNotBlank()
                                        val nameLines = ((usable - metaRows * metaLineDp) / nameLineDp)
                                            .toInt().coerceIn(1, 4)
                                        Column(
                                            Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    horizontal = if (isCompact) 2.5.dp else 3.dp,
                                                    vertical = innerVertical,
                                                ),
                                            // 内容整体居中：短课名的块不会顶在卡片上沿。
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                cell.name,
                                                style = cellNameStyle,
                                                color = onBg,
                                                maxLines = nameLines,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                            if (showLocationRow) {
                                                Text(
                                                    "@$shownLocation",
                                                    style = cellMetaStyle,
                                                    color = prismTextMuted(onBg),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                            if (showTeacherRow) {
                                                Text(
                                                    cell.teacher,
                                                    style = cellMetaStyle,
                                                    color = prismTextMuted(onBg),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) {
                    val lunchEnd = times[TimetableSchedule.LUNCH_AFTER_SECTION]?.end.orEmpty()
                    BreakBand(
                        label = "午休 $lunchEnd 起",
                        y = sectionTop(TimetableSchedule.LUNCH_AFTER_SECTION) + rowHeight,
                        height = breakHeight,
                    )
                }
                if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) {
                    val (start, end) = TimetableSchedule.dinnerRange()
                    BreakBand(
                        label = "晚休 $start–$end",
                        y = sectionTop(TimetableSchedule.DINNER_AFTER_SECTION) + rowHeight,
                        height = breakHeight,
                    )
                }

                nowY?.let { y ->
                    Box(
                        Modifier
                            .offset(y = y)
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        Modifier
                            .offset(x = timeWidth - 4.dp, y = y - 3.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        Modifier
                            // 徽标收在时间栏里，不再盖住周一第一节课的名字。
                            .offset(x = timeWidth - 32.dp, y = y - 9.dp)
                            .clip(tagShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            "现在",
                            style = caption2Style().copy(fontSize = fixedSp(10f)),
                            fontWeight = FontWeight(700),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun BreakBand(label: String, y: Dp, height: Dp) {
    Box(
        Modifier
            .offset(y = y)
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = caption2Style(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun dayName(day: Int): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").getOrElse(day - 1) { "" }

/** 课表格子里只显示教务地点方括号内的教室号，例如「知会楼(S1)[S1-301]」→「S1-301」。 */
private val locationBracketRegex = Regex("""\[([^\]]*)]|【([^】]*)】""")

/** 中日韩汉字：方括号里混进来的说明文字（[多媒体]、[线上]）要剔掉，只留教室号。 */
private val cjkRegex = Regex("""[\u3400-\u4dbf\u4e00-\u9fa5]""")

/**
 * 课表与今天页共用的地点过滤：只显示教务地点方括号内的教室号。
 * internal 让同模块的今天页也能复用同一套规则，避免两页地点文案不一致。
 */
internal fun displayLocation(location: String): String {
    val inside = locationBracketRegex.find(location)
        ?.groupValues
        ?.drop(1)
        ?.firstOrNull { it.isNotBlank() }
        ?.trim()
        .orEmpty()
    val cleaned = inside.replace(cjkRegex, "").replace(Regex("""\s{2,}"""), " ").trim()
    if (cleaned.isNotBlank()) return cleaned
    // 括号里只有中文（没有教室号）时退回括号外的部分，别让格子里出现一长串说明。
    return location.replace(locationBracketRegex, "").trim()
}

private fun minutesOfDay(now: Long): Int {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
    return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
}

private fun parseMinutesOfDay(text: String): Int? {
    val parts = text.split(":")
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    return hour * 60 + minute
}

/**
 * 按钮翻周动画的任务槽。
 *
 * 用普通字段而不是 snapshot state：任务起停属于手势内部事件，不该让整屏课表跟着重组。
 */
private class WeekSlideSlot {
    var job: Job? = null
}
