package com.union.campus.widget

import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.NowTomorrowResolver
import com.union.campus.domain.ResolverSnapshot
import com.union.campus.domain.TimetableScheduleConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 小组件数据装配：与今天页共用 [NowTomorrowResolver] 同一套定位
 * （现行教务学期 + 既有周锚点，不再优先课表页浏览学期）。
 *
 * 取数顺序：先读对应周的本地缓存；明天那周缓存缺失且教务已绑定时，
 * 经仓库既有周缓存路径拉一次进缓存（命中不联网，未命中走网络，与课表页邻周预取同路），
 * 再读缓存构建快照。预取失败不清空已渲染快照——本次用已有缓存构建（取不到则明天标未同步），
 * 电费/洗浴各自兜错互不影响。跨学期（明天属下学期）只读缓存不联网拉：仓库 timetable
 * 拉下学期第 1 周会经 saveWeekStart 改写全局周锚点，当天仍按旧学期算周次会立刻错位；
 * 下学期未同步就标未同步，不改锚点既有写入语义。
 */
object WidgetDataLoader {

    /**
     * 读取缓存并构建快照。所有读取都各自兜错：一块失败不影响其它块。
     *
     * @param now 交给纯函数构建器的「当前时间」，便于测试注入。
     */
    suspend fun load(now: Long = System.currentTimeMillis()): WidgetSnapshot {
        val settings = ServiceLocator.settings
        val jw = ServiceLocator.jwRepository
        val config = TimetableScheduleConfig.fromStored(
            jLate = settings.timetableJLate.first(),
            fallbackValue = settings.timetableFallbackGroup.first(),
        )
        // 统一口径：定位学期只认现行教务学期（缺失由解析器按月份估算）；浏览学期只进快照备查、不参与定位。
        val snapshot = ResolverSnapshot(
            currentSemesterDm = settings.currentSemesterDm.first(),
            timetableSemesterDm = settings.timetableSemesterDm.first(),
            firstWeekStartMs = settings.firstWeekStart.first(),
            scheduleConfig = config,
        )

        // 预取明天那周：目标由解析器按今天那周的 maxWeek 推导；缓存已有则不联网。
        runCatching {
            val (todaySemester, todayWeek) = NowTomorrowResolver.todayTarget(snapshot, now)
            val todayCached = jw.cachedTimetable(todaySemester, todayWeek)
            val (tomorrowSemester, tomorrowWeek) =
                NowTomorrowResolver.tomorrowTarget(snapshot, now, todayCached)
            val tomorrowCached = if (tomorrowSemester == todaySemester && tomorrowWeek == todayWeek) {
                todayCached
            } else {
                jw.cachedTimetable(tomorrowSemester, tomorrowWeek)
            }
            // 跨学期明天只读缓存（见类注释）；同学期跨周/同周缺失才经仓库拉取进缓存。
            if (tomorrowCached == null && tomorrowSemester == todaySemester && jw.isBound()) {
                jw.timetable(tomorrowSemester, tomorrowWeek, forceRefresh = false)
            }
        }.exceptionOrNull()?.let { error ->
            if (error is CancellationException) throw error
        }

        val resolution = NowTomorrowResolver.resolve(snapshot, now) { semesterDm, week ->
            jw.cachedTimetable(semesterDm, week)
        }

        // 电费：只读缓存（不看 TTL，宁旧勿空）；没绑定或没同步过则为 null。
        val (balance, threshold) = runCatching {
            val electric = ServiceLocator.electricRepository
            val room = electric.cachedRoom()
            (room?.let { electric.cachedBalance(it.roomVerify) ?: ElectricBalance(
                it.roomVerify, it.fullName, "", "", "", fetchedAt = 0L,
            ) }) to
                settings.lowElectricThreshold.first()
        }.getOrDefault(null to 20)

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

        // 待办：纯缓存口径（不联网），与今天页同源同开关；取数失败只影响待办区块，空列表如实展示。
        val todos = runCatching {
            ServiceLocator.todoRepository.cachedTodos(now).items
        }.getOrDefault(emptyList())

        return WidgetSnapshotBuilder.build(
            resolution = resolution,
            now = now,
            balance = balance,
            lowThreshold = threshold,
            weekText = "第 ${resolution.today.week} 周",
            day = resolution.today.day,
            shower = shower,
            todos = todos,
        )
    }

}
