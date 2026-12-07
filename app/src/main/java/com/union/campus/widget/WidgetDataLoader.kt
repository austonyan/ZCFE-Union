package com.union.campus.widget

import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ExamsData
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableScheduleConfig
import kotlinx.coroutines.flow.first

/**
 * 小组件数据装配：只读 EntityStore / 仓库缓存，全程不发起网络请求。
 *
 * 数据新鲜度跟随 App 内的同步节奏（课表/考试页刷新、学习通 Worker、低电费 Worker、
 * 今天页刷新都会更新对应缓存并顺手让小组件重建），这里只负责把缓存读出来交给
 * [WidgetSnapshotBuilder]。
 */
object WidgetDataLoader {

    /**
     * 读取缓存并构建快照。所有读取都各自兜错：一块失败不影响其它块。
     *
     * @param now 交给纯函数构建器的「当前时间」，便于测试注入。
     */
    suspend fun load(now: Long = System.currentTimeMillis()): WidgetSnapshot {
        val settings = ServiceLocator.settings
        // 学期代码只看本地设置（与上课提醒的兜底口径一致）；解不出按月份估算。
        val semesterDm = settings.timetableSemesterDm.first()
            .ifBlank { settings.currentSemesterDm.first() }
            .ifBlank { SemesterCalc.guessSemesterDm() }
        val week = SemesterCalc.currentWeek(semesterDm, settings.firstWeekStart.first(), now)
        val config = TimetableScheduleConfig.fromStored(
            jLate = settings.timetableJLate.first(),
            fallbackValue = settings.timetableFallbackGroup.first(),
        )

        // 课表：读本周缓存，取今天的 cell。EntityStore 自吞解析异常，read 失败即 null。
        val timetableEntry = ServiceLocator.entities.read(
            timetableKey(semesterDm, week),
            TimetableData.serializer(),
        )
        val todayCells = timetableEntry?.data?.days
            ?.firstOrNull { it.day == SemesterCalc.dayOfWeek(now) }?.cells.orEmpty()

        // 电费：只读缓存（不看 TTL，宁旧勿空）；没绑定或没同步过则为 null。
        val (balance, threshold) = runCatching {
            val electric = ServiceLocator.electricRepository
            val room = electric.cachedFirstRoom()
            (room?.let { electric.cachedBalance(it.roomVerify) }) to
                settings.lowElectricThreshold.first()
        }.getOrDefault(null to 20)

        // 待办：TodoRepository 的缓存聚合（考试/低电费/学习通作业，无网络）。
        val todos = runCatching { ServiceLocator.todoRepository.cachedTodos(now) }
            .getOrDefault(emptyList())

        // 洗浴：只读仓库内存态/落盘恢复的会话与预约。钱包余额是网络接口，小组件不碰。
        val shower = runCatching {
            val repo = ServiceLocator.showerRepository
            val session = repo.activeSession.first()
            val reservation = repo.reservation.first()
            when {
                session != null -> WidgetShower(
                    inSession = true,
                    deviceName = session.deviceName,
                    areaName = session.areaName,
                    elapsedSec = ((now - session.startedAt) / 1000L).coerceAtLeast(0L).toInt(),
                    reserved = false,
                    remainingSec = 0,
                )
                reservation != null -> WidgetShower(
                    inSession = false,
                    deviceName = reservation.deviceName,
                    areaName = reservation.areaName,
                    elapsedSec = 0,
                    reserved = true,
                    remainingSec = ((reservation.expiresAt - now) / 1000L).coerceAtLeast(0L).toInt(),
                )
                else -> null
            }
        }.getOrNull()

        // 角标时间取三个来源里最新的一次落盘，任何来源都没有就退回 now。
        val updatedAt = maxOf(
            timetableEntry?.updatedAt ?: 0L,
            balance?.fetchedAt ?: 0L,
            latestTodoCacheAt(),
        ).takeIf { it > 0L } ?: now

        return WidgetSnapshotBuilder.build(
            todayCells = todayCells,
            hasTimetableCache = timetableEntry != null,
            config = config,
            now = now,
            balance = balance,
            lowThreshold = threshold,
            todos = todos,
            hasTodoCache = hasAnyTodoCache(semesterDm),
            weekText = "第 $week 周",
            day = SemesterCalc.dayOfWeek(now),
            updatedAt = updatedAt,
            shower = shower,
        )
    }

    /** 课表缓存 key：与 JwRepository.timetable 写入的完全一致。 */
    private fun timetableKey(semesterDm: String, week: Int) = "jw.timetable.$semesterDm.w$week"

    /** 待办「有缓存」的判定：考试 / 电费 / 学习通任一来源有落盘缓存即可。 */
    private fun hasAnyTodoCache(semesterDm: String): Boolean {
        val entities = ServiceLocator.entities
        if (semesterDm.isNotBlank() &&
            entities.read("jw.exams.$semesterDm", ExamsData.serializer()) != null
        ) {
            return true
        }
        val electric = ServiceLocator.electricRepository
        if (electric.cachedFirstRoom()?.roomVerify
                ?.let { electric.cachedBalance(it) != null } == true
        ) return true
        return ServiceLocator.xxtRepository.cached() != null
    }

    /** 学习通快照的同步时间（用于角标；考试/电费的落盘时间已在各自条目里）。 */
    private fun latestTodoCacheAt(): Long =
        ServiceLocator.xxtRepository.cached()?.syncedAt ?: 0L
}
