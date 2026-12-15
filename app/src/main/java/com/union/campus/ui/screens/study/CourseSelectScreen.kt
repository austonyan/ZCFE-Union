package com.union.campus.ui.screens.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.runPageLoad
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle

// ---------------- 选课 ----------------

data class SelectableCourse(
    val id: String,
    val name: String,
    val credit: String,
    val teacher: String,
    val time: String,
)

/** 选课：单选课程后查看预览，再交由官方系统完成选课。 */
@Composable
fun CourseSelectScreen(
    onBack: () -> Unit,
    onConfirm: (SelectableCourse) -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val messenger = LocalPrismMessenger.current
    var state by remember { mutableStateOf<UiState<List<SelectableCourse>>>(UiState.Loading) }
    var selectedCourseId by rememberSaveable { mutableStateOf<String?>(null) }
    // 搜索只影响列表可见性，不影响选择与提交。
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // 未绑定才在空态给「去登录」；“已绑定但暂无课程”是正常空态，不给登录入口。
    var bound by remember { mutableStateOf(false) }
    // 已有内容时，刷新只在顶栏图标转圈，不把整页换成骨架屏。
    var refreshing by remember { mutableStateOf(false) }

    fun load(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            if (refreshing) return
            refreshing = true
        } else if (state.dataOrNull() == null) {
            state = UiState.Loading
        }
        launchUi {
            try {
                bound = jw.isBound()
                if (!bound) {
                    state = UiState.Empty("我的 → 凭证中心")
                    if (forceRefresh) messenger.info("登录教务后才能查看可选课程")
                    return@launchUi
                }
                // 已有内容刷新失败保留内容只叠横幅（toastOnSnapshot 传 null）；快照时间沿用 Ready 上的更新时间。
                val snapshot = state.dataOrNull()?.let {
                    it to ((state as? UiState.Ready<*>)?.updatedAt ?: 0L)
                }
                val result = runPageLoad(
                    genericPrefix = "选课加载失败",
                    snapshot = snapshot,
                    toastOnSnapshot = null,
                ) {
                    // 可选课程：Zxkc_wsxk（未开放时为空 → 空态）
                    val element = jw.rawCall(
                        "Zxkc_wsxk",
                        mapOf("xktype" to "1", "njzy" to "", "sellx" to ""),
                    )
                    val arr = com.union.campus.data.repo.Parse.array(element)
                    val list = com.union.campus.data.repo.Parse.objects(arr).mapIndexed { i, c ->
                        SelectableCourse(
                            id = com.union.campus.data.repo.Parse.str(c, "kcid", "kcdm", "id").ifBlank { "kc_$i" },
                            name = com.union.campus.data.repo.Parse.str(c, "kcmc", "name").ifBlank { "未命名课程" },
                            credit = com.union.campus.data.repo.Parse.str(c, "xf", "credit"),
                            teacher = com.union.campus.data.repo.Parse.str(c, "jsmc", "teacher"),
                            time = com.union.campus.data.repo.Parse.str(c, "sksj", "time"),
                        )
                    }
                    list to 0L
                }
                // 空列表转 Empty 留在赋值外：runPageLoad 只表达取数成败，空态口径不变。
                state = if (
                    result is UiState.Ready<List<SelectableCourse>> &&
                        result.data.isEmpty() && result.failedMessage == null
                ) {
                    UiState.Empty("暂未获取到可选课程")
                } else {
                    result
                }
                if (forceRefresh) {
                    // 空列表不代表新数据到手，别报假成功。
                    if (
                        result is UiState.Ready<List<SelectableCourse>> &&
                            result.data.isEmpty() && result.failedMessage == null
                    ) {
                        messenger.info("已刷新，暂未获取到可选课程")
                    } else if (result is UiState.Ready && result.failedMessage == null) {
                        messenger.success("已刷新")
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新可选课程",
                enabled = state !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            refreshing = refreshing,
            onRefresh = { load(forceRefresh = true) },
            modifier = Modifier.padding(padding),
        ) {
        ScrollablePageColumn(padding = PaddingValues(0.dp)) {
            val unboundLoginAction: (@Composable () -> Unit)? =
                if (bound) null else ({ GoLoginButton(onClick = onOpenCredentials) })
            val allCourses = state.dataOrNull().orEmpty()
            val keyword = searchQuery.trim()
            // 有课程才给搜索入口，避免空态上方摆一个无用输入框。
            if (allCourses.isNotEmpty()) {
                StudySearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    label = "搜索课程名、教师、代码或时间",
                )
            }
            StateContent(
                state = state,
                emptyIcon = Icons.Rounded.HowToVote,
                emptyTitle = if (bound) "暂无可选课程" else "登录教务后查看可选课程",
                emptyAction = unboundLoginAction,
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
            ) { list ->
                // 选中项从完整列表里找：搜索把已选课程过滤掉时，仍然可以查看课程。
                val selectedCourse = list.firstOrNull { it.id == selectedCourseId }
                val visibleCourses = filterCourses(list, keyword)
                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    // 刷新失败但保留了上次课程时，在内容上方叠加失败横幅，不整页替换。
                    val drift = (state as? UiState.Ready)?.failedMessage
                    val driftAuth = (state as? UiState.Ready)?.failedAuth == true
                    if (drift != null) {
                        UiFailureBanner(
                            failure = UiFailure(message = drift, isAuth = driftAuth),
                            onRetry = { load(forceRefresh = true) },
                            onLogin = { onOpenCredentials() },
                        )
                    }
                    if (keyword.isNotEmpty()) {
                        Text(
                            text = "匹配 ${visibleCourses.size} 门 · 共 ${list.size} 门",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // 已选课程被搜索结果过滤掉时，在计数行下补一行提示：清除搜索即自动消失（纯派生，不新增状态）。
                    val selectedHidden = selectedCourse != null &&
                        visibleCourses.none { it.id == selectedCourse.id }
                    if (selectedHidden) {
                        Text(
                            text = "已选：${selectedCourse!!.name}（不在当前搜索结果中）",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (visibleCourses.isEmpty()) {
                        // 与“未绑定/未开放”区分开：这里只是搜索没命中。
                        NullStatus(
                            icon = Icons.Rounded.Search,
                            title = "没有匹配的课程",
                            subtitle = "换个关键词",
                            action = {
                                PrismTextButton(onClick = { searchQuery = "" }) { Text("清除搜索") }
                            },
                        )
                        return@Column
                    }
                    PrismSection(title = "选择课程") {
                        PrismGroupedList(modifier = Modifier.selectableGroup()) {
                            visibleCourses.forEachIndexed { i, c ->
                                PrismRow(
                                    title = c.name,
                                    modifier = Modifier.selectable(
                                        selected = c.id == selectedCourseId,
                                        role = Role.RadioButton,
                                        onClick = { selectedCourseId = c.id },
                                    ),
                                    subtitle = listOfNotNull(
                                        c.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                                        c.teacher.ifBlank { "—" },
                                        c.time.ifBlank { "时间待定" },
                                    ).joinToString(" · "),
                                    leading = { IconBadge(when (i % 3) { 0 -> Icons.Rounded.Storage; 1 -> Icons.Rounded.SmartToy; else -> Icons.Rounded.Movie }) },
                                    trailing = {
                                        RadioButton(
                                            selected = c.id == selectedCourseId,
                                            onClick = null,
                                        )
                                    },
                                )
                            }
                        }
                    }
                    PrismButton(
                        onClick = { onConfirm(selectedCourse ?: return@PrismButton) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedCourse != null,
                    ) {
                        Icon(Icons.Rounded.Check, null)
                        Text("查看课程")
                    }
                }
            }
        }
        }
    }
}
/** 课程名 / 教师 / 课程代码 / 时间做包含匹配（忽略大小写）。 */
private fun filterCourses(
    courses: List<SelectableCourse>,
    query: String,
): List<SelectableCourse> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return courses
    return courses.filter { c ->
        c.name.contains(keyword, ignoreCase = true) ||
            c.teacher.contains(keyword, ignoreCase = true) ||
            c.id.contains(keyword, ignoreCase = true) ||
            c.time.contains(keyword, ignoreCase = true)
    }
}

// ---------------- 课程信息预览 ----------------

/** 课程信息预览；不在这里伪造选课提交。 */
@Composable
fun ConfirmSelectionScreen(
    course: SelectableCourse,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(padding = padding) {
            val details = listOfNotNull(
                course.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                course.teacher.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            DetailHeroCard(
                title = course.name,
                subtitle = listOf(details, course.time.ifBlank { "时间待定" }).filter { it.isNotBlank() }.joinToString("\n"),
            )
            PrismTextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("返回课程列表")
            }
        }
    }
}
