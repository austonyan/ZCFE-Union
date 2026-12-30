package com.union.campus.app

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.union.campus.MainActivityHolder
import com.union.campus.R
import com.union.campus.core.UiErrorBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerOrder
import com.union.campus.navigation.HomeworkTarget
import com.union.campus.navigation.LocalScreenTitle
import com.union.campus.navigation.Screen
import com.union.campus.ui.common.ExpiredDetailScreen
import com.union.campus.ui.common.LocalSharedTransitionScope
import com.union.campus.ui.common.LocalSharedVisibilityScope
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.LocalPrismTabBottomInset
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismNavigationScaffold
import com.union.campus.ui.prism.PrismSnackbarHost
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.screens.life.DeviceDetailScreen
import com.union.campus.ui.screens.life.ElectricScreen
import com.union.campus.ui.screens.life.FreeClassroomsScreen
import com.union.campus.ui.screens.life.LifeScreen
import com.union.campus.ui.screens.life.ShowerBalanceLogScreen
import com.union.campus.ui.screens.life.ShowerOrderDetailScreen
import com.union.campus.ui.screens.life.ShowerOrdersScreen
import com.union.campus.ui.screens.life.ShowerScreen
import com.union.campus.ui.screens.life.ShowerSessionScreen
import com.union.campus.ui.screens.life.UsageDetailScreen
import com.union.campus.ui.screens.life.WalletScreen
import com.union.campus.ui.screens.homework.HomeworkLoginScreen
import com.union.campus.ui.screens.homework.HomeworkScreen
import com.union.campus.ui.screens.me.CredentialsCenterScreen
import com.union.campus.ui.screens.me.AboutScreen
import com.union.campus.ui.screens.me.HelpScreen
import com.union.campus.ui.screens.me.LicensesScreen
import com.union.campus.ui.screens.me.PrivacyScreen
import com.union.campus.ui.screens.me.ProfileScreen
import com.union.campus.ui.screens.me.RemindersCenterScreen
import com.union.campus.ui.screens.me.SettingsScreen
import com.union.campus.ui.screens.onboarding.BindDoneScreen
import com.union.campus.ui.screens.onboarding.BindElectricScreen
import com.union.campus.ui.screens.onboarding.LoginAcademicScreen
import com.union.campus.ui.screens.onboarding.LoginShowerScreen
import com.union.campus.ui.screens.onboarding.OnboardingCopy
import com.union.campus.ui.screens.onboarding.WelcomeScreen
import com.union.campus.ui.screens.study.AcademicProgressScreen
import com.union.campus.ui.screens.study.SchoolCalendarScreen
import com.union.campus.ui.screens.study.AcademicsScreen
import com.union.campus.ui.screens.study.ConfirmSelectionScreen
import com.union.campus.ui.screens.study.CourseSelectScreen
import com.union.campus.ui.screens.study.EvaluationScreen
import com.union.campus.ui.screens.study.ExamDetailScreen
import com.union.campus.ui.screens.study.ExamsRoute
import com.union.campus.ui.screens.study.GradeDetailScreen
import com.union.campus.ui.screens.study.GradesScreen
import com.union.campus.ui.screens.study.NoticeDetailScreen
import com.union.campus.ui.screens.study.NoticesScreen
import com.union.campus.ui.screens.study.StudentRecordScreen
import com.union.campus.ui.screens.study.TimetableRoute
import com.union.campus.ui.screens.study.TimetableSettingsScreen
import com.union.campus.ui.screens.today.TodayScreen

/**
 * 系统通知深链允许落到的页面白名单：链接先按 [Screen.fromRoute] 解析，
 * 再以本表过滤；未收录的链接消费后直接忽略，不残留等待。
 * 共 11 个目标（电费/学习通/课表/考试/通知/成绩/评价/学业进展/今天/洗浴/关于）见下方集合；
 * 与此前 when 映射逐项等价（各 Screen.route 值与原字面量一致）。
 */
private val notificationDeepLinkScreens: Set<Screen> = setOf(
    Screen.Electric,
    Screen.Homework,
    Screen.Timetable,
    Screen.Exams,
    Screen.Notices,
    Screen.Grades,
    Screen.Evaluation,
    Screen.Progress,
    // 生活小组件洗浴卡发的 today：之前没有映射，清空后静默忽略，应用停在原页。
    Screen.Today,
    Screen.Shower,
    // 自动检查更新的系统通知点击进入关于页（查看更新说明/手动下载安装）。
    Screen.About,
)

/** 系统通知深链到页面的映射：经 [notificationDeepLinkScreens] 白名单过滤，未收录返回 null。 */
internal fun notificationDeepLinkTarget(link: String): Screen? =
    Screen.fromRoute(link)?.takeIf { it in notificationDeepLinkScreens }

internal fun showerLockedPage(hasSession: Boolean, hasReservation: Boolean): Screen? = when {
    hasSession -> Screen.ShowerSession
    hasReservation -> Screen.Shower
    else -> null
}

/** 仓库和组合状态可能相差一帧，两边都解锁后才能消费通知。 */
internal fun showerAllowsDeepLink(
    resumed: Boolean,
    recovered: Boolean,
    hasSession: Boolean,
    hasReservation: Boolean,
    lockedPage: Screen?,
) = resumed && recovered && !hasSession && !hasReservation && lockedPage == null

/**
 * 页面转场：详情页走 24dp 短位移 push/pop（[PrismSpec]），
 * 五个 tab 走 fade-through 微缩放；导航按窗口宽度切换 Dock / Rail。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun UnionApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentScreen = Screen.fromRoute(backStackEntry?.destination?.route)
    val showerRepo = ServiceLocator.showerRepository
    val activeSession by showerRepo.activeSession.collectAsState()
    val reservation by showerRepo.reservation.collectAsState()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState == Lifecycle.State.RESUMED
    val recovered by produceState(false, resumed) {
        value = false
        if (resumed) {
            showerRepo.recoverReservation()
            value = true
        }
    }
    // 即使详情页尚未加载、轮询断网，预约也会按截止时间解锁。
    LaunchedEffect(reservation, resumed) {
        val expected = reservation ?: return@LaunchedEffect
        kotlinx.coroutines.delay((expected.expiresAt - System.currentTimeMillis()).coerceAtLeast(0))
        showerRepo.expireReservation(expected)
    }
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()

    // 全局错误出口：launchUi 兜底捕获的异常经 UiErrorBus 汇总到这里，弹出 error snackbar。
    // 单个调用点无需各自处理，默认兜底即可覆盖约 50 处 launchUi。
    LaunchedEffect(messenger) {
        UiErrorBus.messages.collect { message -> messenger.error(message) }
    }

    // 本地凭证文件存在却解不开（Keystore 密钥失效 / 换机恢复）时，给一次可读提示，
    // 避免用户看到四个平台都「未绑定」却不知道为什么。
    LaunchedEffect(Unit) {
        if (ServiceLocator.credentials.consumeCorruption()) {
            messenger.warning("本地登录凭证已失效，请重新登录")
        }
    }

    // 已完成引导或绑定（含跳过绑定）的用户冷启动直接进今天页
    val startRoute = produceState(initialValue = "", producer = {
        // 进程可能刚被系统重建：先把上次打开详情页的对象按落盘快照补回内存，
        // 否则恢复出来的详情路由读到 null，只能静默弹回上一级。
        withContext(Dispatchers.IO) { DetailMemory.restoreIntoAppState() }
        value = if (
            ServiceLocator.settings.onboardingDone.first() ||
            ServiceLocator.settings.boundDone.first()
        ) Screen.Today.route else Screen.Welcome.route
        // 起始页已定，系统品牌启动页可以撤下；此前 Compose 侧始终画同款品牌页兜底。
        AppState.contentReady = true
    })

    // 应用级锁定页：洗浴进行中落唯一的会话全屏页，存在预约落洗浴页承载的预约锁定页。
    // 这两页都靠「页面在组合里」维持服务端剩余时间、倒计时与到期处理，所以任何入口
    // （通知深链、进程恢复、普通导航）在锁定时都必须回到对应锁定页，不能停在别的页面上。
    val lockedPage = showerLockedPage(activeSession != null, reservation != null)

    // 点系统通知进入时按 deepLink 落到对应页面。未完成引导时先保留、不丢弃；
    // 引导完成（起始页已是今天页，或本次会话里已离开引导流程）后，无论用户当前停在
    // 哪一页都消费一次——不再要求当前路由必须是今天页，否则从生活/教务页点通知会静默没反应。
    // 锁定期间（预约/洗浴中）不消费：链接原样留着，先统一落到锁定页，解除后再消费。
    val pendingDeepLink = AppState.deepLink
    LaunchedEffect(
        pendingDeepLink,
        resumed,
        recovered,
        currentScreen?.route,
        startRoute.value,
        activeSession,
        reservation,
    ) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        val unlocked = showerAllowsDeepLink(
            resumed, recovered, showerRepo.activeSession.value != null,
            showerRepo.reservation.value != null, lockedPage,
        )
        if (!unlocked) return@LaunchedEffect
        // 返回栈还没就绪（起始页判定中或 NavHost 尚未挂载）时不动，避免在没设图的控制器上导航。
        val screen = currentScreen ?: return@LaunchedEffect
        val onboardingDone = startRoute.value == Screen.Today.route ||
            screen.route !in OnboardingRoutes
        // 仍在引导/绑定流程里：继续暂存，等进入主界面后再消费。
        if (!onboardingDone) return@LaunchedEffect
        AppState.deepLink = null
        // 和电费页的 reload 一样，事件交给对应的返回栈项。已在作业页也能打开另一条。
        if (link.startsWith("${HomeworkTarget.Route}?")) {
            if (screen != Screen.Homework) {
                navController.navigate(Screen.Homework.route) { launchSingleTop = true }
            }
            navController.currentBackStackEntry?.savedStateHandle?.set(HomeworkTarget.StateKey, link)
            return@LaunchedEffect
        }
        val target = notificationDeepLinkTarget(link)
        when {
            // 无法识别的链接已清空，不再挂着等下一次。
            target == null -> return@LaunchedEffect
            // tab 目标走统一入口：已在目标页不重复、返回栈里有就退回、否则按去重+恢复状态导航。
            target in Screen.Tabs -> navigateToTab(navController, target)
            // 已经在目标页就不重复导航，避免同一个页面被叠两层。
            screen.route == target.route -> return@LaunchedEffect
            else -> navController.navigate(target.route) { launchSingleTop = true }
        }
    }

    // 洗浴进行中 / 预约锁定期间始终回到唯一锁定页：通知、进程恢复和普通导航一并覆盖。
    // Effect 依赖纳入 reservation 与 activeSession：锁定出现时接管当前页，解除后不再把用户拖回该页。
    LaunchedEffect(lockedPage, currentScreen?.route, startRoute.value, reservation?.deviceUuid) {
        val page = lockedPage ?: return@LaunchedEffect
        if (startRoute.value.isEmpty()) return@LaunchedEffect
        // 预约锁定页有两个承载页：洗浴页与设备详情页都自带同一套全屏预约锁定页
        // （服务端倒计时、到期处理与跨设备启动，见 ShowerDeviceScreens）。
        // 已经停在其中一页时不再改写当前页，否则在设备详情页预约会立刻被顶回洗浴页，
        // 用户正在看的详情与其自带的锁定流程一起丢失。
        val hostRoute = currentScreen?.route
        if (page == Screen.Shower && hostRoute != null && hostRoute in ReservationLockHosts &&
            (hostRoute != Screen.DeviceDetail.route || AppState.selectedDevice?.uuid == reservation?.deviceUuid)
        ) {
            return@LaunchedEffect
        }
        navigateToLocked(navController, page)
    }

    PrismNavigationScaffold(
        modifier = modifier,
        tabs = Screen.Tabs,
        current = currentScreen,
        onSelect = { tab ->
            // 预约/洗浴锁定期间忽略 tab 选择，避免从底部导航绕开全屏页。
            // 即便这里被漏过，上面的应用级守卫也会把用户带回对应锁定页。
            when {
                activeSession != null -> messenger.warning("洗浴中，请先结束")
                reservation != null -> messenger.warning("已预约，请先启动设备或取消预约")
                else -> navigateToTab(navController, tab)
            }
        },
        lifeActive = activeSession != null,
        snackbarHost = { PrismSnackbarHost(messenger) },
    ) { padding ->
        if (startRoute.value.isEmpty()) {
            // 与系统启动画面同一品牌底色与标志：判定帧即使被看到，也不是空白。
            BrandLaunchScreen()
            return@PrismNavigationScaffold
        }
        // Round 3 共享元素转场：根 SharedTransitionLayout 承接两条详情路由（成绩/通知）的边界动画，
        // 并把 Scope 经 CompositionLocal 下发给列表行与详情 Hero；路由转场规格仍完全由下方各
        // composable 的 enter/exit 决定，不改变任何既有语义。
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
        NavHost(
            navController = navController,
            startDestination = startRoute.value,
            // Navigation 2.10.2 的预测路径独立于路由的 popEnter/popExit；
            // composable(route) 没有公开预测参数，统一在宿主显式覆盖（含减少动效）。
            predictivePopEnterTransition = { _ -> PrismSpec.predictivePopEnter(motion) },
            predictivePopExitTransition = { _ -> PrismSpec.predictivePopExit(motion) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // ---------- 绑定流程 ----------
            pushRoute(Screen.Welcome.route, motion) {
                WelcomeScreen(
                    onStartBinding = { navController.navigate(Screen.LoginAcademic.route) { launchSingleTop = true } },
                    onExplore = {
                        // 「暂不绑定」也要记为已引导，否则冷启动会反复回到欢迎页。
                        scope.launch {
                            ServiceLocator.settings.setOnboardingDone()
                            navController.navigate(Screen.Today.route) {
                                launchSingleTop = true
                                popUpTo(Screen.Welcome.route) { inclusive = true }
                            }
                        }
                    },
                )
            }
            pushRoute(Screen.LoginAcademic.route, motion) {
                val credentialMode = navController.previousBackStackEntry?.destination?.route == Screen.Credentials.route
                LoginAcademicScreen(
                    onBack = {
                        navController.popBackStack()
                    },
                    onNext = {
                        if (credentialMode) {
                            finishCredentialLogin(navController)
                        } else {
                            navController.navigate(Screen.LoginHomework.route) { launchSingleTop = true }
                        }
                    },
                    showProgress = !credentialMode,
                    skipLabel = if (credentialMode) PrismCopy.Cancel else OnboardingCopy.SkipBinding,
                    // 取消/稍后绑定只退回凭证中心，不触发「回到来源页」。
                    onSkip = if (credentialMode) ({ navController.popBackStack() }) else null,
                )
            }
            // 初始化第三步：学习通（只读作业同步）。可从本页跳过，继续绑洗浴。
            pushRoute(Screen.LoginHomework.route, motion) {
                HomeworkLoginScreen(
                    onBack = { navController.popBackStack() },
                    onLoggedIn = { navController.navigate(Screen.LoginShower.route) { launchSingleTop = true } },
                    showProgress = true,
                    onSkip = { navController.navigate(Screen.LoginShower.route) { launchSingleTop = true } },
                )
            }
            pushRoute(Screen.LoginShower.route, motion) {
                val credentialMode = navController.previousBackStackEntry?.destination?.route in
                    setOf(Screen.Credentials.route, Screen.Shower.route)
                LoginShowerScreen(
                    onBack = {
                        navController.popBackStack()
                    },
                    onNext = {
                        if (credentialMode) {
                            finishCredentialLogin(navController)
                        } else {
                            navController.navigate(Screen.BindElectric.route) { launchSingleTop = true }
                        }
                    },
                    showProgress = !credentialMode,
                    skipLabel = if (credentialMode) PrismCopy.Cancel else OnboardingCopy.SkipBinding,
                    // 取消/稍后绑定只退回上一页（凭证中心或洗浴页），不触发「回到来源页」。
                    onSkip = if (credentialMode) ({ navController.popBackStack() }) else null,
                )
            }
            pushRoute(Screen.BindElectric.route, motion) {
                val credentialMode = navController.previousBackStackEntry?.destination?.route == Screen.Credentials.route
                BindElectricScreen(
                    onBack = {
                        navController.popBackStack()
                    },
                    onNext = {
                        if (credentialMode) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Screen.BindDone.route) { launchSingleTop = true }
                        }
                    },
                    showProgress = !credentialMode,
                    skipLabel = if (credentialMode) PrismCopy.Cancel else OnboardingCopy.SkipBinding,
                )
            }
            pushRoute(Screen.BindElectricAdd.route, motion) {
                fun finishBinding() {
                    // 返回真实来源（电费/用量），而不是总是重建电费页；取消和成功都重新解析主体与房间。
                    navController.previousBackStackEntry?.savedStateHandle?.set("electric_reload", System.nanoTime())
                    navController.popBackStack()
                }
                BindElectricScreen(
                    onBack = ::finishBinding,
                    onNext = ::finishBinding,
                    showProgress = false,
                )
            }
            pushRoute(Screen.BindDone.route, motion) {
                BindDoneScreen(
                    onEnter = {
                        navController.navigate(Screen.Today.route) {
                            launchSingleTop = true
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }

            // ---------- 今天（tab） ----------
            tabRoute(Screen.Today.route, motion) {
                TodayScreen(
                    onOpenTimetable = { navigateToTab(navController, Screen.Timetable) },
                    onOpenEvaluation = { navController.navigate(Screen.Evaluation.route) { launchSingleTop = true } },
                    onOpenExams = { navController.navigate(Screen.Exams.route) { launchSingleTop = true } },
                    onOpenProgress = { navController.navigate(Screen.Progress.route) { launchSingleTop = true } },
                    onOpenElectric = { navController.navigate(Screen.Electric.route) { launchSingleTop = true } },
                    onOpenShower = { navController.navigate(Screen.Shower.route) { launchSingleTop = true } },
                    onOpenLife = { navigateToTab(navController, Screen.Life) },
                    onOpenReminders = { navController.navigate(Screen.Reminders.route) { launchSingleTop = true } },
                    onOpenHomework = { navController.navigate(Screen.Homework.route) { launchSingleTop = true } },
                )
            }

            // ---------- 学习（tab） ----------
            tabRoute(Screen.Timetable.route, motion) {
                TimetableRoute(
                    onOpenTimetableSettings = { navController.navigate(Screen.TimetableSettings.route) { launchSingleTop = true } },
                    onOpenCredentials = { openCredentials(navController, Screen.Timetable.route) },
                )
            }

            // ---------- 教务（tab） ----------
            tabRoute(Screen.Academics.route, motion) {
                AcademicsScreen(
                    onOpenCredentials = { openCredentials(navController, Screen.Academics.route) },
                    onOpen = { link ->
                        when (link) {
                            "timetable" -> navigateToTab(navController, Screen.Timetable)
                            "grades" -> navController.navigate(Screen.Grades.route) { launchSingleTop = true }
                            "exams" -> navController.navigate(Screen.Exams.route) { launchSingleTop = true }
                            "select" -> navController.navigate(Screen.CourseSelect.route) { launchSingleTop = true }
                            "evaluation" -> navController.navigate(Screen.Evaluation.route) { launchSingleTop = true }
                            "record" -> navController.navigate(Screen.StudentRecord.route) { launchSingleTop = true }
                            "progress" -> navController.navigate(Screen.Progress.route) { launchSingleTop = true }
                            "calendar" -> navController.navigate(Screen.SchoolCalendar.route) { launchSingleTop = true }
                            "notices" -> navController.navigate(Screen.Notices.route) { launchSingleTop = true }
                            "homework" -> navController.navigate(Screen.Homework.route) { launchSingleTop = true }
                        }
                    },
                    onOpenNotice = { n ->
                        AppState.selectedNotice = n
                        navController.navigate(Screen.NoticeDetail.route) { launchSingleTop = true }
                    },
                    onOpenFreeClassrooms = {
                        navController.navigate(Screen.FreeClassrooms.route) { launchSingleTop = true }
                    },
                )
            }

            // ---------- 生活（tab） ----------
            tabRoute(Screen.Life.route, motion) {
                LifeScreen(
                    onOpenElectric = { navController.navigate(Screen.Electric.route) { launchSingleTop = true } },
                    onOpenShower = { navController.navigate(Screen.Shower.route) { launchSingleTop = true } },
                )
            }

            // ---------- 我的（tab） ----------
            tabRoute(Screen.Profile.route, motion) {
                ProfileScreen(
                    onOpenCredentials = { openCredentials(navController, null) },
                    onOpenReminders = { navController.navigate(Screen.Reminders.route) { launchSingleTop = true } },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) { launchSingleTop = true } },
                )
            }

            // ---------- 学习详情 ----------
            pushRoute(Screen.TimetableSettings.route, motion) {
                TimetableSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.TimetableSettings.route) },
                )
            }
            pushRoute(Screen.Grades.route, motion) {
                GradesScreen(
                    onOpenGrade = { g ->
                        AppState.selectedGrade = g
                        navController.navigate(Screen.GradeDetail.route) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.Grades.route) },
                )
            }
            pushRoute(Screen.GradeDetail.route, motion) {
                RestoredDetail(
                    selected = AppState.selectedGrade,
                    load = { DetailMemory.grade() },
                    onRestored = { AppState.selectedGrade = it },
                    onBack = { navController.popBackStack() },
                ) { g ->
                    LaunchedEffect(g) {
                        withContext(Dispatchers.IO) { DetailMemory.rememberGrade(g) }
                    }
                    GradeDetailScreen(grade = g, onBack = { navController.popBackStack() })
                }
            }
            pushRoute(Screen.Progress.route, motion) {
                AcademicProgressScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.Progress.route) },
                )
            }
            pushRoute(Screen.SchoolCalendar.route, motion) {
                SchoolCalendarScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.SchoolCalendar.route) },
                )
            }
            pushRoute(Screen.Exams.route, motion) {
                ExamsRoute(
                    onOpenExam = { e ->
                        AppState.selectedExam = e
                        navController.navigate(Screen.ExamDetail.route) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.Exams.route) },
                )
            }
            pushRoute(Screen.ExamDetail.route, motion) {
                RestoredDetail(
                    selected = AppState.selectedExam,
                    load = { DetailMemory.exam() },
                    onRestored = { AppState.selectedExam = it },
                    onBack = { navController.popBackStack() },
                ) { e ->
                    LaunchedEffect(e) {
                        withContext(Dispatchers.IO) { DetailMemory.rememberExam(e) }
                    }
                    ExamDetailScreen(exam = e, onBack = { navController.popBackStack() })
                }
            }
            pushRoute(Screen.CourseSelect.route, motion) {
                CourseSelectScreen(
                    onBack = { navController.popBackStack() },
                    onConfirm = { c ->
                        AppState.confirmCourse = c
                        navController.navigate(Screen.ConfirmSelection.route) { launchSingleTop = true }
                    },
                    onOpenCredentials = { openCredentials(navController, Screen.CourseSelect.route) },
                )
            }
            pushRoute(Screen.ConfirmSelection.route, motion) {
                // 独立页只读预览，课程参数仅存于内存；进程重建后缺参时提示过期并允许返回。
                val c = AppState.confirmCourse
                if (c == null) {
                    ExpiredDetailScreen(
                        title = "课程信息已过期",
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    ConfirmSelectionScreen(
                        course = c,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            pushRoute(Screen.Evaluation.route, motion) {
                EvaluationScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.Evaluation.route) },
                )
            }
            pushRoute(Screen.StudentRecord.route, motion) {
                StudentRecordScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.StudentRecord.route) },
                )
            }
            pushRoute(Screen.Homework.route, motion) { entry ->
                val handle = entry.savedStateHandle
                val link by handle.getStateFlow<String?>(HomeworkTarget.StateKey, null).collectAsState()
                HomeworkScreen(
                    onBack = { navController.popBackStack() },
                    onLogin = { navController.navigate(Screen.HomeworkLogin.route) { launchSingleTop = true } },
                    deepLink = link,
                    onDeepLinkConsumed = { consumed ->
                        if (handle.get<String>(HomeworkTarget.StateKey) == consumed) {
                            handle.set<String?>(HomeworkTarget.StateKey, null)
                        }
                    },
                )
            }
            pushRoute(Screen.HomeworkLogin.route, motion) {
                HomeworkLoginScreen(
                    onBack = { navController.popBackStack() },
                    onLoggedIn = { finishCredentialLogin(navController) },
                )
            }
            pushRoute(Screen.Notices.route, motion) {
                NoticesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenNotice = { n ->
                        AppState.selectedNotice = n
                        navController.navigate(Screen.NoticeDetail.route) { launchSingleTop = true }
                    },
                    onOpenCredentials = { openCredentials(navController, Screen.Notices.route) },
                )
            }
            pushRoute(Screen.NoticeDetail.route, motion) {
                RestoredDetail(
                    selected = AppState.selectedNotice,
                    load = { DetailMemory.notice() },
                    onRestored = { AppState.selectedNotice = it },
                    onBack = { navController.popBackStack() },
                ) { n ->
                    LaunchedEffect(n) {
                        withContext(Dispatchers.IO) { DetailMemory.rememberNotice(n) }
                    }
                    NoticeDetailScreen(
                        notice = n,
                        onBack = { navController.popBackStack() },
                        onOpenExams = { navController.navigate(Screen.Exams.route) { launchSingleTop = true } },
                    )
                }
            }

            // ---------- 生活详情 ----------
            pushRoute(Screen.Shower.route, motion) {
                ShowerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenWallet = { navController.navigate(Screen.Wallet.route) { launchSingleTop = true } },
                    onOpenBind = { navController.navigate(Screen.LoginShower.route) { launchSingleTop = true } },
                    onOpenDevice = { d, area ->
                        AppState.selectedDevice = d
                        AppState.selectedAreaName = area?.name ?: ""
                        navController.navigate(Screen.DeviceDetail.route) { launchSingleTop = true }
                    },
                    onOpenSession = { navController.navigate(Screen.ShowerSession.route) { launchSingleTop = true } },
                )
            }
            pushRoute(Screen.DeviceDetail.route, motion) {
                RestoredDetail(
                    selected = AppState.selectedDevice?.let {
                        DetailMemory.DeviceSelection(it, AppState.selectedAreaName)
                    },
                    load = { DetailMemory.device() },
                    onRestored = {
                        AppState.selectedDevice = it.device
                        AppState.selectedAreaName = it.areaName
                    },
                    onBack = { navController.popBackStack() },
                ) { selection ->
                    LaunchedEffect(selection) {
                        withContext(Dispatchers.IO) {
                            DetailMemory.rememberDevice(selection.device, selection.areaName)
                        }
                    }
                    DeviceDetailScreen(
                        device = selection.device,
                        areaName = selection.areaName,
                        onBack = { navController.popBackStack() },
                        onOpenSession = { navController.navigate(Screen.ShowerSession.route) { launchSingleTop = true } },
                    )
                }
            }
            pushRoute(Screen.ShowerSession.route, motion) { entry ->
                val session = activeSession
                // 清会话与成功回调可能先后到达；转场中的旧 entry 也仍会重组。
                // 导航只能在副作用中执行，且只能退出当前这一个会话 entry。
                LaunchedEffect(session == null, entry.id) {
                    if (session == null) finishShowerSession(navController, entry.id)
                }
                if (session == null) {
                    BrandLaunchScreen()
                } else {
                    ShowerSessionScreen(
                        session = session,
                        onBack = { finishShowerSession(navController, entry.id) },
                    )
                }
            }
            fun openShowerOrder(order: ShowerOrder) {
                if (order.orderItemId.isBlank() || order.orderSn.isBlank()) {
                    messenger.info("这条消费记录缺少订单标识，暂时无法查看详情")
                    return
                }
                navController.navigate(Screen.ShowerOrderDetail.route) { launchSingleTop = true }
                // 只把查询标识交给详情页的返回栈项，进程恢复后重新查询。
                navController.currentBackStackEntry?.savedStateHandle?.apply {
                    set("order_item_id", order.orderItemId)
                    set("order_sn", order.orderSn)
                }
            }
            pushRoute(Screen.Wallet.route, motion) {
                WalletScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBalanceLog = { navController.navigate(Screen.ShowerBalanceLog.route) { launchSingleTop = true } },
                    onOpenAllOrders = { navController.navigate(Screen.ShowerOrders.route) { launchSingleTop = true } },
                    onOpenOrder = ::openShowerOrder,
                )
            }
            pushRoute(Screen.ShowerBalanceLog.route, motion) {
                ShowerBalanceLogScreen(onBack = { navController.popBackStack() })
            }
            pushRoute(Screen.ShowerOrders.route, motion) {
                ShowerOrdersScreen(
                    onBack = { navController.popBackStack() },
                    onOpenOrder = ::openShowerOrder,
                )
            }
            pushRoute(Screen.ShowerOrderDetail.route, motion) { entry ->
                val itemId = entry.savedStateHandle.get<String>("order_item_id")
                val orderSn = entry.savedStateHandle.get<String>("order_sn")
                if (itemId.isNullOrBlank() || orderSn.isNullOrBlank()) {
                    ExpiredDetailScreen(onBack = { navController.popBackStack() })
                } else {
                    ShowerOrderDetailScreen(
                        orderItemId = itemId,
                        orderSn = orderSn,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            pushRoute(Screen.Electric.route, motion) { entry ->
                val reload by entry.savedStateHandle.getStateFlow("electric_reload", 0L).collectAsState()
                ElectricScreen(
                    onBack = { navController.popBackStack() },
                    onOpenUsage = { navController.navigate(Screen.UsageDetail.route) { launchSingleTop = true } },
                    onOpenBind = { navController.navigate(Screen.BindElectricAdd.route) { launchSingleTop = true } },
                    refreshKey = reload,
                )
            }
            pushRoute(Screen.UsageDetail.route, motion) { entry ->
                val reload by entry.savedStateHandle.getStateFlow("electric_reload", 0L).collectAsState()
                UsageDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBind = { navController.navigate(Screen.BindElectricAdd.route) { launchSingleTop = true } },
                    refreshKey = reload,
                )
            }
            pushRoute(Screen.FreeClassrooms.route, motion) {
                FreeClassroomsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCredentials = { openCredentials(navController, Screen.FreeClassrooms.route) },
                )
            }

            // ---------- 我的详情 ----------
            pushRoute(Screen.Credentials.route, motion) {
                CredentialsCenterScreen(
                    onBack = { navController.popBackStack() },
                    onLogoutAll = {
                        navController.navigate(Screen.Welcome.route) {
                            launchSingleTop = true
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onLoginAcademic = {
                        navController.navigate(Screen.LoginAcademic.route) { launchSingleTop = true }
                    },
                    onLoginShower = {
                        navController.navigate(Screen.LoginShower.route) { launchSingleTop = true }
                    },
                    onLoginElectric = {
                        navController.navigate(Screen.BindElectric.route) { launchSingleTop = true }
                    },
                    onLoginXxt = {
                        navController.navigate(Screen.HomeworkLogin.route) { launchSingleTop = true }
                    },
                )
            }
            pushRoute(Screen.Reminders.route, motion) {
                RemindersCenterScreen(onBack = { navController.popBackStack() })
            }
            pushRoute(Screen.Settings.route, motion) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenTimetableSettings = { navController.navigate(Screen.TimetableSettings.route) { launchSingleTop = true } },
                    onOpenReminders = { navController.navigate(Screen.Reminders.route) { launchSingleTop = true } },
                    onOpenPrivacy = { navController.navigate(Screen.Privacy.route) { launchSingleTop = true } },
                    onOpenAbout = { navController.navigate(Screen.About.route) { launchSingleTop = true } },
                    onOpenHelp = { navController.navigate(Screen.Help.route) { launchSingleTop = true } },
                )
            }
            pushRoute(Screen.Privacy.route, motion) {
                PrivacyScreen(
                    onBack = { navController.popBackStack() },
                    onWipeAll = {
                        navController.navigate(Screen.Welcome.route) {
                            launchSingleTop = true
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    requestBiometric = { MainActivityHolder.requestBiometric() },
                )
            }
            pushRoute(Screen.About.route, motion) {
                AboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLicenses = { navController.navigate(Screen.Licenses.route) { launchSingleTop = true } },
                )
            }
            pushRoute(Screen.Licenses.route, motion) {
                LicensesScreen(onBack = { navController.popBackStack() })
            }
            pushRoute(Screen.Help.route, motion) {
                HelpScreen(onBack = { navController.popBackStack() })
            }
        }
            }
        }
    }
}

/**
 * 详情页路由的恢复态：内存里有对象就直接渲染（正常路径不变）；
 * 内存里没有（进程刚被系统重建）先按落盘快照恢复，恢复不到则显示
 * 「内容已过期」而不是静默 popBackStack。
 */
private sealed interface DetailValue<out T> {
    data object Loading : DetailValue<Nothing>
    data class Ready<T>(val value: T) : DetailValue<T>
    data object Expired : DetailValue<Nothing>
}

@Composable
private fun <T : Any> RestoredDetail(
    selected: T?,
    load: suspend () -> T?,
    onRestored: (T) -> Unit,
    onBack: () -> Unit,
    content: @Composable (T) -> Unit,
) {
    if (selected != null) {
        content(selected)
        return
    }
    val restored by produceState<DetailValue<T>>(initialValue = DetailValue.Loading) {
        val loaded = withContext(Dispatchers.IO) { runCatching { load() }.getOrNull() }
        value = if (loaded == null) {
            DetailValue.Expired
        } else {
            onRestored(loaded)
            DetailValue.Ready(loaded)
        }
    }
    when (val state = restored) {
        // 快照恢复也明确展示加载态，慢设备上不留空白；骨架自带不确定进度语义。
        DetailValue.Loading -> com.union.campus.ui.prism.PrismSkeletonList(
            modifier = Modifier.fillMaxSize()
                .padding(start = PrismSpace.Page, top = 12.dp, end = PrismSpace.Page),
            showMetricRow = false,
        )
        DetailValue.Expired -> ExpiredDetailScreen(onBack = onBack)
        is DetailValue.Ready -> content(state.value)
    }
}

/**
 * 品牌启动页的 Compose 副本：系统启动画面（Theme.UnionCampus.Splash）撤下的那一帧，
 * 若起始页仍在判定，这里保持完全相同的底色与 288dp 标志，避免闪出空白。
 */
@Composable
private fun BrandLaunchScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.splash_background))
            // 品牌启动兜底帧：给等价加载语义，读屏不会把它当成无内容空白。
            .semantics { contentDescription = "郑财校园，正在加载" },
        contentAlignment = Alignment.Center,
    ) {
        // Android 12 无图标背景的启动图标规格：整图 288dp，内容占内圈 2/3
        Image(
            painter = painterResource(R.drawable.ic_splash_logo),
            contentDescription = null,
            modifier = Modifier.size(288.dp),
        )
    }
}

/** 标签页路由：fade-through + 0.98→1 微缩放。 */
private fun NavGraphBuilder.tabRoute(
    route: String,
    motion: PrismMotionConfig,
    content: @Composable () -> Unit,
) {
    // 当前路由的目标 Screen 标题注入 CompositionLocal：页面脚手架可默认取用，
    // 显式传参仍优先；复用同一 Composable 的不同路由（BindElectric / BindElectricAdd）各取其名。
    val screenTitle = Screen.fromRoute(route)?.title.orEmpty()
    // 保留既有 NavHost 硬兜底：关闭时用 None 明确禁用（null 会继承宿主默认转场），
    // 不用含起始偏移/缩放的 snap 转场替代，未实测闪帧前不改变既有直切语义。
    composable(
        route = route,
        enterTransition = { if (motion.enabled) PrismSpec.tabEnter(motion) else EnterTransition.None },
        exitTransition = { if (motion.enabled) PrismSpec.tabExit(motion) else ExitTransition.None },
        popEnterTransition = { if (motion.enabled) PrismSpec.tabEnter(motion) else EnterTransition.None },
        popExitTransition = { if (motion.enabled) PrismSpec.tabExit(motion) else ExitTransition.None },
    ) {
        CompositionLocalProvider(
            LocalScreenTitle provides screenTitle,
            LocalPrismBottomInset provides LocalPrismTabBottomInset.current,
            // 共享元素需要当前路由的 AnimatedVisibilityScope（导航的 AnimatedContentScope）：
            // 入口/出口两端各取自己的 scope，才能把列表行与详情 Hero 的边界接起来。
            LocalSharedVisibilityScope provides this,
        ) { content() }
    }
}

/** 详情/二级路由：统一使用 24dp push/pop，避免依赖 NavHost 默认转场。 */
private fun NavGraphBuilder.pushRoute(
    route: String,
    motion: PrismMotionConfig,
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    // 当前路由的目标 Screen 标题注入 CompositionLocal：页面脚手架可默认取用，
    // 显式传参仍优先；复用同一 Composable 的不同路由（BindElectric / BindElectricAdd）各取其名。
    val screenTitle = Screen.fromRoute(route)?.title.orEmpty()
    // 与 tabRoute 同一硬兜底：关动画明确返回 None，不回落 NavHost 默认转场。
    composable(
        route = route,
        enterTransition = { if (motion.enabled) PrismSpec.pushEnter(motion) else EnterTransition.None },
        exitTransition = { if (motion.enabled) PrismSpec.pushExit(motion) else ExitTransition.None },
        popEnterTransition = { if (motion.enabled) PrismSpec.popEnter(motion) else EnterTransition.None },
        popExitTransition = { if (motion.enabled) PrismSpec.popExit(motion) else ExitTransition.None },
    ) { entry ->
        CompositionLocalProvider(
            LocalScreenTitle provides screenTitle,
            // 与 tabRoute 同一作用域注入：详情页 Hero 取当前路由的 AnimatedVisibilityScope。
            LocalSharedVisibilityScope provides this,
        ) { content(entry) }
    }
}

/**
 * 引导/绑定流程内的路由：通知深链在这些页上继续暂存，
 * 等用户进入主界面（今天页或任一业务页）后再消费。
 */
private val OnboardingRoutes = setOf(
    Screen.Welcome.route,
    Screen.LoginAcademic.route,
    Screen.LoginHomework.route,
    Screen.LoginShower.route,
    Screen.BindElectric.route,
    Screen.BindElectricAdd.route,
    Screen.BindDone.route,
)

/**
 * 自带全屏预约锁定页的路由：洗浴页与设备详情页。
 *
 * 两页都渲染 ShowerReservationScreen，各自靠「页面在组合里」维持倒计时与到期处理；
 * 锁定期间已经停在其中一页时，不必（也不应该）再导航到另一个承载页。
 */
private val ReservationLockHosts = setOf(
    Screen.Shower.route,
    Screen.DeviceDetail.route,
)

/**
 * 锁定页导航：已在目标页不动；返回栈里已有该页就退回它（把被详情/深链顶掉的锁定页
 * 重新接上），否则新起一页。这样同一锁定页不会被叠成两层，也不依赖调用方的当前路由。
 */
private fun navigateToLocked(navController: NavHostController, target: Screen) {
    if (navController.currentDestination?.route == target.route) return
    if (navController.popBackStack(target.route, inclusive = false)) return
    navController.navigate(target.route) { launchSingleTop = true }
}

private fun navigateToTab(navController: NavHostController, tab: Screen) {
    if (navController.currentDestination?.route == tab.route) return
    // 如果目标 tab 已在返回栈里，直接回到它，避免从详情/生活入口进入后
    // 直接 navigate 造成的重复实例或无法回到原 tab。
    if (navController.popBackStack(tab.route, inclusive = false)) return
    navController.navigate(tab.route) {
        popUpTo(Screen.Today.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * 从业务页「去登录」进入凭证中心：先记录来源路由（[returnRoute]），
 * 登录成功后由 [finishCredentialLogin] 据此回到原页。
 * 从「我的」进入凭证中心时传 null，登录后仍留在凭证中心。
 */
private fun openCredentials(navController: NavHostController, returnRoute: String?) {
    AppState.authReturnRoute = returnRoute
    navController.navigate(Screen.Credentials.route) { launchSingleTop = true }
}

/**
 * 登录/重新登录成功后的返回：若经凭证中心发起且记录了仍在返回栈里的来源页，
 * 直接回到来源页；否则退回凭证中心（与原先只 popBackStack 一致）。
 *
 * 非凭证中心发起（如作业页直接登录、洗浴页重新登录）时，上一步不是凭证中心，
 * 仍按原行为 popBackStack 回到进入登录页的那一页。
 */
private fun finishCredentialLogin(navController: NavHostController) {
    val cameFromCredentials =
        navController.previousBackStackEntry?.destination?.route == Screen.Credentials.route
    val target = AppState.authReturnRoute
    AppState.authReturnRoute = null
    if (cameFromCredentials && target != null &&
        navController.popBackStack(target, inclusive = false)
    ) {
        return
    }
    navController.popBackStack()
}
