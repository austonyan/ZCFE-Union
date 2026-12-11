package com.union.campus.ui.screens.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.maskAccount
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricRoom
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.rememberDiscardInputGuard
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 绑定电费时当前打开的层级选择。 */
private enum class BindPick { Zone, Build, Floor, Room }

/**
 * 某一级选项的读取状态。
 *
 * 每级各存一份，页面才能区分「还没选上一级」「正在加载」「确实没有选项」和「请求失败」，
 * 不会再把加载中和失败都说成「暂无可选园区」。
 */
private sealed interface BindLevelState {
    /** 前置条件未满足（还没输入学号 / 还没选上一级）。 */
    data object Idle : BindLevelState
    data object Loading : BindLevelState

    /** 请求成功且有选项。 */
    data class Ready(val options: List<BindWizardNode>) : BindLevelState

    /** 请求成功但确实没有选项。 */
    data object Empty : BindLevelState

    /** 请求失败：让这一级自己可以重试，具体原因统一显示在页面错误条。 */
    data object Failed : BindLevelState
}

/** 当前这一级的选项；只有 Ready 才有内容。 */
private val BindLevelState.options: List<BindWizardNode>
    get() = (this as? BindLevelState.Ready)?.options.orEmpty()

/**
 * 各级 ID/名称的保存方式：只存选中节点的 id 与名称，
 * 不存远端选项列表，也不存请求中状态——重建后按父子顺序重取并校验。
 */
private val bindNodeSaver = listSaver<BindWizardNode?, String>(
    save = { node -> if (node == null) emptyList() else listOf(node.id, node.name) },
    restore = { saved -> saved.takeIf { it.size == 2 }?.let { BindWizardNode(it[0], it[1]) } },
)

/** 绑定电费：学号带入 → 园区 → 楼栋 → 楼层 → 房间（写操作，上游不校验身份，只查本人房间）。 */
@Composable
fun BindElectricScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    skipLabel: String = OnboardingCopy.SkipBinding,
) {
    val electric = ServiceLocator.electricRepository
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val accountFocus = remember { FocusRequester() }

    var account by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var requestError by rememberSaveable { mutableStateOf<String?>(null) }
    var accountError by rememberSaveable { mutableStateOf<String?>(null) }
    var zoneError by rememberSaveable { mutableStateOf<String?>(null) }
    var buildError by rememberSaveable { mutableStateOf<String?>(null) }
    var floorError by rememberSaveable { mutableStateOf<String?>(null) }
    var roomError by rememberSaveable { mutableStateOf<String?>(null) }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    var confirmBind by remember { mutableStateOf(false) }

    // 四级选择：只保存 ID/名称，进程重建后路径仍在，再按父子顺序重取校验。
    var zone by rememberSaveable(stateSaver = bindNodeSaver) { mutableStateOf<BindWizardNode?>(null) }
    var build by rememberSaveable(stateSaver = bindNodeSaver) { mutableStateOf<BindWizardNode?>(null) }
    var floor by rememberSaveable(stateSaver = bindNodeSaver) { mutableStateOf<BindWizardNode?>(null) }
    var room by rememberSaveable(stateSaver = bindNodeSaver) { mutableStateOf<BindWizardNode?>(null) }

    // 每级独立状态：加载 / 就绪 / 真空 / 失败互不覆盖。
    var zoneState by remember { mutableStateOf<BindLevelState>(BindLevelState.Idle) }
    var buildState by remember { mutableStateOf<BindLevelState>(BindLevelState.Idle) }
    var floorState by remember { mutableStateOf<BindLevelState>(BindLevelState.Idle) }
    var roomState by remember { mutableStateOf<BindLevelState>(BindLevelState.Idle) }

    // 每级独立请求版本：重试当前这一级（父级没变）也要真正再发一次请求。
    var zoneRequest by remember { mutableIntStateOf(0) }
    var buildRequest by remember { mutableIntStateOf(0) }
    var floorRequest by remember { mutableIntStateOf(0) }
    var roomRequest by remember { mutableIntStateOf(0) }

    var boundRooms by remember { mutableStateOf<List<ElectricRoom>>(emptyList()) }
    var boundLoading by remember { mutableStateOf(false) }
    var boundFailed by rememberSaveable { mutableStateOf<String?>(null) }
    var boundRequest by remember { mutableIntStateOf(0) }

    var pickLevel by remember { mutableStateOf<BindPick?>(null) }
    // 选择器显示与数据分开：关掉只是走共享退场动画，退场播完（onHidden）才清 pickLevel，
    // 这样选中某一级后面板不会直接消失、也不会在退场途中变成空白。
    var pickerVisible by remember { mutableStateOf(false) }
    // 自动带入的学号不算用户输入，返回时不该为它弹「放弃填写？」。
    var prefilledAccount by rememberSaveable { mutableStateOf("") }
    // 缓存的教务学号：用于「已填入教务学号」提示，避免每次重组都同步读凭证（Keystore 解密）。
    var jwStudentNo by remember { mutableStateOf("") }

    val accountReady = account.trim().length >= 6

    /** 换到另一个父级时只清下级；同一父级重选走各级自己的重试，不静默清掉未恢复的错误。 */
    fun clearBelow(level: BindPick) {
        when (level) {
            BindPick.Zone -> {
                build = null
                floor = null
                room = null
                buildError = null
                floorError = null
                roomError = null
                buildState = BindLevelState.Idle
                floorState = BindLevelState.Idle
                roomState = BindLevelState.Idle
            }
            BindPick.Build -> {
                floor = null
                room = null
                floorError = null
                roomError = null
                floorState = BindLevelState.Idle
                roomState = BindLevelState.Idle
            }
            BindPick.Floor -> {
                room = null
                roomError = null
                roomState = BindLevelState.Idle
            }
            BindPick.Room -> Unit
        }
    }

    val retryZone: () -> Unit = { zoneRequest++ }
    val retryBuild: () -> Unit = { buildRequest++ }
    val retryFloor: () -> Unit = { floorRequest++ }
    val retryRoom: () -> Unit = { roomRequest++ }

    LaunchedEffect(Unit) {
        // 凭证含 Keystore 解密与 JSON 解析，统一放到 IO 读一次，组合主线程不再同步读盘。
        val snapshot = withContext(Dispatchers.IO) { ServiceLocator.credentials.load() }
        jwStudentNo = snapshot.jwStudentNo
        if (account.isBlank()) {
            // 优先用教务学号；纯电费用户则用已保存的电费账号
            val filled = snapshot.jwStudentNo.ifBlank { snapshot.electricAccount }
            account = filled
            prefilledAccount = filled
        }
    }

    // 学号有效后：先查该账号已绑定房间（打字过程中 LaunchedEffect 会被取消，天然防抖）
    LaunchedEffect(account, boundRequest) {
        val a = account.trim()
        boundRooms = emptyList()
        boundFailed = null
        requestError = null
        boundLoading = a.length >= 6
        if (a.length < 6) {
            return@LaunchedEffect
        }
        // 打字防抖：每次输入都会取消上一个协程，避免逐位请求网关
        kotlinx.coroutines.delay(400)
        try {
            boundRooms = electric.boundRooms(a)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            boundFailed = "已绑定房间查询失败，请稍后重试"
            requestError = boundFailed
        } finally {
            boundLoading = false
        }
    }

    // 园区：学号可用后加载；zoneRequest 让它在失败/空列表后原地重试。
    LaunchedEffect(accountReady, zoneRequest) {
        if (!accountReady) {
            zoneState = BindLevelState.Idle
            return@LaunchedEffect
        }
        zoneState = BindLevelState.Loading
        requestError = null
        try {
            val options = electric.zones()
            zoneState = if (options.isEmpty()) BindLevelState.Empty else BindLevelState.Ready(options)
            // 恢复出来的园区若已不存在，清掉它和下面的层级，让用户重新选。
            if (zone != null && options.none { it.id == zone?.id }) zone = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            zoneState = BindLevelState.Failed
            requestError = "园区加载失败，请稍后重试"
        }
    }

    // 楼栋：跟随园区；父级为空时这一级回到「请先选择园区」，不残留上一级的选项。
    LaunchedEffect(zone?.id, buildRequest) {
        val z = zone
        if (z == null) {
            buildState = BindLevelState.Idle
            build = null
            return@LaunchedEffect
        }
        buildState = BindLevelState.Loading
        requestError = null
        try {
            val options = electric.builds(z.id)
            buildState = if (options.isEmpty()) BindLevelState.Empty else BindLevelState.Ready(options)
            if (build != null && options.none { it.id == build?.id }) build = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            buildState = BindLevelState.Failed
            requestError = "楼栋加载失败，请稍后重试"
        }
    }

    LaunchedEffect(build?.id, floorRequest) {
        val b = build
        if (b == null) {
            floorState = BindLevelState.Idle
            floor = null
            return@LaunchedEffect
        }
        floorState = BindLevelState.Loading
        requestError = null
        try {
            val options = electric.floors(b.id)
            floorState = if (options.isEmpty()) BindLevelState.Empty else BindLevelState.Ready(options)
            if (floor != null && options.none { it.id == floor?.id }) floor = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            floorState = BindLevelState.Failed
            requestError = "楼层加载失败，请稍后重试"
        }
    }

    LaunchedEffect(floor?.id, roomRequest) {
        val f = floor
        if (f == null) {
            roomState = BindLevelState.Idle
            room = null
            return@LaunchedEffect
        }
        roomState = BindLevelState.Loading
        requestError = null
        try {
            val options = electric.roomNums(f.id)
            roomState = if (options.isEmpty()) BindLevelState.Empty else BindLevelState.Ready(options)
            if (room != null && options.none { it.id == room?.id }) room = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            roomState = BindLevelState.Failed
            requestError = "房间加载失败，请稍后重试"
        }
    }

    fun chooseBoundRoom(bound: ElectricRoom) {
        if (loading || boundLoading) return
        if (account.isBlank()) {
            accountError = OnboardingCopy.StudentNumberRequired
            accountFocus.requestFocus()
            return
        }
        loading = true
        requestError = null
        focusManager.clearFocus()
        scope.launch {
            try {
                electric.bindAccount(account.trim())
                ServiceLocator.settings.setLastElectricRoom(bound.roomVerify)
                messenger.feedback(PrismMessageTone.Success)
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                messenger.feedback(PrismMessageTone.Error)
                requestError = "选择房间失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    fun doBind() {
        if (loading || boundLoading) return
        requestError = null
        accountError = if (account.isBlank()) OnboardingCopy.StudentNumberRequired else null
        zoneError = if (zone == null) "请选择园区" else null
        buildError = if (build == null) "请选择楼栋" else null
        floorError = if (floor == null) "请选择楼层" else null
        roomError = if (room == null) "请选择房间" else null
        if (accountError != null || zoneError != null || buildError != null || floorError != null || roomError != null) {
            if (accountError != null) accountFocus.requestFocus()
            return
        }
        val z = zone ?: return
        val b = build ?: return
        val f = floor ?: return
        val r = room ?: return
        // 已在绑定列表中：不重复写上游，直接引导用户选择
        val duplicate = boundRooms.any { bound ->
            bound.fullName.contains(r.name) || (r.id.isNotBlank() && bound.roomVerify.contains(r.id))
        }
        if (duplicate) {
            roomError = "房间已绑定，请在上方选择「使用」"
            return
        }
        loading = true
        requestError = null
        focusManager.clearFocus()
        scope.launch {
            try {
                electric.bindAccount(account.trim())
                val bound = electric.bindRoom(z.id, b.id, f.id, r.id)
                val verify = bound.roomVerify.ifBlank {
                    electric.rooms(forceRefresh = true)
                        .firstOrNull { it.fullName.contains(r.name) || (r.id.isNotBlank() && it.roomVerify.contains(r.id)) }
                        ?.roomVerify
                        .orEmpty()
                }
                ServiceLocator.settings.setLastElectricRoom(verify)
                messenger.feedback(PrismMessageTone.Success)
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                messenger.feedback(PrismMessageTone.Error)
                requestError = e.userMessage
            } catch (_: Exception) {
                messenger.feedback(PrismMessageTone.Error)
                requestError = "绑定失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    /**
     * 选中某一级：换了父级才清下级；点的是同一项则视为重试这一项的下级列表。
     */
    fun selectNode(level: BindPick, id: String) {
        when (level) {
            BindPick.Zone -> {
                val node = zoneState.options.firstOrNull { it.id == id } ?: return
                if (node.id == zone?.id) {
                    retryBuild()
                } else {
                    zone = node
                    clearBelow(BindPick.Zone)
                }
            }
            BindPick.Build -> {
                val node = buildState.options.firstOrNull { it.id == id } ?: return
                if (node.id == build?.id) {
                    retryFloor()
                } else {
                    build = node
                    clearBelow(BindPick.Build)
                }
            }
            BindPick.Floor -> {
                val node = floorState.options.firstOrNull { it.id == id } ?: return
                if (node.id == floor?.id) {
                    retryRoom()
                } else {
                    floor = node
                    clearBelow(BindPick.Floor)
                }
            }
            BindPick.Room -> {
                val node = roomState.options.firstOrNull { it.id == id } ?: return
                room = node
            }
        }
        // 用户刚补齐的就是这条提示对应的选择：不清掉的话「请选择园区」会留在已经选好的表单上。
        requestError = null
        when (level) {
            BindPick.Zone -> zoneError = null
            BindPick.Build -> buildError = null
            BindPick.Floor -> floorError = null
            BindPick.Room -> roomError = null
        }
        focusManager.clearFocus()
    }

    fun openPicker(level: BindPick) {
        when (level) {
            BindPick.Zone -> zoneError = null
            BindPick.Build -> buildError = null
            BindPick.Floor -> floorError = null
            BindPick.Room -> roomError = null
        }
        pickLevel = level
        pickerVisible = true
    }

    fun closePicker() {
        pickerVisible = false
    }

    // 返回时若有未提交的输入（改过学号或选过房间），先确认放弃；否则直接返回。
    val guardedBack = rememberDiscardInputGuard(
        hasInput = (account.isNotBlank() && account.trim() != prefilledAccount.trim()) ||
            zone != null || build != null || floor != null || room != null,
        onBack = onBack,
    )

    if (helpVisible) {
        PrismAlertDialog(
            title = "电费绑定说明",
            body = "只能绑定本人宿舍，绑定结果写入当前完美校园账号。",
            confirmText = "关闭",
            dismissText = null,
            onConfirm = { helpVisible = false },
            onDismiss = { helpVisible = false },
        )
    }

    if (confirmBind) {
        PrismAlertDialog(
            title = "绑定本人房间？",
            body = "将 ${zone?.name.orEmpty()} / ${build?.name.orEmpty()} / ${floor?.name.orEmpty()} / ${room?.name.orEmpty()} 绑定到当前完美校园账号，只能绑定本人宿舍。",
            confirmText = "确认绑定",
            onConfirm = { confirmBind = false; doBind() },
            onDismiss = { confirmBind = false },
        )
    }

    pickLevel?.let { level ->
        val state = when (level) {
            BindPick.Zone -> zoneState
            BindPick.Build -> buildState
            BindPick.Floor -> floorState
            BindPick.Room -> roomState
        }
        val selectedId = when (level) {
            BindPick.Zone -> zone?.id
            BindPick.Build -> build?.id
            BindPick.Floor -> floor?.id
            BindPick.Room -> room?.id
        }.orEmpty()
        val icon = when (level) {
            BindPick.Zone -> Icons.Rounded.LocationOn
            BindPick.Build, BindPick.Floor -> Icons.Rounded.Apartment
            BindPick.Room -> Icons.Rounded.MeetingRoom
        }
        val title = when (level) {
            BindPick.Zone -> "选择园区"
            BindPick.Build -> "选择楼栋"
            BindPick.Floor -> "选择楼层"
            BindPick.Room -> "选择房间"
        }
        // 当前层级可选项（状态机 Ready 才有内容，其余为空列表）。
        val options = state.options
        val onRetry = when (level) {
            BindPick.Zone -> retryZone
            BindPick.Build -> retryBuild
            BindPick.Floor -> retryFloor
            BindPick.Room -> retryRoom
        }
        PrismSnapSheet(
            visible = pickerVisible,
            onDismiss = { closePicker() },
            paneTitle = title,
            onHidden = { pickLevel = null },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = pageTitleStyle())
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    when (state) {
                        BindLevelState.Loading -> BindSheetHint("${title.removePrefix("选择")}加载中…")
                        BindLevelState.Empty -> BindSheetHint("暂无可选${title.removePrefix("选择")}")
                        BindLevelState.Idle -> BindSheetHint("请先完成前置选择")
                        BindLevelState.Failed -> BindSheetFailure("加载失败，请稍后重试", onRetry)
                        is BindLevelState.Ready -> {
                            // 选项可能上百条（楼栋/房间）：交给 LazyColumn 逐项组合，
                            // 不再一次 map 成整表、也不外套 verticalScroll。
                            LazyColumn(
                                Modifier
                                    .fillMaxSize()
                                    .prismRecordGroup(count = options.size, selectable = true),
                            ) {
                                prismRecordItems(
                                    items = options,
                                    leading = icon,
                                    title = { it.name },
                                    selected = { it.id == selectedId },
                                    key = { it.id },
                                    onItemClick = { node ->
                                        selectNode(level, node.id)
                                        closePicker()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    UnionScreenScaffold(
        onBack = guardedBack,
        actions = {
            PrismIconButton(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = "电费绑定说明",
                onClick = { helpVisible = true },
            )
        },
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showProgress) {
                PrismProgressRail(
                    step = 5,
                    total = 5,
                    labels = OnboardingCopy.StepLabels,
                )
            }
            OnboardingIntro(
                title = "绑定电费",
                description = "用本人学号选择宿舍房间；已绑定的房间直接选「使用」。",
                icon = Icons.Rounded.MeetingRoom,
            )

            PrismSection(
                title = "完美校园账号",
                modifier = Modifier.animateContentSize(motion.tween(PrismMotion.Quick)),
            ) {
                PrismTextField(
                    value = account,
                    onValueChange = {
                        account = it
                        boundRooms = emptyList()
                        boundLoading = it.trim().length >= 6
                        accountError = null
                        zoneError = null
                        buildError = null
                        floorError = null
                        roomError = null
                        requestError = null
                    },
                    label = "学号",
                    modifier = Modifier.focusRequester(accountFocus),
                    enabled = !loading,
                    isError = accountError != null,
                    errorText = accountError,
                    leadingIcon = Icons.Rounded.Person,
                    supportingText = if (jwStudentNo.isNotBlank() && account.trim() == jwStudentNo) "已填入教务学号 ${maskAccount(jwStudentNo)}，请核对" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                )
                if (boundLoading) {
                    Text(
                        "已绑定房间查询中…",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (boundFailed != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        PrismTextButton(onClick = { boundRequest++ }, enabled = !loading) {
                            Text("重试查询已绑定房间", maxLines = 1)
                        }
                    }
                } else if (boundRooms.isNotEmpty()) {
                    PrismCard(
                        containerColor = surfaceColorOf(SurfaceLevel.Card),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        // 已绑定房间数随账号变化：等宽数字 + 上滑淡入，避免宽度跳一下。
                        PrismAnimatedText(
                            text = "已绑定房间（${boundRooms.size}）",
                            style = headlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        boundRooms.forEach { bound ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        bound.fullName,
                                        style = subheadlineStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        bound.roomVerify,
                                        style = footnoteStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                PrismTextButton(
                                    onClick = { chooseBoundRoom(bound) },
                                    enabled = !loading,
                                ) {
                                    Text("使用", color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                OnboardingError(boundFailed)
            }
            PrismSection(title = "选择本人房间") {
                PrismGroupedList {
                    BindLevelRow(
                        label = "园区",
                        value = zone?.name,
                        state = zoneState,
                        readyText = "请选择",
                        loadingText = "园区加载中…",
                        emptyText = "暂无可选园区",
                        prerequisiteText = "输入学号后自动加载",
                        errorText = zoneError,
                        icon = Icons.Rounded.LocationOn,
                        enabled = !loading,
                        onRetry = retryZone,
                        onClick = { openPicker(BindPick.Zone) },
                    )
                    BindLevelRow(
                        label = "楼栋",
                        value = build?.name,
                        state = buildState,
                        readyText = "请选择",
                        loadingText = "楼栋加载中…",
                        emptyText = "暂无可选楼栋",
                        prerequisiteText = "请先选择园区",
                        errorText = buildError,
                        icon = Icons.Rounded.Apartment,
                        enabled = !loading,
                        onRetry = retryBuild,
                        onClick = { openPicker(BindPick.Build) },
                    )
                    BindLevelRow(
                        label = "楼层",
                        value = floor?.name,
                        state = floorState,
                        readyText = "请选择",
                        loadingText = "楼层加载中…",
                        emptyText = "暂无可选楼层",
                        prerequisiteText = "请先选择楼栋",
                        errorText = floorError,
                        icon = Icons.Rounded.Apartment,
                        enabled = !loading,
                        onRetry = retryFloor,
                        onClick = { openPicker(BindPick.Floor) },
                    )
                    BindLevelRow(
                        label = "房间",
                        value = room?.name,
                        state = roomState,
                        readyText = "请选择",
                        loadingText = "房间加载中…",
                        emptyText = "暂无可选房间",
                        prerequisiteText = "请先选择楼层",
                        errorText = roomError,
                        icon = Icons.Rounded.MeetingRoom,
                        enabled = !loading,
                        onRetry = retryRoom,
                        onClick = { openPicker(BindPick.Room) },
                    )
                }
            }

            Column(Modifier.fillMaxWidth()) {
                OnboardingError(requestError?.takeIf { it != boundFailed && pickLevel == null })
                PrismButton(
                    onClick = {
                        if (account.isBlank() || zone == null || build == null || floor == null || room == null) {
                            doBind() // 仅复用已有校验；缺少字段时不会发起写操作。
                        } else {
                            confirmBind = true
                        }
                    },
                    loading = loading,
                    enabled = !boundLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Link, null)
                    Spacer(Modifier.width(8.dp))
                    Text("绑定房间", maxLines = 1)
                }
            }
            PrismTextButton(onClick = onNext, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Schedule, null)
                Spacer(Modifier.width(8.dp))
                Text(skipLabel, maxLines = 1)
            }

            PrismCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("只能绑定本人宿舍", style = headlineStyle())
                Text("绑定会写入当前完美校园账号。账号凭证仅加密保存在本机。请核对学号和房间。", style = subheadlineStyle())
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 抽屉内的行级状态说明：不把加载/空态伪装成可选列表。 */
@Composable
private fun BindSheetHint(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 抽屉内的失败态：错误条与重试动作保持在同一面板内。 */
@Composable
private fun BindSheetFailure(message: String, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OnboardingError(message)
        PrismButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text("重试", maxLines = 1)
        }
    }
}

/**
 * 绑定电费的一级选择行：当前值直接显示，点击打开对应层级的抽屉。
 *
 * 状态全部来自这一级自己的 [state]：未选上一级、加载中、确实没有选项、请求失败各不相同；
 * 失败时整行变成「重试」入口，因此只有一个园区/楼栋时也能恢复。
 */
@Composable
private fun BindLevelRow(
    label: String,
    value: String?,
    state: BindLevelState,
    readyText: String,
    loadingText: String,
    emptyText: String,
    prerequisiteText: String,
    errorText: String?,
    icon: ImageVector,
    enabled: Boolean,
    onRetry: () -> Unit,
    onClick: () -> Unit,
) {
    val failed = state == BindLevelState.Failed
    // 失败和「空列表」都要能重取：空列表时抽屉里没有可点的项，园区这一级又没有上一级可重选，
    // 否则用户只能靠删掉学号再重新输入才会重新请求。
    val retryable = failed || state is BindLevelState.Empty
    val subtitle = value ?: when (state) {
        BindLevelState.Idle -> prerequisiteText
        BindLevelState.Loading -> loadingText
        BindLevelState.Empty -> emptyText
        is BindLevelState.Ready -> readyText
        BindLevelState.Failed -> "加载失败"
    }
    // 失败时整行就是这一级的重试入口（只有一个园区/楼栋时也能恢复）。
    val retryIcon: (@Composable () -> Unit)? = if (retryable) {
        {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = "重试加载$label",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    } else {
        null
    }
    Column(Modifier.fillMaxWidth()) {
        PrismRow(
            title = label,
            subtitle = subtitle.takeUnless { errorText != null },
            leading = { IconBadge(icon) },
            onClick = when {
                retryable -> onRetry
                enabled && state is BindLevelState.Ready -> onClick
                else -> null
            },
            trailing = retryIcon,
        )
        errorText?.let {
            Text(
                it,
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
