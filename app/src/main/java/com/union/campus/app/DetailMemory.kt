package com.union.campus.app

import com.union.campus.data.store.EntityStore
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.CourseCell
import com.union.campus.domain.Exam
import com.union.campus.domain.Grade
import com.union.campus.domain.JwNotice
import com.union.campus.domain.ShowerDevice
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/**
 * 详情页对象的「最近一次打开」快照。
 *
 * 详情页靠 [AppState] 的单 Activity 内存态传对象，进程被系统回收后这些对象全部丢失，
 * 从最近任务回来时详情路由读到 null 只能静默 popBackStack。这里在打开详情时把该对象
 * 写一份小快照到 EntityStore（与列表缓存同一套落盘），进程重建后先按快照恢复；
 * 恢复不到则由页面显示「内容已过期」，而不是直接跳回上一级。
 *
 * 只落盘详情页真正需要的单个对象，不把大对象序列化进导航路由。
 */
object DetailMemory {
    private const val COURSE = "ui.detail.course"
    private const val GRADE = "ui.detail.grade"
    private const val EXAM = "ui.detail.exam"
    private const val NOTICE = "ui.detail.notice"
    private const val DEVICE = "ui.detail.device"

    /** 设备详情还要带着区域名，一起存。 */
    @Serializable
    data class DeviceSelection(val device: ShowerDevice, val areaName: String = "")

    fun rememberCourse(cell: CourseCell) = write(COURSE, CourseCell.serializer(), cell)
    fun rememberGrade(grade: Grade) = write(GRADE, Grade.serializer(), grade)
    fun rememberExam(exam: Exam) = write(EXAM, Exam.serializer(), exam)
    fun rememberNotice(notice: JwNotice) = write(NOTICE, JwNotice.serializer(), notice)
    fun rememberDevice(device: ShowerDevice, areaName: String) =
        write(DEVICE, DeviceSelection.serializer(), DeviceSelection(device, areaName))

    fun course(): CourseCell? = read(COURSE, CourseCell.serializer())
    fun grade(): Grade? = read(GRADE, Grade.serializer())
    fun exam(): Exam? = read(EXAM, Exam.serializer())
    fun notice(): JwNotice? = read(NOTICE, JwNotice.serializer())
    fun device(): DeviceSelection? = read(DEVICE, DeviceSelection.serializer())

    /**
     * 进程重建时把快照补回 [AppState]：只填空缺，不覆盖内存里已有的对象，
     * 因此正常路径（用户从列表点进详情）行为不变。
     * 应在 NavHost 首次组合前调用（IO 线程）。
     */
    fun restoreIntoAppState() {
        if (AppState.selectedCourse == null) course()?.let { AppState.selectedCourse = it }
        if (AppState.selectedGrade == null) grade()?.let { AppState.selectedGrade = it }
        if (AppState.selectedExam == null) exam()?.let { AppState.selectedExam = it }
        if (AppState.selectedNotice == null) notice()?.let { AppState.selectedNotice = it }
        if (AppState.selectedDevice == null) {
            device()?.let {
                AppState.selectedDevice = it.device
                AppState.selectedAreaName = it.areaName
            }
        }
    }

    // 未初始化（如 Compose 预览）时静默跳过，不影响页面渲染。
    private fun store(): EntityStore? = runCatching { ServiceLocator.entities }.getOrNull()

    private fun <T> read(key: String, serializer: KSerializer<T>): T? =
        store()?.read(key, serializer)?.data

    private fun <T> write(key: String, serializer: KSerializer<T>, value: T) {
        store()?.write(key, serializer, value)
    }
}