package com.union.campus.work

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.union.campus.R
import com.union.campus.domain.ClassLivePlan
import com.union.campus.domain.ClassLiveTarget
import com.union.campus.navigation.Screen

/**
 * 上课常驻通知的构建与投递：独立渠道「上课实况」，三态各用独立通知 ID。
 *
 * 同 ID 更新会被系统视为静默替换（倒计时 Chronometer 会卡住），所以课前倒计时、
 * 已上课、课中进度必须用三个 ID 互不干扰；切换时由调度层连带收起同课其它态。
 * 常驻靠 `setOngoing(true)`，不依赖前台服务；下课收起靠边界闹钟，
 * `setTimeoutAfter` 是最后一道兜底：即使闹钟全丢，到下课时刻系统也会自动收起。
 */
object ClassLiveNotifications {

    const val CHANNEL_LIVE_ID = "union_class_live"

    // 三态独立 ID（与普通提醒的 id 空间错开）；固定值便于取消时按态精确收起。
    const val COUNTDOWN_ID = 9101
    const val STARTED_ID = 9102
    const val IN_CLASS_ID = 9103

    fun ensureLiveChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_LIVE_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_LIVE_ID,
                "上课实况",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "课前倒计时与课中进度常驻通知"
                setShowBadge(false)
            },
        )
    }

    /** 常驻能否投递：与普通通知共用三道关卡，再确认实况渠道没被单独关掉。 */
    fun canPostLive(context: Context): Boolean {
        if (!UnionNotifications.canPost(context)) return false
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_LIVE_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** 课前倒计时常驻：提醒窗口内挂着，分钟对账链逐分钟更新剩余分钟。 */
    fun showCountdown(context: Context, target: ClassLiveTarget, now: Long) {
        if (!canPostLive(context)) return
        ensureLiveChannel(context)
        val minutes = ClassLivePlan.minutesToStart(target, now)
        val text = listOfNotNull(
            "$minutes 分钟后上课",
            target.location.takeIf { it.isNotBlank() },
            "${target.startText} 开始".takeIf { target.startText.isNotBlank() },
        ).joinToString(" · ")
        val notification = if (Build.VERSION.SDK_INT >= 36) {
            Notification.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, COUNTDOWN_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(target.startAt)
                .setUsesChronometer(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .apply {
                    trySetRequestPromotedOngoing(this)
                    setShortCriticalText("$minutes 分钟")
                }
                .build()
        } else {
            NotificationCompat.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, COUNTDOWN_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(target.startAt)
                .setUsesChronometer(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText("$minutes 分钟")
                .build()
        }
        post(context, COUNTDOWN_ID, notification)
    }

    /** 「已上课」实况：开课瞬间闪现，`setTimeoutAfter` 到时自动收起，随后切课中进度。 */
    fun showStarted(context: Context, target: ClassLiveTarget) {
        if (!canPostLive(context)) return
        ensureLiveChannel(context)
        val text = listOfNotNull(
            "${target.startText} 开始".takeIf { target.startText.isNotBlank() },
            "已上课",
        ).joinToString(" · ")
        val notification = if (Build.VERSION.SDK_INT >= 36) {
            Notification.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, STARTED_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setTimeoutAfter(ClassLivePlan.STARTED_VISIBLE_MS)
                .apply {
                    trySetRequestPromotedOngoing(this)
                    setShortCriticalText(target.name)
                }
                .build()
        } else {
            NotificationCompat.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, STARTED_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setTimeoutAfter(ClassLivePlan.STARTED_VISIBLE_MS)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(target.name)
                .build()
        }
        post(context, STARTED_ID, notification)
    }

    /** 课中进度常驻：剩余分钟 + 进度，`setTimeoutAfter(下课-现在)` 兜底自动收起。 */
    fun showInClass(context: Context, target: ClassLiveTarget, now: Long) {
        if (!canPostLive(context)) return
        ensureLiveChannel(context)
        val remainMin = ClassLivePlan.remainMinutes(target, now)
        val progress = ClassLivePlan.progress(target, now)
        val text = listOfNotNull(
            "剩 $remainMin 分钟",
            "${target.endText} 下课".takeIf { target.endText.isNotBlank() },
            target.location.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val timeoutMs = (target.endAt - now).coerceAtLeast(1_000L)
        val notification = if (Build.VERSION.SDK_INT >= 36) {
            Notification.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, IN_CLASS_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setTimeoutAfter(timeoutMs)
                .setStyle(
                    Notification.ProgressStyle()
                        .setProgressSegments(listOf(Notification.ProgressStyle.Segment(100)))
                        .setProgress(progress),
                )
                .apply {
                    trySetRequestPromotedOngoing(this)
                    setShortCriticalText("$remainMin 分钟")
                }
                .build()
        } else {
            NotificationCompat.Builder(context, CHANNEL_LIVE_ID)
                .setSmallIcon(R.drawable.ic_stat_union)
                .setContentTitle(target.name)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(context, IN_CLASS_ID))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setProgress(100, progress, false)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setTimeoutAfter(timeoutMs)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText("$remainMin 分钟")
                .build()
        }
        post(context, IN_CLASS_ID, notification)
    }

    fun cancelCountdown(context: Context) = cancel(context, COUNTDOWN_ID)

    fun cancelStarted(context: Context) = cancel(context, STARTED_ID)

    fun cancelInClass(context: Context) = cancel(context, IN_CLASS_ID)

    /** 收起全部三态；切换状态或下课收尾时调用，防残留。 */
    fun cancelAllLive(context: Context) {
        cancelCountdown(context)
        cancelStarted(context)
        cancelInClass(context)
    }

    private fun cancel(context: Context, id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }

    /**
     * 请求实况提升（API 36.1+）：36.0 调用会 NoSuchMethodError，故反射弱调用，
     * 无此接口或系统不支持时静默按普通 ongoing 常驻显示，不影响其余构建路径。
     */
    private fun trySetRequestPromotedOngoing(builder: Notification.Builder) {
        runCatching {
            builder.javaClass
                .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
        }
    }

    private fun contentIntent(context: Context, notificationId: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            notificationId,
            DeepLinkIntents.notificationIntent(context, Screen.Timetable.route),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
