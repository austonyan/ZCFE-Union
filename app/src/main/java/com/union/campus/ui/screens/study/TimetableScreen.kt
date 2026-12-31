package com.union.campus.ui.screens.study

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Users
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.data.store.RecentClassTimetable
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.AdministrativeClassEntry
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.ClassTimetableEntry
import com.union.campus.domain.CourseCell
import com.union.campus.domain.CourseSearchEntry
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.Semester
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRecordRow
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.PrismSkeleton
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SkeletonChipRow
import com.union.campus.ui.prism.SkeletonGrid
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.buttonLabelStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.followDragFloat
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.prismCoursePaletteOf
import com.union.campus.ui.prism.prismAnimateItem
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.PrismSpec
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
import java.time.ZoneId
import kotlin.math.abs

/*
 * 课表网格密度例外登记（D2/S37）：本文件网格几何与字号锁定维持现状、不套普通间距阶梯——
 * 行高 42-56dp×gridScale、时间栏 33/38dp、保底宽 340dp、格内距 0.5-3dp、字号 9-13.5sp 按 dp 锁死
 * （见 fixedSp 与 PrismFontScale.Grid）、课程块圆角 8/10 与「现在」标签 4、单节块触摸面积可小于 48dp。
 * 普通页面间距在网格外仍走 PrismSpace 令牌。
 */
/** 我的/班级课表共用切周条、网格与课程详情；学期一律跟随课表设置。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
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
    var courseInfo by remember { mutableStateOf<CourseCell?>(null) }

    var semesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
    var classTimetableMode by rememberSaveable { mutableStateOf(false) }
    var classWeekInitialized by rememberSaveable { mutableStateOf(false) }
    var selectedClassCode by rememberSaveable { mutableStateOf("") }
    var selectedClassName by rememberSaveable { mutableStateOf("") }
    var classSheetOpen by remember { mutableStateOf(false) }
    val recentClasses by settings.recentClasses.collectAsState(initial = emptyList())
    // 学期/周次用 rememberSaveable：切换标签页或进入设置后仍恢复用户翻到的那一周。
    var semesterDm by rememberSaveable { mutableStateOf("") }
    var semesterReady by remember { mutableStateOf(false) }
    // 两种模式各留自己的周次与内存页；看班级课表不会挪动我的课表，再切回来原样恢复。
    val myWeekState = rememberSaveable { mutableIntStateOf(1) }
    val classWeekState = rememberSaveable { mutableIntStateOf(1) }
    val activeWeekState = if (classTimetableMode) classWeekState else myWeekState
    var week by activeWeekState
    var maxWeek by rememberSaveable { mutableIntStateOf(25) }
    var weekTransitionToken by remember { mutableIntStateOf(0) }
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
    // 请求键带齐学期、班级代码与周次：快速换班/换学期时，旧响应只能写回自己的键位。
    val classWeekPages = remember { mutableStateMapOf<ClassTimetableWeek, WeekPage>() }
    val classWeekLoading = remember { mutableStateMapOf<ClassTimetableWeek, Boolean>() }
    // 教务口径的当前周：`week=0` 响应里的周次是权威值，拿到就记在这里；
    // 没有权威值时按开学日估算，开学日被教务校正后重算（A12）。
    var serverCurrentWeek by remember { mutableIntStateOf(0) }
    // 开学日：DataStore 的内存镜像。周次计算只读这个值，不在组合/点击里同步读盘（A16）。
    val firstWeekStartMs by settings.firstWeekStart.collectAsState(initial = 0L)
    // 是否已登录教务（含 Cookie 恢复与 Keystore 解密）：IO 预读一次放进内存，
    // 组合分支与点击处理都只读内存值，不再同步读凭证（A16）。null = 还没读出来。
    var bound by remember { mutableStateOf<Boolean?>(null) }
    // 分钟时钟保留状态对象本身，不在页面根作用域读取值：只有当前周网格自己读它，
    // 分钟 tick 不会重建 visiblePages，也不会让根/邻周内容跟着重组。
    val nowTickState = remember { mutableLongStateOf(System.currentTimeMillis()) }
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
    // 邻周网格按需组合门控：静止时只组合当前周，拖动/吸附/相邻按钮翻周期间才让邻周进入组合。
    // 这里只在事件/动画起止写布尔值，不读取 weekOffsetState，所以拖动每帧不会触发重组。
    var neighborPagesActive by remember { mutableStateOf(false) }
    // 班级模式的展示数据复制按完整输入键缓存，避免每次重组 copy 整周数据，并限制条目增长。
    val classDisplayCache = remember { ClassTimetableDisplayCache() }
    // 松手吸附、按钮翻周都从这里取弹簧规格：减少动效时位移直接落位。
    val motion = rememberPrismMotion()
    var pageWidthPx by remember { mutableIntStateOf(0) }
    // 动画必须跑在带 MonotonicFrameClock 的组合作用域里；launchUi 是普通作用域，
    // Animatable.animateTo 在里面会抛「A MonotonicFrameClock is not available」。
    val uiScope = rememberCoroutineScope()

    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val scheduleConfig = remember(jLate, fallbackValue) {
        TimetableScheduleConfig(
            j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
            fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6,
        )
    }

    /** 当前周：教务权威周次优先；没有权威值时才按开学日估算（两者都夹进 1..maxWeek）。 */
    val currentWeek: Int =
        (if (serverCurrentWeek > 0) serverCurrentWeek else SemesterCalc.currentWeek(semesterDm, firstWeekStartMs))
            .coerceIn(1, maxWeek.coerceAtLeast(1))

    /** 命令式路径（点击、加载）里的当前周：每次调用都读最新状态，不吃组合期的旧快照。 */
    fun localCurrentWeek(): Int =
        SemesterCalc.currentWeek(semesterDm, firstWeekStartMs).coerceIn(1, maxWeek.coerceAtLeast(1))

    /** 他班的 qssj 不能成为新的日期锚点；班级网格与本周标记统一沿用我的课表开学日。 */
    fun classDataForDisplay(data: TimetableData, w: Int): TimetableData =
        classTimetableDisplayData(data, w, firstWeekStartMs, semesterDm, classDisplayCache)

    /** 当前周的数据；页头副标题、周末列数等都以它为准。 */
    fun pageOf(w: Int): TimetableData? =
        if (classTimetableMode) {
            classWeekPages[ClassTimetableWeek(semesterDm, selectedClassCode, w)].readyData
                ?.let { classDataForDisplay(it, w) }
        } else {
            weekPages[w].readyData
        }

    /**
     * 从本地缓存捞一周：文件读取 + JSON 解码放在 IO 调度器上，组合与点击都不再同步读盘（A16）。
     * 只写内存状态，下一位读它的人（页头、网格）都拿得到。
     */
    suspend fun preloadCachedWeek(w: Int, requestSemester: String = semesterDm): TimetableData? {
        if (semesterDm != requestSemester) return null
        (weekPages[w] as? WeekPage.Ready)?.let { return it.data }
        if (requestSemester.isBlank() || w < 1) return null
        val entry = withContext(Dispatchers.IO) {
            entities.read("jw.timetable.$requestSemester.w$w", TimetableData.serializer())
        } ?: return null
        if (semesterDm != requestSemester) return null
        // 缓存不覆盖更新的网络结果；之前失败（或还没取到）的周才吃这一份。
        if (weekPages[w] !is WeekPage.Ready) weekPages[w] = WeekPage.Ready(entry.data)
        weekUpdatedAt[w] = entry.updatedAt
        if (w == myWeekState.intValue) maxWeek = entry.data.maxWeek.coerceAtLeast(1)
        return entry.data
    }

    /** 网络/缓存结果落进周页，并把页头“xx 更新”对齐到落盘条目。 */
    suspend fun storeWeekPage(data: TimetableData, requestSemester: String = semesterDm) {
        if (semesterDm != requestSemester) return
        val w = data.week.coerceAtLeast(1)
        weekPages[w] = WeekPage.Ready(data)
        if (data.maxWeek >= 1) maxWeek = data.maxWeek
        // 服务端写回的周缓存 key 用的是它自己给的周次，读回来就是这次拉取时间。
        withContext(Dispatchers.IO) {
            entities.read("jw.timetable.$requestSemester.w$w", TimetableData.serializer())
        }?.let { if (semesterDm == requestSemester) weekUpdatedAt[w] = it.updatedAt }
    }

    /**
     * 拉一周的数据：先吃缓存，缓存未命中才走网络。同一周不会并发重复请求。
     * 这就是邻周预取和翻页共用的入口。
     */
    suspend fun fetchMyWeek(
        w: Int,
        forceRefresh: Boolean = false,
        requestSemester: String = semesterDm,
    ): Boolean {
        if (semesterDm != requestSemester || requestSemester.isBlank() || w !in 1..maxWeek) return false
        // 不强制刷新时缓存优先；强制刷新则绕过缓存直接打网络。
        if (!forceRefresh && preloadCachedWeek(w, requestSemester) != null) return true
        if (weekLoading[w] == true) return false
        if (bound != true) {
            // 未登录不是网络失败：直接给出登录指引，别让页面转圈到天荒地老。
            if (weekPages[w] !is WeekPage.Ready) weekPages[w] = WeekPage.Failed(UNBOUND_MESSAGE, isAuth = true)
            return false
        }
        val hadPage = weekPages[w] is WeekPage.Ready
        // 没有可显示的课时才盖掉内容换骨架；已有课在屏上就保留，重取只是更新。
        if (!hadPage) weekPages[w] = WeekPage.Loading
        weekLoading[w] = true
        try {
            // 请求里还有缓存读取与 H5 解码，整段放到 IO，主线程只等结果（A16）。
            val data = withContext(Dispatchers.IO) {
                jw.timetable(requestSemester, w, forceRefresh = forceRefresh)
            }
            storeWeekPage(data, requestSemester)
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 被取消不是失败：没内容就退回“未开始”，有内容就继续显示。
            if (semesterDm == requestSemester && !hadPage && weekPages[w] is WeekPage.Loading) weekPages.remove(w)
            throw e
        } catch (e: Exception) {
            // 已缓存/已在屏上的周继续保留；只有空白周才落到失败态，页面据它显示原因与重试。
            if (semesterDm == requestSemester) {
                val previous = weekPages[w] as? WeekPage.Ready
                weekPages[w] = previous?.copy(failure = UiFailure(e.userFacingMessage(), e is AppError.AuthExpired))
                    ?: weekFailureOf(e)
            }
            return false
        } finally {
            if (semesterDm == requestSemester) weekLoading.remove(w)
        }
    }

    /** 班级页只走仓库契约，不读取/写入我的课表缓存，也不校正周次锚点。 */
    suspend fun fetchClassWeek(query: ClassTimetableWeek, forceRefresh: Boolean = false): Boolean {
        if (query.semesterDm.isBlank() || query.classCode.isBlank() || query.week !in 1..maxWeek) return false
        if (!forceRefresh && classWeekPages[query] is WeekPage.Ready) return true
        if (classWeekLoading[query] == true) return false
        val previous = classWeekPages[query] as? WeekPage.Ready
        if (previous == null) classWeekPages[query] = WeekPage.Loading
        classWeekLoading[query] = true
        return try {
            // 仓库负责隔离本地缓存；失败时仍保留本页面已展示的快照。
            val data = withContext(Dispatchers.IO) {
                jw.timetableByClass(query.semesterDm, query.week, query.classCode, forceRefresh = forceRefresh)
            }
            classWeekPages[query] = WeekPage.Ready(data)
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (previous == null && classWeekPages[query] is WeekPage.Loading) classWeekPages.remove(query)
            throw e
        } catch (e: Exception) {
            classWeekPages[query] = previous?.copy(
                failure = UiFailure(e.userFacingMessage(), e is AppError.AuthExpired),
            ) ?: weekFailureOf(e)
            false
        } finally {
            classWeekLoading.remove(query)
        }
    }

    suspend fun fetchWeek(w: Int, forceRefresh: Boolean = false): Boolean =
        if (classTimetableMode) {
            fetchClassWeek(ClassTimetableWeek(semesterDm, selectedClassCode, w), forceRefresh)
        } else {
            fetchMyWeek(w, forceRefresh)
        }

    /** 预取当前周两侧的邻周：拖到一半时邻页已经有课，不用等松手。 */
    suspend fun prefetchNeighbors() {
        val requestSemester = semesterDm
        val requestClass = selectedClassCode.takeIf { classTimetableMode }
        listOf(week - 1, week + 1)
            .filter { it in 1..maxWeek }
            .forEach { w ->
                if (requestClass != null) {
                    fetchClassWeek(ClassTimetableWeek(requestSemester, requestClass, w))
                } else {
                    fetchMyWeek(w, requestSemester = requestSemester)
                }
            }
    }

    /** 失败页的“重试”：只重取这一周，不影响其它已就绪的周。 */
    fun retryWeek(w: Int) {
        if (bound != true) {
            messenger.info("登录教务后才能加载课表")
            return
        }
        val requestSemester = semesterDm
        val requestClass = selectedClassCode.takeIf { classTimetableMode }
        uiScope.launch {
            if (requestClass != null) {
                fetchClassWeek(ClassTimetableWeek(requestSemester, requestClass, w), forceRefresh = true)
            } else {
                fetchMyWeek(w, forceRefresh = true, requestSemester = requestSemester)
            }
        }
    }

    /**
     * 加载学期课表。keepWeek = true 用于页面重建：沿用 rememberSaveable 里的周次，
     * 不把 week 重置成教务返回的当前周；换学期/首次加载仍以 data.week 为准。
     */
    suspend fun loadSemester(dm: String, force: Boolean = false, keepWeek: Boolean = false) {
        if (dm.isBlank()) return
        if (!force && dm == semesterDm && weekPages[myWeekState.intValue] is WeekPage.Ready) return
        if (dm != semesterDm) {
            // 换学期：权威周次作废，先按开学日算一个，“本周”按钮和今天高亮先有个落点。
            serverCurrentWeek = 0
            semesterReady = false
            semesterDm = dm
            classWeekInitialized = false
            // 换学期 = 换整套周页，旧学期的邻页不能留着。
            weekPages.clear()
            weekUpdatedAt.clear()
            weekLoading.clear()
        }
        val requestWeek = if (keepWeek) myWeekState.intValue else 0
        if (bound != true) {
            // 未登录：本地缓存里有什么就显示什么，页面顶部另有登录引导。
            if (!keepWeek) {
                myWeekState.intValue = localCurrentWeek()
                classWeekState.intValue = myWeekState.intValue
            }
            preloadCachedWeek(myWeekState.intValue)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            semesterReady = true
            return
        }
        val result = try {
            Result.success(withContext(Dispatchers.IO) { jw.timetable(dm, requestWeek) })
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (semesterDm != dm) return
        val data = result.getOrNull()
        if (data != null) {
            storeWeekPage(data, dm)
            if (requestWeek == 0) {
                // 教务 `week=0` 的响应是权威周次：同步当前周，本地与教务不一致时以教务为准（A12）。
                if (data.week in 1..data.maxWeek.coerceAtLeast(1)) serverCurrentWeek = data.week
            }
            if (!keepWeek) {
                myWeekState.intValue = data.week.coerceIn(1, data.maxWeek.coerceAtLeast(1))
                classWeekState.intValue = myWeekState.intValue
            }
        } else {
            if (!keepWeek) {
                myWeekState.intValue = localCurrentWeek()
                classWeekState.intValue = myWeekState.intValue
            }
            // 缓存兜底：拿不到网络时至少把这一周的本地缓存放进来。
            preloadCachedWeek(myWeekState.intValue)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            // 空白周要能看到失败原因与重试，而不是永远“加载中”（A11）。
            if (weekPages[myWeekState.intValue] !is WeekPage.Ready) {
                weekPages[myWeekState.intValue] = weekFailureOf(result.exceptionOrNull())
            }
        }
        semesterReady = true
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
            // 页面重建：先用缓存恢复用户翻到的那一周，缓存命中就不再走网络。
            preloadCachedWeek(myWeekState.intValue)?.let { if (it.maxWeek >= 1) maxWeek = it.maxWeek }
            loadSemester(semesterDm, keepWeek = true)
            semesterReady = true
        }
        // 学期选择在「课表设置」里完成；设置保存后这里立刻跟着换学期（周次归到 data.week）。
        settings.timetableSemesterDm.collect { next ->
            val target = next.ifBlank { withContext(Dispatchers.IO) { jw.currentSemesterDm() } }
            if (target.isNotBlank() && target != semesterDm) loadSemester(target)
        }
    }

    // 时钟受生命周期约束：只在 RESUMED 推进，应用进后台不再空转耗电（对齐 TodayScreen）。
    // 对齐到分钟边界醒来：同一分钟内 nowTick 不变，避免固定轮询在没有变化时也触发整屏网格重组；
    // 「今天」高亮与课程进度本就按整分钟计算，分钟级更新即可（跨节/跨日仍随分钟推进刷新）。
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = System.currentTimeMillis()
                if (now / 60_000L != nowTickState.longValue / 60_000L) nowTickState.longValue = now
                kotlinx.coroutines.delay(60_000L - now % 60_000L)
            }
        }
    }

    fun changeWeek(delta: Int) {
        val newWeek = (week + delta).coerceIn(1, maxWeek)
        if (newWeek == week) return
        // 点击处理只切周次，缓存预读与网络都在协程里异步做（A16），
        // 页面这一帧先显示占位，读到缓存/网络回来后自然换成课表。
        week = newWeek
        // 统一由下方 LaunchedEffect 拉当前周与邻周，避免点击与 effect 重复请求/互相取消。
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
    // §4.4 跟手例外：保留具名刚度与手势时序，不入离散格；经 spec 保留 snap 闸与逐帧镜像。
    suspend fun animateSlideTo(dest: Float, stiffness: Float = PrismSpec.TimetableSettleStiffness): Boolean {
        // 任何滑动/吸附动画都会让邻页进入画面：开始时就打开邻周组合门控，而不是等位移跨过半页。
        if (!neighborPagesActive) neighborPagesActive = true
        if (!motion.enabled) {
            // 减少动效：停掉可能还在跑的旧动画，位移与页号直接落位。
            weekSlide.stop()
            weekOffsetState.floatValue = dest
            return true
        }
        return try {
            weekSlide.snapTo(weekOffsetState.floatValue)
            weekSlide.animateTo(dest, motion.spec(PrismMotion.springSmooth(stiffness))) {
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
     * 相邻按钮翻周和拖动走同一条滑页路径；跨多周则用 Quick/Fast 淡变。
     * WeekSwitcher 的 Prism 按钮已在点击时播放触觉，这里和滑到位时都不再补响。
     */
    fun animateToWeek(target: Int) {
        val dest = target.coerceIn(1, maxWeek)
        if (dest == week) return
        if (abs(dest - week) > 1 || pageWidthPx <= 0) {
            cancelWeekSlide()
            uiScope.launch { weekSlide.stop() }
            weekOffsetState.floatValue = 0f
            // 跨多周走整层淡变，只需新旧两张当前周网格，不组合邻周。
            neighborPagesActive = false
            weekTransitionToken++
            changeWeek(dest - week)
            return
        }
        val direction = dest - week
        // 同一时刻只允许一个翻周动画：后一次操作取消前一次，避免两套动画交替写位移。
        cancelWeekSlide()
        // 相邻按钮翻周和手势拖动共用同一套滑动路径，同样需要邻页在滑入前就位。
        neighborPagesActive = true
        weekSlideJob.job = uiScope.launch {
            if (animateSlideTo(-direction * pageWidthPx.toFloat())) {
                // 和拖动一样：滑到位后同一帧换页 + 归零。
                weekOffsetState.floatValue = 0f
                changeWeek(direction)
                neighborPagesActive = false
            }
        }
    }

    // 预取邻周：进入这一周就备好前后两页，滑动时才有东西可看。
    LaunchedEffect(week, semesterDm, maxWeek, classTimetableMode, selectedClassCode, bound, semesterReady) {
        if (bound == null || !semesterReady) return@LaunchedEffect
        if (classTimetableMode && selectedClassCode.isBlank()) return@LaunchedEffect
        fetchWeek(week)
        prefetchNeighbors()
    }

    val currentPage = pageOf(week)
    // 周末不设开关：哪边有课就显示到哪一列，周六没课时不硬留一个空列。
    // 列数按周各自缓存（WeekPage.Ready.dayCount），邻周有周六课时不会被当前周的 5 列裁掉。
    val semesterLabel = currentPage?.semesterName?.takeIf { it.isNotBlank() }
        ?: semesters.firstOrNull { it.dm == semesterDm }?.name
        ?: semesterDm
    // 拖动时手指停在哪一周：周次和日期跟着它换，不用等松手动画。
    // 只在跨过半页那一刻求值变化，不会每帧重组标题栏。
    val liveWeek by remember(classTimetableMode) {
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
    val weekStartDate = remember(livePage?.weekStart) {
        runCatching { LocalDate.parse(livePage?.weekStart.orEmpty()) }.getOrNull()
    }
    val weekRange = remember(weekStartDate) {
        weekStartDate?.let {
            "${TimeText.monthDay(it)}–${TimeText.monthDay(it.plusDays(4))}"
        }.orEmpty()
    }
    // 当前显示那一周的缓存更新时间；没有缓存条目不显示，也不随时钟刷新。
    val updatedAt = if (classTimetableMode) livePage?.fetchedAt else weekUpdatedAt[liveWeek]
    val weekUpdatedText = remember(updatedAt) {
        updatedAt?.takeIf { it > 0 }?.let { formatUpdatedAt(it) }.orEmpty()
    }

    /**
     * 返回本周：向教务要一次 `week = 0`。响应里的周次是权威值，用它校正“当前周”，
     * 于是“返回本周”落到的周和今天高亮、本周标记永远一致（A12）。
     * 拿不到权威响应（断网 / 会话失效）时退回本地估算的一周，至少能离开当前页。
     */
    fun goThisWeek() {
        // 返回动作的触觉由 WeekSwitcher 中的 PrismTextButton 在点击瞬间提供。
        // 归位立即生效：先停掉按钮动画，再停掉同一个动画器上的松手吸附，
        // 否则它们会在下一帧把位移写回去、甚至替用户提交一次翻周。
        cancelWeekSlide()
        uiScope.launch { weekSlide.stop() }
        weekOffsetState.floatValue = 0f
        neighborPagesActive = false
        if (classTimetableMode) {
            val target = currentWeek
            if (week != target) weekTransitionToken++
            week = target
            return
        }
        val fallbackWeek = localCurrentWeek()
        val requestSemester = semesterDm
        if (bound != true) {
            if (week != fallbackWeek) weekTransitionToken++
            week = fallbackWeek
            return
        }
        uiScope.launch {
            val result = try {
                Result.success(withContext(Dispatchers.IO) { jw.timetable(requestSemester, 0, forceRefresh = true) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (semesterDm != requestSemester) return@launch
            val data = result.getOrNull()
            if (data == null) {
                messenger.error(
                    "返回本周失败：" + (result.exceptionOrNull()?.userFacingMessage() ?: "请稍后重试"),
                )
                if (week != fallbackWeek) weekTransitionToken++
                week = fallbackWeek
                fetchMyWeek(week, requestSemester = requestSemester)
                return@launch
            }
            storeWeekPage(data, requestSemester)
            if (data.week in 1..data.maxWeek.coerceAtLeast(1)) serverCurrentWeek = data.week
            val targetWeek = data.week.coerceIn(1, data.maxWeek.coerceAtLeast(1))
            if (week != targetWeek) weekTransitionToken++
            week = targetWeek
            prefetchNeighbors()
        }
    }

    /** 顶栏与下拉共用的刷新：强制重取当前周，失败时保留已显示的周页。 */
    fun refresh() {
        if (refreshing) return
        if (classTimetableMode && selectedClassCode.isBlank()) {
            classSheetOpen = true
            return
        }
        if (bound != true) {
            messenger.info("登录教务后才能刷新课表")
            return
        }
        if (semesterDm.isBlank()) return
        val requestWeek = week
        val requestSemester = semesterDm
        val requestClass = selectedClassCode.takeIf { classTimetableMode }
        refreshing = true
        uiScope.launch {
            try {
                val success = if (requestClass != null) {
                    fetchClassWeek(ClassTimetableWeek(requestSemester, requestClass, requestWeek), forceRefresh = true)
                } else {
                    fetchMyWeek(requestWeek, forceRefresh = true, requestSemester = requestSemester)
                }
                if (success) messenger.success("已刷新")
            } finally {
                refreshing = false
            }
        }
    }

    fun switchMode(index: Int) {
        val nextClassMode = index == 1
        if (nextClassMode == classTimetableMode) return
        cancelWeekSlide()
        uiScope.launch { weekSlide.stop() }
        weekOffsetState.floatValue = 0f
        neighborPagesActive = false
        if (nextClassMode && !classWeekInitialized) {
            classWeekState.intValue = myWeekState.intValue
            classWeekInitialized = true
        }
        if (!nextClassMode) classWeekInitialized = true
        classTimetableMode = nextClassMode
        weekTransitionToken++
    }

    // 周页快照 Map 只在真实源变化时重建：derivedStateOf 内直接读 SnapshotStateMap，
    // 以建立快照订阅；返回的普通 Map 作为 AnimatedContent targetState 的值快照，
    // 退场层继续持有自己那份旧 Map/旧 pages，不会读到被清空或新写入的周页。
    val visiblePages by remember(
        classTimetableMode,
        semesterDm,
        selectedClassCode,
        firstWeekStartMs,
    ) {
        derivedStateOf {
            if (classTimetableMode) {
                classWeekPages.entries
                    .filter { it.key.semesterDm == semesterDm && it.key.classCode == selectedClassCode }
                    .associate { (key, page) ->
                        key.week to if (page is WeekPage.Ready) {
                            page.copy(data = classDataForDisplay(page.data, key.week))
                        } else {
                            page
                        }
                    }
            } else {
                weekPages.toMap()
            }
        }
    }

    PrismRefreshContainer(
        feedbackMode = RefreshFeedbackMode.Toolbar,
        refreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier,
    ) {
        Column(
            Modifier
                .pageWidth()
                .fillMaxSize()
                // Tab 页顶 top8、底 8 为登记例外：安全区与 Dock 由外层脚手架处理；
                // 底部再追加全面屏 Dock/导航栏占用，固定课表网格不钻到 Dock 后面以保证可交互。
                .padding(
                    start = PrismSpace.Page,
                    end = PrismSpace.Page,
                    top = 8.dp,
                    bottom = 8.dp + LocalPrismBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrismPageHeader(
                // 第一行学期，第二行日期 + 上次更新时间：学期名长，放上面读起来更稳。
                subtitle = listOfNotNull(
                    semesterLabel.takeIf { it.isNotBlank() },
                    listOf(weekRange, weekUpdatedText)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                        .takeIf { it.isNotBlank() },
                ).joinToString("\n"),
                actions = {
                    PrismIconButton(
                        icon = Lucide.Settings,
                        contentDescription = "课表设置",
                        onClick = onOpenTimetableSettings,
                    )
                    PrismRefreshButton(
                        refreshing = refreshing,
                        contentDescription = "刷新课表",
                        onClick = { refresh() },
                    )
                },
            )

            PrismSegmented(
                options = listOf("我的课表", "班级课表"),
                selectedIndex = if (classTimetableMode) 1 else 0,
                onSelect = ::switchMode,
                modifier = Modifier.semantics {
                    contentDescription = "课表模式"
                    stateDescription = if (classTimetableMode) "班级课表" else "我的课表"
                },
            )

            if (classTimetableMode) {
                ClassTimetableHeader(
                    name = selectedClassName,
                    code = selectedClassCode,
                    onChoose = { classSheetOpen = true },
                )
            }

            WeekSwitcher(
                // 拖动过程中就显示目标周，松手后 week 才真正切过去。
                week = liveWeek,
                maxWeek = maxWeek,
                currentWeek = currentWeek,
                onPrevious = { animateToWeek(week - 1) },
                onNext = { animateToWeek(week + 1) },
                onThisWeek = { goThisWeek() },
            )

            (visiblePages[week] as? WeekPage.Ready)?.failure?.let { failure ->
                UiFailureBanner(
                    failure = failure,
                    onRetry = { retryWeek(week) },
                    onLogin = onOpenCredentials,
                )
            }

            // 左右拖动切周：3 页横排（上一周 / 当前周 / 下一周），位移只走绘制阶段。
            // 拖动过程中邻页已经在画面边缘，滑到哪就能看到哪一周的课——不再等松手动画。
            // 横向 draggable 只认横向手势，竖向内层网格自己滚动，两者在同一区域共存。
            val density = LocalDensity.current
            BoxWithConstraints(
                Modifier
                    .weight(1f)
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
                            // 同时打开邻周组合门控；状态写在下一帧生效，拖动最开头一帧邻周可能仍是空容器，
                            // 从随后的帧起邻周网格就进入组合，不会整段拖动都空白。
                            onDragStart = {
                                if (!neighborPagesActive) neighborPagesActive = true
                                uiScope.launch { prefetchNeighbors() }
                            },
                            onCommit = { velocity ->
                                val target = settleTarget(weekOffsetState.floatValue, widthPx, velocity)
                                val canMove = when (target) {
                                    1 -> hasNext
                                    -1 -> hasPrev
                                    else -> false
                                }
                                // 回位/翻页都走同一条弹簧，手感和 NumberWheel 一致。
                                if (canMove) haptics.select()
                                val settled = animateSlideTo(if (canMove) -target * widthPx else 0f)
                                if (settled) {
                                    if (canMove) {
                                        // 动画正好停在一页边界：这一帧把 week 和位移一起改掉，
                                        // 屏幕上连续，看不出换页。同帧写入是关键。
                                        weekOffsetState.floatValue = 0f
                                        changeWeek(target)
                                    }
                                    neighborPagesActive = false
                                }
                            },
                        ),
                ) {
                    AnimatedContent(
                        targetState = TimetableWeekContent(
                            transitionToken = weekTransitionToken,
                            week = week,
                            maxWeek = maxWeek,
                            bound = bound,
                            pages = visiblePages,
                            classTimetableMode = classTimetableMode,
                            classSelected = selectedClassCode.isNotBlank(),
                            currentWeek = currentWeek,
                            config = scheduleConfig,
                        ),
                        // 相邻滑页与周数据回填不另播整屏动画，只有显式跳周才换键。
                        contentKey = { it.transitionToken },
                        transitionSpec = {
                            (fadeIn(motion.defaultEffects()) togetherWith
                                fadeOut(motion.fastEffects())).using(null)
                        },
                        label = "timetable-week-jump",
                        modifier = Modifier.fillMaxSize(),
                    ) { content ->
                        // 退场层保留自己的周号和周数据；只让当前层跟随手势位移。
                        val isLiveContent = content.transitionToken == weekTransitionToken
                        when {
                            content.classTimetableMode && !content.classSelected ->
                                ClassTimetableChoosePlaceholder(onChoose = { classSheetOpen = true })
                            // 绑定状态还在 IO 预读：先给整页课表骨架，别闪一下“登录后查看课表”。
                            content.bound == null -> TimetableSkeleton()
                            // 有缓存仍显示；缺的那一周才给登录引导。
                            content.bound == false && content.pages[content.week].readyData == null ->
                                TimetableUnbound(onOpenCredentials = onOpenCredentials)
                            else -> {
                                // 三页各占满容器，平移只在绘制阶段读位移，拖动时网格不逐帧重组。
                                listOf(content.week - 1, content.week, content.week + 1).forEachIndexed { index, pageWeek ->
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val offset = if (isLiveContent) weekOffsetState.floatValue else 0f
                                                translationX = (index - 1) * widthPx + offset
                                            },
                                    ) {
                                        val composeGrid = shouldComposeTimetableGrid(
                                            pageWeek = pageWeek,
                                            contentWeek = content.week,
                                            isLiveContent = isLiveContent,
                                            neighborPagesActive = neighborPagesActive,
                                        )
                                        when {
                                            pageWeek !in 1..content.maxWeek -> Unit
                                            // 静止时邻周只留空占位容器，不组合/测量整张网格；
                                            // 退场层只保自己的当前周，跨周淡变最多只有新旧两张网格。
                                            !composeGrid -> Unit
                                            else -> when (val state = content.pages[pageWeek]) {
                                                // 邻周还没就位：给一块轻骨架，别拿上一周的课顶替。
                                                null, WeekPage.Loading -> TimetablePagePlaceholder()
                                                is WeekPage.Failed -> TimetablePageFailure(
                                                    week = pageWeek,
                                                    message = state.message,
                                                    isAuth = state.isAuth,
                                                    onRetry = { retryWeek(pageWeek) },
                                                    onOpenCredentials = onOpenCredentials,
                                                )
                                                is WeekPage.Ready -> if (
                                                    content.classTimetableMode && state.data.days.all { day ->
                                                        day.cells.none {
                                                            it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1
                                                        }
                                                    }
                                                ) {
                                                    ClassTimetableEmptyWeek(
                                                        week = pageWeek,
                                                        onRefresh = { retryWeek(pageWeek) },
                                                    )
                                                } else {
                                                    TimetableGrid(
                                                        timetable = state.data,
                                                        dayCount = state.dayCount,
                                                        config = content.config,
                                                        // 分钟时钟只传给真正需要「今天/现在线」的当前周网格；
                                                        // 这里只传状态对象引用，不在根/邻周读取它的值。
                                                        nowTickState = if (pageWeek == content.currentWeek) nowTickState else null,
                                                        isCurrentWeek = pageWeek == content.currentWeek,
                                                        onOpenCourse = { courseInfo = it },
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

    ClassTimetablePickerSheet(
        visible = classSheetOpen,
        semesterDm = semesterDm,
        semesters = semesters,
        selectedCode = selectedClassCode,
        recentClasses = recentClasses,
        onDismiss = { classSheetOpen = false },
        onOpenCredentials = onOpenCredentials,
        onSelect = { entry ->
            cancelWeekSlide()
            uiScope.launch { weekSlide.stop() }
            weekOffsetState.floatValue = 0f
            neighborPagesActive = false
            selectedClassCode = entry.code
            selectedClassName = entry.name
            classSheetOpen = false
            weekTransitionToken++
            // 即时直达课表，最近查询异步落盘；失败不撤销本次选择，也不把它误报成课表失败。
            launchUi {
                try {
                    settings.addRecentClass(RecentClassTimetable(entry.code, entry.name, entry.gradeYear))
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    messenger.error("最近查询保存失败：${e.userFacingMessage()}")
                }
            }
        },
    )

    courseInfo?.let { cell ->
        CourseInfoDialog(cell = cell, config = scheduleConfig, onDismiss = { courseInfo = null })
    }
}

/** 班级页内存键与我的课表页完全隔离；班级代码是教务 ID，不能从班级名称反推。 */
private data class ClassTimetableWeek(val semesterDm: String, val classCode: String, val week: Int)

@Composable
private fun ClassTimetableHeader(name: String, code: String, onChoose: () -> Unit) {
    val selected = code.isNotBlank()
    PrismCard(contentPadding = PaddingValues(0.dp)) {
        PrismRow(
            title = if (selected) name else "选择班级",
            subtitle = if (selected) "班级代码 $code" else "",
            titleMaxLines = 2,
            trailing = {
                Text(
                    if (selected) "更换" else "选择",
                    style = buttonLabelStyle(),
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            modifier = Modifier.semantics {
                contentDescription = if (selected) "已选 $name，班级代码 $code，更换班级" else "选择班级"
            },
            onClick = onChoose,
        )
    }
}

@Composable
private fun ClassTimetableChoosePlaceholder(onChoose: () -> Unit) {
    PrismCard(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            NullStatus(
                icon = Lucide.Users,
                title = "选择班级查看课表",
                action = { PrismTextButton(onClick = onChoose) { Text("选择班级") } },
            )
        }
    }
}

@Composable
private fun ClassTimetableEmptyWeek(week: Int, onRefresh: () -> Unit) {
    PrismCard(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            NullStatus(
                icon = Lucide.BookOpen,
                title = "该班级当周无课",
                subtitle = "${weekLabel(week)} · 可切换周次",
                action = { PrismTextButton(onClick = onRefresh) { Text("刷新课表") } },
            )
        }
    }
}

/** 年级沿官方 h5bjkb 页面规则：秋季 Y..Y-5，春/夏季 Y+1..Y-5；不按日历年份猜测。 */
private fun classTimetableGradeYears(semesterDm: String, semesters: List<Semester>): List<String> {
    val dm = semesters.firstOrNull { it.dm == semesterDm }?.dm ?: semesterDm
    val year = dm.take(4).toIntOrNull() ?: return emptyList()
    val term = dm.getOrNull(4)?.digitToIntOrNull() ?: return emptyList()
    val firstYear = year + if (term > 0) 1 else 0
    return (firstYear downTo year - 5).map(Int::toString)
}

internal enum class ClassPickerSearchScope { Classes, Courses }

/** 最近仅在空搜索出现；按班级浏览仍保留年级列表，同码只在最近区显示一次。 */
internal data class ClassPickerVisibleRows(
    val recent: List<RecentClassTimetable>,
    val classes: List<ClassTimetableEntry>,
)

internal fun classPickerVisibleRows(
    recent: List<RecentClassTimetable>,
    classes: List<ClassTimetableEntry>,
    query: String,
): ClassPickerVisibleRows {
    val keyword = query.trim()
    val visibleRecent = if (keyword.isEmpty()) recent.distinctBy { it.code } else emptyList()
    val recentCodes = visibleRecent.mapTo(mutableSetOf()) { it.code }
    val matching = classes.filter {
        it.code !in recentCodes &&
            (it.name.contains(keyword, ignoreCase = true) || it.code.contains(keyword, ignoreCase = true))
    }.distinctBy { it.code }
    return ClassPickerVisibleRows(visibleRecent, matching)
}

/** 只活在抽屉内存中的搜索状态；切范围/重开清空查询，不进入 saved state 或 SettingsStore。 */
internal data class ClassPickerSearchState(
    val scope: ClassPickerSearchScope = ClassPickerSearchScope.Classes,
    val query: String = "",
    val revision: Int = 0,
    val courses: CoursePickerPageState = CoursePickerPageState(),
) {
    fun reset(scope: ClassPickerSearchScope = ClassPickerSearchScope.Classes): ClassPickerSearchState =
        copy(scope = scope, query = "", revision = revision + 1, courses = CoursePickerPageState())

    fun changeScope(scope: ClassPickerSearchScope): ClassPickerSearchState =
        if (this.scope == scope) this else reset(scope)

    fun changeQuery(query: String): ClassPickerSearchState =
        if (this.query == query) this else copy(query = query, revision = revision + 1, courses = CoursePickerPageState())

    fun completeCoursePage(revision: Int, page: Int, entries: List<CourseSearchEntry>): ClassPickerSearchState =
        if (this.revision != revision || scope != ClassPickerSearchScope.Courses) this
        else copy(courses = courses.complete(page, entries))

    fun failCoursePage(revision: Int, page: Int, failure: UiFailure): ClassPickerSearchState =
        if (this.revision != revision || scope != ClassPickerSearchScope.Courses) this
        else copy(courses = courses.fail(page, failure))
}

/** 无总数的分页：只认空页结束，短页和重复教学班都原样保留；失败不动已有快照。 */
internal data class CoursePickerPageState(
    val entries: List<CourseSearchEntry> = emptyList(),
    val nextPage: Int = 1,
    val exhausted: Boolean = false,
    val hasSnapshot: Boolean = false,
    val loadingPage: Int? = null,
    val failedPage: Int? = null,
    val failure: UiFailure? = null,
) {
    fun start(page: Int): CoursePickerPageState = copy(loadingPage = page, failedPage = null, failure = null)

    fun complete(page: Int, entries: List<CourseSearchEntry>): CoursePickerPageState = copy(
        entries = if (page == 1) entries else this.entries + entries,
        nextPage = page + 1,
        exhausted = entries.isEmpty(),
        hasSnapshot = true,
        loadingPage = null,
        failedPage = null,
        failure = null,
    )

    fun fail(page: Int, failure: UiFailure): CoursePickerPageState =
        copy(loadingPage = null, failedPage = page, failure = failure)
}

private data class CoursePickerRequest(val page: Int = 1, val immediate: Boolean = false, val token: Int = 0)

private data class TeachingClassExpansion(
    val classes: List<AdministrativeClassEntry>? = null,
    val failure: UiFailure? = null,
)

/** 复用 SnapSheet 默认档位与同一搜索框；班级本地筛选，课程远程搜索后先展开行政班。 */
@Composable
private fun ClassTimetablePickerSheet(
    visible: Boolean,
    semesterDm: String,
    semesters: List<Semester>,
    selectedCode: String,
    recentClasses: List<RecentClassTimetable>,
    onDismiss: () -> Unit,
    onOpenCredentials: () -> Unit,
    onSelect: (ClassTimetableEntry) -> Unit,
) {
    val jw = ServiceLocator.jwRepository
    val gradeYears = remember(semesterDm, semesters) { classTimetableGradeYears(semesterDm, semesters) }
    var gradeYear by rememberSaveable(semesterDm) { mutableStateOf("") }
    var search by remember(semesterDm) { mutableStateOf(ClassPickerSearchState()) }
    var courseRequest by remember(semesterDm) { mutableStateOf(CoursePickerRequest()) }
    var expandedCourseRow by remember(semesterDm) { mutableStateOf<Int?>(null) }
    val expansions = remember(semesterDm) { mutableStateMapOf<Int, TeachingClassExpansion>() }
    var expansionRetry by remember(semesterDm) { mutableIntStateOf(0) }
    var expansionGeneration by remember(semesterDm) { mutableIntStateOf(0) }
    val lists = remember { mutableStateMapOf<Pair<String, String>, List<ClassTimetableEntry>>() }
    val failures = remember { mutableStateMapOf<Pair<String, String>, UiFailure>() }
    var loadingQuery by remember { mutableStateOf<Pair<String, String>?>(null) }
    var refreshQuery by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }

    fun clearExpansions() {
        expansionGeneration++
        expandedCourseRow = null
        expansions.clear()
    }

    fun changeSearchQuery(value: String) {
        if (value == search.query) return
        search = search.changeQuery(value)
        courseRequest = CoursePickerRequest(token = courseRequest.token + 1)
        clearExpansions()
    }

    fun changeSearchScope(index: Int) {
        val next = if (index == 1) ClassPickerSearchScope.Courses else ClassPickerSearchScope.Classes
        if (search.scope == next) return
        search = search.changeScope(next)
        courseRequest = CoursePickerRequest(token = courseRequest.token + 1)
        clearExpansions()
    }

    fun requestCoursePage(page: Int) {
        if (!visible || search.scope != ClassPickerSearchScope.Courses || semesterDm.isBlank() ||
            search.courses.loadingPage != null || search.query.isBlank()
        ) return
        if (page == 1) clearExpansions()
        // 点击时即上锁，等下一帧 effect 启动前的连续点击也不能重复追加同一页。
        search = search.copy(courses = search.courses.start(page))
        courseRequest = CoursePickerRequest(page, immediate = true, token = courseRequest.token + 1)
    }

    LaunchedEffect(visible) {
        if (visible) {
            // 保留上次有效年级，但每次打开都回到班级范围与空搜索，不保存关键词。
            search = search.reset()
            courseRequest = CoursePickerRequest(token = courseRequest.token + 1)
            clearExpansions()
        }
    }
    LaunchedEffect(visible, gradeYears) {
        if (visible && gradeYear !in gradeYears) {
            gradeYear = gradeYears.firstOrNull().orEmpty()
        }
    }
    LaunchedEffect(visible, semesterDm, gradeYear, reloadTick, search.scope) {
        if (!visible || search.scope != ClassPickerSearchScope.Classes || semesterDm.isBlank() || gradeYear.isBlank()) {
            return@LaunchedEffect
        }
        val key = semesterDm to gradeYear
        val force = refreshQuery == key
        refreshQuery = null
        if (!force && key in lists) return@LaunchedEffect
        loadingQuery = key
        failures.remove(key)
        try {
            lists[key] = withContext(Dispatchers.IO) { jw.classList(key.first, key.second, forceRefresh = force) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            failures[key] = UiFailure(e.userFacingMessage(), e is AppError.AuthExpired)
        } finally {
            if (loadingQuery == key) loadingQuery = null
        }
    }

    // 课程远程输入保留 400ms 防抖；换词、换范围、换学期及关抽屉都会取消旧请求。
    // revision 再挡住已返回但尚未交回主线程的旧响应，分页本身不作为 effect key。
    LaunchedEffect(visible, semesterDm, search.revision, courseRequest) {
        val requestRevision = search.revision
        val keyword = search.query.trim()
        if (!visible || search.scope != ClassPickerSearchScope.Courses || semesterDm.isBlank() || keyword.isEmpty()) {
            return@LaunchedEffect
        }
        if (!courseRequest.immediate) kotlinx.coroutines.delay(400)
        val page = courseRequest.page
        search = search.copy(courses = search.courses.start(page))
        try {
            val entries = withContext(Dispatchers.IO) { jw.searchTeachingClasses(semesterDm, keyword, page) }
            currentCoroutineContext().ensureActive()
            // 刷新保留旧行时仍可展开，但第 1 页真正替换后不能把旧行的行政班贴到新行上。
            if (page == 1 && search.revision == requestRevision) clearExpansions()
            search = search.completeCoursePage(requestRevision, page, entries)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            search = search.failCoursePage(requestRevision, page, UiFailure(e.userFacingMessage(), e is AppError.AuthExpired))
        }
    }

    // 每行按原始顺序位置保留身份，教学班代码相同也不合并。只缓存本次搜索已成功的展开结果。
    LaunchedEffect(visible, semesterDm, search.revision, expandedCourseRow, expansionRetry, expansionGeneration) {
        val row = expandedCourseRow ?: return@LaunchedEffect
        if (!visible || search.scope != ClassPickerSearchScope.Courses || semesterDm.isBlank()) return@LaunchedEffect
        val entry = search.courses.entries.getOrNull(row) ?: return@LaunchedEffect
        if (expansions[row]?.classes != null) return@LaunchedEffect
        val requestRevision = search.revision
        val requestGeneration = expansionGeneration
        expansions[row] = TeachingClassExpansion()
        try {
            val classes = withContext(Dispatchers.IO) { jw.classesByTeachingClass(semesterDm, entry.teachingClassCode) }
            currentCoroutineContext().ensureActive()
            if (search.revision == requestRevision && expansionGeneration == requestGeneration && expandedCourseRow == row) {
                expansions[row] = TeachingClassExpansion(classes = classes)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (search.revision == requestRevision && expansionGeneration == requestGeneration && expandedCourseRow == row) {
                expansions[row] = TeachingClassExpansion(failure = UiFailure(e.userFacingMessage(), e is AppError.AuthExpired))
            }
        }
    }

    val key = semesterDm to gradeYear
    val classes = lists[key]
    val failure = failures[key]
    val loading = loadingQuery == key
    val query = search.query
    val courseScope = search.scope == ClassPickerSearchScope.Courses
    val coursePage = search.courses
    val needle = query.trim()
    val visibleRows = remember(classes, recentClasses, needle) {
        classPickerVisibleRows(recentClasses, classes.orEmpty(), needle)
    }
    val matching = visibleRows.classes
    val retry: () -> Unit = {
        if (!loading) {
            refreshQuery = key
            reloadTick++
        }
    }

    // 调用位置常驻，让抽屉收起时保留内容完成退场。
    PrismSnapSheet(
        visible = visible,
        onDismiss = onDismiss,
        paneTitle = "选择班级",
    ) {
        val focusManager = LocalFocusManager.current
        val pick: (ClassTimetableEntry) -> Unit = { entry ->
            focusManager.clearFocus()
            if (entry.gradeYear in gradeYears) gradeYear = entry.gradeYear
            onSelect(entry)
        }
        // 控件与选项在同一滚动区：沿用 SnapSheet 先扩展再滚动的约定，半高/键盘下也能触达列表。
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp)
                .prismRecordGroup(
                    count = if (courseScope) {
                        visibleRows.recent.size + coursePage.entries.size +
                            expandedCourseRow?.let { expansions[it]?.classes }.orEmpty().size
                    } else visibleRows.recent.size + matching.size,
                    selectable = true,
                ),
        ) {
            item(key = "picker-controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PrismTextButton(onClick = { focusManager.clearFocus(); onDismiss() }) {
                            Text("关闭")
                        }
                        PrismRefreshButton(
                            refreshing = if (courseScope) coursePage.loadingPage != null else loading,
                            enabled = if (courseScope) semesterDm.isNotBlank() && needle.isNotEmpty() else gradeYear.isNotBlank(),
                            contentDescription = if (courseScope) "刷新课程搜索结果" else "刷新当前年级班级列表",
                            onClick = { if (courseScope) requestCoursePage(1) else retry() },
                        )
                    }
                    PrismSegmented(
                        options = listOf("按班级", "按课程"),
                        selectedIndex = if (courseScope) 1 else 0,
                        onSelect = { focusManager.clearFocus(); changeSearchScope(it) },
                        groupLabel = "选择班级",
                        modifier = Modifier.semantics {
                            contentDescription = "班级搜索范围"
                            stateDescription = if (courseScope) "按课程" else "按班级"
                        },
                    )
                    if (courseScope) {
                        Text(
                            "先选课程，再选行政班",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!courseScope) {
                        Text(
                            "年级",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()
                                .semantics { contentDescription = "选择年级" },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            gradeYears.forEach { grade ->
                                PrismChip(
                                    label = "$grade 级",
                                    selected = grade == gradeYear,
                                    onClick = { gradeYear = grade; changeSearchQuery("") },
                                    modifier = Modifier.semantics { contentDescription = "选择 $grade 级班级" },
                                )
                            }
                        }
                    }
                    StudySearchField(
                        query = query,
                        onQueryChange = ::changeSearchQuery,
                        label = if (courseScope) "搜索课程名或教师名" else "搜索班级或代码",
                        clearContentDescription = if (courseScope) "清除课程搜索" else "清除班级搜索",
                        onSearch = { if (courseScope) requestCoursePage(1) },
                    )
                }
            }
            if (visibleRows.recent.isNotEmpty()) {
                item(key = "recent-header") { SectionHeader("最近查询") }
                prismRecordItems(
                    items = visibleRows.recent,
                    leading = Lucide.Users,
                    title = { it.name },
                    detail = { "班级代码 ${it.code}" },
                    selected = { it.code == selectedCode },
                    key = { "recent.${it.code}" },
                    onItemClick = { pick(ClassTimetableEntry(it.code, it.name, it.gradeYear)) },
                )
            }
            if (courseScope) {
                courseTimetableSearchItems(
                    semesterReady = semesterDm.isNotBlank(),
                    keyword = needle,
                    page = coursePage,
                    revision = search.revision,
                    expandedRow = expandedCourseRow,
                    expansions = expansions,
                    selectedCode = selectedCode,
                    onRetry = { requestCoursePage(coursePage.failedPage ?: 1) },
                    onLoadMore = { requestCoursePage(coursePage.nextPage) },
                    onClear = { changeSearchQuery("") },
                    onToggle = { row -> expandedCourseRow = row.takeUnless { expandedCourseRow == it } },
                    onRetryExpansion = { expansionRetry++ },
                    onOpenCredentials = onOpenCredentials,
                    // gethbbj 没有年级，不能借用当前年级或从班名猜；只传行政班代码。
                    onSelect = { pick(coursePickerSelection(it)) },
                )
            } else {
                if (classes.isNullOrEmpty() || matching.isNotEmpty() || needle.isNotEmpty()) {
                    item(key = "classes-header") { SectionHeader(if (gradeYear.isBlank()) "班级列表" else "$gradeYear 级班级") }
                }
                if (failure != null && classes != null) {
                    item(key = "class-list-failure") {
                        UiFailureBanner(failure = failure, onRetry = retry, onLogin = onOpenCredentials)
                    }
                }
                when {
                    gradeYears.isEmpty() -> item(key = "classes-no-semester") {
                        NullStatus(
                            icon = Lucide.Users,
                            title = "学期未就绪",
                            subtitle = "请先在课表设置同步学期",
                        )
                    }
                    classes == null && failure != null -> item(key = "classes-error") {
                        val loginAction: (@Composable () -> Unit)? =
                            if (failure.isAuth) ({ GoLoginButton(onClick = onOpenCredentials) }) else null
                        PrismErrorState(message = failure.message, onRetry = retry, action = loginAction)
                    }
                    classes == null -> item(key = "classes-loading") {
                        TimetableRecordSkeleton(rows = 4, contentDescriptionText = "班级列表加载中")
                    }
                    classes.isEmpty() -> item(key = "classes-empty") {
                        NullStatus(
                            icon = Lucide.Users,
                            title = "该年级暂无班级",
                            subtitle = "$gradeYear 级 · 可切换年级",
                            action = { PrismTextButton(onClick = retry) { Text("刷新班级列表") } },
                        )
                    }
                    matching.isEmpty() && needle.isNotEmpty() -> item(key = "classes-no-match") {
                        NullStatus(
                            icon = Lucide.Search,
                            title = "没有匹配的班级",
                            subtitle = "更换班级名或代码",
                            action = { PrismTextButton(onClick = { changeSearchQuery("") }) { Text("清除搜索") } },
                        )
                    }
                    matching.isEmpty() -> Unit // 当前年级全部已在最近区，无需重复或误报无匹配。
                    else -> prismRecordItems(
                        items = matching,
                        leading = Lucide.Users,
                        title = { it.name },
                        detail = { "班级代码 ${it.code}" },
                        selected = { it.code == selectedCode },
                        key = { "class.${it.code}" },
                        onItemClick = pick,
                    )
                }
            }
        }
    }
}

/** 教学班行原序分组，展开内容插在对应行后；不把教学班当成可选行政班。 */
private fun LazyListScope.courseTimetableSearchItems(
    semesterReady: Boolean,
    keyword: String,
    page: CoursePickerPageState,
    revision: Int,
    expandedRow: Int?,
    expansions: Map<Int, TeachingClassExpansion>,
    selectedCode: String,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onClear: () -> Unit,
    onToggle: (Int) -> Unit,
    onRetryExpansion: () -> Unit,
    onOpenCredentials: () -> Unit,
    onSelect: (AdministrativeClassEntry) -> Unit,
) {
    val failure = page.failure
    when {
        !semesterReady -> item(key = "courses-no-semester") {
            NullStatus(
                icon = Lucide.BookOpen,
                title = "学期未就绪",
                subtitle = "请先在课表设置同步学期",
            )
        }
        keyword.isEmpty() -> item(key = "courses-prompt") {
            NullStatus(icon = Lucide.Search, title = "输入课程名或教师名查找班级")
        }
        !page.hasSnapshot && failure != null -> item(key = "courses-error") {
            val loginAction: (@Composable () -> Unit)? =
                if (failure.isAuth) ({ GoLoginButton(onClick = onOpenCredentials) }) else null
            PrismErrorState(message = failure.message, onRetry = onRetry, action = loginAction)
        }
        !page.hasSnapshot -> item(key = "courses-loading") {
            TimetableRecordSkeleton(rows = 4, contentDescriptionText = "课程搜索中")
        }
        else -> {
            if (failure != null) {
                item(key = "course-list-failure") {
                    UiFailureBanner(failure = failure, onRetry = onRetry, onLogin = onOpenCredentials)
                }
            }
            if (page.entries.isEmpty()) {
                item(key = "courses-empty") {
                    NullStatus(
                        icon = Lucide.Search,
                        title = "没有找到相关课程",
                        action = { PrismTextButton(onClick = onClear) { Text("清除搜索") } },
                    )
                }
            } else {
                fun recordRows(rows: List<IndexedValue<CourseSearchEntry>>) {
                    items(rows, key = { "course.$revision.${it.index}" }) { row ->
                        val expanded = row.index == expandedRow
                        val expansion = expansions[row.index]
                        val status = when {
                            expansion?.failure != null -> if (expanded) "展开失败" else "重试展开"
                            !expanded -> "可展开"
                            expansion?.classes == null -> "加载中"
                            else -> "已展开"
                        }
                        val title = row.value.courseName.ifBlank { "未命名课程" }
                        val detail = coursePickerDetail(row.value)
                        val motion = rememberPrismMotion()
                        // 使用 prismRecordItems 同一行体、分组外形及追加动效；教学班是展开按钮，
                        // 覆盖记录行默认的单选语义，避免读屏误称「未选中的行政班」。
                        PrismRecordRow(
                            entry = PrismRecordEntry(title, detail, amount = status),
                            leading = Lucide.BookOpen,
                            index = row.index - rows.first().index,
                            count = rows.size,
                            onEntryClick = { onToggle(row.index) },
                            subtitleMaxLines = Int.MAX_VALUE,
                            modifier = prismAnimateItem(Modifier, motion).clearAndSetSemantics {
                                contentDescription = listOf(title, detail).filter { it.isNotBlank() }.joinToString("，")
                                role = Role.Button
                                collectionItemInfo = CollectionItemInfo(row.index, 1, 0, 1)
                                stateDescription = when {
                                    !expanded -> "已收起，$status"
                                    status == "已展开" -> status
                                    else -> "已展开，$status"
                                }
                                if (expanded && expansion?.classes == null && expansion?.failure == null) {
                                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                                }
                                onClick(label = if (expanded) "收起行政班" else "展开行政班") {
                                    onToggle(row.index)
                                    true
                                }
                            },
                        )
                    }
                }
                val rows = page.entries.withIndex().toList()
                val expanded = expandedRow?.takeIf { it in page.entries.indices }
                if (expanded == null) {
                    recordRows(rows)
                } else {
                    recordRows(rows.take(expanded + 1))
                    val expansion = expansions[expanded]
                    val expansionFailure = expansion?.failure
                    item(key = "course.$revision.$expanded.expansion") {
                        Column(
                            Modifier.fillMaxWidth().padding(start = PrismSpace.Page, top = 4.dp, bottom = 4.dp)
                                .semantics { stateDescription = "教学班已展开" },
                        ) {
                            when {
                                expansionFailure != null -> {
                                    val loginAction: (@Composable () -> Unit)? =
                                        if (expansionFailure.isAuth) ({ GoLoginButton(onClick = onOpenCredentials) }) else null
                                    PrismErrorState(
                                        message = expansionFailure.message,
                                        onRetry = onRetryExpansion,
                                        action = loginAction,
                                    )
                                }
                                expansion?.classes == null -> TimetableRecordSkeleton(
                                    rows = 2,
                                    contentDescriptionText = "行政班加载中",
                                )
                                expansion.classes.isEmpty() -> NullStatus(
                                    icon = Lucide.Users,
                                    title = "暂无可选行政班",
                                )
                                else -> SectionHeader("选择行政班")
                            }
                        }
                    }
                    if (!expansion?.classes.isNullOrEmpty()) {
                        prismRecordItems(
                            items = expansion.classes.orEmpty(),
                            leading = Lucide.Users,
                            title = { it.name },
                            detail = { "班级代码 ${it.code}" },
                            selected = { it.code == selectedCode },
                            key = { "course.$revision.$expanded.class.${it.code}" },
                            onItemClick = onSelect,
                        )
                    }
                    recordRows(rows.drop(expanded + 1))
                }
                // 显式加载行：追加时锁定，只有空页成功才去掉它；不足 10 条继续请求下一页。
                if (!page.exhausted && failure == null) {
                    item(key = "courses-load-more") {
                        val loading = page.loadingPage != null
                        PrismTextButton(
                            onClick = onLoadMore,
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth().semantics {
                                if (loading) {
                                    stateDescription = "课程分页加载中"
                                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                                }
                            },
                        ) {
                            Text(if (loading) "加载中" else "加载更多课程")
                        }
                    }
                }
            }
        }
    }
}

/** 只展示上游提供的时间、地点与合班信息；hbrs 原文不加单位、不改写成容量或余量。 */
internal fun coursePickerDetail(entry: CourseSearchEntry): String = listOfNotNull(
    entry.teacher.takeIf { it.isNotBlank() }?.let { "教师 $it" },
    entry.teachingClassName.takeIf { it.isNotBlank() }?.let { "教学班 $it" },
    entry.sections.takeIf { it.isNotBlank() }?.let { "时间 $it" },
    entry.location.takeIf { it.isNotBlank() }?.let { "地点 $it" },
    entry.combinedStudentCount.takeIf { it.isNotBlank() }?.let { "合班人数 $it" },
    entry.combinedClassNames.takeIf { it.isNotBlank() }?.let { "合班 $it" },
).joinToString("\n")

internal fun coursePickerSelection(entry: AdministrativeClassEntry): ClassTimetableEntry =
    ClassTimetableEntry(entry.code, entry.name, gradeYear = "")

/** 单周页面状态：有没有可显示的课；没有时是还在取，还是取失败了。 */
private sealed interface WeekPage {
    /** 这一周还没有任何可显示的内容，请求在途（或刚切过来还没开始取）。 */
    data object Loading : WeekPage

    /** 这一周已就绪（网络结果或本地缓存），页面直接显示课表。 */
    data class Ready(val data: TimetableData, val failure: UiFailure? = null) : WeekPage {
        /** 周末列数只随本周数据变化：随 Ready 一次性缓存，避免每次内容重组重新扫描 days。 */
        val dayCount: Int = dayCountOf(data)
    }

    /** 请求失败且本地也没有这一周：显示原因与重试，鉴权失效再给登录入口。 */
    data class Failed(val message: String, val isAuth: Boolean = false) : WeekPage
}

/** 跨周淡变的完整渲染快照；不能只传 token 再让两层一起读取最新的 weekPages。 */
private data class TimetableWeekContent(
    val transitionToken: Int,
    val week: Int,
    val maxWeek: Int,
    val bound: Boolean?,
    val pages: Map<Int, WeekPage>,
    val classTimetableMode: Boolean,
    val classSelected: Boolean,
    val currentWeek: Int,
    val config: TimetableScheduleConfig,
)

/** 班级课表展示数据的缓存键：覆盖 data/week/开学日/学期及本地时区等全部计算输入。 */
internal data class ClassTimetableDisplayKey(
    val data: TimetableData,
    val week: Int,
    val firstWeekStartMs: Long,
    val semesterDm: String,
    val zoneId: String = ZoneId.systemDefault().id,
)

/** 有界缓存：按周/输入去重整周 copy，最多保留 [maxEntries] 条，避免切班/刷新后无限增长。 */
internal class ClassTimetableDisplayCache(private val maxEntries: Int = 32) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val entries = LinkedHashMap<ClassTimetableDisplayKey, TimetableData>()

    val size: Int get() = entries.size

    fun getOrPut(key: ClassTimetableDisplayKey, compute: () -> TimetableData): TimetableData {
        entries[key]?.let { return it }
        val value = compute()
        if (entries.size >= maxEntries) {
            val iterator = entries.keys.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        entries[key] = value
        return value
    }
}

/** 班级周展示数据：只把周次与按我的课表开学日推得的周一日期写回，缓存命中时不重复复制。 */
internal fun classTimetableDisplayData(
    data: TimetableData,
    week: Int,
    firstWeekStartMs: Long,
    semesterDm: String,
    cache: ClassTimetableDisplayCache,
): TimetableData {
    val key = ClassTimetableDisplayKey(
        data = data,
        week = week,
        firstWeekStartMs = firstWeekStartMs,
        semesterDm = semesterDm,
        zoneId = ZoneId.systemDefault().id,
    )
    return cache.getOrPut(key) {
        val startMs = firstWeekStartMs.takeIf { it > 0 } ?: SemesterCalc.estimateStart(semesterDm)
        val monday = localDateOf(startMs).plusWeeks((week - 1).toLong())
        data.copy(week = week, weekStart = monday.toString())
    }
}

/** 周末不设开关：哪边有课就显示到哪一列，周六没课时不硬留一个空列。 */
private fun dayCountOf(data: TimetableData?): Int {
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
    val message = error?.userFacingMessage()?.takeIf { it.isNotBlank() } ?: "课表加载失败，请稍后重试。"
    return WeekPage.Failed(message, isAuth = error is AppError.AuthExpired)
}

/**
 * TT-1 组合门控：当前层始终组合自己的周网格；邻周只在实时层且拖动/吸附/翻周门控打开时组合。
 * 退场层只保留自己的当前周，所以跨周淡变最多只有新旧两张网格而不是六张。
 */
internal fun shouldComposeTimetableGrid(
    pageWeek: Int,
    contentWeek: Int,
    isLiveContent: Boolean,
    neighborPagesActive: Boolean,
): Boolean = pageWeek == contentWeek || (isLiveContent && neighborPagesActive)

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
        icon = Lucide.BookOpen,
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
            weekLabel(week) + " · 会话已失效，重新登录后再重试。"
        } else {
            weekLabel(week) + " · 本地也没有这一周的缓存"
        },
        retryText = "重试",
        onRetry = onRetry,
        action = authAction,
    )
}

/** 班级 / 课程选择列表的加载骨架：行高与就绪态 PrismRow 一致（图标 + 两行文字）。 */
@Composable
private fun TimetableRecordSkeleton(
    rows: Int,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = contentDescriptionText
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        repeat(rows.coerceAtLeast(1)) {
            SkeletonRow(leading = true, lines = 2)
        }
    }
}

/** 整页课表加载骨架：周次切换条 + 星期表头 + 课表格子，贴合真实排版。 */
@Composable
private fun TimetableSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                contentDescription = "课表加载中"
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 顶部周次切换（上一周 / 本周 / 下一周）。
        SkeletonChipRow(count = 3, chipWidth = 88.dp, height = 36.dp)
        // 星期表头（一…五）。
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(5) {
                PrismSkeleton(Modifier.weight(1f).height(18.dp), corner = PrismCorner.Sm)
            }
        }
        // 课表格子（近似行高）。
        SkeletonGrid(columns = 5, rows = 7, cellHeight = 48.dp)
    }
}

/** 邻周数据未就位时的占位：按课表区域形状给一块轻骨架，不显示不属于这一周的课。 */
@Composable
private fun TimetablePagePlaceholder(modifier: Modifier = Modifier) {
    PrismCard(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .semantics(mergeDescendants = true) {
                    contentDescription = "课表加载中"
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 星期表头（一…五）。
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(5) {
                    PrismSkeleton(Modifier.weight(1f).height(18.dp), corner = PrismCorner.Sm)
                }
            }
            // 课表格子（近似行高）。
            SkeletonGrid(columns = 5, rows = 7, cellHeight = 48.dp)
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
    val measurer = rememberTextMeasurer()
    val labelStyle = buttonLabelStyle()
    // 「返回本周」文本宽度只随密度/字号缩放/标签排版变化：缓存测量结果，避免每次重组重复测量。
    val labelWidth = remember(measurer, density, density.fontScale, labelStyle) {
        measurer.measure("返回本周", style = labelStyle, maxLines = 1, softWrap = false).size.width
    }
    val returnWidth = maxOf(88.dp, with(density) { labelWidth.toDp() } + 26.dp)
    val weekWidth = remember(measurer, density, density.fontScale, labelStyle, week) {
        measurer.measure(weekLabel(week), style = labelStyle, maxLines = 1, softWrap = false).size.width
    }

    @Composable
    fun WeekPill(modifier: Modifier) {
        Surface(
            modifier = modifier,
            shape = pill,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PrismIconButton(
                    icon = Lucide.ChevronLeft,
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
                        text = weekLabel(week),
                        style = buttonLabelStyle(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "共 $maxWeek 周",
                        style = caption2Style(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PrismIconButton(
                    icon = Lucide.ChevronRight,
                    contentDescription = "下一周",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNext,
                    enabled = week < maxWeek,
                )
            }
        }
    }

    @Composable
    fun ReturnAction() {
        Box(Modifier.width(returnWidth), contentAlignment = Alignment.Center) {
            if (week == currentWeek) {
                Text(
                    "本周",
                    style = buttonLabelStyle(),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                PrismTextButton(onClick = onThisWeek) {
                    Text("返回本周", maxLines = 1, softWrap = false)
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 左右两个 48dp 点击区、行间隔和文字取整余量。
            val required = returnWidth + 96.dp + 8.dp + with(density) { weekWidth.toDp() } + 2.dp
            if (maxWidth < required) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    WeekPill(Modifier.fillMaxWidth())
                    ReturnAction()
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WeekPill(Modifier.weight(1f))
                    ReturnAction()
                }
            }
        }
        Text(
            "左右滑动也可切换周次",
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 网格几何一次算清并缓存：行高、休息带高度、时间栏宽、各节 top 与总高，
 * 只在可用高度/缩放/可见节次等输入变化时重建；课程块高度直接 O(1) 查表。
 */
internal class TimetableGridGeometry(
    val rowHeight: Dp,
    val breakHeight: Dp,
    val headerHeight: Dp,
    val timeWidth: Dp,
    private val sectionTops: List<Dp>,
) {
    val totalHeight: Dp = (sectionTops.lastOrNull() ?: 0.dp) + rowHeight

    fun sectionTop(section: Int): Dp = sectionTops[section - 1]

    fun blockHeight(start: Int, end: Int): Dp {
        val height = sectionTop(end) + rowHeight - sectionTop(start) - 2.dp
        return maxOf(height, 1.dp)
    }
}

internal fun buildTimetableGridGeometry(
    maxHeight: Dp,
    gridScale: Float,
    visibleEnd: Int,
    isCompact: Boolean,
): TimetableGridGeometry {
    val gridPadding = 4.dp
    val breakHeight = 18.dp * gridScale
    val headerHeight = 40.dp * gridScale
    val timeWidth = if (isCompact) 33.dp else 38.dp
    val breakCount = (if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) 1 else 0) +
        (if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) 1 else 0)
    val rowsRoom = maxHeight - gridPadding * 2 - headerHeight - 4.dp - breakHeight * breakCount
    // 8 节以内按可用高度均分；有 9、10 节或大字号时保底行高，卡片内部滚动。
    val minRowHeight = 42.dp * gridScale
    val rowHeight = (rowsRoom / visibleEnd).coerceIn(minRowHeight, 56.dp * gridScale)
    val sectionTops = ArrayList<Dp>(visibleEnd)
    var y = 0.dp
    for (section in 1..visibleEnd) {
        sectionTops.add(y)
        y += rowHeight
        if (section == TimetableSchedule.LUNCH_AFTER_SECTION ||
            section == TimetableSchedule.DINNER_AFTER_SECTION
        ) {
            y += breakHeight
        }
    }
    return TimetableGridGeometry(rowHeight, breakHeight, headerHeight, timeWidth, sectionTops)
}

/** 单个课程块的预计算展示数据：配色/地点/读屏描述，供网格按表渲染，避免每块每次重组重复解析。 */
private data class CellPresentation(
    val bg: Color,
    val onBg: Color,
    val shownLocation: String,
    val spoken: String,
)

@Composable
private fun TimetableGrid(
    timetable: TimetableData,
    dayCount: Int,
    config: TimetableScheduleConfig,
    nowTickState: State<Long>?,
    isCurrentWeek: Boolean,
    onOpenCourse: (CourseCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = rememberPrismHaptics()
    // 课表是固定网格例外：字号按 dp 锁死，除以实际 fontScale（主题已夹到 Min..Body），
    // 不跟着系统字号一起放大；行高/留白只放大到 [PrismFontScale.Grid]，否则 2.0 倍字号下网格被撑破。
    val fontScale = density.fontScale.coerceAtLeast(0.01f)
    val gridScale = density.fontScale.coerceIn(PrismFontScale.Min, PrismFontScale.Grid)
    // 6/7 列时每列只剩约 44dp，字号和留白都要跟着收，否则课名只能看到两三个字。
    val isCompact = dayCount > 5
    // 网格小圆角登记例外（S8）：10/4 无对应 Role 值、8f 为格内专用，集中在常量处登记，不散写。
    val dayShape = remember(density.density) { PrismShape(8f * density.density) }
    val blockShape = remember(density.density) { PrismShape(10f * density.density) }
    val tagShape = remember(density.density) { PrismShape(4f * density.density) }
    fun fixedSp(dp: Float): TextUnit = (dp / fontScale).sp
    // 基础排版常量在组合期取一次（样式工厂是 @Composable），下面对它们做 copy 的派生样式按尺寸/字号缓存，
    // 避免每次重组重复 copy 6 个 TextStyle。
    val baseCaption2 = caption2Style()
    val baseFootnote = footnoteStyle()
    val baseCaption1 = caption1Style()
    val timeStyle = remember(baseCaption2, isCompact, fontScale) {
        baseCaption2.copy(
            fontSize = fixedSp(if (isCompact) 9f else 9.5f),
            lineHeight = fixedSp(if (isCompact) 10f else 10.5f),
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val sectionStyle = remember(baseFootnote, fontScale) {
        baseFootnote.copy(
            fontSize = fixedSp(12f),
            lineHeight = fixedSp(14f),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val headerStyle = remember(baseFootnote, isCompact, fontScale) {
        baseFootnote.copy(
            fontSize = fixedSp(if (isCompact) 11.5f else 13f),
            lineHeight = fixedSp(if (isCompact) 14f else 16f),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    // 课名 12.5dp、地点/教师 10dp，与参考图一致；7 列时各降 1dp。
    val nameLineDp = if (isCompact) 12.5f else 13.5f
    val metaLineDp = if (isCompact) 10f else 11f
    val cellNameStyle = remember(baseCaption1, isCompact, fontScale) {
        baseCaption1.copy(
            fontSize = fixedSp(if (isCompact) 11.5f else 12.5f),
            lineHeight = fixedSp(nameLineDp),
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val cellMetaStyle = remember(baseCaption2, isCompact, fontScale) {
        baseCaption2.copy(
            fontSize = fixedSp(if (isCompact) 9f else 10f),
            lineHeight = fixedSp(metaLineDp),
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    // 「现在」徽标文字样式（也随系统字号缩放）缓存，避免内联 copy。
    val nowTagStyle = remember(baseCaption2, fontScale) {
        baseCaption2.copy(fontSize = fixedSp(10f))
    }

    // 分钟时钟只在这里（当前周网格组合作用域）读取：邻周传 null 不会建立快照订阅、不随 tick 重组。
    val nowTick = nowTickState?.value ?: 0L
    // 只有显示本周时才有「今天」；翻到其他周不沿用今天的列高亮。
    // 高亮还要和列上的实际日期核对：开学日/周次被教务校正后，星期几可能已经对不上（A12）。
    val weekStart = remember(timetable.weekStart) {
        runCatching { LocalDate.parse(timetable.weekStart) }.getOrNull()
    }
    val today = remember(isCurrentWeek, weekStart, dayCount, nowTick) {
        if (!isCurrentWeek) {
            0
        } else if (weekStart != null) {
            val todayDate = localDateOf(nowTick)
            (1..dayCount).firstOrNull { weekStart.plusDays((it - 1).toLong()) == todayDate } ?: 0
        } else {
            SemesterCalc.dayOfWeek(nowTick).takeIf { it <= dayCount } ?: 0
        }
    }
    val nowMinutes = remember(nowTick, isCurrentWeek) {
        if (isCurrentWeek) minutesOfDay(nowTick) else 0
    }
    val maxSection = TimetableSchedule.MAX_SECTION

    BoxWithConstraints(modifier.fillMaxSize()) {
        // 几何/派生一次算清并缓存：只在 timetable/dayCount/config/尺寸/字体缩放/分钟变化时重算，
        // 分钟 tick、父级重组、拖周跨半页时命中缓存，省去重复扫描/复制/建表。
        val displayedDays = remember(timetable, dayCount) {
            timetable.days.filter { it.day in 1..dayCount }
        }
        // 画到第几节由同一处规则算：页面给的高度也用它，两边不会算叉（A15）。
        val visibleEnd = remember(timetable, dayCount) { visibleEndOf(timetable, dayCount) }
        // 第 3、4 节 J 组和 S 组差 20 分钟。时间栏只显示一套：看这一节本周实际有课的楼栋，
        // 两种楼都出现时取占多数的那套，这一节没课就用设置里的默认组。
        val times = remember(displayedDays, config, visibleEnd) {
            (1..visibleEnd).associateWith { section ->
                val counts = displayedDays.asSequence()
                    .flatMap { it.cells.asSequence() }
                    .filter { it.startSection == section }
                    .mapNotNull { TimetableSchedule.buildingGroupOf(it.location) }
                    .groupingBy { it }
                    .eachCount()
                val group = counts.maxByOrNull { it.value }?.key ?: config.fallbackGroup
                TimetableSchedule.sectionTimesBySection(config.slotFor(group)).getValue(section)
            }
        }

        // 几何缓存 key 覆盖所有输入：可用高度、行高缩放、原始字号缩放、可见节次、
        // 可见天数据与紧凑列数，避免旋转/分屏/字号变化后沿用旧几何。
        val geometry = remember(
            maxHeight,
            gridScale,
            fontScale,
            density.fontScale,
            visibleEnd,
            displayedDays,
            isCompact,
        ) {
            buildTimetableGridGeometry(
                maxHeight = maxHeight,
                gridScale = gridScale,
                visibleEnd = visibleEnd,
                isCompact = isCompact,
            )
        }
        val breakHeight = geometry.breakHeight
        val timeWidth = geometry.timeWidth
        val rowHeight = geometry.rowHeight
        val totalHeight = geometry.totalHeight
        val gridPadding = 4.dp

        // 按天取课程只做一次：渲染循环里不再逐列 firstOrNull 扫描；同日重复时保持先出现者优先。
        val cellsByDay = remember(displayedDays) {
            val map = HashMap<Int, List<CourseCell>>()
            displayedDays.forEach { day ->
                if (day.day !in map) map[day.day] = day.cells
            }
            map
        }

        // 「现在」线位置只随分钟/可见节次/几何变化：缓存，避免每次重组重复逐节解析时间。
        val nowY: Dp? = remember(today, nowMinutes, times, geometry) {
            if (today <= 0) return@remember null
            var result: Dp? = null
            // 只有列上的实际日期就是今天时才画“现在”：周次估算偏了一周时不能把线画在别的周里。
            for (section in 1..visibleEnd) {
                val time = times[section] ?: continue
                val start = parseMinutesOfDay(time.start) ?: continue
                val end = parseMinutesOfDay(time.end) ?: continue
                if (nowMinutes in start..end) {
                    val fraction = (nowMinutes - start).toFloat() / (end - start).coerceAtLeast(1)
                    result = geometry.sectionTop(section) + rowHeight * fraction
                    break
                }
                if (nowMinutes < start) {
                    result = geometry.sectionTop(section)
                    break
                }
            }
            result
        }

        // 每个课程块的展示数据（配色/地点/读屏描述）按 timetable/config/周起始/可见节次预计算：
        // 从「每块每次重组多次 Regex/列表/调色板分配」降为查表；分钟 tick/父级重组都不再重算。
        val dark = LocalPrismDark.current
        val presentations = remember(timetable, config, weekStart, visibleEnd, dark) {
            val map = HashMap<CourseCell, CellPresentation>()
            timetable.days.forEach { day ->
                val dayLabel = dayName(day.day) +
                    (weekStart?.plusDays((day.day - 1).toLong())?.let { " ${TimeText.monthDay(it)}" } ?: "")
                day.cells.forEach { cell ->
                    val (bg, onBg) = prismCoursePaletteOf(cell.name, dark)
                    val scheduleInfo = TimetableSchedule.courseSchedule(cell, config)
                    val shownLocation = displayLocation(cell.location)
                    val start = cell.startSection.coerceIn(1, visibleEnd)
                    val end = cell.endSection.coerceIn(start, visibleEnd)
                    val sectionLabel = if (end > start) "第 $start–$end 节" else "第 $start 节"
                    // 列窄到 41dp 时块里只能读到课名，读屏必须补上“哪一天、哪一周的哪一号”：
                    // 星期几 + 该周实际日期 + 非空教师，跨日同名课程才分得清（C25）。
                    val spoken = listOfNotNull(
                        cell.name.takeIf { it.isNotBlank() },
                        dayLabel,
                        sectionLabel,
                        // 可见时间段统一用无空格 en dash；读屏保留「至」作为唯一例外，避免朗读歧义。
                        scheduleInfo?.let { "${it.start} 至 ${it.end}" },
                        shownLocation.takeIf { it.isNotBlank() }?.let { "地点 $it" },
                        cell.teacher.takeIf { it.isNotBlank() }?.let { "教师 $it" },
                    ).joinToString("，")
                    map[cell] = CellPresentation(bg, onBg, shownLocation, spoken)
                }
            }
            map
        }

        PrismCard(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (isCompact) 3.dp else 4.dp,
                vertical = gridPadding,
            ),
        ) {
            // 纵向滚动保留；横向手势只交给外层周切换 draggable。
            // 这里不能再包一层横向滚动容器：它与周拖拽同向，会先把手势消费在网格内部
            // （窄屏下仅约 20dp 横向溢出），外层收不到足够拖动量，翻周永远走不到 onCommit。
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
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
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
                                    .offset(y = geometry.sectionTop(section))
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
                                    fontWeight = FontWeight.Bold,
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
                            val cells = cellsByDay[day].orEmpty()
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
                                            .offset(y = geometry.sectionTop(section))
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
                                    val blockH = geometry.blockHeight(start, end)
                                    val presentation = presentations[cell] ?: return@forEach
                                    val bg = presentation.bg
                                    val onBg = presentation.onBg
                                    val shownLocation = presentation.shownLocation
                                    val spoken = presentation.spoken
                                    // 密集课表格豁免缩放，避免列缝抖动；触屏和读屏打开课程都只在动作瞬间响一次。
                                    val openCourse: () -> Unit = {
                                        haptics.tap()
                                        onOpenCourse(cell)
                                    }
                                    Box(
                                        Modifier
                                            .offset(y = geometry.sectionTop(start))
                                            .height(blockH)
                                            .fillMaxWidth()
                                            .padding(horizontal = 0.5.dp, vertical = 1.dp)
                                            .clip(blockShape)
                                            .background(bg)
                                            // 先清空内部所有语义，再挂一条完整描述；触摸仍由 clickable 处理。
                                            .clearAndSetSemantics {
                                                contentDescription = spoken
                                                onClick(label = "查看课程") {
                                                    openCourse()
                                                    true
                                                }
                                            }
                                            // 按钮角色与动作标签挂在 clickable 上：读屏念“按钮”，
                                            // 并保留“查看课程”这一条动作（C25）。
                                            .clickable(role = Role.Button, onClickLabel = "查看课程", onClick = openCourse),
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
                        y = geometry.sectionTop(TimetableSchedule.LUNCH_AFTER_SECTION) + rowHeight,
                        height = breakHeight,
                    )
                }
                if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) {
                    BreakBand(
                        label = timetableDinnerBandLabel,
                        y = geometry.sectionTop(TimetableSchedule.DINNER_AFTER_SECTION) + rowHeight,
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
                            style = nowTagStyle,
                            fontWeight = FontWeight.Bold,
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

internal fun dayName(day: Int): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").getOrElse(day - 1) { "" }

private fun weekLabel(week: Int): String = "第 $week 周"

/** 课表格子里只显示教务地点方括号内的教室号，例如「知会楼(S1)[S1-301]」→「S1-301」。 */
private val locationBracketRegex = Regex("""\[([^\]]*)]|【([^】]*)】""")

/** 中日韩汉字：方括号里混进来的说明文字（[多媒体]、[线上]）要剔掉，只留教室号。 */
private val cjkRegex = Regex("""[\u3400-\u4dbf\u4e00-\u9fa5]""")

/** 连续多空格归一：提升为顶层常量，避免 `displayLocation` 每块/每行每次调用都编译 Regex。 */
private val multiSpaceRegex = Regex("""\s{2,}""")

/** 晚休区间固定不变：顶层算一次，避免每次网格重组再走 sectionTimes 列表复制。 */
private val timetableDinnerBandLabel: String = TimetableSchedule.dinnerRange().let { (start, end) ->
    "晚休 $start–$end"
}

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
    val cleaned = inside.replace(cjkRegex, "").replace(multiSpaceRegex, " ").trim()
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
