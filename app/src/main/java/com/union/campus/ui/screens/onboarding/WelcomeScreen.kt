package com.union.campus.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ClipboardList
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.School
import com.composables.icons.lucide.ShowerHead
import com.composables.icons.lucide.Zap
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.union.campus.R
import com.union.campus.ui.common.PrismLottie
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.buttonLabelStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismMeshBackground
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMeshPainter
import com.union.campus.ui.prism.rememberPrismOrganicShape
import com.union.campus.ui.prism.subheadlineStyle

/** 欢迎页：说明 Union 把教务、洗浴、电费合成一个入口。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WelcomeScreen(
    onStartBinding: () -> Unit,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 本页刻意零局部入场，入场由页面转场承担；如后续观感验证决定补 stagger 再改此处（09-M8/Q19）。
    // 低透明 Mesh 氛围铺在整页绘制层（不遮挡/不改排版），只做一层柔和气韵。
    val meshPainter = rememberPrismMeshPainter(alpha = 0.10f)
    // 首屏品牌 Hero 舞台：有机形状 + 低透明 Mesh 气韵，承载装饰 Lottie（不进读屏）。
    val heroShape = rememberPrismOrganicShape(MaterialShapes.Cookie4Sided)
    val heroMeshPainter = rememberPrismMeshPainter(alpha = PrismMesh.SurfaceAlpha)
    Column(
        modifier = modifier
            .pageWidth()
            .fillMaxSize()
            .prismMeshBackground(painter = meshPainter, shape = RectangleShape)
            // 背景仍全屏，只把滚动视口压到状态栏下方；末尾追加全面屏 Dock/导航栏占用。
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = PrismSpace.Page,
                end = PrismSpace.Page,
                top = 24.dp,
                bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        // 品牌标题 + 一行克制 tagline，构成首屏第一印象。
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "郑财校园",
                style = pageTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "一个 App 装下校园生活",
                style = subheadlineStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 品牌 Hero 舞台：184dp 有机形状底（primaryContainer + Mesh），Lottie 128dp 居中。
        Box(
            modifier = Modifier
                .size(184.dp)
                .align(Alignment.CenterHorizontally)
                .prismMeshBackground(
                    painter = heroMeshPainter,
                    shape = heroShape,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            // 装饰性微动效：关闭动效时停在首帧，不进读屏导航。
            PrismLottie(
                resId = R.raw.lottie_welcome,
                modifier = Modifier.size(128.dp),
                contentDescription = null,
            )
        }

        PrismProgressRail(step = 1, total = 5, labels = OnboardingCopy.StepLabels)

        OnboardingIntro(
            title = "四个平台账号",
            description = "可全部跳过，之后在凭证中心补绑。",
            icon = Lucide.School,
        )
        PlatformBadges(
            listOf(
                Lucide.School to "教务",
                Lucide.ClipboardList to "学习通",
                Lucide.ShowerHead to "洗浴",
                Lucide.Zap to "电费",
            ),
        )

        PrismButton(
            onClick = onStartBinding,
            modifier = Modifier.fillMaxWidth(),
            // 主按钮加高点按面积（≥52dp）：内容 20sp + 上下各 16dp，仍走 PrismButton 自身按压/加载/无障碍。
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text("开始绑定", maxLines = 1)
            Icon(Lucide.ArrowRight, contentDescription = null)
        }

        PrismTextButton(
            onClick = onExplore,
            // 大字号下标签会变高：48dp 只作为下限，实际高度由内容决定。
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Lucide.Compass, contentDescription = null)
            Text("跳过，进入应用")
        }
    }
}

/**
 * 四个平台标签：按可用宽度和标签实测宽度选四列 / 两列 / 单列，
 * 320dp 窗口、2.0 倍字号下标签不会被压成省略号。
 */
@Composable
private fun PlatformBadges(
    labels: List<Pair<ImageVector, String>>,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = buttonLabelStyle()
    val cellPadding = 8.dp
    val spacing = 8.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widestLabel = labels.maxOf { (_, label) ->
            measurer.measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width
        }
        val cellWidth = with(density) { widestLabel.toDp() }.coerceAtLeast(20.dp) + cellPadding * 2
        val columns = when {
            (maxWidth - spacing * 3) / 4 >= cellWidth -> 4
            (maxWidth - spacing) / 2 >= cellWidth -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            labels.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEach { (icon, label) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = prismShape(PrismShapeRole.Field),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Column(
                                Modifier.padding(horizontal = cellPadding, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(icon, null, Modifier.size(PrismIconSize.Card))
                                Text(label, style = labelStyle, maxLines = 1)
                            }
                        }
                    }
                    // 末行不足列数时补等宽占位，保持每格宽度与上一行一致。
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
