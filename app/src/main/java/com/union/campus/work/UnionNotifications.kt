package com.union.campus.work

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.union.campus.MainActivity
import com.union.campus.R

/**
 * 系统通知统一出口：渠道、权限、点击深链与“一天只提醒一次”的去重都收在这里。
 * 应用内横幅（PrismNoticeBanner / PrismMessenger）是另一条链路，这里只负责通知栏。
 */
object UnionNotifications {

    const val CHANNEL_ID = "union_reminders"
    const val CHANNEL_ID_UPDATES = "union_updates"
    const val EXTRA_DEEP_LINK = "deepLink"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "校园提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "上课、学习通作业与通知、低电量提醒"
            },
        )
    }

    /**
     * 「应用更新」独立渠道：与校园提醒分开，用户可单独静音更新提示而不影响课程/作业提醒。
     * 与 [ensureChannel] 一样，已存在则不重建（重建会覆盖用户对该渠道的静音设置）。
     */
    fun ensureUpdateChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID_UPDATES) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_UPDATES,
                "应用更新",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "发现新版本提醒"
            },
        )
    }

    /**
     * 提醒能否真正送达的三道关卡。提醒偏好（`remindEnabled` 等）只说明用户想不想要，
     * 这里说明系统放不放行——两者必须分开呈现，否则会出现「开关是开的，提醒却一条不来」。
     */
    enum class DeliveryStatus {
        /** 运行时权限、应用通知总开关、校园提醒渠道都放行。 */
        Allowed,

        /** Android 13+ 的 POST_NOTIFICATIONS 尚未授权（首次拒绝或被撤销）。 */
        PermissionMissing,

        /** 应用通知总开关被关闭；Android 13 以下的系统禁用通知也落在这里。 */
        AppDisabled,

        /** 应用通知已允许，但 union_reminders 渠道被关成 IMPORTANCE_NONE。 */
        ChannelBlocked,
    }

    /**
     * 读取真实投递状态。顺序有意义：Android 13+ 上拒绝 POST_NOTIFICATIONS 会让
     * `areNotificationsEnabled()` 一并变 false，先查权限才能区分「运行时未授权」与「总开关关闭」。
     *
     * 渠道尚未创建时按放行处理——它会在首次投递时以默认 importance 创建。
     */
    fun deliveryStatus(context: Context, channelId: String = CHANNEL_ID): DeliveryStatus {
        if (needsRuntimePermission(context)) return DeliveryStatus.PermissionMissing
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return DeliveryStatus.AppDisabled
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager?.getNotificationChannel(channelId)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return DeliveryStatus.ChannelBlocked
        }
        return DeliveryStatus.Allowed
    }

    /** 系统通知是否真正可投递：运行时授权 + 应用通知总开关 + 校园提醒渠道。 */
    fun canPost(context: Context): Boolean = deliveryStatus(context) == DeliveryStatus.Allowed

    /** Android 13+ 且 POST_NOTIFICATIONS 未授予。 */
    private fun needsRuntimePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    /**
     * 打开应用通知设置：对应「运行时未授权且系统不再弹框」和「应用通知总开关关闭」。
     * 两种情况在这一页都能改到，所以共用同一个恢复入口。
     *
     * @return 是否成功拉起设置页
     */
    fun openAppNotificationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
        // 少数 ROM 没有应用通知设置页，退回到应用详情页。
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    /**
     * 打开「校园提醒」渠道设置：只有渠道被关成 IMPORTANCE_NONE 时才需要。
     * 此时总开关和运行时权限都已就绪，进渠道页才能一次改到正确的地方。
     *
     * @return 是否成功拉起设置页
     */
    fun openChannelNotificationSettings(context: Context, channelId: String = CHANNEL_ID): Boolean {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /**
     * 系统是否还会为 POST_NOTIFICATIONS 弹授权框。
     *
     * Android 13 起同一权限只弹两次：弹过之后
     * [ActivityCompat.shouldShowRequestPermissionRationale] 为 true 表示还能再问一次；
     * 为 false 则是永久拒绝——此时再调用 requestPermissions 什么都不会弹（也不抛异常），
     * 只能去系统设置里授予。从未问过时它同样是 false，所以必须先用 [wasPermissionPrompted] 区分。
     */
    fun canRequestPostNotificationPermission(context: Context): Boolean {
        if (!needsRuntimePermission(context)) return false
        if (!wasPermissionPrompted(context)) return true
        val activity = context.findActivity() ?: return false
        return runCatching {
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                "android.permission.POST_NOTIFICATIONS",
            )
        }.getOrDefault(false)
    }

    /**
     * 直接向系统申请通知权限。
     *
     * 不用 rememberLauncherForActivityResult：它由 ActivityResultRegistry 自动生成 requestCode，
     * 在当前依赖组合下可能超出 FragmentActivity 限制的低 16 位，点击即崩
     * （`IllegalArgumentException: Can only use lower 16 bits for requestCode`）。
     * 结果不需要回调——调用方在 ON_RESUME 里重读 [deliveryStatus] 即可。
     *
     * 只处理「运行时未授权且系统还会弹框」这一种情况：渠道被关或总开关关闭时申请权限没有意义，
     * 已被永久拒绝时申请也不会弹框。两种情况调用方都应改用
     * [openChannelNotificationSettings] / [openAppNotificationSettings]。
     * 用户主动点击时可以反复调用，不受 [requestPostNotificationPermissionOnce] 的一次性限制。
     *
     * @return 是否真的弹出了系统授权框
     */
    fun requestPostNotificationPermission(context: Context, requestCode: Int = POST_PERMISSION_REQUEST_CODE): Boolean {
        // 权限判断同样写在调用点：Lint 的 MissingPermission 不跟随多层方法间接。
        if (!needsRuntimePermission(context)) return false
        if (!canRequestPostNotificationPermission(context)) return false
        val activity = context.findActivity() ?: return false
        val popped = runCatching {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf("android.permission.POST_NOTIFICATIONS"),
                requestCode,
            )
            true
        }.getOrDefault(false)
        // 记下「已经弹过授权框」：之后系统若不再提示，[canRequestPostNotificationPermission] 就能判定为永久拒绝。
        if (popped) markPermissionPrompted(context)
        return popped
    }

    /** 系统权限框的固定请求码；必须 < 0x10000。 */
    const val POST_PERMISSION_REQUEST_CODE = 0x6e01

    /** 自动申请通知权限的一次性标记：一旦弹过（无论后续允许还是拒绝）就不再自动打扰。 */
    private const val PERMISSION_PREFS = "union_notification_permission"
    private const val KEY_PERMISSION_ASKED = "post_notification_asked"

    /** 是否弹过授权框（自动申请与用户手动点击都算）：用来区分「还没问过」与「系统不再弹框」。 */
    private const val KEY_PERMISSION_PROMPTED = "post_notification_prompted"

    private fun wasPermissionAsked(context: Context): Boolean =
        context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PERMISSION_ASKED, false)

    private fun markPermissionAsked(context: Context) {
        context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_PERMISSION_ASKED, true) }
    }

    private fun wasPermissionPrompted(context: Context): Boolean =
        context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PERMISSION_PROMPTED, false)

    private fun markPermissionPrompted(context: Context) {
        context.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_PERMISSION_PROMPTED, true) }
    }

    /**
     * 是否满足自动申请通知权限的条件：运行时权限尚未授予，且此前从未自动弹过。
     * 只看运行时权限——渠道被关、总开关关闭都不是「申请一次」能解决的问题。
     * 供调用方在弹出前决定是否一并展示“为什么要通知”的文案（被拒后不再重复）。
     */
    fun shouldRequestPostNotificationPermission(context: Context): Boolean =
        needsRuntimePermission(context) && !wasPermissionAsked(context)

    /**
     * 自动申请通知权限：仅当系统尚未授权、且此前从未自动弹过时才弹一次。
     *
     * 用于「补绑/跳过引导」这类用户首次具备提醒条件（如从凭证中心绑定教务）的场景：
     * 补上一次当初没走的授权。被拒或允许后都记下标记，之后不再自动弹；
     * 用户仍可在「提醒中心」的「去开启」里手动申请或跳系统设置。
     *
     * @return 是否真的弹出了系统授权框
     */
    fun requestPostNotificationPermissionOnce(context: Context): Boolean {
        if (!shouldRequestPostNotificationPermission(context)) return false
        val popped = requestPostNotificationPermission(context)
        // 只有确实叫出了授权框才记标记，避免因没有 Activity 等临时原因白白用掉唯一的机会。
        if (popped) markPermissionAsked(context)
        return popped
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun notify(
        context: Context,
        id: Int,
        title: String,
        text: String,
        deepLink: String?,
        urgent: Boolean = false,
    ): Boolean {
        // 三道关卡任一不放行都直接跳过：投递到 IMPORTANCE_NONE 渠道也会被系统丢弃。
        if (!canPost(context)) return false
        ensureChannel(context)
        val intent = DeepLinkIntents.notificationIntent(context, deepLink)
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_union)
            .setContentTitle(title)
            .setContentText(text.replace("\n", " · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(
                if (urgent) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT,
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        // 权限检查在 canPost() 里跨了一层方法，Lint 的 MissingPermission 只认调用点附近；
        // 这里显式再确认一次，顺带兜住「Worker 执行期间用户撤掉权限」的 SecurityException。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * 应用更新通知：走独立的 [CHANNEL_ID_UPDATES]，点击进入关于页。
     *
     * 投递前单独检查三道关卡（Android 13 POST_NOTIFICATIONS / 通知总开关 / 更新渠道未被关闭）；
     * 任一不放行就返回 false、不抛异常——自动检查在通知未授权时仍会静默运行。
     *
     * @return 是否真正投递成功（供 Worker 决定是否记录「已通知版本」）
     */
    fun notifyUpdate(
        context: Context,
        id: Int,
        title: String,
        text: String,
        deepLink: String?,
    ): Boolean {
        ensureUpdateChannel(context)
        // Android 13+ 运行时权限：未授予时直接跳过，不崩溃。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager?.getNotificationChannel(CHANNEL_ID_UPDATES)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false

        val intent = DeepLinkIntents.notificationIntent(context, deepLink)
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_union)
            .setContentTitle(title)
            .setContentText(text.replace("\n", " · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        }.getOrDefault(false)
    }
}

/**
 * 深链 Intent 工厂：系统通知与小组件点击共用 MainActivity 组件与三项 flags，
 * 但其余差异有意保留、不合并为一个可空参数工厂：
 * - [notificationIntent] 不设 data——通知 PendingIntent 由 requestCode 区分；
 *   link != null 时才写 EXTRA_DEEP_LINK（空串也原样写入，与此前 notify 行为一致）。
 * - [widgetIntent] 必设 union://widget/<link> data——组件侧多个点击动作的
 *   PendingIntent 靠 data 经 filterEquals 区分，避免互相覆盖；且必写 extra。
 * 两入口仅共同部分收敛到 [baseIntent]。
 */
internal object DeepLinkIntents {

    fun notificationIntent(context: Context, link: String?): Intent =
        baseIntent(context).apply {
            if (link != null) putExtra(UnionNotifications.EXTRA_DEEP_LINK, link)
        }

    fun widgetIntent(context: Context, link: String): Intent =
        baseIntent(context).apply {
            putExtra(UnionNotifications.EXTRA_DEEP_LINK, link)
            // data URI 按 link 区分，避免多个 PendingIntent 因 filterEquals 相同被互相覆盖
            data = Uri.Builder()
                .scheme("union")
                .authority("widget")
                .appendPath(link)
                .build()
        }

    private fun baseIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
}
