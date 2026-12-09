package com.union.campus.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricRoom
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.rememberDiscardInputGuard
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRecordTable
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 绑定电费时当前打开的层级选择。 */
private enum class BindPick { Zone, Build, Floor, Room }

/** 绑定电费：学号带入 → 园区 → 楼栋 → 楼层 → 房间（写操作，上游不校验身份，只查本人房间）。 */
@Composable
fun BindElectricScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    skipLabel: String = "稍后绑定",
) {
    val electric = ServiceLocator.electricRepository
    val jw = ServiceLocator.jwRepository
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var account by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    var confirmBind by remember { mutableStateOf(false) }

    var zones by remember { mutableStateOf<List<BindWizardNode>>(emptyList()) }
    var builds by remember { mutableStateOf<List<BindWizardNode>>(emptyList()) }
    var floors by remember { mutableStateOf<List<BindWizardNode>>(emptyList()) }
    var rooms by remember { mutableStateOf<List<BindWizardNode>>(emptyList()) }

    var boundRooms by remember { mutableStateOf<List<ElectricRoom>>(emptyList()) }
    var boundLoading by remember { mutableStateOf(false) }

    var zone by remember { mutableStateOf<BindWizardNode?>(null) }
    var build by remember { mutableStateOf<BindWizardNode?>(null) }
    var floor by remember { mutableStateOf<BindWizardNode?>(null) }
    var room by remember { mutableStateOf<BindWizardNode?>(null) }
    var zoneRequest by remember { mutableIntStateOf(0) }
    var buildRequest by remember { mutableIntStateOf(0) }
    var floorRequest by remember { mutableIntStateOf(0) }
    var pickLevel by remember { mutableStateOf<BindPick?>(null) }
    // 选择器显示与数据分开：关掉只是走共享退场动画，退场播完（onHidden）才清 pickLevel，
    // 这样选中某一级后面板不会直接消失、也不会在退场途中变成空白。
    var pickerVisible by remember { mutableStateOf(false) }
    // 自动带入的学号不算用户输入，返回时不该为它弹「放弃填写？」。
    var prefilledAccount by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (account.isBlank()) {
            // 优先用教务学号；纯电费用户则用已保存的电费账号
            val filled = jw.studentNo().ifBlank { ServiceLocator.credentials.load().electricAccount }
            account = filled
            prefilledAccount = filled
        }
    }

    // 学号有效后：先查该账号已绑定房间，再加载园区列表（打字过程中 LaunchedEffect 会被取消，天然防抖）
    LaunchedEffect(account) {
        val a = account.trim()
        boundRooms = emptyList()
        boundLoading = a.length >= 6
        if (a.length < 6) {
            return@LaunchedEffect
        }
        // 打字防抖：每次输入都会取消上一个协程，避免逐位请求网关
        kotlinx.coroutines.delay(400)

        boundLoading = true
        try {
            boundRooms = electric.boundRooms(a)
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            boundRooms = emptyList()
            error = "已绑定房间查询失败：${e.userMessage}"
        } catch (e: Exception) {
            boundRooms = emptyList()
            error = "已绑定房间查询失败：${e.userFacingMessage()}"
        } finally {
            boundLoading = false
        }

        if (zones.isEmpty()) {
            try {
                zones = electric.zones()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                error = "园区加载失败：${e.userMessage}"
            } catch (e: Exception) {
                error = "园区加载失败：${e.userFacingMessage()}"
            }
        }
    }

    LaunchedEffect(zone, zoneRequest) {
        val z = zone ?: return@LaunchedEffect
        try {
            builds = electric.builds(z.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "楼栋加载失败，请重新选择园区"
        }
    }
    LaunchedEffect(build, buildRequest) {
        val b = build ?: return@LaunchedEffect
        try {
            floors = electric.floors(b.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "楼层加载失败，请重新选择楼栋"
        }
    }
    LaunchedEffect(floor, floorRequest) {
        val f = floor ?: return@LaunchedEffect
        try {
            rooms = electric.roomNums(f.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "房间加载失败，请重新选择楼层"
        }
    }

    fun chooseBoundRoom(room: ElectricRoom) {
        if (loading || boundLoading) return
        if (account.isBlank()) { error = "请输入学号"; return }
        loading = true
        error = null
        focusManager.clearFocus()
        scope.launch {
            try {
                electric.bindAccount(account.trim())
                ServiceLocator.settings.setLastElectricRoom(room.roomVerify)
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "选择房间失败：${e.userFacingMessage()}"
            } finally {
                loading = false
            }
        }
    }

    fun doBind() {
        if (loading || boundLoading) return
        val z = zone ?: run { error = "请选择园区"; return }
        val b = build ?: run { error = "请选择楼栋"; return }
        val f = floor ?: run { error = "请选择楼层"; return }
        val r = room ?: run { error = "请选择房间"; return }
        if (account.isBlank()) { error = "请输入学号"; return }
        // 已在绑定列表中：不重复写上游，直接引导用户选择
        val duplicate = boundRooms.any { bound ->
            bound.fullName.contains(r.name) || (r.id.isNotBlank() && bound.roomVerify.contains(r.id))
        }
        if (duplicate) {
            error = "房间已绑定，请在上方选择「使用」"
            return
        }
        loading = true
        error = null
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
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                error = e.userMessage
            } catch (e: Exception) {
                error = "绑定失败：${e.userFacingMessage()}"
            } finally {
                loading = false
            }
        }
    }

    /** 选中某一级后清空下级，回到「从这一级继续」的状态。 */
    fun selectNode(level: BindPick, id: String) {
        when (level) {
            BindPick.Zone -> zones.firstOrNull { it.id == id }?.let { node ->
                if (node.id != zone?.id) {
                    zone = node
                    zoneRequest++
                    build = null
                    floor = null
                    room = null
                    builds = emptyList()
                    floors = emptyList()
                    rooms = emptyList()
                }
            }
            BindPick.Build -> builds.firstOrNull { it.id == id }?.let { node ->
                if (node.id != build?.id) {
                    build = node
                    buildRequest++
                    floor = null
                    room = null
                    floors = emptyList()
                    rooms = emptyList()
                }
            }
            BindPick.Floor -> floors.firstOrNull { it.id == id }?.let { node ->
                if (node.id != floor?.id) {
                    floor = node
                    floorRequest++
                    room = null
                    rooms = emptyList()
                }
            }
            BindPick.Room -> rooms.firstOrNull { it.id == id }?.let { room = it }
        }
        error = null
        focusManager.clearFocus()
    }

    fun openPicker(level: BindPick) {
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
            title = "绑定说明",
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
            body = "将 ${zone?.name.orEmpty()} / ${build?.name.orEmpty()} / ${floor?.name.orEmpty()} / ${room?.name.orEmpty()} 绑定到当前完美校园账号，仅限本人宿舍。",
            confirmText = "确认绑定",
            onConfirm = { confirmBind = false; doBind() },
            onDismiss = { confirmBind = false },
        )
    }

    pickLevel?.let { level ->
        val options = when (level) {
            BindPick.Zone -> zones
            BindPick.Build -> builds
            BindPick.Floor -> floors
            BindPick.Room -> rooms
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
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    PrismRecordTable(
                        entries = options.map { node ->
                            PrismRecordEntry(
                                title = node.name,
                                detail = "",
                                selected = node.id == selectedId,
                                key = node.id,
                            )
                        },
                        leading = icon,
                        modifier = Modifier.fillMaxWidth(),
                        onEntryClick = { entry ->
                            // 先捕获选中的层级与选项，再关面板；数据留到 onHidden 才清。
                            selectNode(level, entry.key.orEmpty())
                            closePicker()
                        },
                    )
                }
            }
        }
    }

    UnionScreenScaffold(
        title = "完美校园电费",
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
                    labels = listOf("欢迎", "教务", "学习通", "洗浴", "电费"),
                )
            }
            OnboardingIntro(
                title = "绑定宿舍电费",
                description = "用本人学号选择宿舍房间；已绑定的房间直接选「使用」。",
                icon = Icons.Rounded.MeetingRoom,
            )
            Text("完美校园账号", style = MaterialTheme.typography.titleMedium)

            PrismTextField(
                value = account,
                onValueChange = {
                    account = it
                    boundRooms = emptyList()
                    boundLoading = it.trim().length >= 6
                    error = null
                },
                label = "学号",
                enabled = !loading,
                leadingIcon = Icons.Rounded.Person,
                supportingText = if (jw.isBound() && account.trim() == jw.studentNo()) "已填入教务学号 ${jw.maskedStudentNo()}，请核对" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            if (boundLoading) {
                Text(
                    "已绑定房间查询中…",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (boundRooms.isNotEmpty()) {
                PrismCard(
                    containerColor = surfaceColorOf(SurfaceLevel.Card),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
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
            Text("选择本人房间", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            PrismGroupedList {
                BindLevelRow(
                    label = "园区",
                    value = zone?.name,
                    placeholder = when {
                        zones.isNotEmpty() -> "请选择"
                        account.isBlank() -> "输入学号后自动加载"
                        boundLoading -> "园区加载中…"
                        else -> "暂无可选园区"
                    },
                    icon = Icons.Rounded.LocationOn,
                    enabled = !loading && zones.isNotEmpty(),
                    onClick = { openPicker(BindPick.Zone) },
                )
                BindLevelRow(
                    label = "楼栋",
                    value = build?.name,
                    placeholder = if (zones.isEmpty()) "请先选择园区" else "请选择",
                    icon = Icons.Rounded.Apartment,
                    enabled = !loading && builds.isNotEmpty(),
                    onClick = { openPicker(BindPick.Build) },
                )
                BindLevelRow(
                    label = "楼层",
                    value = floor?.name,
                    placeholder = if (builds.isEmpty()) "请先选择楼栋" else "请选择",
                    icon = Icons.Rounded.Apartment,
                    enabled = !loading && floors.isNotEmpty(),
                    onClick = { openPicker(BindPick.Floor) },
                )
                BindLevelRow(
                    label = "房间",
                    value = room?.name,
                    placeholder = if (floors.isEmpty()) "请先选择楼层" else "请选择",
                    icon = Icons.Rounded.MeetingRoom,
                    enabled = !loading && rooms.isNotEmpty(),
                    onClick = { openPicker(BindPick.Room) },
                )
            }

            error?.let { OnboardingError(it) }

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
            PrismTextButton(onClick = onNext, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Schedule, null)
                Spacer(Modifier.width(8.dp))
                Text(skipLabel, maxLines = 1)
            }

            PrismCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("只可绑定本人宿舍", style = headlineStyle())
                Text("绑定会写入当前完美校园账号。请核对学号和房间。", style = subheadlineStyle())
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 绑定电费的一级选择行：当前值直接显示，点击打开对应层级的抽屉。 */
@Composable
private fun BindLevelRow(
    label: String,
    value: String?,
    placeholder: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    PrismRow(
        title = label,
        subtitle = value ?: placeholder,
        leading = { IconBadge(icon) },
        onClick = onClick.takeIf { enabled },
    )
}
