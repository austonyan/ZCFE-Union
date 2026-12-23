package com.union.campus.data.repo

import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.core.runAccountCheck
import com.union.campus.data.remote.jw.JwClient
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.data.store.SettingsStore
import com.union.campus.data.store.cachedOrFetch
import com.union.campus.domain.AcademicProgressCategory
import com.union.campus.domain.AcademicProgressData
import com.union.campus.domain.AdministrativeClassEntry
import com.union.campus.domain.ClassTimetableEntry
import com.union.campus.domain.CourseCell
import com.union.campus.domain.CourseSearchEntry
import com.union.campus.domain.DayCourses
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.EvaluationForm
import com.union.campus.domain.Exam
import com.union.campus.domain.ExamsData
import com.union.campus.domain.FreeClassroom
import com.union.campus.domain.Grade
import com.union.campus.domain.GradeBand
import com.union.campus.domain.GradesData
import com.union.campus.domain.JwNotice
import com.union.campus.domain.RemainingCourse
import com.union.campus.domain.SchoolCalendar
import com.union.campus.domain.SectionTime
import com.union.campus.domain.Semester
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.SemesterGradeEntry
import com.union.campus.domain.SemesterGradePoint
import com.union.campus.domain.StudentRecord
import com.union.campus.domain.TeachingBuilding
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TrainingCourse
import com.union.campus.domain.buildGradeTrend
import com.union.campus.domain.gradeBandOf
import com.union.campus.domain.semesterTrendLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 教务仓库：CAS 会话管理 + H5 读接口 + 缓存。
 * 教务在校园网内才可达；本仓库对不可达情形返回明确错误，UI 呈现对应空态。
 */
class JwRepository internal constructor(
    private val client: JwClient,
    private val store: EntityCache,
    private val credentials: CredentialAccess,
    private val settings: JwRepositorySettings,
) {
    constructor(client: JwClient, store: EntityStore, credentials: CredentialStore, settings: SettingsStore) :
        this(client, store, credentials, JwSettingsStoreAccess(settings))

    private val parse = Parse

    // 班级课表读取器只接触查询与实体缓存，没有 SettingsStore，不能改写自有周次锚点。
    private val classTimetableQueries = ClassTimetableQueries(
        store = store,
        request = { action, params -> client.h5Call(action, params) },
        semesterName = { dm ->
            try {
                semesterList().firstOrNull { it.dm == dm }?.name.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                throw e
            } catch (_: Exception) {
                ""
            }
        },
    )

    // 搜索词及分页结果不落盘；展开也不缓存，不接触现有班级/课表缓存与周次锚点。
    private val courseSearchQueries = CourseSearchQueries(
        search = client::searchTeachingClasses,
        expand = client::classesByTeachingClass,
    )

    private val schoolCalendarQueries = SchoolCalendarQueries(
        store = store,
        request = { semesterDm -> client.schoolCalendar(semesterDm) },
    )

    private val _sessionState = MutableStateFlow(SessionState.UNKNOWN)
    val sessionState: StateFlow<SessionState> = _sessionState

    enum class SessionState { UNKNOWN, VALID, EXPIRED, NOT_BOUND }

    private var connected: Boolean = false
    private val todoSessionIdentity = RepositorySessionIdentity()

    /** 来源身份的一致快照；登录/退登过渡期不可用于待办缓存。 */
    internal fun todoSessionToken(): RepositorySessionToken? =
        todoSessionIdentity.snapshot { credentials.load().jwStudentNo }

    /**
     * 是否已连接：有学号即可用。启动时的会话恢复可能晚于页面或体检，
     * 这里在内存未连接时按已保存的 Cookie 补一次，避免已登录却显示未绑定。
     */
    fun isBound(): Boolean {
        val cred = credentials.load()
        if (cred.jwStudentNo.isBlank()) return false
        if (!connected) restoreSession()
        return connected
    }

    fun restoreSession() {
        val cred = credentials.load()
        if (cred.jwCookie.isNotBlank()) {
            client.cookieJar.restore(
                listOf(
                    okhttp3.Cookie.Builder()
                        .name("JSESSIONID")
                        .value(cred.jwCookie)
                        .domain("jw.zzife.edu.cn")
                        .build(),
                ),
            )
            client.studentNo = cred.jwStudentNo
            connected = cred.jwStudentNo.isNotBlank()
            _sessionState.value = if (connected) SessionState.UNKNOWN else SessionState.NOT_BOUND
        } else {
            _sessionState.value = SessionState.NOT_BOUND
        }
    }

    /** 拉取 CAS 图形验证码（失败时由调用方提示）。 */
    suspend fun captchaImage(studentNo: String): ByteArray = client.fetchCaptchaImage(studentNo)

    /** CAS 登录：成功后保存 Cookie + 学号。 */
    suspend fun login(studentNo: String, password: String, captcha: String = ""): Unit = todoSessionIdentity.transition {
        client.login(studentNo, password, captcha)
        // authserver 与 jw 都可能写 JSESSIONID；持久化教务域上的那个
        val cookie = client.cookieJar.snapshot().firstOrNull {
            it.name == "JSESSIONID" && it.domain.endsWith("jw.zzife.edu.cn")
        } ?: client.cookieJar.snapshot().firstOrNull { it.name == "JSESSIONID" }
        credentials.update { it.copy(
            jwStudentNo = studentNo,
            jwCookie = cookie?.value ?: "",
            jwPassword = password,
        ) }
        client.studentNo = studentNo
        connected = true
        _sessionState.value = SessionState.VALID
        // 换账号后不能复用上一个账号的课表/成绩/学籍缓存
        store.removeByPrefix("jw.")
        // 用教务返回的“当前学期”校正本地学期，避免猜成 20261（未来学期）导致课表为空
        runCatching { syncCurrentSemester() }
    }

    suspend fun logout() = todoSessionIdentity.transition {
        credentials.update { it.copy(jwStudentNo = "", jwCookie = "", jwPassword = "") }
        client.cookieJar.clear()
        store.removeByPrefix("jw.")
        settings.setCurrentSemesterDm("")
        connected = false
        _sessionState.value = SessionState.NOT_BOUND
    }

    /** 会话体检：区分未绑定、登录失效与网络/上游异常。 */
    suspend fun checkAccount(): AccountCheck = runAccountCheck(bound = isBound()) {
        semesterList(forceRefresh = true)
        AccountCheck(AccountCheckState.OK)
    }

    /** 会话保活/探测：getxnxq_xl。 */
    suspend fun probe(): Boolean = checkAccount().isOk

    /** 原始 H5 调用（选课/评教等未封装接口使用）。 */
    suspend fun rawCall(action: String, params: Map<String, String> = emptyMap()): kotlinx.serialization.json.JsonElement =
        client.h5Call(action, params)

    // ---------------- 基础字典 ----------------

    suspend fun semesterList(forceRefresh: Boolean = false): List<Semester> {
        val cacheKey = "jw.semesters"
        val cached = store.read(cacheKey, ListSerializer(Semester.serializer()))
        val cachedFresh = cached != null && fresh(cached.updatedAt, CacheTtl.CALENDAR)
        if (!forceRefresh) {
            usableSemesterCache(cached?.data, cachedFresh)?.let { return it }
        }
        val element = client.h5Call("getxnxq_xl")
        val fetched = parseSemesters(element)
        // 空字典只会是本次响应异常：不落盘，避免 30 天内把未知冒充已知空（成绩聚合会恒空、全页零已修）。
        if (fetched.isNotEmpty()) {
            store.write(cacheKey, ListSerializer(Semester.serializer()), fetched)
            return fetched
        }
        // 重新拉取返回空时，回退到旧的非空缓存，而不是把「过期缓存存在但本次响应异常」当成已知空。
        return resolveSemesterList(fetched, cached?.data)
    }

    private fun parseSemesters(element: JsonElement): List<Semester> {
        val arr = parse.array(element) ?: return emptyList()
        return parse.objects(arr).mapNotNull { obj ->
            val dm = parse.str(obj, "dm", "xnxq", "xnxqdm")
            val mc = parse.str(obj, "mc", "xnxqmc", "name").ifBlank {
                if (dm.length >= 5) "${dm.take(4)}-${dm.drop(4).toIntOrNull() ?: 0}学期" else dm
            }
            if (dm.isBlank()) null else Semester(dm, mc, parse.str(obj, "dqxq") == "1")
        }.distinctBy { it.dm }
    }

    /** 当前学期代码：优先本地保存，否则从教务学期列表里取 dqxq=1 的学期。 */
    suspend fun currentSemesterDm(): String {
        val saved = settings.currentSemesterDm.first()
        if (saved.isNotBlank()) return saved
        if (!isBound()) return SemesterCalc.guessSemesterDm()
        return syncCurrentSemester()
    }

    /** 从教务学期列表同步“当前学期”，写入本地设置。 */
    suspend fun syncCurrentSemester(): String {
        val fallback = SemesterCalc.guessSemesterDm()
        val current = try {
            val list = semesterList(forceRefresh = true)
            list.firstOrNull { it.isCurrent }?.dm
                ?: list.firstOrNull { it.dm == fallback }?.dm
                ?: list.firstOrNull()?.dm
                ?: fallback
        } catch (_: AppError) {
            // 网络/会话异常时不要写入猜测值，下次进入再尝试同步
            return fallback
        }
        settings.setCurrentSemesterDm(current)
        return current
    }

    suspend fun sectionTimes(): List<SectionTime> {
        val cacheKey = "jw.sectiontimes"
        val cached = store.read(cacheKey, ListSerializer(SectionTime.serializer()))
        if (cached != null) return cached.data
        val element = try {
            client.h5Call("getZxsj")
        } catch (_: AppError) {
            return defaultSectionTimes()
        }
        val arr = parse.array(element)
        val times = parse.objects(arr).mapIndexedNotNull { i, obj ->
            val start = parse.str(obj, "kssj", "start", "sj1", "d1")
            val end = parse.str(obj, "jssj", "end", "sj2", "d2")
            val no = parse.int(obj, "jc", "jcxx", "no", "id").takeIf { it > 0 } ?: (i + 1)
            if (start.isBlank()) null else SectionTime(no, start, end)
        }
        val result = times.ifEmpty { defaultSectionTimes() }
        store.write(cacheKey, ListSerializer(SectionTime.serializer()), result)
        return result
    }

    private fun defaultSectionTimes(): List<SectionTime> = listOf(
        SectionTime(1, "08:20", "09:05"),
        SectionTime(2, "09:15", "10:00"),
        SectionTime(3, "10:20", "11:05"),
        SectionTime(4, "11:15", "12:00"),
        SectionTime(5, "14:30", "15:15"),
        SectionTime(6, "15:25", "16:10"),
        SectionTime(7, "16:30", "17:15"),
        SectionTime(8, "17:25", "18:10"),
        SectionTime(9, "18:30", "19:15"),
        SectionTime(10, "19:25", "20:10"),
    )

    // ---------------- 校历 ----------------

    /** 某学期校历；缓存优先（与 grades/exams 同口径，无 TTL），forceRefresh 绕过缓存重拉。 */
    suspend fun schoolCalendar(semesterDm: String, forceRefresh: Boolean = false): SchoolCalendar =
        schoolCalendarQueries.schoolCalendar(
            semesterDm.ifBlank { currentSemesterDm() },
            forceRefresh,
        )

    /** 只读缓存：某学期校历快照（不打网络），供页面失败时保留上次内容。 */
    fun cachedSchoolCalendar(semesterDm: String): SchoolCalendar? =
        schoolCalendarQueries.cached(semesterDm)

    // ---------------- 课表 ----------------

    suspend fun timetable(semesterDm: String, week: Int, forceRefresh: Boolean = false): TimetableData {
        val sem = semesterDm.ifBlank { currentSemesterDm() }
        val explicitWeek = week > 0
        val cacheKey = "jw.timetable.$sem.w$week"
        if (explicitWeek && !forceRefresh) {
            store.read(cacheKey, TimetableData.serializer())?.let { return it.data }
        }
        val params = buildMap {
            put("xnxq", sem)
            if (explicitWeek) put("week", week.toString())
        }
        val element = client.h5Call("mycourseschedule", params)
        val semesterName = runCatching {
            semesterList().firstOrNull { it.dm == sem }?.name
        }.getOrNull().orEmpty()
        val data = parseTimetableData(element, sem, if (explicitWeek) week else 0, semesterName)
        if (data.week > 0) {
            store.write("jw.timetable.$sem.w${data.week}", TimetableData.serializer(), data)
        }
        saveWeekStart(data)
        return data
    }

    /**
     * 只读缓存：某学期某周的自有课表（不打网络，键与 [timetable] 写入的完全一致）。
     * 学期/周次对不上缓存数据时返回 null，供今天/明天解析器区分「缺失」与「已加载为空」。
     */
    fun cachedTimetable(semesterDm: String, week: Int): TimetableData? {
        if (semesterDm.isBlank() || week <= 0) return null
        return store.read("jw.timetable.$semesterDm.w$week", TimetableData.serializer())?.data
            ?.takeIf { it.semesterDm == semesterDm && it.week == week }
    }

    /** 年级下的全量行政班列表；搜索由页面本地过滤，不上传搜索关键字。 */
    suspend fun classList(
        semesterDm: String,
        gradeYear: String,
        forceRefresh: Boolean = false,
    ): List<ClassTimetableEntry> = classTimetableQueries.classList(
        semesterDm.ifBlank { currentSemesterDm() }, gradeYear, forceRefresh,
    )

    /** 班级课表与自有课表分键缓存；本路径禁止调用 saveWeekStart。 */
    suspend fun timetableByClass(
        semesterDm: String,
        week: Int,
        classCode: String,
        forceRefresh: Boolean = false,
    ): TimetableData = classTimetableQueries.timetableByClass(
        semesterDm.ifBlank { currentSemesterDm() }, week, classCode, forceRefresh,
    )

    /**
     * 单个关键词同时交由教务搜索课程名/教师名，返回教学班层级；不保存关键词或搜索结果。
     * 页码从 1 开始，每页固定 10 条；无总数，调用方遇到空页才结束（不能按不足 10 条推断）。
     */
    suspend fun searchTeachingClasses(
        semesterDm: String,
        keyword: String,
        page: Int = 1,
    ): List<CourseSearchEntry> {
        // 必须先短路，连 currentSemesterDm 的潜在学期查询也不能触发。
        if (keyword.isBlank()) return emptyList()
        return courseSearchQueries.searchTeachingClasses(semesterDm.ifBlank { currentSemesterDm() }, keyword, page)
    }

    /** 展开搜索行对应的行政班；teachingClassCode 必须来自 skbj，选中后用返回 code 查班级课表。 */
    suspend fun classesByTeachingClass(
        semesterDm: String,
        teachingClassCode: String,
    ): List<AdministrativeClassEntry> {
        if (teachingClassCode.isBlank()) throw AppError.Validation("请选择教学班")
        return courseSearchQueries.classesByTeachingClass(semesterDm.ifBlank { currentSemesterDm() }, teachingClassCode)
    }

    /** 用教务返回的“本周周一”反推第一周周一，供本地周次计算使用。 */
    private suspend fun saveWeekStart(data: TimetableData) {
        if (data.weekStart.isBlank() || data.week <= 0) return
        val start = firstWeekStart(data.weekStart, data.week) ?: return
        settings.setFirstWeekStart(start)
    }

    private fun firstWeekStart(weekStart: String, week: Int): Long? {
        val date = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).parse(weekStart)
        }.getOrNull() ?: return null
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_MONTH, -7 * (week - 1))
        return cal.timeInMillis
    }


    // ---------------- 成绩 ----------------

    suspend fun grades(semesterDm: String, effective: Boolean, forceRefresh: Boolean = false): GradesData {
        val cacheKey = "jw.grades.$semesterDm.${if (effective) 1 else 0}"
        if (!forceRefresh) {
            store.read(cacheKey, GradesData.serializer())?.let { return it.data }
        }
        val element = client.h5Call(
            "MyCourseScore",
            mapOf("xnxq" to semesterDm, "type" to if (effective) "1" else "0"),
        )
        val arr = parse.array(element)
        val list = parse.objects(arr).map { g ->
            Grade(
                courseCode = parse.str(g, "kcdm", "courseCode"),
                courseName = parse.str(g, "kcmc", "courseName").ifBlank { "未知课程" },
                credits = parse.str(g, "xf", "credit", "学分"),
                score = parse.str(g, "kscj", "cj", "score", "zpj"),
                gpa = parse.str(g, "jd", "jidian", "gpa"),
                category = parse.str(g, "kclb", "type", "kcxz"),
                // 保留整行原始字段：考核方式等字段因学期/接口版本而异，不在这里逐个点名。
                raw = g.keys.associateWith { key -> (g[key] as? JsonPrimitive)?.content.orEmpty() }
                    .filterValues { it.isNotBlank() },
            )
        }
        val data = GradesData(semesterDm, effective, list, now())
        store.write(cacheKey, GradesData.serializer(), data)
        return data
    }

    // ---------------- 学业进展 ----------------

    suspend fun academicProgress(forceRefresh: Boolean = false): AcademicProgressData {
        // v2 使旧 takenCredits 字段缓存失效，避免把当前应修静默解码成默认 0。
        val cacheKey = "jw.progress.v2"
        // 官方「入学以来修读情况」：当前应修/已获/未获，不计算毕业要求。鉴权错误原样上抛。
        return store.cachedOrFetch(
            cacheKey, AcademicProgressData.serializer(), CacheTtl.STUDENT_RECORD, forceRefresh,
        ) {
            parseAcademicProgressData(client.h5Call("getXqjs"), now())
        }
    }

    /** 严格只读缓存：即使过期也返回快照，今日待办/小组件不能从这里触发网络。 */
    fun cachedAcademicProgress(): AcademicProgressData? =
        store.read("jw.progress.v2", AcademicProgressData.serializer())?.data

    suspend fun trainingPlan(forceRefresh: Boolean = false): List<TrainingCourse> {
        val cacheKey = "jw.trainingPlan.v2"
        val serializer = ListSerializer(TrainingCourse.serializer())
        return store.cachedOrFetch(cacheKey, serializer, CacheTtl.STUDENT_RECORD, forceRefresh) {
            // 仅 getPyfa 需要 yhzh -> 大小写敏感 userID 映射，仍与通用 userid/userId/yhzh 并存。
            // loginId 在 fetch 内求值，保持与原实现相同的求值时机（仅回源时读取）。
            val loginId = credentials.load().jwStudentNo.ifBlank { client.studentNo }
            parseTrainingPlanCourses(client.h5Call("getPyfa", mapOf("userID" to loginId)))
        }
    }

    /** 严格只读 v2 分组方案缓存，不读旧漏参造成的空方案。 */
    fun cachedTrainingPlan(): List<TrainingCourse>? =
        store.read("jw.trainingPlan.v2", ListSerializer(TrainingCourse.serializer()))?.data

    /**
     * 全学期 type=1 有效成绩的及格课程名；复用 [grades] 缓存优先语义，不发原始成绩请求。
     * 与成绩页同用 gradeBandOf（含补考后有效及格、等级制及绩点回退），不计算学分差集。
     * 这里没有 forceRefresh 参数：今日页强刷方案/修读数据，但已修名称仍按有效成绩缓存优先。
     *
     * 严格完整语义（今日待办落后判定）：任一学期请求失败或学期字典为空都整体抛错，
     * 调用方据此走缓存/当前未获退路，不能拿部分或空集合冒充完整已获集合误报落后。
     * 各学期并行拉取（分批限流），语义与旧串行实现一致，只缩短完整聚合耗时。
     */
    suspend fun earnedCourseNames(): Set<String> {
        val semesters = earnedSemesters()
        val results = fetchEffectiveGrades(semesters, fetch = { dm -> grades(dm, effective = true) })
        return academicEarnedCourseNamesStrict(semesters.size, results)
    }

    /**
     * 学业进展页的单次全学期聚合：同一次 [fetchEffectiveGrades] 同时产出「已修」快照与逐学期趋势，
     * 页面不再为趋势发第二次全学期成绩请求。
     *
     * 已修逐学期隔离失败，成功学期的及格名即时并入并回报；全部学期失败（含字典为空）时
     * earned 为 null，页面保留 null 的零 tag 降级。打标是肯定性结论（命中即确实已过），
     * 部分集合不会误打任何 tag；抽屉计数与逐行 tag 同源同口径。
     *
     * 趋势同样逐学期增量回报，失败学期在最终 trend 中保留 failed 缺口点；
     * 全部失败时 trend 为全缺口列表（不冒充有数据），缓存由调用方自行保留。
     */
    suspend fun progressGradeAggregate(
        onSemesterEarnedNames: suspend (Set<String>) -> Unit = {},
        onSemesterGradePoint: suspend (SemesterGradePoint) -> Unit = {},
    ): ProgressGradeAggregate {
        val semesters = earnedSemesters()
        return aggregateProgressGrades(
            semesters = semesters,
            fetch = { dm -> grades(dm, effective = true) },
            onSemesterEarnedNames = onSemesterEarnedNames,
            onSemesterGradePoint = onSemesterGradePoint,
        )
    }

    private suspend fun earnedSemesters(): List<Semester> =
        semesterList().filter { it.dm.isNotBlank() }.distinctBy { it.dm }

    /**
     * 只读全部学期的有效成绩缓存。任一学期缺缓存/误存原始成绩则返回 null，
     * 不能把不完整快照当空集合，否则培养方案会把已获课误报成落后。旧缓存不因 TTL 触网。
     */
    fun cachedEarnedCourseNames(): Set<String>? = readCachedAcademicEarnedCourseNames(store)

    /**
     * 严格只读各学期有效成绩缓存并构建趋势。全部学期缓存齐全才返回非 null；
     * 缺失、原始成绩误存或学期错位都返回 null，不拿部分快照冒充完整趋势。
     */
    fun cachedGradeTrend(): List<SemesterGradePoint>? = readCachedGradeTrend(store)

    // ---------------- 考试 ----------------

    /**
     * 只读缓存：某学期考试安排（不打网络）。key 与 [exams] 一致；考试页每次刷新都会
     * 更新这条缓存，桌面小组件的考试倒计时从这里读；缓存过期后也照样展示。
     */
    fun cachedExams(semesterDm: String): ExamsData? {
        if (semesterDm.isBlank()) return null
        return store.read("jw.exams.$semesterDm", ExamsData.serializer())?.data
    }

    suspend fun exams(semesterDm: String, forceRefresh: Boolean = false): ExamsData {
        val cacheKey = "jw.exams.$semesterDm"
        if (!forceRefresh) {
            store.read(cacheKey, ExamsData.serializer())?.let { return it.data }
        }
        val element = client.h5Call("getAllExam", mapOf("xnxq" to semesterDm))
        val arr = parse.array(element)
        val list = parse.objects(arr).mapIndexed { i, e ->
            Exam(
                id = parse.str(e, "ksapid", "id").ifBlank { "exam_$i" },
                courseName = parse.str(e, "kcmc", "course").ifBlank { "未知课程" },
                time = parse.str(e, "kssj", "sjsj", "time").ifBlank { "时间待定" },
                location = parse.str(e, "ksdd", "cdmc", "room").ifBlank { "以教务通知为准" },
                seatNo = parse.str(e, "zwh", "seat", "zwh_"),
                note = parse.str(e, "bz", "ksxz", "note"),
            )
        }
        val data = ExamsData(semesterDm, list, now())
        store.write(cacheKey, ExamsData.serializer(), data)
        return data
    }

    // ---------------- 评教 ----------------

    /**
     * 待评列表：**每次调用都会请求教务**（本仓库没有评教的落盘缓存）。
     *
     * 聚合待办的调用方不要把它当“读缓存”：只在用户显式刷新今天页时才请求，
     * 平时用上一次的结果，避免每次重建页面都打一次教务。
     */
    suspend fun pendingEvaluations(): List<EvaluationItem> =
        parseEvaluationItems(client.h5Call("getJxpj_wjs"))

    suspend fun evaluationQuestions(item: EvaluationItem): EvaluationForm {
        val params = evaluationCourseParams(item)
        if (!hasCoreEvaluationIds(item)) throw AppError.Validation("课程评教信息不完整")
        val response = client.h5Call("getJxpjnr", params)
        return parseEvaluationForm(response)
    }

    suspend fun submitEvaluation(
        item: EvaluationItem,
        form: EvaluationForm,
        answers: Map<String, String>,
    ) {
        // This is a one-shot write. Never retry after a network-ambiguous result.
        val studentNo = credentials.load().jwStudentNo
        val payload = buildEvaluationSubmissionJson(item, form, answers, studentNo)
        val response = client.h5Call("submitJxpj", buildEvaluationRequestParams(payload), allowRetry = false)
        val reply = parseEvaluationSubmissionReply(response)
            ?: throw AppError.Upstream("教务未确认评价提交结果")
        if (reply.flag != "1") {
            throw EvaluationSubmissionRejected(reply.message.ifBlank { "教务未接受本次评价" })
        }
    }

    // ---------------- 学籍 ----------------

    suspend fun studentRecord(forceRefresh: Boolean = false): StudentRecord {
        val cacheKey = "jw.record"
        return store.cachedOrFetch(
            cacheKey, StudentRecord.serializer(), CacheTtl.STUDENT_RECORD, forceRefresh,
        ) {
            // loginId 在 fetch 内求值，保持与原实现相同的求值时机（仅回源时读取）。
            val loginId = credentials.load().jwStudentNo.ifBlank { client.studentNo }
            // 教务要求 loginId；只传 other=1 会返回空 resultSet
            val element = client.h5Call("MyXjda", mapOf("loginId" to loginId))
            parseStudentRecordData(element, loginId)
        }
    }

    // ---------------- 通知 ----------------

    suspend fun notices(forceRefresh: Boolean = false): List<JwNotice> {
        val cacheKey = "jw.notices.v2"
        if (!forceRefresh) {
            val cached = store.read(cacheKey, ListSerializer(JwNotice.serializer()))
            if (cached != null && fresh(cached.updatedAt, CacheTtl.NOTICES)) return cached.data
        }
        // 两路组成同一份通知快照；任一路失败都不能伪装成成功空结果，
        // 也不能用不完整快照覆盖旧缓存。错误（包括会话失效）交给界面呈现。
        val news = run {
            val element = client.h5Call("edunews")
            parse.objects(parse.array(element)).mapIndexed { i, n ->
                JwNotice(
                    id = "news_$i",
                    title = parse.str(n, "title", "newstitle", "bt").ifBlank { "教务公告 ${i + 1}" },
                    date = parse.str(n, "time", "createtime", "rq", "fbsj"),
                    source = parse.str(n, "source", "fbr", "dept").ifBlank { "教务科" },
                    kind = "news",
                    body = parse.str(n, "content", "nr", "body"),
                )
            }
        }
        val changes = run {
            val element = client.h5Call("MyTkXx")
            parse.objects(parse.array(element)).mapIndexed { i, n ->
                val kc = parse.str(n, "kc", "kcmc")
                val tklx = parse.str(n, "tklx", "lx").ifBlank { "调课" }
                val details = parse.objects(n["tknr"] as? kotlinx.serialization.json.JsonArray)
                    .mapNotNull { d ->
                        val item = parse.str(d, "tkxm", "xm")
                        val from = parse.str(d, "tkq", "q")
                        val to = parse.str(d, "tkh", "h")
                        if (item.isBlank()) null
                        else "$item: $from" + if (to.isNotBlank() && to != from) " → $to" else ""
                    }
                val body = buildString {
                    val campus = parse.str(n, "skbjgc")
                    if (campus.isNotBlank()) appendLine(campus)
                    val bz = parse.str(n, "bz", "tkyy")
                    if (bz.isNotBlank()) appendLine(bz)
                    append(details.joinToString("\n"))
                }.trim()
                JwNotice(
                    id = "change_$i",
                    title = if (kc.isBlank()) "${tklx}通知" else "$kc · $tklx",
                    date = parse.str(n, "tksj", "tkrq", "time", "createtime", "rq"),
                    source = "调课",
                    kind = "change",
                    body = body,
                )
            }
        }
        val result = (news + changes).take(20)
        // 两路成功的空列表同样是权威结果，不能在下次读缓存时复活旧通知。
        store.write(cacheKey, ListSerializer(JwNotice.serializer()), result)
        return result
    }

    // ---------------- 空闲教室 ----------------

    private val classroomQueries = ClassroomQueries(::fetchFreeClassrooms)

    suspend fun teachingBuildings(): List<TeachingBuilding> {
        val element = client.h5Call("GetJxlbyXQ", mapOf("flag" to "1"))
        return parseTeachingBuildings(element)
    }

    /**
     * 空闲教室。
     * `jxl` 必须是楼栋代码（教学楼接口返回的 dm，如 11），传楼栋名称会返回空响应。
     * 响应结构：`{"result":{"zdjc":"10","jsxx":[{jsmc,jsrl,jslxmc,sfkx}]}}`。
     */
    suspend fun freeClassrooms(date: String, buildingCode: String): List<FreeClassroom> {
        if (buildingCode.isBlank()) return emptyList()
        val session = todoSessionToken() ?: throw AppError.AuthExpired(AppError.Module.JW)
        val rooms = classroomQueries.query(session, date, buildingCode)
        if (session != todoSessionToken()) throw AppError.AuthExpired(AppError.Module.JW)
        return rooms
    }

    private suspend fun fetchFreeClassrooms(date: String, buildingCode: String): List<FreeClassroom> {
        val element = try {
            client.h5Call("getJsxx", mapOf("rq" to date, "jxl" to buildingCode))
        } catch (e: AppError.Upstream) {
            // 部分楼栋/日期上游返回空 body，视为“没有空闲教室”而不是协议错误
            if (e.debugDetail?.contains("空响应") == true) return emptyList()
            throw e
        }
        return parseFreeClassrooms(element)
    }

    suspend fun clearModuleCache() {
        store.removeByPrefix("jw.")
    }

    private fun fresh(updatedAt: Long, ttl: Long) = System.currentTimeMillis() - updatedAt < ttl

    private fun now() = System.currentTimeMillis()
}

/**
 * 有效成绩并发拉取上限：服务端限流与会话容忍度未经真机验证，保守取 3（仍为分批并行，非旧串行 8 路）。
 * 提高前须先做真机压测确认；所有取数入口都必须复用这个常量，不得残留裸数字。
 */
internal const val EFFECTIVE_GRADES_CONCURRENCY = 3

/**
 * 分批并行拉取各学期有效成绩；单学期失败记为 [Result.failure] 不中断其余学期，取消照常上抛。
 * [fetch] 可注入以便纯 JVM 测试；结果顺序与 [semesters] 一致（chunk + awaitAll 保持块内顺序）。
 * [onSemesterLoaded] 在取数成功、该学期 Result 已定位为 success 之后独立回调（已移出取数 try），
 * 其异常只影响调用方展示，绝不把已成功的学期改判为 failure；回调中的 CancellationException 仍上抛。
 */
internal suspend fun fetchEffectiveGrades(
    semesters: List<Semester>,
    fetch: suspend (String) -> GradesData,
    onSemesterLoaded: suspend (GradesData) -> Unit = {},
): List<Result<GradesData>> = semesters.chunked(EFFECTIVE_GRADES_CONCURRENCY).flatMap { chunk ->
    coroutineScope {
        chunk.map { semester ->
            async(Dispatchers.IO) {
                val result = try {
                    Result.success(fetch(semester.dm))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (result.isSuccess) {
                    try {
                        onSemesterLoaded(result.getOrThrow())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // 回调异常不得改判取数结果：该学期仍是 success。
                    }
                }
                result
            }
        }.awaitAll()
    }
}

/** getXqjs 的 result 是对象而非列表，严格读取 xdqk，不递归误取别的数组。 */
internal fun parseAcademicProgressData(element: JsonElement, fetchedAt: Long = 0L): AcademicProgressData {
    val root = element as? JsonObject
    val result = root?.get("result") as? JsonObject ?: root ?: JsonObject(emptyMap())
    val categories = Parse.objects(result["xdqk"] as? JsonArray).map { category ->
        AcademicProgressCategory(
            name = academicProgressField(category, "lb", "name", "category"),
            courseCountRaw = academicProgressField(category, "kchjs"),
            currentRequiredCredits = academicProgressCredits(academicProgressField(category, "dqyxxf")),
            obtainedCredits = academicProgressCredits(academicProgressField(category, "dqyhxf")),
            notObtainedCredits = academicProgressCredits(academicProgressField(category, "dqwhxf")),
            remainingCourses = Parse.objects(category["hxxdkc"] as? JsonArray).mapNotNull { course ->
                parseAcademicCourse(course)?.let { parsed ->
                    RemainingCourse(
                        code = parsed.code,
                        name = parsed.name,
                        credits = parsed.credits,
                        category = parsed.category,
                        suggestedTermRaw = parsed.suggestedTermRaw,
                        raw = course.mapNotNull { (key, value) ->
                            (value as? JsonPrimitive)?.content?.takeUnless { it == "null" }?.let { key to it }
                        }.toMap(),
                    )
                }
            },
        )
    }
    return AcademicProgressData(
        gradeYearRaw = academicProgressField(result, "zxnj"),
        majorRaw = academicProgressField(result, "zxzy"),
        categories = categories,
        fetchedAt = fetchedAt,
    )
}

/**
 * getPyfa 真实结构：resultSet.llkc/sjhj[] 的父 xq 为学年学期，子 kc[] 分别为理论课/实践环节。
 * H5 无课码或已修标记，code 恒空；不解析 fxbj 为已修，不递归误取元数据里的课程数组。
 */
internal fun parseTrainingPlanCourses(element: JsonElement): List<TrainingCourse> {
    val body = (element as? JsonObject)?.get("resultSet") as? JsonObject ?: return emptyList()
    return listOf("llkc", "sjhj").flatMap { groupKey ->
        val isPractice = groupKey == "sjhj"
        Parse.objects(body[groupKey] as? JsonArray).flatMap { group ->
            val term = academicProgressField(group, "xq")
            Parse.objects(group["kc"] as? JsonArray).mapNotNull { course ->
                val name = academicProgressField(course, if (isPractice) "hjmc" else "kcmc")
                if (name.isBlank()) null
                else TrainingCourse(
                    name = name,
                    credits = academicProgressCredits(academicProgressField(course, "xf")),
                    category = academicProgressField(course, if (isPractice) "hjlb" else "kclb"),
                    suggestedTermRaw = term,
                    isPractice = isPractice,
                )
            }
        }
    }
}

/** 与成绩页相同的及格判定，只有 type=1 有效成绩进入名称集合。 */
internal fun academicEarnedCourseNames(data: List<GradesData>): Set<String> = data.asSequence()
    .filter { it.isEffective }
    .flatMap { it.grades.asSequence() }
    .filter { grade ->
        gradeBandOf(grade.score, grade.gpa) in setOf(GradeBand.Excellent, GradeBand.Good, GradeBand.Medium, GradeBand.Pass)
    }
    .map { it.courseName.trim() }
    .filter { it.isNotBlank() && it != "未知课程" }
    .toSet()

/**
 * 严格聚合（今日待办）：学期字典为空、结果数对不上或任一学期失败都整体抛错。
 * 失败时原样抛出该学期的异常，保留既有 AppError 类型供调用方分流；绝不返回部分/空集合。
 */
internal fun academicEarnedCourseNamesStrict(semesterCount: Int, results: List<Result<GradesData>>): Set<String> {
    if (semesterCount <= 0) {
        throw AppError.Upstream(
            detail = "学期字典为空，不能把空集合冒充完整已获集合",
            userMessage = "学期数据暂不可用，请稍后刷新",
        )
    }
    if (results.size != semesterCount) {
        throw AppError.Upstream(detail = "有效成绩学期数不完整", userMessage = "部分学期成绩暂不可用")
    }
    results.firstOrNull { it.isFailure }?.let { throw it.exceptionOrNull() ?: IllegalStateException("有效成绩不可用") }
    return academicEarnedCourseNames(results.mapNotNull { it.getOrNull() })
}

/**
 * 容忍聚合（学业进展打标）：只并入成功学期的及格名；无一成功（含字典为空）返回 null 表示不可用。
 * 部分集合只会被用于肯定打标（命中即已过），不会反推未修；null 保留页面零 tag 的降级语义。
 */
internal fun academicEarnedCourseNamesTolerant(results: List<Result<GradesData>>): Set<String>? {
    val successes = results.mapNotNull { it.getOrNull() }
    return if (successes.isEmpty()) null else academicEarnedCourseNames(successes)
}

/** 容忍聚合结果：names 为已并入的成功学期及格名；complete=true 表示全部学期成功（可精确计数）。 */
data class EarnedNamesSnapshot(val names: Set<String>, val complete: Boolean)

/**
 * 学业进展页单次全学期取数的结果：已修快照（全失败为 null）与逐学期趋势（失败学期保留缺口点）。
 * 两者来自同一次 [fetchEffectiveGrades]，趋势不会触发第二次全学期成绩请求。
 */
data class ProgressGradeAggregate(
    val earned: EarnedNamesSnapshot?,
    val trend: List<SemesterGradePoint>,
)

/**
 * 容忍聚合完整性快照：全成功 complete=true；部分成功 complete=false 且只并入成功项；
 * 无一成功（含空字典）返回 null（与 [academicEarnedCourseNamesTolerant] 不可用语义一致）。
 */
internal fun academicEarnedSnapshotTolerant(results: List<Result<GradesData>>): EarnedNamesSnapshot? {
    val successes = results.mapNotNull { it.getOrNull() }
    if (successes.isEmpty()) return null
    return EarnedNamesSnapshot(
        names = academicEarnedCourseNames(successes),
        complete = results.all { it.isSuccess },
    )
}

/**
 * 单次全学期聚合：一次 [fetchEffectiveGrades] 同时增量回报已修并集与趋势点，
 * 结束时用学期字典 + 结果补齐失败缺口。可注入 [fetch] 以便纯 JVM 回归（请求次数、失败隔离）。
 * 与 [JwRepository.progressGradeAggregate] 的取数语义完全一致，后者只注入真实 grades 请求。
 */
internal suspend fun aggregateProgressGrades(
    semesters: List<Semester>,
    fetch: suspend (String) -> GradesData,
    onSemesterEarnedNames: suspend (Set<String>) -> Unit = {},
    onSemesterGradePoint: suspend (SemesterGradePoint) -> Unit = {},
): ProgressGradeAggregate {
    // 累计集合：每学期只并入自身及格名，回调给当前并集，避免每次回调对已加载全部学期全量重算。
    val cumulative = linkedSetOf<String>()
    val results = fetchEffectiveGrades(
        semesters,
        fetch = fetch,
        onSemesterLoaded = { data ->
            val snapshot = synchronized(cumulative) {
                cumulative.addAll(academicEarnedCourseNames(listOf(data)))
                cumulative.toSet()
            }
            onSemesterEarnedNames(snapshot)
            gradeTrendPoint(data)?.let { onSemesterGradePoint(it) }
        },
    )
    return ProgressGradeAggregate(
        earned = academicEarnedSnapshotTolerant(results),
        trend = progressGradeTrend(semesters, results),
    )
}

/** 单学期趋势点：成功但 0 门成绩返回 null（该学期不进入趋势），与 [buildGradeTrend] 同口径。 */
internal fun gradeTrendPoint(data: GradesData): SemesterGradePoint? =
    buildGradeTrend(
        listOf(
            SemesterGradeEntry(
                semesterDm = data.semesterDm,
                label = semesterTrendLabel(data.semesterDm),
                data = data,
            ),
        ),
    ).firstOrNull()

/**
 * 最终趋势：按学期字典请求顺序取结果，成功学期数值化、失败学期保留 failed 缺口点；
 * 结果数不足时同样按缺口处理，不把缺失结果当成已知空学期。
 */
internal fun progressGradeTrend(
    semesters: List<Semester>,
    results: List<Result<GradesData>>,
): List<SemesterGradePoint> = buildGradeTrend(
    semesters.mapIndexed { index, semester ->
        SemesterGradeEntry(
            semesterDm = semester.dm,
            label = semesterTrendLabel(semester.dm),
            data = results.getOrNull(index)?.getOrNull(),
        )
    },
)

/** 学期字典缓存可用性：空列表不是已知空（多半是异常响应），必须视为未命中以便重拉且不落盘。 */
internal fun usableSemesterCache(data: List<Semester>?, fresh: Boolean): List<Semester>? =
    data?.takeIf { it.isNotEmpty() && fresh }

/**
 * 学期字典取数决策：fresh 非空取 fresh；fresh 空但旧缓存非空回退旧缓存；皆空返空。
 * 空字典不落盘由调用方（[JwRepository.semesterList]）保证。
 */
internal fun resolveSemesterList(fresh: List<Semester>, stale: List<Semester>?): List<Semester> =
    fresh.ifEmpty { stale.orEmpty() }

/** 可用 fake EntityCache 验证完整性；只读缓存，不检查 TTL、不写入、不发网络。 */
internal fun readCachedAcademicEarnedCourseNames(store: EntityCache): Set<String>? {
    val semesters = store.read("jw.semesters", ListSerializer(Semester.serializer()))?.data
        ?.filter { it.dm.isNotBlank() }?.distinctBy { it.dm }?.takeIf { it.isNotEmpty() } ?: return null
    val data = semesters.map { semester ->
        store.read("jw.grades.${semester.dm}.1", GradesData.serializer())?.data
            ?.takeIf { it.isEffective && it.semesterDm == semester.dm } ?: return null
    }
    return academicEarnedCourseNames(data)
}

/**
 * 只读全部学期有效成绩缓存并构建趋势：任一学期缺缓存、误存原始成绩或学期错位都返回 null。
 * 与 [readCachedAcademicEarnedCourseNames] 同口径，不检查 TTL、不写入、不发网络。
 */
internal fun readCachedGradeTrend(store: EntityCache): List<SemesterGradePoint>? {
    val semesters = store.read("jw.semesters", ListSerializer(Semester.serializer()))?.data
        ?.filter { it.dm.isNotBlank() }?.distinctBy { it.dm }?.takeIf { it.isNotEmpty() } ?: return null
    val entries = semesters.map { semester ->
        val data = store.read("jw.grades.${semester.dm}.1", GradesData.serializer())?.data
            ?.takeIf { it.isEffective && it.semesterDm == semester.dm } ?: return null
        SemesterGradeEntry(
            semesterDm = semester.dm,
            label = semesterTrendLabel(semester.dm),
            data = data,
        )
    }
    return buildGradeTrend(entries)
}

private val academicCourseCodeKeys = arrayOf("kcdm", "kch", "courseCode", "code", "课程代码", "课程编号")
private val academicCourseNameKeys = arrayOf("kcmc", "kcmc__mc", "courseName", "name", "课程名称", "课程")
private val academicCourseCreditKeys = arrayOf("xf", "kcxf", "credit", "credits", "学分")
private val academicCourseCategoryKeys = arrayOf("lb", "kclbmc", "kcxzmc", "kclb", "kcxz", "category", "课程类别", "课程性质")
private val academicCourseTermKeys = arrayOf(
    "suggestedTermRaw", "jyxq", "jyxnxq", "jynxq", "suggestedTerm", "recommendedTerm",
    "xnxqmc", "xnxq", "kkxqmc", "kkxq", "jxjj", "建议学期", "学年学期", "开课学期",
)

private fun parseAcademicCourse(course: JsonObject): TrainingCourse? {
    val code = academicProgressField(course, *academicCourseCodeKeys)
    val name = academicProgressField(course, *academicCourseNameKeys)
    if (code.isBlank() && name.isBlank()) return null
    return TrainingCourse(
        code = code,
        name = name,
        credits = academicProgressCredits(academicProgressField(course, *academicCourseCreditKeys)),
        category = academicProgressField(course, *academicCourseCategoryKeys),
        suggestedTermRaw = academicProgressField(course, *academicCourseTermKeys),
    )
}

/** 字段别名只取标量；对象/数组不能经 toString 冒充课名或学期。 */
private fun academicProgressField(obj: JsonObject, vararg keys: String): String =
    Parse.strTrimmed(obj, *keys)

/** 脏数据统一为 0，不接受千分位、单位后缀、负数、NaN 或 Infinity。 */
private fun academicProgressCredits(raw: String): Double {
    val text = raw.trim()
    if (!academicCreditPattern.matches(text)) return 0.0
    return text.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
}

private val academicCreditPattern = Regex("\\d+(?:\\.\\d+)?")

/** getxl 校历解析：探针形状为顶层单个对象（skksrq/skjsrq/jqksrq/jqjsrq/zcks/bz），无条目列表。 */
internal fun parseSchoolCalendar(element: JsonElement, semesterDm: String, fetchedAt: Long = 0L): SchoolCalendar {
    val obj = schoolCalendarObject(element)
    return SchoolCalendar(
        semesterDm = semesterDm,
        classStartDate = academicProgressField(obj, "skksrq"),
        classEndDate = academicProgressField(obj, "skjsrq"),
        holidayStartDate = academicProgressField(obj, "jqksrq"),
        holidayEndDate = academicProgressField(obj, "jqjsrq"),
        totalWeeks = schoolCalendarWeeks(academicProgressField(obj, "zcks")),
        note = academicProgressField(obj, "bz"),
        fetchedAt = fetchedAt,
    )
}

private val schoolCalendarKeys = listOf("skksrq", "skjsrq", "jqksrq", "jqjsrq", "zcks", "bz")

/** 只认标量字段所在的单对象：顶层对象优先，其次 result 对象、resultSet 首行；其余归一为空对象。 */
private fun schoolCalendarObject(element: JsonElement): JsonObject {
    val root = element as? JsonObject
        ?: return (element as? JsonArray)?.firstOrNull() as? JsonObject ?: JsonObject(emptyMap())
    if (schoolCalendarKeys.any { root.containsKey(it) }) return root
    (root["result"] as? JsonObject)?.let { return it }
    return Parse.objects(root["resultSet"] as? JsonArray).firstOrNull() ?: root
}

/** zcks 容忍数字与数字字符串（含 "20.0"）；空白、null、不可解析与负数归一为 0。 */
private fun schoolCalendarWeeks(raw: String): Int {
    val text = raw.trim()
    if (text.isEmpty()) return 0
    text.toIntOrNull()?.let { return it.takeIf { weeks -> weeks >= 0 } ?: 0 }
    val value = text.toDoubleOrNull() ?: return 0
    if (!value.isFinite() || value < 0.0 || value != value.toInt().toDouble()) return 0
    return value.toInt()
}

internal fun schoolCalendarCacheKey(semesterDm: String): String = "jw.calendar.$semesterDm"

/**
 * 校历只读路径：按学期分键缓存，缓存优先、forceRefresh 绕过（与 grades/exams 同口径）。
 * semesterDm 以请求参数为准；缓存读回时校验 dm 一致，避免错学期快照串页。
 */
internal class SchoolCalendarQueries(
    private val store: EntityCache,
    private val request: suspend (String) -> JsonElement,
) {
    suspend fun schoolCalendar(semesterDm: String, forceRefresh: Boolean = false): SchoolCalendar {
        if (semesterDm.isBlank()) throw AppError.Validation("请选择学期")
        if (!forceRefresh) cached(semesterDm)?.let { return it }
        val data = parseSchoolCalendar(
            request(semesterDm), semesterDm, fetchedAt = System.currentTimeMillis(),
        )
        store.write(schoolCalendarCacheKey(semesterDm), SchoolCalendar.serializer(), data)
        return data
    }

    fun cached(semesterDm: String): SchoolCalendar? {
        if (semesterDm.isBlank()) return null
        return store.read(schoolCalendarCacheKey(semesterDm), SchoolCalendar.serializer())?.data
            ?.takeIf { it.semesterDm == semesterDm }
    }
}

/**
 * 按课程查班的只读路径：复用 JwClient.h5Call 的编码通道与错误类型，不吞鉴权/网络/取消异常。
 * 刻意只注入请求，不注入 EntityCache/SettingsStore，搜索词不会成为缓存键或历史记录。
 */
internal class CourseSearchQueries(
    private val search: suspend (String, String, Int) -> JsonElement,
    private val expand: suspend (String, String) -> JsonElement,
) {
    suspend fun searchTeachingClasses(
        semesterDm: String,
        keyword: String,
        page: Int = 1,
    ): List<CourseSearchEntry> {
        if (keyword.isBlank()) return emptyList()
        if (page < 1) throw AppError.Validation("请选择有效页码")
        return parseCourseSearchEntries(search(semesterDm, keyword, page))
    }

    suspend fun classesByTeachingClass(
        semesterDm: String,
        teachingClassCode: String,
    ): List<AdministrativeClassEntry> {
        if (teachingClassCode.isBlank()) throw AppError.Validation("请选择教学班")
        return parseAdministrativeClassEntries(expand(semesterDm, teachingClassCode))
    }
}

/** 只解析探针已确认的 resultSet 行，忽略作息元数据、行内 page 与教师 jsdm 等字段。 */
internal fun parseCourseSearchEntries(element: JsonElement): List<CourseSearchEntry> =
    Parse.objects((element as? JsonObject)?.get("resultSet") as? JsonArray).mapNotNull { entry ->
        val code = courseSearchField(entry, "skbj")
        if (code.isBlank()) null else CourseSearchEntry(
            courseName = courseSearchField(entry, "kcmc"),
            teacher = courseSearchField(entry, "ls"),
            teachingClassCode = code,
            teachingClassName = courseSearchField(entry, "skbjmc"),
            combinedStudentCount = courseSearchField(entry, "hbrs"),
            location = courseSearchField(entry, "jsdd"),
            sections = courseSearchField(entry, "jc"),
            courseCode = courseSearchField(entry, "kcdm"),
            courseId = courseSearchField(entry, "kcyhdm"),
            combinedClassNames = courseSearchField(entry, "hbxx"),
        )
    }

/** 与一期班级列表一样保留内部 bjdm，不从展示名称或合班名称推导代码。 */
internal fun parseAdministrativeClassEntries(element: JsonElement): List<AdministrativeClassEntry> =
    Parse.objects((element as? JsonObject)?.get("resultSet") as? JsonArray).mapNotNull { entry ->
        val code = courseSearchField(entry, "bjdm")
        val name = courseSearchField(entry, "bjmc")
        if (code.isBlank() || name.isBlank()) null else AdministrativeClassEntry(code, name)
    }.distinctBy { it.code }

/** 只接收标量；不能把包含个人或无关字段的对象/数组转成展示字符串。 */
private fun courseSearchField(entry: JsonObject, key: String): String =
    Parse.strTrimmed(entry, key)

/**
 * 班级课表只读路径。单独注入查询与 EntityCache 便于纯 JVM 回归，刻意不接收锚点写入能力。
 * 缓存策略与 timetable() 一致：显式周缓存优先，forceRefresh/清缓存更新；不另加淘汰策略。
 */
internal class ClassTimetableQueries(
    private val store: EntityCache,
    private val request: suspend (String, Map<String, String>) -> JsonElement,
    private val semesterName: suspend (String) -> String,
) {
    suspend fun classList(
        semesterDm: String,
        gradeYear: String,
        forceRefresh: Boolean = false,
    ): List<ClassTimetableEntry> {
        if (!gradeYear.matches(Regex("[0-9]{4}"))) throw AppError.Validation("请选择有效年级")
        val cacheKey = "jw.classes.$semesterDm.$gradeYear"
        val serializer = ListSerializer(ClassTimetableEntry.serializer())
        if (!forceRefresh) store.read(cacheKey, serializer)?.let { return it.data }
        val response = request(
            "getAllbj",
            mapOf(
                "xnxq" to semesterDm,
                "xn" to semesterDm.take(4),
                "xq" to semesterDm.drop(4),
                "nj" to gradeYear,
                // 官方 h5bjkb 的 reqBjlist 显式传空；非空值的业务含义未经证实，不猜枚举。
                "jstj" to "",
            ),
        )
        val entries = parseClassTimetableEntries(response, gradeYear)
        store.write(cacheKey, serializer, entries)
        return entries
    }

    suspend fun timetableByClass(
        semesterDm: String,
        week: Int,
        classCode: String,
        forceRefresh: Boolean = false,
    ): TimetableData {
        // 空 bjdm 会退回自有课表，必须在请求前拦住，不能混入班级缓存。
        if (classCode.isBlank()) throw AppError.Validation("请选择班级")
        val explicitWeek = week > 0
        val cacheKey = classTimetableCacheKey(semesterDm, week, classCode)
        if (explicitWeek && !forceRefresh) {
            store.read(cacheKey, TimetableData.serializer())?.let { return it.data }
        }
        val response = request(
            "mycourseschedule",
            buildMap {
                put("xnxq", semesterDm)
                if (explicitWeek) put("week", week.toString())
                put("bjdm", classCode)
            },
        )
        val data = parseTimetableData(
            response, semesterDm, if (explicitWeek) week else 0, semesterName(semesterDm),
        )
        if (data.week > 0) {
            store.write(classTimetableCacheKey(semesterDm, data.week, classCode), TimetableData.serializer(), data)
        }
        // 只返回数据与写实体缓存；绝不调用 saveWeekStart 或写 firstWeekStart。
        return data
    }
}

internal fun classTimetableCacheKey(semesterDm: String, week: Int, classCode: String): String =
    "jw.timetable.$semesterDm.w$week.bj.$classCode"

/** getAllbj 的公开班级字段；丢弃辅导员等附带个人字段，不保存原始响应。 */
internal fun parseClassTimetableEntries(element: JsonElement, gradeYear: String): List<ClassTimetableEntry> =
    Parse.objects(Parse.array(element, "resultSet", "classes", "list")).mapNotNull { entry ->
        val code = Parse.str(entry, "bjdm", "dm", "code").trim()
        val name = Parse.str(entry, "bjmc", "mc", "name").trim()
        if (code.isBlank() || name.isBlank()) null else ClassTimetableEntry(code, name, gradeYear)
    }.distinctBy { it.code }

/**
 * 学籍档案解析。
 * `MyXjda` 的响应可能是标准 JSON，也可能是单引号对象（调用方已归一化）。
 * 关键字段：yhxh/xm/yx/zy/ssbj/rxnj/zxzt/sfzjh。
 */
internal fun parseStudentRecordData(element: JsonElement, fallbackNo: String): StudentRecord {
    val root = element as? JsonObject
    val first = Parse.array(element)?.firstOrNull() as? JsonObject
    val obj = when {
        root != null && (root.containsKey("xm") || root.containsKey("yhxh") || root.containsKey("xh")) -> root
        first != null -> first
        else -> root ?: JsonObject(emptyMap())
    }
    return StudentRecord(
        name = Parse.str(obj, "xm", "name"),
        studentNo = Parse.str(obj, "yhxh", "xh", "xhdm", "loginid").ifBlank { fallbackNo },
        college = stripSchoolCode(Parse.str(obj, "yx", "yxmc", "college")),
        major = stripSchoolCode(Parse.str(obj, "zy", "lqzy", "zymc", "major")),
        className = Parse.str(obj, "ssbj", "bjmc", "bj", "className"),
        grade = Parse.str(obj, "rxnj", "nj", "grade"),
        status = Parse.str(obj, "zxzt", "xjzt", "status").ifBlank { "在读" },
        idCardMasked = maskId(Parse.str(obj, "sfzjh", "sfzh", "sfz", "idcard")),
        raw = flattenJson(obj),
    )
}

/** 去掉教务字段里的 [10402] 前缀。 */
private fun stripSchoolCode(raw: String): String = raw.replace(Regex("^\\[[^]]*]\\s*"), "")

private fun maskId(raw: String): String = when {
    raw.isBlank() -> "未提供"
    raw.length >= 10 -> raw.take(4) + "**********" + raw.takeLast(2)
    else -> "已脱敏"
}

private fun flattenJson(obj: JsonObject): Map<String, String> {
    val out = mutableMapOf<String, String>()
    obj.forEach { (k, v) ->
        when (v) {
            is JsonPrimitive -> out[k] = v.content
            is JsonObject -> v.forEach { (k2, v2) ->
                (v2 as? JsonPrimitive)?.let { out["$k.$k2"] = it.content }
            }
            else -> Unit
        }
    }
    return out
}

/**
 * 课表解析。
 * 未指定 week 时教务返回当前周（`zc`）与该周周一（`qssj`），
 * 用它校正“第几周”，避免本地按 9 月 1 日估算导致周次错误。
 */
internal fun parseTimetableData(
    element: JsonElement,
    semesterDm: String,
    requestedWeek: Int,
    semesterName: String = "",
): TimetableData {
    val obj = element as? JsonObject
        ?: return TimetableData(
            semesterDm = semesterDm,
            week = requestedWeek.coerceAtLeast(1),
            days = emptyList(),
            fetchedAt = System.currentTimeMillis(),
            semesterName = semesterName,
        )
    var idCounter = 0
    val days = (1..7).map { day ->
        val arr = obj["week$day"] as? kotlinx.serialization.json.JsonArray
        val cells = Parse.objects(arr).map { c ->
            val name = Parse.str(c, "kcmc", "kcmc__mc", "course")
            val jcxx = Parse.str(c, "jcxx", "jcdm", "jc")
            val (start, end) = parseSections(jcxx)
            idCounter++
            CourseCell(
                id = "d${day}_$idCounter",
                name = name.ifBlank { "未命名课程" },
                teacher = Parse.str(c, "rkjs", "jsmc", "teacher").ifBlank { "未安排" },
                location = Parse.str(c, "skdd", "cdmc", "room").ifBlank { "未安排" },
                day = day,
                sections = jcxx.ifBlank { "未安排" },
                startSection = start,
                endSection = end,
                weeks = Parse.str(c, "skzs", "zcd", "weeks"),
                note = Parse.str(c, "bz", "note"),
            )
        }.sortedBy { it.startSection }
        DayCourses(day, cells)
    }
    val serverWeek = Parse.int(obj, "zc").takeIf { it > 0 } ?: requestedWeek.coerceAtLeast(1)
    val maxWeek = Parse.int(obj, "maxzc").takeIf { it > 0 } ?: 25
    return TimetableData(
        semesterDm = semesterDm,
        week = serverWeek,
        days = days,
        fetchedAt = System.currentTimeMillis(),
        maxWeek = maxWeek,
        weekStart = Parse.str(obj, "qssj"),
        semesterName = semesterName,
    )
}

private fun parseSections(jcxx: String): Pair<Int, Int> {
    val nums = Regex("\\d+").findAll(jcxx).toList()
    val start = nums.firstOrNull()?.value?.toIntOrNull() ?: 1
    val end = nums.getOrNull(1)?.value?.toIntOrNull() ?: start
    return start to end
}

/** 教学楼列表：`{"resultSet":[{dm,mc,xqmc}]}`。 */
internal fun parseTeachingBuildings(element: JsonElement): List<TeachingBuilding> =
    Parse.objects(Parse.array(element)).mapNotNull { b ->
        val dm = Parse.str(b, "dm", "id")
        val name = Parse.str(b, "mc", "jxlmc", "name")
        if (dm.isBlank() || name.isBlank()) null
        else TeachingBuilding(dm, name, Parse.str(b, "xqmc", "campus"))
    }.distinctBy { it.dm }

/** 空闲教室：`{"result":{"zdjc":"10","jsxx":[{jsmc,jsrl,jslxmc,sfkx}]}}`。 */
internal fun parseFreeClassrooms(element: JsonElement): List<FreeClassroom> {
    val root = element as? JsonObject
    val result = root?.get("result") as? JsonObject
    // zdjc 决定最大的节次列数；上游缺失时按 10 节处理。
    val maxSection = Parse.int(result ?: root ?: JsonObject(emptyMap()), "zdjc")
        .takeIf { it > 0 } ?: 10
    return Parse.objects(Parse.array(element)).mapNotNull { r ->
        val name = Parse.str(r, "jsmc", "jsdm", "room", "name")
        val rawSections = Parse.str(r, "sfkx")
        if (name.isBlank()) null
        else FreeClassroom(
            name = name,
            type = Parse.str(r, "jslxmc", "jslxdm"),
            capacity = Parse.str(r, "jsrl", "rl"),
            freeSections = rawSections,
            sections = parseSectionFlags(rawSections, maxSection),
            maxSection = maxSection,
        )
    }
}

/**
 * sfkx（逗号分隔）按位置映射成定长节次列：
 * `1` = 空闲、其他非空 = 占用、空串 = 未知；不足 zdjc 补 null，超出截断。
 */
private fun parseSectionFlags(raw: String, maxSection: Int): List<Boolean?> {
    val parts = raw.split(',')
    return List(maxSection) { index ->
        when (parts.getOrNull(index)?.trim().orEmpty()) {
            "" -> null
            "1" -> true
            else -> false
        }
    }
}
