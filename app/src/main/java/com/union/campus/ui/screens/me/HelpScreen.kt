package com.union.campus.ui.screens.me

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.prism.GroupDivider
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.prismEdge
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion

private data class HelpQa(val question: String, val answer: String)

private data class HelpTopic(val title: String, val items: List<HelpQa>)

/**
 * 应用内帮助：把「为什么拉不到课程」「为什么收不到通知」这类高频疑问
 * 放在用户能自己找到的地方，而不是只在出错瞬间给一句提示。
 */
private val HelpTopics = listOf(
    HelpTopic(
        "账号与登录",
        listOf(
            HelpQa(
                "为什么要分别登录四个账号？",
                "教务、学习通、洗浴、电费来自四个系统，凭证各自独立：登录或退出其中一个，不影响另外三个。" +
                    "初始化可以全部跳过；凭证只加密保存在本机。",
            ),
            HelpQa(
                "账号在哪里登录、怎么确认还能用？",
                "「我的 → 平台账号」四行对应四个平台，点任意一行进入「凭证中心」，登录、重新登录与退出都在那里。" +
                    "同组「检查全部账号」会验证四个平台，结果写回每行的状态（未绑定 / 正常 / 登录失效 / 暂不可用）。",
            ),
            HelpQa(
                "忘记教务密码怎么办？",
                "登录页的「忘记密码？」打开学校统一认证的找回页面。App 不保存密码明文。",
            ),
            HelpQa(
                "提示「登录失效」怎么办？",
                "会话会过期。到「我的 → 平台账号 → 凭证中心」重新登录对应账号，其他账号不用动。",
            ),
        ),
    ),
    HelpTopic(
        "课表与教务",
        listOf(
            HelpQa(
                "课表拉不到课程？",
                "先确认教务已登录。教务维护或网络不通时会显示原因，恢复后点「重试」。" +
                    "课表按周显示，左右滑动切周，点「返回本周」回到当前周。",
            ),
            HelpQa(
                "上课时间和我实际的不一样？",
                "到「我的 → 设置 → 课表设置」选择教学楼作息（J1–J6 早/晚）和默认分组，" +
                    "课表会按本周实际楼栋套用对应作息。",
            ),
            HelpQa(
                "成绩 / 考试是空的？",
                "先确认教务账号已登录，再看页面提示，区分暂无数据和加载失败。" +
                    "成绩页可切换学期及「有效 / 原始」，点右上角刷新重新查询。",
            ),
            HelpQa(
                "空闲教室在哪里查？",
                "从「教务 → 全部教务事务 → 教室预约」进入「空闲教室」，按日期、节次和教学楼查询。",
            ),
        ),
    ),
    HelpTopic(
        "学习通作业",
        listOf(
            HelpQa(
                "作业清单在哪里看？",
                "「教务」页的「学习通」分组里点「学习通作业」。入口只读上次同步结果：有未交作业时写条数与最近截止时间，" +
                    "同步不完整时提示「同步不完整」；未绑定或还没同步过只提示登录，不会自行请求网络。",
            ),
            HelpQa(
                "学习通会改动我的数据吗？",
                "不会。只读同步课程、未交作业与未读通知，不代提交作业，也不改学习通里的内容。",
            ),
            HelpQa(
                "作业同步失败？",
                "会话过期时，重新登录学习通后再点右上角刷新。遇到验证码拦截时，应用内没有输入验证码的入口，" +
                    "请稍后再试。部分课程失败时，其余课程照常显示；页面会提示同步错误，只列出前几条，不代表全部失败原因。",
            ),
        ),
    ),
    HelpTopic(
        "洗浴",
        listOf(
            HelpQa(
                "为什么提示不在洗浴服务时间？",
                "浴室开放时间由大白U帮决定。未开放时无法预约或启动设备，按浴室开放时间使用。",
            ),
            HelpQa(
                "预约了没启动会怎样？",
                "到号后按洗浴页提示预约空闲设备，并在倒计时内启动。启动失败或结果不明时，先看洗浴页的设备和预约状态；" +
                    "确认未启动前不要重复启动或重新预约。超时会尝试取消预约，结果以当前状态为准。",
            ),
        ),
    ),
    HelpTopic(
        "电费",
        listOf(
            HelpQa(
                "绑定电费要填什么？",
                "本人学号，再依次选园区、楼栋和房间。仅限本人学号与宿舍；学号可修改，请核对。",
            ),
            HelpQa(
                "为什么没有金额，只显示度数？",
                "服务端没返回电价时只显示度数，不估算金额。点右上角刷新可重新取余额与用量。",
            ),
        ),
    ),
    HelpTopic(
        "提醒与通知",
        listOf(
            HelpQa(
                "提醒中心在哪里？",
                "从「我的 → 提醒中心」进入，或在「我的 → 设置」的「通知」分组点「提醒中心」。" +
                    "可逐项开关各类提醒。",
            ),
            HelpQa(
                "收不到提醒？",
                "先在「我的 → 提醒中心」开启总开关和所需提醒，再允许系统通知。系统省电可能限制后台提醒，" +
                    "可检查本应用的电池限制。首次同步不补发已有作业和通知的提醒，临近截止的作业仍可能收到截止提醒。",
            ),
            HelpQa(
                "提醒太多太吵？",
                "在「我的 → 提醒中心」关掉不需要的提醒类型，或用总开关暂停全部提醒。" +
                    "误关总开关时，可点提示条上的「撤销」恢复。",
            ),
        ),
    ),
    HelpTopic(
        "隐私与数据",
        listOf(
            HelpQa(
                "数据存在哪里？",
                "只在本机：凭证用系统 Keystore 加密，查询结果缓存在本机。" +
                    "到「我的 → 设置 → 隐私与安全」可开启防截屏、生物识别解锁，或清除缓存 / 全部数据。" +
                    "清除缓存保留凭证、设置和当天上课提醒记录；清除全部数据会删除凭证、业务缓存和设置并退出登录，" +
                    "但当天上课提醒记录仍会保留。两种清理都不会停止正在进行的洗浴，也不会取消已预约或排队中的设备。",
            ),
            HelpQa(
                "这是学校官方应用吗？",
                "这是个人开发的校园工具，非学校官方应用。数据来自各平台，平台服务变动时部分功能可能暂不可用。",
            ),
        ),
    ),
)

@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    // 记住展开的问题，进出详情页不丢；用问题原文当 key，内容改动后也不会串。
    var expanded by rememberSaveable(
        stateSaver = listSaver<Set<String>, String>(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) { mutableStateOf<Set<String>>(emptySet()) }

    UnionScreenScaffold(
        title = "帮助与常见问题",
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
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(
                    "常见问题",
                    style = headlineStyle(),
                    color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                )
            }

            HelpTopics.forEach { topic ->
                PrismSection(topic.title) {
                    PrismCard(modifier = Modifier.fillMaxWidth()) {
                        topic.items.forEachIndexed { index, qa ->
                            if (index > 0) GroupDivider(startPadding = 0.dp)
                            HelpQaRow(
                                qa = qa,
                                expanded = qa.question in expanded,
                                onToggle = {
                                    expanded = if (qa.question in expanded) {
                                        expanded - qa.question
                                    } else {
                                        expanded + qa.question
                                    }
                                },
                            )
                        }
                    }
                }
            }

            PrismSection("反馈") {
                PrismGroupedList(
                    modifier = Modifier.prismEdge(prismShape(PrismShapeRole.GroupOuter)),
                ) {
                    PrismRow(
                        title = "提交问题或建议",
                        subtitle = "在 GitHub Issues 里描述复现步骤",
                        leading = { IconBadge(Icons.AutoMirrored.Outlined.Chat) },
                        onClick = {
                            openExternalLink(ExternalLinks.Feedback, onFailure = {
                                messenger.error("无法打开反馈页面")
                            })
                        },
                    )
                }
            }

            Text(
                "反馈问题时附上版本号和复现步骤。版本号见「我的 → 设置 → 关于」。",
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 一问一答：整行可点，展开后答案接在问题下方；读屏会播报展开/收起状态。 */
@Composable
private fun HelpQaRow(
    qa: HelpQa,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val motion = rememberPrismMotion()
    // 整行是点击区域：按压回弹与卡片/按钮同一档，避免只有 FAQ 行按下去没反馈。
    val interaction = remember { MutableInteractionSource() }
    // 箭头跟随展开角度，和答案一样有方向：转 180° 表示"翻开了"。
    val arrowAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.spec(PrismMotion.springSmooth()),
        label = "help-qa-arrow",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .prismPressScale(interaction, target = 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .padding(vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                qa.question,
                style = bodyStyle(),
                color = PrismTextRole.Primary.color(),
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = PrismTextRole.Secondary.color(),
                modifier = Modifier
                    .size(20.dp)
                    .rotate(arrowAngle),
            )
        }
        // 答案按自身高度展开/收起，不再"啪"地多一段文字。
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(motion.tween(PrismMotion.Quick)) +
                expandVertically(motion.spec(PrismMotion.springSmooth())),
            exit = fadeOut(motion.tween(PrismMotion.Fast)) +
                shrinkVertically(motion.spec(PrismMotion.springSmooth())),
        ) {
            Column {
                Spacer(Modifier.height(6.dp))
                Text(
                    qa.answer,
                    style = footnoteStyle(),
                    color = PrismTextRole.Secondary.color(),
                )
            }
        }
    }
}
