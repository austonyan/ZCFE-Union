package com.union.campus.ui.screens.me

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.readingStyle
import com.union.campus.ui.prism.rememberPrismMotion

private data class HelpQa(val question: String, val answer: String)

private data class HelpTopic(val title: String, val items: List<HelpQa>)

/**
 * 应用内帮助：把「为什么拉不到课程」「为什么收不到通知」这类高频疑问
 * 放在用户能自己找到的地方，而不是只在出错瞬间给一句提示。
 *
 * 页面按「搜索 + 主题折叠」组织：搜索同时匹配问题、答案和主题名，
 * 命中后直接展开答案；没搜索时按主题浏览。
 */
private val HelpTopics = listOf(
    HelpTopic(
        "账号与登录",
        listOf(
            HelpQa(
                "为什么要分别登录四个账号？",
                "四个平台的账号相互独立，登录或退出其中一个不影响其他平台。" +
                    "首次设置可全部跳过；凭证仅在本机加密保存。",
            ),
            HelpQa(
                "账号在哪里登录、怎么确认还能用？",
                "在「我的 → 平台账号」点任一平台进入「凭证中心」，可登录、重新登录或退出。" +
                    "「检查全部账号」会验证四个平台，结果显示在各行状态（未绑定 / 正常 / 登录已失效 / 暂不可用）。",
            ),
            HelpQa(
                "忘记教务密码怎么办？",
                "登录页的「忘记密码？」打开学校统一认证的找回页面。本应用不保存密码明文。",
            ),
            HelpQa(
                "提示「登录已失效」怎么办？",
                "会话会过期。到「我的 → 平台账号 → 凭证中心」重新登录对应账号，其他账号不用动。",
            ),
        ),
    ),
    HelpTopic(
        "课表与教务",
        listOf(
            HelpQa(
                "课表拉不到课程？",
                "先确认教务已登录；网络或服务异常时，请稍后重试。" +
                    "课表按周显示，左右滑动切周，点「返回本周」回到当前周。",
            ),
            HelpQa(
                "上课时间和我实际的不一样？",
                "到「我的 → 设置 → 课表设置」选择 J1–J6 的上午作息与默认楼栋组，" +
                    "课表会按本周实际楼栋套用对应作息。",
            ),
            HelpQa(
                "成绩 / 考试是空的？",
                "先确认教务账号已登录，再看页面提示，区分暂无数据和加载失败。" +
                    "成绩页可切换学期及「有效 / 原始」，点右上角刷新重新查询。",
            ),
            HelpQa(
                "空闲教室在哪里查？",
                "从「教务 → 全部教务事务 → 空闲教室」进入，按日期、节次和教学楼查询。",
            ),
        ),
    ),
    HelpTopic(
        "学习通作业",
        listOf(
            HelpQa(
                "作业清单在哪里看？",
                "「教务」页的「学习通」分组里点「学习通作业」。入口只读上次同步结果：有未交作业时写条数与最早截止时间；" +
                    "内容未完全同步时，作业页会说明「部分内容未同步，结果可能不完整」；" +
                    "未绑定或还没同步过只提示登录，不会自行请求网络。",
            ),
            HelpQa(
                "学习通会改动我的数据吗？",
                "不会。只读同步课程、未交作业与未读通知，不代提交作业，也不改学习通里的内容。",
            ),
            HelpQa(
                "作业同步失败？",
                "会话过期时，重新登录后再刷新。验证码拦截时应用内没有输入入口，请稍后重试。" +
                    "部分课程失败时其余照常显示；同步错误只列前几条，不代表全部失败原因。",
            ),
        ),
    ),
    HelpTopic(
        "洗浴",
        listOf(
            HelpQa(
                "为什么提示不在洗浴服务时间？",
                "浴室开放时间由大白U帮决定，未开放时无法预约或启动设备。",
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
                "学号只读，来自本机教务认证记录；旧账号需重新登录教务校验。再依次选园区、楼栋、楼层和房间，提交前核对完整路径。结果待核实时仅可只读核对，勿重复绑定。没有可信身份可跳过电费，不影响其他功能。",
            ),
            HelpQa(
                "为什么没有金额，只显示度数？",
                "未获取到电价时只显示度数，不估算金额。点右上角刷新余额与用量。",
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
        "隐私与安全",
        listOf(
            HelpQa(
                "数据存在哪里？",
                "只在本机：凭证用系统 Keystore 加密，查询结果缓存在本机。" +
                    "到「我的 → 设置 → 隐私与安全」可开启防截屏、生物识别解锁，或清除缓存 / 全部数据。" +
                    "清除缓存保留凭证、设置和当天上课提醒记录；清除全部数据会删除凭证、业务缓存和设置并退出登录，" +
                    "当天上课提醒记录仍保留。两种清理都不会停止洗浴，也不会取消预约或排队。",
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
    val motion = rememberPrismMotion()
    // 记住展开的问题，进出详情页不丢；用问题原文当 key，内容改动后也不会串。
    var expanded by rememberSaveable(
        stateSaver = listSaver<Set<String>, String>(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) { mutableStateOf<Set<String>>(emptySet()) }
    var query by rememberSaveable { mutableStateOf("") }
    // 搜索前用户自己展开过的项，清空搜索时还原，避免一次搜索打乱浏览状态。
    // 快照与「是否在搜索阶段」一起保存：重建后仍能还原搜索前的浏览展开集，
    // 不会把重建时读到的搜索结果展开集误当成原浏览状态。null 表示尚未进入搜索。
    var expandedBeforeSearch by rememberSaveable(
        stateSaver = listSaver<Set<String>?, String>(
            save = { set -> if (set == null) listOf("null") else listOf("set") + set },
            restore = { list ->
                when (list.firstOrNull()) {
                    "set" -> list.drop(1).toSet()
                    else -> null
                }
            },
        ),
    ) { mutableStateOf<Set<String>?>(null) }

    val trimmedQuery = query.trim()
    val totalQuestions = remember { HelpTopics.sumOf { it.items.size } }
    val visibleTopics = remember(trimmedQuery) {
        if (trimmedQuery.isBlank()) {
            HelpTopics
        } else {
            HelpTopics.mapNotNull { topic ->
                val items = if (topic.title.contains(trimmedQuery, ignoreCase = true)) {
                    topic.items
                } else {
                    topic.items.filter { qa ->
                        qa.question.contains(trimmedQuery, ignoreCase = true) ||
                            qa.answer.contains(trimmedQuery, ignoreCase = true)
                    }
                }
                if (items.isEmpty()) null else HelpTopic(topic.title, items)
            }
        }
    }
    val visibleQuestions = remember(visibleTopics) {
        visibleTopics.flatMap { topic -> topic.items.map { it.question } }.toSet()
    }
    val allExpanded = visibleQuestions.isNotEmpty() && expanded.containsAll(visibleQuestions)

    // 搜索命中后直接展开答案；清空搜索时还原搜索前的展开状态。
    LaunchedEffect(trimmedQuery) {
        if (trimmedQuery.isNotBlank()) {
            if (expandedBeforeSearch == null) expandedBeforeSearch = expanded
            expanded = visibleQuestions
        } else {
            expandedBeforeSearch?.let {
                expanded = it
                expandedBeforeSearch = null
            }
        }
    }

    fun toggleAll() {
        expanded = if (allExpanded) {
            expanded - visibleQuestions
        } else {
            expanded + visibleQuestions
        }
    }

    UnionScreenScaffold(
        subtitle = "搜索关键词，或按主题浏览",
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PrismTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "搜索问题或答案",
                    leadingIcon = Icons.Rounded.Search,
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "清除搜索",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (trimmedQuery.isBlank()) {
                            "共 $totalQuestions 个问题 · ${HelpTopics.size} 个主题"
                        } else {
                            "找到 ${visibleQuestions.size} 个相关问题"
                        },
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (visibleTopics.isNotEmpty()) {
                        PrismTextButton(onClick = ::toggleAll) {
                            Text(if (allExpanded) "全部收起" else "全部展开", maxLines = 1)
                        }
                    }
                }
            }

            Crossfade(
                targetState = visibleTopics.isEmpty(),
                animationSpec = motion.tween(PrismMotion.Quick),
                label = "help-search-results",
            ) { noResults ->
                if (noResults) {
                    NullStatus(
                        icon = Icons.Rounded.SearchOff,
                        title = "没有匹配的问题",
                        subtitle = "换个关键词",
                        action = {
                            PrismButton(filled = false, onClick = { query = "" }) {
                                Text("清除搜索")
                            }
                        },
                    )
                } else {
                    visibleTopics.forEach { topic ->
                        PrismSection(topic.title) {
                            PrismGroupedList(
                                modifier = Modifier.animateContentSize(
                                    motion.tween(PrismMotion.Quick),
                                ),
                            ) {
                                topic.items.forEach { qa ->
                                    val isOpen = qa.question in expanded
                                    // 问题行与展开答案同属一个分组项：展开时整块长高，
                                    // 与学习通作业列表使用同一套分组卡片与动效。
                                    Column(Modifier.animateContentSize(motion.tween(PrismMotion.Quick))) {
                                        HelpQaRow(
                                            qa = qa,
                                            expanded = isOpen,
                                            onToggle = {
                                                expanded = if (isOpen) {
                                                    expanded - qa.question
                                                } else {
                                                    expanded + qa.question
                                                }
                                            },
                                        )
                                        if (isOpen) HelpAnswer(qa.answer)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PrismSection("没有解决？") {
                PrismGroupedList {
                    PrismRow(
                        title = "提交问题或建议",
                        subtitle = "在 GitHub Issues 反馈，附上版本号与复现步骤",
                        leading = { IconBadge(Icons.AutoMirrored.Outlined.Chat) },
                        onClick = {
                            openExternalLink(ExternalLinks.Feedback, onFailure = {
                                messenger.error("无法打开反馈页面")
                            })
                        },
                    )
                }
                Text(
                    "版本号见「我的 → 设置 → 关于」。",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 问题行：沿用列表行的按压与无障碍语义，尾部箭头只在展开时翻转。 */
@Composable
private fun HelpQaRow(
    qa: HelpQa,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val motion = rememberPrismMotion()
    val arrowAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.spec(PrismMotion.springSmooth()),
        label = "help-qa-arrow",
    )
    PrismRow(
        title = qa.question,
        onClick = onToggle,
        titleMaxLines = Int.MAX_VALUE,
        trailing = {
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(arrowAngle),
            )
        },
        modifier = Modifier.semantics {
            stateDescription = if (expanded) "已展开" else "已收起"
        },
    )
}

/** 答案接在问题行下方，留在同一个分组项里；长文走阅读字号，比脚注更适合连续阅读。 */
@Composable
private fun HelpAnswer(answer: String) {
    Text(
        answer,
        style = readingStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
    )
}
