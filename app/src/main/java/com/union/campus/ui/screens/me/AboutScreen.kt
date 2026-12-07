package com.union.campus.ui.screens.me

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.union.campus.BuildConfig
import com.union.campus.data.remote.update.AppRelease
import com.union.campus.data.remote.update.stripHtmlComments
import com.union.campus.data.remote.update.UpdateCheckResult
import com.union.campus.data.remote.update.UpdateChecker
import com.union.campus.data.remote.update.normalizeVersion
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 关于：版本与检查更新、外部链接、作者版权、数据来源与开源许可入口。 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<AppRelease?>(null) }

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
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_200, easing = LinearEasing),
            ),
            label = "about-brand-border-angle",
        )
    } else {
        null
    }

    fun openUrl(url: String) {
        if (!openExternalLink(url)) messenger.error("链接未打开，检查浏览器是否可用后重试")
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
                        messenger.info("已是最新版本 · v${result.currentVersion}")
                    is UpdateCheckResult.NewerAvailable ->
                        latestRelease = result.release
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messenger.error("检查更新失败，可重试或查看「发布与更新日志」")
            } finally {
                checking = false
            }
        }
    }

    latestRelease?.let { release ->
        PrismAlertDialog(
            title = "发现新版本 v${release.version}",
            body = releaseNotesPreview(release.notes),
            confirmText = "去下载",
            onConfirm = {
                latestRelease = null
                openUrl(release.pageUrl)
            },
            onDismiss = { latestRelease = null },
        )
    }

    UnionScreenScaffold(
        title = "关于",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 外圈 2.5dp 扫光描边：整块铺满旋转 sweep 渐变（四角也覆盖），
            // 再由内层纯色卡盖住中心，只露出这一圈。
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
                    contentPadding = PaddingValues(20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(prismShape(18f))
                                .background(
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                        .copy(alpha = 0.10f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "郑财校园",
                                style = pageTitleStyle(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "郑州财经学院校园生活入口",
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
                            Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("检查更新")
                    }
                }
            }

            PrismSection("链接") {
                PrismGroupedList {
                    PrismRow(
                        title = "发布与更新日志",
                        subtitle = "GitHub Releases",
                        leading = { IconBadge(Icons.Outlined.SystemUpdate) },
                        onClick = { openUrl(UpdateChecker.ReleasesPage) },
                    )
                    PrismRow(
                        title = "问题反馈",
                        subtitle = "GitHub Issues",
                        leading = { IconBadge(Icons.Outlined.BugReport) },
                        onClick = { openUrl(ExternalLinks.Feedback) },
                    )
                    PrismRow(
                        title = "项目主页",
                        subtitle = "github.com/austonyan/ZCFE-Union",
                        leading = { IconBadge(Icons.Outlined.Code) },
                        onClick = { openUrl(UpdateChecker.RepositoryPage) },
                    )
                }
            }

            PrismSection("应用信息") {
                PrismGroupedList {
                    PrismRow(
                        title = "版本",
                        subtitle = "${normalizeVersion(BuildConfig.VERSION_NAME)}（构建 ${BuildConfig.VERSION_CODE}）",
                        leading = { IconBadge(Icons.Outlined.Info) },
                    )
                    PrismRow(
                        title = "作者",
                        subtitle = "Auston · 设计与开发",
                        leading = { IconBadge(Icons.Outlined.Person) },
                    )
                    PrismRow(
                        title = "版权",
                        subtitle = "© 2026 Auston. 保留所有权利。",
                        leading = { IconBadge(Icons.Outlined.Lock) },
                    )
                }
            }

            PrismSection("开放源代码") {
                PrismGroupedList {
                    PrismRow(
                        title = "开源许可",
                        subtitle = "本应用使用的第三方库与许可证",
                        leading = { IconBadge(Icons.Outlined.Description) },
                        onClick = onOpenLicenses,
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
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 发布说明取前几行，过长的 Markdown 留在发布页里看。 */
private fun releaseNotesPreview(notes: String): String {
    val cleaned = stripHtmlComments(notes)
        .lines()
        .map {
            it.trim()
                // 去掉 markdown 标题井号、加粗与行内代码标记，弹窗里按纯文本展示。
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace("**", "")
                .replace("`", "")
        }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
        .trim()
    if (cleaned.isBlank()) return "打开发布页查看本次更新内容。"
    return if (cleaned.length > 320) cleaned.take(320).trimEnd() + "…" else cleaned
}