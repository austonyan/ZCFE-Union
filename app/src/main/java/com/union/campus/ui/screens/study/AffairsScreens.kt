package com.union.campus.ui.screens.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.JwNotice
import com.union.campus.domain.StudentRecord
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.serialization.builtins.ListSerializer

// 与 JwRepository 的缓存 key 保持一致：刷新失败时用落盘数据兜底。
private const val STUDENT_RECORD_CACHE_KEY = "jw.record"
private const val NOTICES_CACHE_KEY = "jw.notices.v2"

// ---------------- 教务事务 ----------------

/** 教务事务：学籍、异动、免修、选课、教材、教室预约、问卷、通知的集中入口。 */
@Composable
fun AcademicAffairsScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit, // "record" / "select" / "freeClassrooms" / "evaluation" / "notices"
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        title = "教务事务",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        val entries = listOf(
            "学籍档案" to ("姓名、院系、专业与学籍状态" to Icons.Rounded.Badge),
            "选课" to ("可选课程预览" to Icons.Rounded.Event),
            "教室预约" to ("查询空闲教室" to Icons.Rounded.MeetingRoom),
            "问卷与评价" to ("待填问卷、班主任评价" to Icons.Rounded.RateReview),
            "教务通知" to ("新闻、公告、调课/停课" to Icons.Rounded.Campaign),
        )
        val links = listOf("record", "select", "freeClassrooms", "evaluation", "notices")
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismGroupedList {
                entries.forEachIndexed { i, (title, pair) ->
                    val (subtitle, icon) = pair
                    PrismRow(
                        title = title, subtitle = subtitle,
                        leading = { IconBadge(icon) },
                        onClick = { onOpen(links[i]) },
                    )
                }
            }
            Text("功能以学校开放情况为准", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---------------- 学籍档案 ----------------

/** 学籍档案：学号、院系、专业、学籍状态与脱敏身份证。 */
@Composable
fun StudentRecordScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    var state by remember { mutableStateOf<UiState<StudentRecord>>(UiState.Loading) }
    // 已显示内容时，刷新只在顶栏图标转圈，不把整页换成骨架屏。
    var refreshing by remember { mutableStateOf(false) }

    // 失败时：已有内容就保留内容只提示；否则退到上次落盘的学籍（可能已过期），比空白页有用。
    fun reportFailure(message: String, isAuth: Boolean = false) {
        if (state.dataOrNull() != null) {
            messenger.error(message)
            return
        }
        val cached = entities.read(STUDENT_RECORD_CACHE_KEY, StudentRecord.serializer())?.data
        if (cached != null) {
            state = UiState.Ready(cached)
            messenger.warning("$message · 已显示上次的学籍信息")
        } else {
            state = UiState.Failed(message, isAuth = isAuth)
        }
    }

    fun load(forceRefresh: Boolean = false) {
        if (forceRefresh) refreshing = true else state = UiState.Loading
        launchUi {
            try {
                if (!jw.isBound()) {
                    state = UiState.Empty("登录教务后查看学籍档案")
                } else {
                    state = UiState.Ready(jw.studentRecord(forceRefresh = forceRefresh))
                }
            } catch (e: AppError.AuthExpired) {
                reportFailure(e.userMessage, isAuth = true)
            } catch (e: AppError) {
                reportFailure(e.userMessage)
            } catch (e: Exception) {
                reportFailure("学籍信息加载失败：${e.userFacingMessage()}")
            } finally {
                refreshing = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    UnionScreenScaffold(
        title = "学籍档案",
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新学籍档案",
                enabled = state !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StateContent(
                state = state,
                emptyIcon = Icons.Rounded.Badge,
                emptyTitle = "还没有学籍信息",
                emptyAction = { PrismButton(onClick = onOpenCredentials) { Text("去登录") } },
                onRetry = { load() },
            ) { r ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrismCard {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.name.ifBlank { "—" }, style = pageTitleStyle())
                            Text("${r.grade} 级 · ${r.major} · ${r.className}", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    PrismGroupedList {
                        PrismRow(title = "学号", subtitle = r.studentNo.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.Tag) })
                        PrismRow(title = "院系", subtitle = r.college.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.AccountBalance) })
                        PrismRow(title = "专业", subtitle = r.major.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.School) })
                        PrismRow(title = "学籍状态", subtitle = r.status, leading = { IconBadge(Icons.Rounded.CheckCircle) })
                        PrismRow(title = "身份证", subtitle = r.idCardMasked.ifBlank { "已脱敏 · 仅本人可见" }, leading = { IconBadge(Icons.Rounded.Lock) })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---------------- 教务通知 ----------------

/** 教务通知：新闻、公告、调课与评教截止提醒。 */
@Composable
fun NoticesScreen(
    onBack: () -> Unit,
    onOpenNotice: (JwNotice) -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    var state by remember { mutableStateOf<UiState<List<JwNotice>>>(UiState.Loading) }
    // 已显示内容时，刷新只在顶栏图标转圈，不把整页换成骨架屏。
    var refreshing by remember { mutableStateOf(false) }

    // 已有内容时刷新失败只提示；否则给出带重试的错误态。
    fun reportFailure(message: String, isAuth: Boolean = false) {
        if (state.dataOrNull() != null) {
            messenger.error(message)
        } else {
            state = UiState.Failed(message, isAuth = isAuth)
        }
    }

    fun load(forceRefresh: Boolean = false) {
        if (forceRefresh) refreshing = true else state = UiState.Loading
        launchUi {
            try {
                if (!jw.isBound()) {
                    state = UiState.Empty("登录教务后查看通知")
                    return@launchUi
                }
                val fetched = jw.notices(forceRefresh = forceRefresh)
                if (fetched.isEmpty()) {
                    // 两个通知来源都失败时会得到空列表（缓存不会被空结果覆盖），
                    // 这里回退到上次落盘的通知，并保留已显示内容。
                    val previous = state.dataOrNull()
                    val cached = if (previous == null) {
                        entities.read(NOTICES_CACHE_KEY, ListSerializer(JwNotice.serializer()))?.data
                    } else {
                        null
                    }
                    when {
                        previous != null -> {
                            // 已显示内容原样保留，刷新失败只给一条提示
                            if (forceRefresh) messenger.warning("暂时没取到新通知，已保留上次的内容")
                        }
                        !cached.isNullOrEmpty() -> {
                            state = UiState.Ready(cached)
                            messenger.warning("暂时没取到新通知，已显示上次的内容")
                        }
                        else -> state = UiState.Empty()
                    }
                } else {
                    state = UiState.Ready(fetched)
                }
            } catch (e: AppError.AuthExpired) {
                reportFailure(e.userMessage, isAuth = true)
            } catch (e: AppError) {
                reportFailure(e.userMessage)
            } catch (e: Exception) {
                reportFailure(e.userFacingMessage())
            } finally {
                refreshing = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    UnionScreenScaffold(
        title = "教务通知",
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新教务通知",
                enabled = state !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StateContent(
                state = state,
                emptyIcon = Icons.Rounded.Campaign,
                emptyTitle = "还没有教务通知",
                emptyAction = { PrismButton(onClick = onOpenCredentials) { Text("去登录") } },
                onRetry = { load() },
            ) { notices ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrismGroupedList {
                        notices.forEach { n ->
                            PrismRow(
                                title = n.title,
                                subtitle = "${TimeText.normalize(n.date)} · ${n.source}",
                                leading = {
                                    IconBadge(
                                        when (n.kind) {
                                            "change" -> Icons.Rounded.SwapHoriz
                                            "news" -> Icons.Rounded.Campaign
                                            else -> Icons.Rounded.Assignment
                                        },
                                    )
                                },
                                onClick = { onOpenNotice(n) },
                            )
                        }
                    }
                    Text("已显示最近 ${notices.size} 条", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 通知详情：正文与相关考试入口。 */
@Composable
fun NoticeDetailScreen(
    notice: JwNotice,
    onBack: () -> Unit,
    onOpenExams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        title = "通知详情",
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
            Text(notice.title, style = pageTitleStyle())
            Text("${TimeText.normalize(notice.date)} · ${notice.source}", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                notice.body.ifBlank { "暂未获取到通知正文" },
                style = subheadlineStyle(),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (notice.title.contains("考试")) {
                PrismButton(onClick = onOpenExams, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Event, null)
                    Spacer(Modifier.width(8.dp))
                    Text("查看考试安排")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
