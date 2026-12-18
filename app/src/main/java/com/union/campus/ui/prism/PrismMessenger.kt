package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class PrismMessageTone { Success, Warning, Error, Info }

data class PrismMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val tone: PrismMessageTone = PrismMessageTone.Info,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/** 全局轻提示：替代“已取消排队”“解绑完成”这类打断式弹窗。 */
class PrismMessenger {
    internal var current by mutableStateOf<PrismMessage?>(null)
        private set

    /**
     * 最多 1 条被挂起的普通（无 action）消息。
     *
     * 当 [current] 正在展示带 `actionLabel` 的消息时，新到的普通消息不抢占它，先挂在这里；
     * 等当前 action 消息被点按 action、手动关闭或超时消解后再顶上，保证“撤销”这类入口
     * 不会在其展示窗口内被普通 info 挤掉。普通消息覆盖普通消息的行为不变。
     */
    private var pending by mutableStateOf<PrismMessage?>(null)

    /**
     * 只需要一次触觉、不需要文案的场景（例如轻点切换后的确认感）。
     *
     * 结果类触觉统一由 [PrismSnackbarHost] 按 [PrismMessage.tone] 播放：页面不要再自己调
     * `haptics.success()/warning()/error()`，否则同一次结果会响两遍，体感取决于系统合并行为。
     */
    internal var feedbackTone by mutableStateOf<PrismMessageTone?>(null)
        private set

    fun show(
        text: String,
        tone: PrismMessageTone = PrismMessageTone.Info,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        val next = PrismMessage(
            text = text,
            tone = tone,
            actionLabel = actionLabel,
            onAction = onAction,
        )
        val active = current
        // 当前在展示带 action 的消息、而新消息是普通消息：不抢占，挂起为 pending（单槽，后来的普通消息覆盖前者）。
        if (active?.actionLabel != null && next.actionLabel == null) {
            pending = next
        } else {
            // 普通覆盖普通（保持原行为）；另一条带 action 的消息直接替换（保留最新操作机会）。
            current = next
        }
    }

    fun success(text: String) = show(text, PrismMessageTone.Success)
    fun info(text: String) = show(text, PrismMessageTone.Info)
    fun warning(text: String) = show(text, PrismMessageTone.Warning)
    fun error(text: String) = show(text, PrismMessageTone.Error)

    /** 无消息文案、只要一次触觉时用这个明确接口；由宿主 SnackbarHost 播放并清空。 */
    fun feedback(tone: PrismMessageTone = PrismMessageTone.Info) {
        feedbackTone = tone
    }

    internal fun consumeFeedback() {
        feedbackTone = null
    }

    fun dismiss(id: Long) {
        if (current?.id != id) return
        // 消解当前消息后，若有挂起的普通消息则顶上（超时、点按 action、手动关闭都会走到这里）。
        val next = pending
        pending = null
        current = next
    }
}

val LocalPrismMessenger = staticCompositionLocalOf { PrismMessenger() }

/** 结果类触觉的唯一播放点：SnackbarHost 消费消息与一次性反馈请求，页面不再各自触发。 */
private fun performFeedback(haptics: PrismHaptics, tone: PrismMessageTone) {
    when (tone) {
        PrismMessageTone.Success -> haptics.success()
        PrismMessageTone.Warning -> haptics.warning()
        PrismMessageTone.Error -> haptics.error()
        PrismMessageTone.Info -> Unit
    }
}

/**
 * 全局轻提示宿主。
 *
 * 结果触觉（成功/警告/失败）**只在这里**按 tone 播放一次：调用方只负责发消息，
 * 不要再自己调 `haptics.success()/warning()/error()`。需要“无文案但有触觉”时用
 * [PrismMessenger.feedback]。
 */
@Composable
fun PrismSnackbarHost(
    messenger: PrismMessenger,
    modifier: Modifier = Modifier,
) {
    val message = messenger.current
    val feedback = messenger.feedbackTone
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val accessibility = LocalAccessibilityManager.current
    // 无消息文案、只要一次触觉的场景：走同一条出口，播放后立刻清空（明确一次，不重复）。
    LaunchedEffect(feedback) {
        val tone = feedback ?: return@LaunchedEffect
        performFeedback(haptics, tone)
        messenger.consumeFeedback()
    }
    LaunchedEffect(message?.id) {
        val current = message ?: return@LaunchedEffect
        performFeedback(haptics, current.tone)
        val baseTimeout = if (current.actionLabel != null) PrismMotion.ActionDwell else PrismMotion.MessageDwell
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            baseTimeout, containsIcons = true, containsText = true, containsControls = current.actionLabel != null,
        ) ?: baseTimeout
        delay(timeout)
        messenger.dismiss(current.id)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PrismSpace.Page, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = message,
            transitionSpec = {
                if (motion.enabled) {
                    (PrismSpec.snackbarEnter(motion) togetherWith PrismSpec.snackbarExit(motion))
                        .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                } else (EnterTransition.None togetherWith ExitTransition.None).using(null)
            },
            label = "prism-snackbar",
        ) { current ->
            if (current == null) {
                Spacer(Modifier.height(0.dp))
            } else {
                // 官方 M3：所有 snackbar 统一 inverse 配色，tone 由图标 + 触觉 + liveRegion 表达。
                val container = MaterialTheme.colorScheme.inverseSurface
                val content = MaterialTheme.colorScheme.inverseOnSurface
                val actionColor = MaterialTheme.colorScheme.inversePrimary
                val icon = when (current.tone) {
                    PrismMessageTone.Success -> Icons.Rounded.CheckCircle
                    PrismMessageTone.Warning -> Icons.Rounded.WarningAmber
                    PrismMessageTone.Error -> Icons.Rounded.ErrorOutline
                    PrismMessageTone.Info -> Icons.Rounded.Info
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    shape = prismShape(PrismShapeRole.Field),
                    color = container,
                    contentColor = content,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = PrismSpace.Page, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            text = current.text,
                            style = subheadlineStyle(),
                            modifier = Modifier.weight(1f),
                        )
                        if (current.actionLabel != null) {
                            PrismTextButton(
                                onClick = {
                                    current.onAction?.invoke()
                                    messenger.dismiss(current.id)
                                },
                            ) {
                                Text(current.actionLabel, color = actionColor)
                            }
                        }
                    }
                }
            }
        }
    }
}
