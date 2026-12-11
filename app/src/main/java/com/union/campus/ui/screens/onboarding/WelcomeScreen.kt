package com.union.campus.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.rememberPrismMotion

/** 欢迎页：说明 Union 把教务、洗浴、电费合成一个入口。 */
@Composable
fun WelcomeScreen(
    onStartBinding: () -> Unit,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 本页刻意零局部入场，入场由页面转场承担；如后续观感验证决定补 stagger 再改此处（09-M8/Q19）。
    Column(
        modifier = modifier
            .pageWidth()
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "郑财校园",
            style = pageTitleStyle(),
            color = MaterialTheme.colorScheme.onSurface,
        )

        WelcomeBindingProgress()

        Spacer(Modifier.height(8.dp))

        OnboardingIntro(
            title = "四个平台账号",
            description = "可全部跳过，之后在凭证中心补绑。",
            icon = Icons.Rounded.School,
        )
        PlatformBadges(
            listOf(
                Icons.Rounded.School to "教务",
                Icons.AutoMirrored.Rounded.Assignment to "学习通",
                Icons.Rounded.Shower to "洗浴",
                Icons.Rounded.Bolt to "电费",
            ),
        )

        PrismButton(
            onClick = onStartBinding,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("开始绑定", maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
        }

        PrismTextButton(
            onClick = onExplore,
            // 大字号下标签会变高：48dp 只作为下限，实际高度由内容决定。
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(Icons.Rounded.Explore, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("跳过，进入应用")
        }
    }
}

/** S7c: one determinate onboarding-completion rail, never an indeterminate list-loading signal. */
@Composable
internal fun WelcomeBindingProgress(modifier: Modifier = Modifier) {
    val motion = rememberPrismMotion()
    val labels = OnboardingCopy.StepLabels
    Column(
        modifier.semantics(mergeDescendants = true) {
            // Preserve PrismProgressRail's 1/5 (20%), not 0% from the range 1..5.
            progressBarRangeInfo = ProgressBarRangeInfo(1f, 0f..labels.size.toFloat())
            contentDescription = "第 1 步，共 ${labels.size} 步，当前为${labels.first()}"
        },
    ) {
        // Native wave offset/amplitude animations do not consume Prism specs. Zero speed cancels
        // the infinite offset job; rebuilding its node also avoids an amplitude fade-out tail.
        key(motion.enabled) {
            LinearWavyProgressIndicator(
                progress = { 1f / labels.size },
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                // 15% of native amplitude: a subtle completion cue without obscuring the step labels.
                amplitude = { if (motion.enabled) 0.15f else 0f },
                waveSpeed = if (motion.enabled) {
                    WavyProgressIndicatorDefaults.LinearDeterminateWavelength / 2f
                } else 0.dp,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            labels.forEachIndexed { index, label ->
                Text(
                    label,
                    style = footnoteStyle(),
                    color = if (index == 0) MaterialTheme.colorScheme.onSurface else prismTextFaint(),
                    modifier = Modifier.weight(1f),
                )
            }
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
    val labelStyle = MaterialTheme.typography.labelLarge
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
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Column(
                                Modifier.padding(horizontal = cellPadding, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(icon, null, Modifier.size(20.dp))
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
