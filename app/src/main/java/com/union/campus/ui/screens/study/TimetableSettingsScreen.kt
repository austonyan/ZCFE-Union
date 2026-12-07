package com.union.campus.ui.screens.study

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.Semester
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.common.TimetableSchedulePicker
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRecordTable
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.subheadlineStyle

/** 课表设置：教学楼作息与完整节次时间预览。 */
@Composable
fun TimetableSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = ServiceLocator.settings
    val jw = ServiceLocator.jwRepository
    val savedSemesterDm by settings.timetableSemesterDm.collectAsState(initial = "")
    var currentSemesterDm by remember { mutableStateOf("") }
    var semesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
    var semesterSheetOpen by remember { mutableStateOf(false) }
    val activeSemesterDm = savedSemesterDm.ifBlank { currentSemesterDm }
    val activeSemesterLabel = semesters.firstOrNull { it.dm == activeSemesterDm }?.name
        ?: activeSemesterDm.ifBlank { "未同步" }
    LaunchedEffect(Unit) {
        currentSemesterDm = jw.currentSemesterDm()
        semesters = if (jw.isBound()) {
            runCatching { jw.semesterList() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }
    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6
    val config = TimetableScheduleConfig(
        j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
        fallbackGroup = fallbackGroup,
    )
    val sSlot = config.slotFor(BuildingGroup.S1ToS6AndJ7)
    val jSlot = config.slotFor(BuildingGroup.J1ToJ6)
    val sEnd4 = TimetableSchedule.sectionTimes(sSlot).first { it.section == 4 }.end
    val jEnd4 = TimetableSchedule.sectionTimes(jSlot).first { it.section == 4 }.end
    val commonTimes = TimetableSchedule.sectionTimes(MorningSlot.Early)
        .filter { it.section !in 3..4 }
    val (dinnerStart, dinnerEnd) = TimetableSchedule.dinnerRange()

    UnionScreenScaffold(
        title = "课表设置",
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
            SectionHeader("学期")
            if (semesters.isEmpty()) {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        "登录教务后选择学期。当前：$activeSemesterLabel",
                        style = subheadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    PrismRow(
                        title = activeSemesterLabel,
                        subtitle = if (savedSemesterDm.isBlank()) "跟随教务当前学期" else "已固定此学期",
                        leading = { IconBadge(Icons.Rounded.Event) },
                        onClick = { semesterSheetOpen = true },
                    )
                }
                Text(
                    "点击上方选择学期，列表支持滑动查看全部学期",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionHeader("教学楼作息")
            TimetableSchedulePicker(
                jLate = jLate,
                onJLateChange = { late -> launchUi { settings.setTimetableJLate(late) } },
                fallbackGroup = fallbackGroup,
                onFallbackGroupChange = { group ->
                    launchUi {
                        settings.setTimetableFallbackGroup(
                            if (group == BuildingGroup.J1ToJ6) 1 else 2,
                        )
                    }
                },
            )

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("其余节次（作息相同）", style = headlineStyle())
            }
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                commonTimes.forEach { time ->
                    if (time.section == TimetableSchedule.LUNCH_AFTER_SECTION + 1) {
                        BreakLine("第 3、4 节见上方 · 午休 $sEnd4 / $jEnd4 起")
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${time.section}",
                                style = caption1Style(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("第 ${time.section} 节", style = subheadlineStyle(), maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${time.start} – ${time.end}",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (time.section == TimetableSchedule.DINNER_AFTER_SECTION) {
                        BreakLine("晚休 $dinnerStart–$dinnerEnd")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (semesters.isNotEmpty()) {
        val semesterEntries = buildList {
            add(
                PrismRecordEntry(
                    title = "跟随教务",
                    detail = "当前：$activeSemesterLabel",
                    selected = savedSemesterDm.isBlank(),
                    key = "",
                ),
            )
            semesters.forEach { semester ->
                add(
                    PrismRecordEntry(
                        title = semester.name,
                        detail = buildString {
                            append(semester.shortLabel)
                            if (semester.isCurrent) append(" · 当前学期")
                        },
                        selected = savedSemesterDm == semester.dm,
                        key = semester.dm,
                    ),
                )
            }
        }
        PrismSnapSheet(
            visible = semesterSheetOpen,
            onDismiss = { semesterSheetOpen = false },
            paneTitle = "选择学期",
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("选择学期", style = headlineStyle())
                Text(
                    "跟随教务会自动使用教务当前学期",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrismRecordTable(
                    entries = semesterEntries,
                    leading = Icons.Rounded.Event,
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    onEntryClick = { entry ->
                        val target = entry.key.orEmpty()
                        if (savedSemesterDm != target) {
                            launchUi { settings.setTimetableSemesterDm(target) }
                        }
                        semesterSheetOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun BreakLine(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}
