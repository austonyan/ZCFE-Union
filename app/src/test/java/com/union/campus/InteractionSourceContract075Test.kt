package com.union.campus

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** 静态接线契约，不替代设备/网络行为测试。 */
class InteractionSourceContract075Test {
    @Test fun allFailedHomeworkDoesNotReplaceItemsOrAdvanceHomeworkTimestamp() {
        val repository = source("data/repo/XxtRepository.kt")
        val commit = repository.substringAfter("val updatedAt = System.currentTimeMillis()")
            .substringBefore("seedJournal(base, snapshot, freshKeys)")
        assertTrue(commit.contains("val work = homework?.takeIf { it.updated }"))
        assertTrue(commit.contains("items = work?.items ?: base.items"))
        assertTrue(commit.contains("val homeworkAt = if (homework?.complete == true) updatedAt else base.homeworkSyncedAt"))
    }

    @Test fun todoResultsAreScopedToRepositorySessionAndFallbackSource() {
        val todo = source("data/repo/TodoRepository.kt")
        assertTrue(todo.contains("private var lastEvaluations: SourceSessionValue<List<EvaluationItem>>?"))
        assertTrue(todo.contains("private var lastGoodBySource: Map<TodoSource, SourceSessionValue<List<TodoItem>>>"))
        assertTrue(todo.contains("agg.successfulSources.forEach { source ->"))
        assertTrue(todo.contains("if (!sameTodoSession(session))"))
        assertTrue(todo.contains("todoFallbackMatchesFailure("))
        assertTrue(todo.contains("todoSourceOf(item)?.let { it in failedSources } == true"))
    }

    @Test fun deviceConfirmationRechecksReservationAndRejectsChangedDeviceBeforeStarting() {
        val device = source("ui/screens/life/ShowerDeviceScreens.kt")
        val confirm = device.substringAfter("startConfirm?.let {").substringBefore("LifeResultDialog(")
        assertTrue(confirm.contains("body = showerStartConfirmationBody(target.name, buildingText, areaText)"))
        assertTrue(confirm.contains("if (!ops.busy)"))
        assertTrue(confirm.indexOf("ops.startFromLocked(") < confirm.indexOf("ops.performStart("))
        assertTrue(confirm.contains("if (latest.deviceUuid != target.uuid)"))
        val locked = device.substringAfter("val lockedReservation =").substringBefore("val reservedHere =")
        assertTrue(locked.contains("startConfirm = Triple(target, areaText, buildingText)"))
    }

    @Test fun updateStateAndSettingsUseUpdateChannelWhileDefaultRemainsCampusChannel() {
        val about = source("ui/screens/me/AboutScreen.kt")
        val delivery = source("ui/common/NotificationDelivery.kt")
        val notifications = source("work/UnionNotifications.kt")
        assertTrue(about.contains("rememberNotificationDelivery(UnionNotifications.CHANNEL_ID_UPDATES)"))
        assertTrue(delivery.contains("private val channelId: String = UnionNotifications.CHANNEL_ID"))
        assertTrue(delivery.contains("UnionNotifications.deliveryStatus(context, channelId)"))
        assertTrue(delivery.contains("UnionNotifications.openChannelNotificationSettings(context, channelId)"))
        assertTrue(notifications.contains("getNotificationChannel(channelId)"))
        assertTrue(notifications.contains("putExtra(Settings.EXTRA_CHANNEL_ID, channelId)"))
    }

    @Test fun unbindCompletionInvalidatesCurrentPageBeforeSkippingDisposedUi() {
        val unbind = source("ui/screens/life/ElectricScreens.kt").substringAfter("if (unbindConfirm)")
        val write = unbind.indexOf("electric.unbindRooms(")
        val changed = unbind.indexOf("electricRoomChanges.changed()")
        val skip = unbind.indexOf("if (!attached) return@launchUi")
        assertTrue(write >= 0 && changed > write && skip > changed)
        val page = source("ui/screens/life/ElectricScreens.kt")
        assertTrue(page.contains("LaunchedEffect(roomsTick, refreshKey, roomRevision)"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
