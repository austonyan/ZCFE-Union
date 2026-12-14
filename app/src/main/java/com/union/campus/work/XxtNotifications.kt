package com.union.campus.work

import android.app.Notification
import android.content.Context
import com.union.campus.domain.HomeworkReminder
import com.union.campus.navigation.HomeworkTarget

/**
 * 学习通作业提醒的本地通知：与其它提醒共用 [UnionNotifications] 的渠道与深链，
 * 设备端测试仍可直接调用这里点亮一条通知。
 */
object XxtNotifications {

    fun notify(context: Context, reminder: HomeworkReminder): Boolean {
        val key = "xxt:" + reminder.key + "|" + reminder.tag
        return UnionNotifications.notify(
            context = context,
            id = key.hashCode(),
            title = reminder.title,
            text = reminder.body,
            deepLink = HomeworkTarget.link(reminder),
            urgent = reminder.urgent,
        )
    }

    /** 通知文案在系统里的标题，测试断言用它。 */
    fun titleOf(notification: Notification): String? =
        notification.extras.getString(Notification.EXTRA_TITLE)
}
