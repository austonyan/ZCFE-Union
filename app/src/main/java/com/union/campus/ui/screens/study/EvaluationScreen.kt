package com.union.campus.ui.screens.study

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ClipboardCheck
import com.composables.icons.lucide.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.EVALUATION_UNSUPPORTED_QUESTION_MESSAGE
import com.union.campus.data.repo.decodeEvaluationMultiAnswer
import com.union.campus.data.repo.EvaluationSubmissionRejected
import com.union.campus.data.repo.encodeEvaluationMultiAnswer
import com.union.campus.data.repo.validateEvaluationAnswers
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.EvaluationCategory
import com.union.campus.domain.EvaluationForm
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.EvaluationQuestion
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.MetaChip
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.prismEdge
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private const val SUBMISSION_NOTICE = "提交后通常无法修改，提交前核对全部答案。"
private const val SUBMISSION_UNCERTAIN_FOLLOW_UP = "刷新教学评价列表核对，避免重复提交。"
private const val SUBMISSION_UNCERTAIN = "提交结果未确认。$SUBMISSION_UNCERTAIN_FOLLOW_UP"

@Composable
fun EvaluationScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
    isBound: () -> Boolean = { ServiceLocator.jwRepository.isBound() },
    loadCourses: suspend () -> List<EvaluationItem> = { ServiceLocator.jwRepository.pendingEvaluations() },
    loadForm: suspend (EvaluationItem) -> EvaluationForm = { ServiceLocator.jwRepository.evaluationQuestions(it) },
    submit: suspend (EvaluationItem, EvaluationForm, Map<String, String>) -> Unit = { item, form, answers ->
        ServiceLocator.jwRepository.submitEvaluation(item, form, answers)
    },
    accountIdentity: () -> String = { ServiceLocator.credentials.load().jwStudentNo },
) {
    val scope = rememberCoroutineScope()
    val messenger = LocalPrismMessenger.current
    val context = LocalContext.current.applicationContext
    val pendingGuard = remember(context) { EvaluationPendingGuard(EvaluationFileJournal(context)) }
    var accountKey by remember { mutableStateOf("") }
    var pendingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedRecoveryKey by rememberSaveable { mutableStateOf("") }
    var resumedBefore by remember { mutableStateOf(false) }
    var courses by remember { mutableStateOf<List<EvaluationItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    // C24：单独的请求守卫，避免初始 loading=true 挡住首次加载、又保证加载期间不重复触发。
    var requestingCourses by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }
    var listNeedsLogin by remember { mutableStateOf(false) }
    var currentCourse by remember { mutableStateOf<EvaluationItem?>(null) }
    var form by remember { mutableStateOf<EvaluationForm?>(null) }
    var formReloadNonce by remember { mutableIntStateOf(0) }
    var formLoading by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var formNeedsLogin by remember { mutableStateOf(false) }
    var answerDrafts by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
    var confirmSubmit by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submissionUncertain by remember { mutableStateOf(false) }
    var submitResult by remember { mutableStateOf<String?>(null) }

    fun discardVisibleAccountState() {
        accountKey = ""
        courses = emptyList()
        currentCourse = null
        form = null
        selectedRecoveryKey = ""
        confirmSubmit = false
        submitResult = null
        submissionUncertain = false
        pendingKeys = emptySet()
        listError = "账号已变化，请刷新教学评价列表"
        listNeedsLogin = false
    }

    fun refreshCourses() {
        // C24：加载期间禁用重复触发，避免并发请求互相覆盖。
        if (requestingCourses || submitting) return
        requestingCourses = true
        loading = true
        listError = null
        listNeedsLogin = false
        scope.launch {
            try {
                val identity = withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) }
                if (identity != accountKey) {
                    accountKey = identity
                    courses = emptyList()
                    currentCourse = null
                    form = null
                    confirmSubmit = false
                }
                pendingKeys = withContext(Dispatchers.IO) { pendingGuard.pendingKeys() }
                if (!isBound() || identity.isBlank()) {
                    courses = emptyList()
                    listNeedsLogin = true
                    listError = "登录教务后查看教学评价"
                } else {
                    val loadedCourses = loadCourses()
                    // An account change while reading must never restore another account's form/draft.
                    if (withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) } != identity) {
                        discardVisibleAccountState()
                        return@launch
                    }
                    pendingKeys = withContext(Dispatchers.IO) { pendingGuard.reconcile(identity, loadedCourses) }
                    courses = loadedCourses
                    currentCourse = loadedCourses.firstOrNull {
                        evaluationRecoveryKey(identity, it) == selectedRecoveryKey
                    }
                    submissionUncertain = currentCourse?.let {
                        evaluationRecoveryKey(identity, it) in pendingKeys
                    } == true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: EvaluationJournalUnavailable) {
                listError = EVALUATION_JOURNAL_RECOVERY_MESSAGE
            } catch (e: AppError.AuthExpired) {
                listError = e.userMessage
                listNeedsLogin = true
            } catch (e: AppError) {
                listError = e.userMessage
            } catch (e: Exception) {
                listError = "教学评价列表加载失败：${e.userFacingMessage()}"
            } finally {
                loading = false
                requestingCourses = false
            }
        }
    }

    LaunchedEffect(Unit) { refreshCourses() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (resumedBefore) refreshCourses()
        resumedBefore = true
    }

    LaunchedEffect(currentCourse?.courseKey, formReloadNonce) {
        val item = currentCourse ?: run {
            form = null
            formError = null
            formNeedsLogin = false
            formLoading = false
            return@LaunchedEffect
        }
        form = null
        formError = null
        formNeedsLogin = false
        formLoading = true
        try {
            form = loadForm(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError.AuthExpired) {
            formError = e.userMessage
            formNeedsLogin = true
        } catch (e: AppError) {
            formError = e.userMessage
        } catch (e: Exception) {
            formError = "问卷加载失败：${e.userFacingMessage()}"
        } finally {
            formLoading = false
        }
    }

    if (confirmSubmit) {
        val item = currentCourse
        PrismAlertDialog(
            title = "提交前确认",
            body = "提交「${item?.courseName.orEmpty()}」的评价？提交后通常无法修改。",
            confirmText = "提交评价",
            onConfirm = {
                confirmSubmit = false
                val currentForm = form
                val course = currentCourse
                if (currentForm != null && course != null && course.isPending && currentForm.statusCode == "0" &&
                    !loading && listError == null && !submitting && !submissionUncertain
                ) {
                    submitting = true
                    val submittingAccount = accountKey
                    val recoveryKey = evaluationRecoveryKey(submittingAccount, course)
                    val submittedAnswers = answerDraftsFor(submittingAccount, course, currentForm, answerDrafts)
                    scope.launch {
                        var requestStarted = false
                        try {
                            if (withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) } != submittingAccount) {
                                discardVisibleAccountState()
                                return@launch
                            }
                            // Persist before the one-shot request; cancellation leaves a recoverable marker.
                            withContext(Dispatchers.IO) { pendingGuard.begin(submittingAccount, course) }
                            pendingKeys = pendingKeys + recoveryKey
                            if (withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) } != submittingAccount) {
                                discardVisibleAccountState()
                                return@launch
                            }
                            pendingGuard.ensureCurrent()
                            requestStarted = true
                            submit(
                                course,
                                currentForm,
                                submittedAnswers,
                            )
                            // Keep the marker until an authoritative list confirms completion. A delayed
                            // still-pending list after an accepted write must not reopen submission.
                            pendingGuard.ensureCurrent()
                            if (withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) } != submittingAccount) {
                                discardVisibleAccountState()
                                return@launch
                            }
                            answerDrafts = answerDrafts.filterKeys { !it.startsWith("$recoveryKey\u001e") }
                            courses = courses.map { if (it == course) it.copy(courseStatusCode = "1") else it }
                            currentCourse = null
                            selectedRecoveryKey = ""
                            submissionUncertain = false
                            try {
                                val refreshedCourses = loadCourses()
                                if (withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) } != submittingAccount) {
                                    discardVisibleAccountState()
                                    return@launch
                                }
                                pendingKeys = withContext(Dispatchers.IO) {
                                    pendingGuard.reconcile(submittingAccount, refreshedCourses)
                                }
                                courses = refreshedCourses
                                messenger.success("评价已提交")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                messenger.warning("评价已提交，列表更新失败。重新打开教学评价列表核对状态。")
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: AppError.Network) {
                            submissionUncertain = true
                            submitResult = SUBMISSION_UNCERTAIN
                        } catch (e: EvaluationSubmissionRejected) {
                            try {
                                withContext(Dispatchers.IO) { pendingGuard.reject(submittingAccount, course) }
                                pendingKeys = pendingKeys - recoveryKey
                                messenger.error(ensureSentencePeriod(e.message ?: "教务未接受本次评价"))
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                submissionUncertain = true
                                submitResult = "教务未接受本次评价，但本地待核实记录未能更新。请先核实提交结果。"
                            }
                        } catch (e: AppError.Validation) {
                            submissionUncertain = requestStarted
                            submitResult = if (requestStarted) SUBMISSION_UNCERTAIN else e.userMessage
                        } catch (e: AppError) {
                            submissionUncertain = true
                            submitResult = "提交结果未确认（${e.userMessage}）。$SUBMISSION_UNCERTAIN_FOLLOW_UP"
                        } catch (e: Exception) {
                            submissionUncertain = requestStarted || recoveryKey in pendingKeys
                            submitResult = if (submissionUncertain) SUBMISSION_UNCERTAIN else "未发送评价，请重新加载后重试。"
                        } finally {
                            submitting = false
                            if (currentCoroutineContext().isActive) {
                                val activeAccount = try {
                                    withContext(Dispatchers.IO) { evaluationAccountKey(accountIdentity()) }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    null
                                }
                                if (activeAccount != null && activeAccount != submittingAccount) {
                                    discardVisibleAccountState()
                                } else if (activeAccount == null) {
                                    listError = "暂时无法核实账号，请刷新教学评价列表"
                                }
                            }
                        }
                    }
                }
            },
            onDismiss = { confirmSubmit = false },
        )
    }

    submitResult?.let { message ->
        PrismAlertDialog(
            title = if (submissionUncertain) "提交结果未确认" else "教学评价结果",
            body = message,
            confirmText = "关闭",
            dismissText = null,
            onConfirm = { submitResult = null },
            onDismiss = { submitResult = null },
        )
    }

    fun goBack() {
        if (submitting) return
        if (currentCourse == null) onBack() else {
            currentCourse = null
            selectedRecoveryKey = ""
            if (submissionUncertain) refreshCourses()
        }
    }
    BackHandler(enabled = currentCourse != null || submitting) { goBack() }

    // 页底粘性提交条：问卷可编辑时固定露出，校验提示与提交确认都从这一处走。
    val draftItem = currentCourse
    val draftForm = form
    val draftEditable = draftItem != null && draftForm != null &&
        accountKey.isNotBlank() && !loading && listError == null &&
        draftItem.isPending && draftForm.statusCode == "0"
    val draftAnswers = if (draftItem != null && draftForm != null) {
        answerDraftsFor(accountKey, draftItem, draftForm, answerDrafts)
    } else {
        emptyMap()
    }
    val draftValidation = draftForm?.let { validateEvaluationAnswers(it, draftAnswers) }
    val showSubmitBar = draftEditable &&
        draftForm.formats.isNotEmpty() &&
        !submissionUncertain
    val motion = rememberPrismMotion()
    val listState: UiState<List<EvaluationItem>> = when {
        loading && courses.isEmpty() -> UiState.Loading
        listError != null && courses.isEmpty() -> UiState.Failed(
            message = listError ?: "教学评价列表加载失败",
            isAuth = listNeedsLogin,
        )
        courses.isEmpty() -> UiState.Empty()
        else -> UiState.Ready(courses)
    }
    val formState = when {
        formLoading -> EvaluationFormScreenState.Loading
        formError != null -> EvaluationFormScreenState.Failed(formError ?: "问卷加载失败")
        form == null || form?.formats.isNullOrEmpty() -> EvaluationFormScreenState.Empty
        else -> EvaluationFormScreenState.Ready(form!!)
    }

    UnionScreenScaffold(
        onBack = ::goBack,
        modifier = modifier,
        actions = {
            // A23/C24：顶栏常驻刷新入口，加载期间禁用重复触发。
            PrismRefreshButton(
                refreshing = loading,
                contentDescription = "刷新教学评价列表",
                enabled = !loading && !submitting,
                onClick = ::refreshCourses,
            )
        },
    ) { padding ->
        // 在滚动区和提交条分配高度前统一避让；imePadding 只补足导航栏未消费的部分。
        val insets = if (currentCourse != null) Modifier.navigationBarsPadding().imePadding() else Modifier
        EvaluationViewport(Modifier.fillMaxSize().padding(padding).then(insets)) { compact ->
            AnimatedContent(
                    targetState = currentCourse,
                    contentKey = { it?.courseKey ?: "evaluation-list" },
                    transitionSpec = { PrismSpec.fadeContentTransform(motion) },
                    label = "evaluation-list-form",
                    modifier = Modifier.fillMaxWidth().weight(1f),
            ) { item ->
                    // 列表态才允许下拉刷新；问卷表单态必须禁用（下拉不得触发列表刷新）。
                    val scrollContent: @Composable () -> Unit = {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(key(item?.courseKey) { rememberScrollState() })
                            .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
                        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
                    ) {
                        if (item == null) {
                            StateContent(
                                state = listState,
                                emptyIcon = Lucide.Star,
                                emptyTitle = "暂无教学评价课程",
                                emptyAction = {
                                    PrismButton(
                                        onClick = ::refreshCourses,
                                        enabled = !loading,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("重试") }
                                },
                                authAction = if (listNeedsLogin) {
                                    { GoLoginButton(onClick = onOpenCredentials) }
                                } else null,
                                retryText = "重试",
                                onRetry = ::refreshCourses,
                                loadingContent = { EvaluationListSkeleton() },
                            ) { displayedCourses ->
                                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                                    // A23/C24：失败保留已有列表，仅无内容时才整页报错。
                                    listError?.let { message ->
                                        UiFailureBanner(
                                            failure = UiFailure(message, isAuth = listNeedsLogin),
                                            onRetry = ::refreshCourses,
                                            onLogin = onOpenCredentials,
                                        )
                                    }
                                    Text(
                                        "待评 ${displayedCourses.count { it.isPending }} 门 · 共 ${displayedCourses.size} 门",
                                        style = subheadlineStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    displayedCourses.groupBy { it.roundKey }.values.forEach { roundCourses ->
                                        val round = roundCourses.first()
                                        val heading = listOf(round.semesterName, round.roundName)
                                            .filter(String::isNotBlank).joinToString(" · ").ifBlank { "教学评价" }
                                        PrismSection(title = heading) {
                                            if (round.startsAt.isNotBlank() || round.endsAt.isNotBlank()) {
                                                Text(
                                                    listOf(round.startsAt, round.endsAt)
                                                        .filter(String::isNotBlank)
                                                        .joinToString("–") { TimeText.normalize(it) },
                                                    style = subheadlineStyle(),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            PrismGroupedList {
                                                roundCourses.sortedBy { it.courseStatusCode }.forEach { course ->
                                                    val pending = evaluationRecoveryKey(accountKey, course) in pendingKeys
                                                    val status = if (pending) "待核实" else if (course.isPending) "评价" else "查看"
                                                    val subtitle = listOf(
                                                        course.teacher,
                                                        course.credits.takeIf(String::isNotBlank)?.let { "$it 学分" },
                                                        course.evaluationType,
                                                    ).filterNotNull().filter(String::isNotBlank).joinToString(" · ")
                                                    PrismRow(
                                                        title = course.courseName,
                                                        subtitle = subtitle,
                                                        leading = { IconBadge(Lucide.ClipboardCheck) },
                                                        trailing = { Text(status, style = subheadlineStyle(), color = MaterialTheme.colorScheme.primary) },
                                                        onClick = {
                                                            form = null
                                                            formError = null
                                                            formLoading = true
                                                            selectedRecoveryKey = evaluationRecoveryKey(accountKey, course)
                                                            submissionUncertain = pending
                                                            currentCourse = course
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            PrismCard(modifier = Modifier.fillMaxWidth()) {
                                Text(item.courseName, style = pageTitleStyle(), modifier = Modifier.semantics { heading() })
                                val metadata = listOfNotNull(
                                    item.credits.takeIf(String::isNotBlank)?.let { "$it 学分" },
                                    item.evaluationType.takeIf(String::isNotBlank),
                                    item.teacher.takeIf(String::isNotBlank),
                                ).joinToString(" · ")
                                if (metadata.isNotBlank()) Text(metadata, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    listOf(item.semesterName, item.roundName).filter(String::isNotBlank).joinToString(" · "),
                                    style = footnoteStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.startsAt.isNotBlank() || item.endsAt.isNotBlank()) {
                                    Text(
                                        listOf(item.startsAt, item.endsAt)
                                            .filter(String::isNotBlank)
                                            .joinToString("–") { TimeText.normalize(it) },
                                        style = footnoteStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            listError?.let { message ->
                                UiFailureBanner(
                                    failure = UiFailure(message, isAuth = listNeedsLogin),
                                    onRetry = ::refreshCourses,
                                    onLogin = onOpenCredentials,
                                )
                            }

                            AnimatedContent(
                                targetState = formState,
                                contentKey = { it::class },
                                transitionSpec = { PrismSpec.fadeContentTransform(motion) },
                                label = "evaluation-form-state",
                            ) { state ->
                                when (state) {
                                    // 问卷区是页内子区域：用贴合题卡的内嵌骨架，不铺整页骨架。
                                    EvaluationFormScreenState.Loading -> EvaluationFormSkeleton()
                                    is EvaluationFormScreenState.Failed -> PrismErrorState(
                                        message = state.message,
                                        retryText = "重试",
                                        onRetry = { formReloadNonce++ },
                                        action = if (formNeedsLogin) {
                                            { GoLoginButton(onClick = onOpenCredentials) }
                                        } else {
                                            null
                                        },
                                    )
                                    EvaluationFormScreenState.Empty ->
                                        NullStatus(
                                            Lucide.Star,
                                            "暂未获取到教学评价题目",
                                            subtitle = "返回教学评价列表后重新打开问卷",
                                        )
                                    is EvaluationFormScreenState.Ready -> {
                                        val currentForm = state.form
                                        val answers = draftAnswers
                                        val editable = draftEditable
                                        currentForm.formats.forEach { format ->
                                            if (format.title.isNotBlank()) SectionHeader(format.title)
                                            format.categories.forEach { category ->
                                                EvaluationCategoryEditor(
                                                    category = category,
                                                    answers = answers,
                                                    compact = compact,
                                                    enabled = editable && !submitting && !submissionUncertain,
                                                    onAnswerChange = { question, answer ->
                                                        answerDrafts = answerDrafts + (answerKey(accountKey, item, question) to answer)
                                                    },
                                                )
                                            }
                                        }
                                        if (!editable && !submissionUncertain) {
                                            Text("当前不可修改评价。", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        } else if (submissionUncertain) {
                                            Text(
                                                "上次提交结果未确认，先刷新教学评价列表核对，不要重复提交。",
                                                style = footnoteStyle(),
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                            PrismButton(
                                                onClick = {
                                                    currentCourse = null
                                                    selectedRecoveryKey = ""
                                                    refreshCourses()
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("核实提交结果") }
                                            Text(SUBMISSION_NOTICE, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            // 高度不足时提示随问卷滚动，避免挤掉输入区；提交操作仍固定。
                            if (compact && showSubmitBar) EvaluationSubmitHint(draftValidation)
                        }
                    }
                    }
                    if (item == null) {
                        PrismRefreshContainer(
                            feedbackMode = RefreshFeedbackMode.Toolbar,
                            refreshing = loading,
                            onRefresh = ::refreshCourses,
                        ) {
                            scrollContent()
                        }
                    } else {
                        scrollContent()
                    }
            }
            AnimatedVisibility(
                visible = showSubmitBar,
                enter = fadeIn(motion.fastEffects()) +
                    expandVertically(motion.defaultSpatial()),
                exit = fadeOut(motion.fastEffects()) +
                    shrinkVertically(motion.defaultSpatial()),
            ) {
                EvaluationSubmitBar(
                    validation = draftValidation,
                    submitting = submitting,
                    compact = compact,
                    onConfirm = { confirmSubmit = true },
                )
            }
        }
    }
}

@Composable
private fun EvaluationViewport(
    modifier: Modifier,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit,
) {
    BoxWithConstraints(modifier) {
        // 以扣除顶栏、导航栏和键盘后的可用高度为准，窗口恢复时自动回到常规布局。
        val compact = maxHeight < 300.dp
        Column(Modifier.fillMaxSize()) { content(compact) }
    }
}

private sealed interface EvaluationFormScreenState {
    data object Loading : EvaluationFormScreenState
    data object Empty : EvaluationFormScreenState
    data class Failed(val message: String) : EvaluationFormScreenState
    data class Ready(val form: EvaluationForm) : EvaluationFormScreenState
}

/**
 * 待评课程列表骨架：贴合 [EvaluationScreen] 列表态的 Ready 排版。
 *
 * 顶部「待评 N 门 · 共 M 门」摘要 → 两轮评价（轮次分组头 + 两行课程）。
 * 课程行左侧为评价图标，右侧显示「评价 / 查看」状态；横向边距由外层提供。
 */
@Composable
private fun EvaluationListSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        SkeletonTextLines(lines = 1)

        repeat(2) {
            // 学期/轮次分组头。
            SkeletonTextLines(lines = 1)
            repeat(2) {
                SkeletonRow(leading = true, lines = 2, trailing = true)
            }
        }
    }
}

/**
 * 问卷骨架：贴合 [EvaluationQuestionEditor] 的分区头 + 题卡结构。
 *
 * 每个评价项目：区段标题 → 题干一行 → 三道选项行（左圆形控件位 + 选项文字）。
 * 问卷区在页面内嵌，横向边距由外层滚动列提供，故 horizontalPadding 传 0。
 */
@Composable
private fun EvaluationFormSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 0.dp) {
        SkeletonTextLines(lines = 1)

        repeat(2) {
            // 题干。
            SkeletonTextLines(lines = 1)
            // 单选/多选选项行。
            repeat(3) {
                SkeletonRow(leading = true, lines = 1)
            }
        }
    }
}

@Composable
private fun EvaluationSubmitHint(validation: String?) {
    Text(
        validation ?: SUBMISSION_NOTICE,
        style = footnoteStyle(),
        color = if (validation != null) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EvaluationSubmitBar(
    validation: String?,
    submitting: Boolean,
    compact: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 粘底提交条登记例外：无阴影，以发丝顶边与滚动内容分层。
    Surface(
        modifier = modifier.fillMaxWidth().prismEdge(RectangleShape),
        color = surfaceColorOf(SurfaceLevel.Page),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PrismSpace.Page, vertical = if (compact) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!compact) EvaluationSubmitHint(validation)
            PrismButton(
                onClick = onConfirm,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = if (compact) 4.dp else 12.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !submitting && validation == null,
                loading = submitting,
            ) {
                Text("提交评价")
            }
        }
    }
}

@Composable
private fun EvaluationCategoryEditor(
    category: EvaluationCategory,
    answers: Map<String, String>,
    compact: Boolean,
    enabled: Boolean,
    onAnswerChange: (EvaluationQuestion, String) -> Unit,
) {
    PrismSection(title = category.title.ifBlank { "评价项目" }) {
        category.questions.forEachIndexed { index, question ->
            EvaluationQuestionEditor(
                question = question,
                answer = answers[question.key] ?: defaultEvaluationAnswer(question),
                enabled = enabled,
                position = index + 1,
                compact = compact,
                onAnswer = { onAnswerChange(question, it) },
            )
        }
    }
}

/** 题型/分值说明行：「说明文字 + 必答小标签」同行排列，合并语义让读屏一次读全。 */
@Composable
private fun EvaluationRequiredMetaLine(text: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        MetaChip("必答")
    }
}

@Composable
internal fun EvaluationQuestionEditor(
    question: EvaluationQuestion,
    answer: String,
    enabled: Boolean,
    position: Int? = null,
    compact: Boolean = false,
    onAnswer: (String) -> Unit,
) {
    PrismCard(modifier = Modifier.fillMaxWidth()) {
        val haptics = rememberPrismHaptics()
        Text(if (position != null) "$position、${question.title}" else question.title, style = subheadlineStyle())
        Spacer(Modifier.height(8.dp))
        when (question.typeCode) {
            "1" -> {
                EvaluationRequiredMetaLine("单选题")
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    question.options.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = answer == option.code,
                                    enabled = enabled,
                                    role = Role.RadioButton,
                                    onClick = {
                                        haptics.select()
                                        onAnswer(option.code)
                                    },
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = answer == option.code, onClick = null, enabled = enabled)
                            Spacer(Modifier.width(8.dp))
                            Text(option.label, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            "2" -> {
                val range = listOf(question.minimum, question.maximum).filter(String::isNotBlank).joinToString("–")
                // 输入框 label 只接 String，标签在调用处与输入框同行组合，不扩散改组件 API。
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrismTextField(
                        value = answer,
                        onValueChange = onAnswer,
                        label = if (range.isBlank()) "分值" else "分值 $range",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        enabled = enabled,
                    )
                    MetaChip("必答")
                }
            }
            "3" -> {
                EvaluationRequiredMetaLine("多选题")
                val selected = decodeEvaluationMultiAnswer(answer).toSet()
                Column(Modifier.fillMaxWidth()) {
                    question.options.forEach { option ->
                        val checked = option.code in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = checked,
                                    enabled = enabled,
                                    role = Role.Checkbox,
                                    onValueChange = { next ->
                                        haptics.select()
                                        val values = if (next) selected + option.code else selected - option.code
                                        onAnswer(encodeEvaluationMultiAnswer(question.options.map { it.code }.filter { it in values }))
                                    },
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
                            Spacer(Modifier.width(8.dp))
                            Text(option.label, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            "4" -> {
                EvaluationRequiredMetaLine("问答题")
                PrismTextField(
                    value = answer,
                    onValueChange = onAnswer,
                    label = "评价内容",
                    singleLine = false,
                    minLines = if (compact) 1 else 3,
                    maxLines = if (compact) 1 else 8,
                    enabled = enabled,
                )
            }
            else -> Text(
                EVALUATION_UNSUPPORTED_QUESTION_MESSAGE,
                style = subheadlineStyle(),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun answerKey(account: String, item: EvaluationItem, question: EvaluationQuestion): String =
    "${evaluationRecoveryKey(account, item)}\u001e${question.key}"

private fun ensureSentencePeriod(text: String): String {
    val trimmed = text.trimEnd()
    return if (trimmed.endsWith("。")) trimmed else "$trimmed。"
}

private fun answerDraftsFor(
    account: String,
    item: EvaluationItem,
    form: EvaluationForm,
    drafts: Map<String, String>,
): Map<String, String> = form.formats
    .flatMap { it.categories }
    .flatMap { it.questions }
    .associate { question ->
        question.key to (drafts[answerKey(account, item, question)] ?: defaultEvaluationAnswer(question))
    }

private fun defaultEvaluationAnswer(question: EvaluationQuestion): String = when (question.typeCode) {
    "3" -> encodeEvaluationMultiAnswer(question.initialAnswers)
    else -> question.initialAnswers.firstOrNull().orEmpty()
}
