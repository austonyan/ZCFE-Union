package com.union.campus.ui.screens.me

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Bug
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.School
import com.composables.icons.lucide.Type
import com.composables.icons.lucide.User
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.union.campus.BuildConfig
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.data.remote.update.AppUpdateInstaller
import com.union.campus.data.remote.update.UpdateDownloadLifecycle
import com.union.campus.data.remote.update.AppRelease
import com.union.campus.data.remote.update.stripHtmlComments
import com.union.campus.data.remote.update.UpdateCheckResult
import com.union.campus.data.remote.update.UpdateChecker
import com.union.campus.data.remote.update.normalizeVersion
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.openExternalLinkOrError
import com.union.campus.ui.common.rememberNotificationDelivery
import com.union.campus.ui.common.notificationActionLabel
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.SnapSheetDefaults
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.work.UpdateCheckWorker
import com.union.campus.work.UnionNotifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset
import okhttp3.Call

private sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val downloaded: Long, val total: Long) : UpdateDownloadState

    /** 取消中：已请求取消，等旧任务真正结束后才回到 Idle，期间禁止重试。 */
    data object Cancelling : UpdateDownloadState

    /** 下载失败：网络或 IO 问题，保留下载句柄以便原地重试。 */
    data class DownloadFailed(val reason: String) : UpdateDownloadState

    /** 缺少安装权限：需要用户先允许「安装未知应用」。 */
    data class InstallPermissionRequired(val reason: String) : UpdateDownloadState

    /** 安装器启动失败：下载已成功，但拉起系统安装器失败。 */
    data class InstallStartupFailed(val reason: String) : UpdateDownloadState
}

/** 面板内失败反馈：把下载错误、安装权限、安装启动失败统一读成「原因」文案。 */
private val UpdateDownloadState.failureReason: String?
    get() = when (this) {
        is UpdateDownloadState.DownloadFailed -> reason
        is UpdateDownloadState.InstallPermissionRequired -> reason
        is UpdateDownloadState.InstallStartupFailed -> reason
        else -> null
    }

/** 关于：版本与检查更新、外部链接、作者版权、数据来源与开源许可入口。 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    // 更新面板：数据（shownRelease）与显示（updateSheetVisible）分开。退出动画期间继续用
    // 最后一份发布信息渲染，onHidden 之后才清空，避免关闭瞬间面板内容先被清掉。
    var shownRelease by remember { mutableStateOf<AppRelease?>(null) }
    var updateSheetVisible by remember { mutableStateOf(false) }
    var downloadState by remember { mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle) }
    // 保存下载协程：面板里的「取消下载」据此真正取消下载，而不是只能干等。
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    // 保存底层 Call：取消下载时据此 call.cancel()，让阻塞的 execute/读流立即返回。
    var downloadCall by remember { mutableStateOf<Call?>(null) }
    val downloadLifecycle = remember { UpdateDownloadLifecycle() }
    var downloadAttempt by remember { mutableStateOf<UpdateDownloadLifecycle.Attempt?>(null) }
    DisposableEffect(downloadLifecycle) {
        onDispose {
            // 仅取消页面拥有的下载，不引入后台任务；迟到创建的 Call 同样会被取消。
            downloadLifecycle.close()
            downloadJob?.cancel()
        }
    }
    val updateDelivery = rememberNotificationDelivery(UnionNotifications.CHANNEL_ID_UPDATES)

    // 自动检查更新：首帧用 null 表示未就绪，避免用默认值冒充真实偏好造成误操作。
    // 间隔由 SettingsStore 读取时已归一，这里只做「小时 → 分段序号」映射。
    val settings = ServiceLocator.settings
    val autoUpdateEnabled: Boolean? by settings.autoUpdateCheckEnabled.collectAsState(initial = null)
    val autoUpdateIntervalHours: Int? by settings.autoUpdateCheckIntervalHours.collectAsState(initial = null)
    val autoUpdateIntervalIndex = when (autoUpdateIntervalHours) {
        6 -> 0
        12 -> 1
        72 -> 3
        else -> 2 // 24 / 未就绪都落到「每天」
    }

    // 品牌卡外圈扫光：主题色沿 conic 渐变绕卡旋转；卡内保持纯色。
    // 默认 Teal 主题的 primary/secondary/tertiary 色相与明度都太接近，整圈扫光会读成
    // 单一主题色，所以高对比停点改用项目已定义的语义状态色（绿/琥珀/蓝），
    // primary 只作首尾品牌收口。关动效时只是不转，仍是多色渐变。
    val motion = rememberPrismMotion()
    val scheme = MaterialTheme.colorScheme
    val brandStopColors = listOf(
        scheme.primary,
        PrismStatus.success(),
        PrismStatus.warning(),
        PrismStatus.info(),
        scheme.primary,
    )
    val brandBorderBrush = remember(brandStopColors) {
        Brush.sweepGradient(
            *listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
                .zip(brandStopColors) { stop, color -> stop to color }
                .toTypedArray(),
        )
    }
    val brandBorderAngle = if (motion.enabled) {
        val transition = rememberInfiniteTransition(label = "about-brand-border")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = motion.brandScanSpec,
            label = "about-brand-border-angle",
        )
    } else {
        null
    }

    fun openUrl(url: String) {
        openExternalLinkOrError(url, messenger, "链接未打开，请检查浏览器是否可用后重试")
    }

    fun checkUpdate() {
        if (checking) return
        checking = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    UpdateChecker.check(BuildConfig.VERSION_NAME)
                }
                when (result) {
                    is UpdateCheckResult.UpToDate ->
                        messenger.info("已是最新版本 · v${normalizeVersion(result.currentVersion)}")
                    is UpdateCheckResult.NewerAvailable -> {
                        downloadState = UpdateDownloadState.Idle
                        shownRelease = result.release
                        updateSheetVisible = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messenger.error("检查更新失败，请稍后重试，也可查看「发布与更新日志」")
            } finally {
                checking = false
            }
        }
    }

    fun updateErrorMessage(prefix: String, error: Throwable): String =
        "$prefix${error.userFacingMessage().ifBlank { "请稍后重试" }}"

    fun downloadAndInstall(release: AppRelease) {
        // 取消/下载中都不允许再次发起：等待旧任务真正结束（Cancelling → Idle）后再开放重试。
        if (downloadState is UpdateDownloadState.Downloading ||
            downloadState is UpdateDownloadState.Cancelling
        ) {
            return
        }
        if (!AppUpdateInstaller.canInstallPackages(context)) {
            val opened = AppUpdateInstaller.openInstallPermissionSettings(context)
            downloadState = UpdateDownloadState.InstallPermissionRequired(
                if (opened) {
                    "请允许本应用安装未知应用，然后再次点击「下载并安装」"
                } else {
                    "无法打开安装权限设置，请在系统设置中允许本应用安装未知应用"
                },
            )
            return
        }
        downloadState = UpdateDownloadState.Downloading(downloaded = 0L, total = -1L)
        val attempt = downloadLifecycle.begin()
        downloadAttempt = attempt
        downloadJob = scope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    AppUpdateInstaller.downloadApk(
                        context = context,
                        release = release,
                        onCall = { call ->
                            attempt.attach(call)
                            downloadCall = call
                        },
                    ) { downloaded, total ->
                        withContext(Dispatchers.Main.immediate) {
                            // 已请求取消时，迟到的进度回调不再把状态拉回 Downloading。
                            if (downloadState !is UpdateDownloadState.Cancelling) {
                                downloadState = UpdateDownloadState.Downloading(downloaded, total)
                            }
                        }
                    }
                }
// 下载成功后先尝试启动安装；成功则收起面板，退场期间保留发布信息与「下载完成」
                // 状态，清状态留到 onHidden；失败则留在面板内反馈。
                try {
                    AppUpdateInstaller.install(context, apk)
                    updateSheetVisible = false
                } catch (e: Exception) {
                    downloadState = UpdateDownloadState.InstallStartupFailed(
                        updateErrorMessage("安装启动失败：", e),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 取消驱动也会抛出 IOException，此时不要误报为下载失败。
                if (downloadState !is UpdateDownloadState.Cancelling) {
                    downloadState = UpdateDownloadState.DownloadFailed(
                        updateErrorMessage("更新下载失败：", e),
                    )
                }
            } finally {
                downloadLifecycle.finish(attempt)
                // 只清理自己这一个任务：取消后立刻重新下载时，不能把新任务的句柄一起清掉。
                // Call 句柄必须跟着同一条判断走：否则旧任务收尾时会把新任务的 Call 清成 null，
                // 新任务正卡在阻塞读上时「取消下载」就再也调不到 call.cancel()。
                if (downloadJob === currentCoroutineContext()[Job]) {
                    downloadJob = null
                    downloadCall = null
                    if (downloadAttempt === attempt) downloadAttempt = null
                }
            }
        }
    }

    /** 取消下载：先取消底层 Call 让阻塞读立即返回，等旧任务真正结束后再开放重试。 */
    fun cancelDownload() {
        if (downloadState is UpdateDownloadState.Cancelling) return
        val job = downloadJob
        if (job == null) {
            // 没有可等待的任务（例如任务异常结束、句柄已清空）：面板不再有下载在跑，
            // 直接回到可重试态，否则下载态既取消不了、也关不掉面板。
            if (downloadState is UpdateDownloadState.Downloading) {
                downloadCall = null
                downloadState = UpdateDownloadState.Idle
            }
            return
        }
        downloadState = UpdateDownloadState.Cancelling
        // 必须先记录本轮取消：IO 尚未创建/登记 Call 时，迟到的 attach 也会立即 cancel。
        downloadAttempt?.cancel()
        // 先取消 Call：阻塞的 execute/读流会立即抛 IOException 退出，旧任务不再继续写临时文件。
        downloadCall?.cancel()
        job.cancel()
        // 等待旧任务真正结束（cancelAndJoin）后再回到 Idle，避免新旧下载竞争同一临时文件。
        scope.launch {
            job.cancelAndJoin()
            // 只收尾自己这一次取消：等待期间若已有新任务接手，句柄和状态都属于新任务，不能清掉。
            if (downloadJob === job) downloadJob = null
            if (downloadJob == null) {
                downloadCall = null
                if (downloadState is UpdateDownloadState.Cancelling) {
                    downloadState = UpdateDownloadState.Idle
                }
            }
        }
    }

    // 面板调用位置稳定保留：显示由 updateSheetVisible 控制，关掉只是走共享退场动画，
    // 退场播完（onHidden）才清发布信息，因此关闭过程中内容不会先消失。
    shownRelease?.let { release ->
        PrismSnapSheet(
            visible = updateSheetVisible,
            onDismiss = {
// 下载/取消中不允许关闭面板，避免状态还在跑却丢失句柄；关闭走退场动画，清状态留到 onHidden。
                if (downloadState !is UpdateDownloadState.Downloading &&
                    downloadState !is UpdateDownloadState.Cancelling
                ) {
                    updateSheetVisible = false
                }
            },
            paneTitle = "发现新版本 v${normalizeVersion(release.version)}",
            // 更新说明可能很长：默认直接展开整页，避免半屏里只露出前几条、还要先上滑。
            startAt = SnapSheetDefaults.Full,
            // 退场播完才清发布信息与下载状态：退场途中继续用「下载完成」渲染，
            // 面板真正离开组合后再回到可重新下载的初始态。
            onHidden = {
                shownRelease = null
                downloadState = UpdateDownloadState.Idle
            },
        ) {
            UpdateReleaseSheet(
                release = release,
                downloadState = downloadState,
                onDownloadAndInstall = { downloadAndInstall(release) },
                onCancelDownload = { cancelDownload() },
            )
        }
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(
            padding = padding,
        ) {
            // 外圈 2.5dp 扫光描边：整块铺满旋转 sweep 渐变（四角也覆盖），
            // 再由内层纯色卡盖住中心，只露出这一圈。
            // 品牌例外登记（P04/P18/D6）：外框 Card、内卡 Card-2.5f、56dp 图标盒与 prismShape(18f) 保留原数值。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(prismShape(PrismShapeRole.Card))
                    .drawBehind {
                        rotate(brandBorderAngle?.value ?: 0f) {
                            drawRect(brush = brandBorderBrush)
                        }
                    }
                    .padding(2.5.dp),
            ) {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    corner = PrismShapeRole.Card - 2.5f,
                    contentPadding = PaddingValues(PrismSpace.CardHero),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(prismShape(18f))
                                .background(
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                        .withAlpha(PrismAlpha.ContainerTint),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Lucide.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.width(PrismSpace.Item))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "郑财校园",
                                style = pageTitleStyle(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "郑州财经学院",
                                style = subheadlineStyle(),
                                color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "v${normalizeVersion(BuildConfig.VERSION_NAME)}",
                                style = footnoteStyle(),
                                color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    PrismButton(onClick = ::checkUpdate, loading = checking) {
                        Icon(
                            Lucide.Download,
                            contentDescription = null,
                            modifier = Modifier.size(PrismIconSize.Card),
                        )
                        Text("检查更新")
                    }
                }
            }

            PrismSection("应用更新") {
                PrismGroupedList {
                    Column(Modifier.animateContentSize(motion.defaultSpatial())) {
                        PrismToggleRow(
                            title = "自动检查更新",
                            subtitle = "发现新版本会通知，并给出更新说明",
                            leading = { IconBadge(Lucide.RefreshCw) },
                            checked = autoUpdateEnabled ?: true,
                            enabled = autoUpdateEnabled != null,
                            onCheckedChange = { on ->
                                scope.launch {
                                    settings.setAutoUpdateCheckEnabled(on)
                                    UpdateCheckWorker.reschedule(context)
                                    // 重新开启时立即检查一次，不必等下一个周期。
                                    if (on) UpdateCheckWorker.requestRun(context)
                                }
                            },
                        )
                        if (autoUpdateEnabled == true) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PrismSpace.RowHorizontal)
                                    .padding(bottom = PrismSpace.Item),
                            ) {
                                Text(
                                    "检查间隔",
                                    style = subheadlineStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                PrismSegmented(
                                    options = listOf("每 6 小时", "每 12 小时", "每天", "每 3 天"),
                                    selectedIndex = autoUpdateIntervalIndex,
                                    onSelect = { index ->
                                        val hours = listOf(6, 12, 24, 72)[index]
                                        scope.launch {
                                            settings.setAutoUpdateCheckIntervalHours(hours)
                                            UpdateCheckWorker.reschedule(context)
                                        }
                                    },
                                    enabled = autoUpdateIntervalHours != null,
                                    groupLabel = "自动检查更新间隔",
                                )
                                Spacer(Modifier.height(8.dp))
                                val blocked = updateDelivery.status != UnionNotifications.DeliveryStatus.Allowed
                                if (blocked) {
                                    PrismNoticeBanner(
                                        title = when (updateDelivery.status) {
                                            UnionNotifications.DeliveryStatus.PermissionMissing -> "更新通知未授权"
                                            UnionNotifications.DeliveryStatus.AppDisabled -> "系统通知已关闭"
                                            else -> "「应用更新」渠道已关闭"
                                        },
                                        message = "自动检查照常进行，但无法发送更新通知。手动检查不受影响。",
                                        tone = PrismNoticeTone.Warning,
                                        actionLabel = notificationActionLabel(updateDelivery.status, updateDelivery.canAskPermission),
                                        onAction = {
                                            updateDelivery.recover(context) {
                                                messenger.error("无法打开通知设置，请到系统设置中允许应用更新通知")
                                            }
                                        },
                                    )
                                } else {
                                    Text("系统已允许更新通知", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            PrismSection("链接") {
                PrismGroupedList {
                    PrismRow(
                        title = "发布与更新日志",
                        leading = { IconBadge(Lucide.Download) },
                        onClick = { openUrl(UpdateChecker.ReleasesPage) },
                    )
                    PrismRow(
                        title = "问题反馈",
                        subtitle = "在 GitHub 提交问题反馈",
                        leading = { IconBadge(Lucide.Bug) },
                        onClick = { openUrl(ExternalLinks.Feedback) },
                    )
                    PrismRow(
                        title = "项目主页",
                        subtitle = "github.com/austonyan/ZCFE-Union",
                        leading = { IconBadge(Lucide.Code) },
                        onClick = { openUrl(UpdateChecker.RepositoryPage) },
                    )
                }
            }

            PrismSection("应用信息") {
                PrismGroupedList {
                    PrismRow(
                        title = "版本",
                        subtitle = "v${normalizeVersion(BuildConfig.VERSION_NAME)}（构建 ${BuildConfig.VERSION_CODE}）",
                        leading = { IconBadge(Lucide.Info) },
                    )
                    PrismRow(
                        title = "作者",
                        subtitle = "Auston · 设计与开发",
                        leading = { IconBadge(Lucide.User) },
                    )
                    PrismRow(
                        title = "版权",
                        subtitle = "© 2026 Auston，保留所有权利。",
                        leading = { IconBadge(Lucide.Lock) },
                    )
                }
            }

            PrismSection("开源许可") {
                PrismGroupedList {
                    PrismRow(
                        title = "开源许可",
                        leading = { IconBadge(Lucide.FileText) },
                        onClick = onOpenLicenses,
                    )
                    // MiSans 许可第 2.1 条要求：在软件中特别注明使用了 MiSans 字体。
                    // 非点击条目，仅作署名；副标题放长文案，放开行数避免大字号下被裁切。
                    PrismRow(
                        title = "MiSans 字体",
                        subtitle = "© Xiaomi Inc. · 依据 MiSans 字体知识产权许可协议免费商用",
                        leading = { IconBadge(Lucide.Type) },
                        subtitleMaxLines = Int.MAX_VALUE,
                    )
                }
            }

            PrismCard(modifier = Modifier.fillMaxWidth()) {
                CardHeader("数据来源")
                Spacer(Modifier.height(6.dp))
                Text(
                    "课表、成绩与考试来自教务；作业与通知来自学习通；洗浴来自大白U帮；电费来自完美校园。",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                "个人开发的校园工具，非学校官方应用。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Release 正文的一个小节：标题 + 若干条更新项。 */
internal data class ReleaseNoteSection(val title: String, val items: List<String>)

/**
 * 将 Release Markdown 按小节拆成标题 + 条目。
 * 每条列表项单独成行（旧版把所有条目拼成一段，读起来像一整块），
 * 小节内没有列表时，普通段落也按条目展示。
 */
internal fun releaseNoteSections(notes: String): List<ReleaseNoteSection> {
    val lines = stripHtmlComments(notes)
        .lines()
        .map(String::trim)
        .filter(String::isNotEmpty)
    val sections = mutableListOf<ReleaseNoteSection>()
    var title = "更新内容"
    var items = mutableListOf<String>()

    fun flush() {
        if (items.isNotEmpty()) {
            sections += ReleaseNoteSection(title, items)
            items = mutableListOf()
        }
    }

    lines.forEach { line ->
        if (line.startsWith("#")) {
            flush()
            title = line.replace(Regex("^#{1,6}\\s*"), "").cleanReleaseNoteText()
                .ifBlank { "更新内容" }
        } else {
            line.cleanReleaseNoteText()
                .takeIf(String::isNotBlank)
                ?.let(items::add)
        }
    }
    flush()
    return sections.ifEmpty {
        listOf(ReleaseNoteSection("更新内容", listOf("本次更新暂无详细说明。")))
    }
}

private fun String.cleanReleaseNoteText(): String = trim()
    .removePrefix("> ")
    .replace(Regex("^[-*+]\\s+"), "")
    .replace(Regex("^\\d+[.)]\\s+"), "")
    .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")

@Composable
private fun UpdateReleaseSheet(
    release: AppRelease,
    downloadState: UpdateDownloadState,
    onDownloadAndInstall: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val sections = remember(release.notes) { releaseNoteSections(release.notes) }
    val notesScroll = rememberScrollState()
    // 说明放不下时给一个明确的可滚动提示，避免看起来像「内容只加载了一半」。
    // maxValue 为 Int.MAX_VALUE 表示还没量过内容，先不显示，避免入场时闪一下。
    val notesCanScroll = notesScroll.maxValue != Int.MAX_VALUE && notesScroll.canScrollForward
    val downloading = downloadState is UpdateDownloadState.Downloading
    val cancelling = downloadState is UpdateDownloadState.Cancelling
    val downloaded = (downloadState as? UpdateDownloadState.Downloading)?.downloaded ?: 0L
    val total = (downloadState as? UpdateDownloadState.Downloading)?.total ?: -1L
    // total > 0 时才有确定进度可画；服务器没给文件大小时退回不定进度，文案保留「正在下载…」。
    val knownProgress = total > 0L
    // 面板内失败反馈：下载错误 / 安装权限 / 安装启动失败的原因，直接显示在按钮附近。
    val failureReason = downloadState.failureReason
    val busy = downloading || cancelling
    val progressText = when {
        downloadState is UpdateDownloadState.Downloading && knownProgress ->
            "正在下载 ${((downloaded * 100) / total).toInt().coerceIn(0, 100)}%"
        downloading -> "正在下载…"
        cancelling -> "正在取消…"
        else -> null
    }
    // 短/全分档（同 Q03 / 08-C03）：按钮用短档「暂无安装包」，正文用全档说明。
    val buttonText = when {
        release.apkUrl.isNullOrBlank() -> "暂无安装包"
        downloading -> "正在下载"
        cancelling -> "正在取消"
        failureReason != null -> PrismCopy.Retry
        else -> "下载并安装"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        // 面板自己的标题：页面内所有 SnapSheet 都在内容顶部放 pageTitle，
        // paneTitle 只服务读屏；此前只剩「更新说明」一行，打开面板不知道是哪个版本。
        Column {
            Text("发现新版本 v${normalizeVersion(release.version)}", style = pageTitleStyle())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    // 发布日期走统一时间格式（2026.09.30），缺失或解析不了就退回「更新说明」。
                    releaseDateText(release.publishedAt)
                        ?.let { "发布于 $it · 更新说明" }
                        ?: "更新说明",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (notesCanScroll) {
                    Text(
                        "上滑查看全部",
                        style = caption2Style(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // 说明区占满剩余高度（整页展开时能一次读到大部分条目），任意长正文都在这里滚动；
        // 旧版与底部留白各占一半，正文只露出前几条，看起来像是「内容没加载完」。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(notesScroll),
        ) {
            PrismCard(modifier = Modifier.fillMaxWidth()) {
                sections.forEachIndexed { index, section ->
                    if (index > 0) Spacer(Modifier.height(16.dp))
                    Text(
                        section.title,
                        style = headlineStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                        // 小节标题标 heading：读屏可按「新增 / 修复 / 优化」在更新说明里跳转。
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(6.dp))
                    section.items.forEach { item -> ReleaseNoteBullet(item) }
                }
            }
        }
        // 确定进度条只画在 total 已知的下载上：进度与百分比文字同一数据源，不会各说各话。
        if (knownProgress) {
            AboutDownloadProgress(
                progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (progressText != null) {
            Text(
                progressText,
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (release.apkUrl.isNullOrBlank()) {
            Text(
                "本次更新暂无可用的安装包。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // 失败原因留在面板内、按钮上方：用户不用退出模态去全局找报错。
        if (failureReason != null) {
            Text(
                failureReason,
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.error,
            )
        }
        PrismButton(
            onClick = onDownloadAndInstall,
            enabled = !busy && !release.apkUrl.isNullOrBlank(),
            loading = downloading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Lucide.Download, contentDescription = null, modifier = Modifier.size(PrismIconSize.Card))
            Text(buttonText)
        }
        // 下载中必须留一个取消出口：否则面板被下载状态锁住，用户只能杀进程。
        if (downloading || cancelling) {
            Text(
                "下载仅在此页进行，中断后可重新检查更新并重试。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrismTextButton(
                onClick = onCancelDownload,
                enabled = downloading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (cancelling) "正在取消" else "取消下载")
            }
        }
    }
}

/** 下载百分比条遵循 Prism 动效开关：启用时短暂补间，减少动效时直接显示当前进度。 */
@Composable
private fun AboutDownloadProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = motion.defaultSpatial(),
        label = "about-download-progress",
    )
    val displayedProgress = if (motion.enabled) animatedProgress else progress
    val indicator = MaterialTheme.colorScheme.primary
    val track = indicator.withAlpha(PrismAlpha.PressTint)
    Canvas(
        modifier = modifier
            .height(4.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(displayedProgress, 0f..1f)
            },
    ) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = track, cornerRadius = radius)
        drawRoundRect(
            color = indicator,
            size = Size(width = size.width * displayedProgress, height = size.height),
            cornerRadius = radius,
        )
    }
}

/**
 * 发布日期：GitHub 返回的是 ISO 时间戳（2026-09-30T14:30:00Z），
 * 这里统一交给 [TimeText] 输出 `2026.09.30`，不再自己截前十位拼分隔符；
 * 缺失或解析不了时返回 null，由调用方退回「更新说明」。
 */
internal fun releaseDateText(publishedAt: String): String? {
    val text = publishedAt.trim()
    if (text.isEmpty()) return null
    // 发布时间是 UTC：按 UTC 取日期，避免时区把发布日期推到相邻的一天。
    runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
        ?.let { return TimeText.date(it, ZoneOffset.UTC) }
    // 非标准时间戳：只归一化其中的日期部分，仍拿不到完整年月日就放弃。
    val datePart = text.substringBefore('T').substringBefore(' ')
    val normalized = TimeText.normalize(datePart)
    return normalized.takeIf { Regex("""\d{4}\.\d{2}\.\d{2}""").matches(it) }
}

/** 更新说明的一条：圆点 + 单行正文；每条独立换行，长条目仍在行内自动折行。 */
@Composable
private fun ReleaseNoteBullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 用字形圆点而不是固定 4dp 方块：随系统字号一起放大，始终对齐第一行文字。
        Text(
            "•",
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Text(
            text,
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
