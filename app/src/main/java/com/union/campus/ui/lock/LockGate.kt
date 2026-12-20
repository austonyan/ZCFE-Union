package com.union.campus.ui.lock

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.union.campus.BiometricOutcome
import com.union.campus.MainActivityHolder
import com.union.campus.R
import com.union.campus.app.AppState
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismSnackbarHost
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 「最后一次离开前台」的墙上时间。
 *
 * 用 SharedPreferences 而不是 DataStore：这个值必须在 `onPause` 里同步进内存、
 * 并且能在进程被系统回收后从磁盘读回。DataStore 的写入是异步的，进程被 kill 时
 * 还没落盘就会丢掉这次记录，冷启动就会误判为「没离开过」而不上锁。
 */
object AutoLockClock {

    private const val PREFS = "union_auto_lock"
    private const val KEY_LEFT_AT = "left_at_ms"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 记录离开前台的时刻；`onPause` 调用。apply() 的写入在同进程内立即可见。 */
    fun recordLeft(context: Context, atMs: Long = System.currentTimeMillis()) {
        prefs(context).edit { putLong(KEY_LEFT_AT, atMs) }
    }

    /** 上次离开前台的时刻；0 表示从未记录过（首次安装，不锁定）。 */
    fun lastLeftAt(context: Context): Long = prefs(context).getLong(KEY_LEFT_AT, 0L)

    /** 离开时长是否已超过自动锁定阈值。 */
    fun awayTooLong(context: Context, minutes: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val at = lastLeftAt(context)
        val delta = nowMs - at
        // 系统时钟被回拨时 delta 为负：不能静默放行，按「已离开」处理以保持自动锁生效。
        if (at > 0L && delta < 0L) return true
        return at > 0L && nowMs - at >= minutes * 60_000L
    }
}

/**
 * 进程内的锁定态。
 *
 * Activity 会因配置变更（旋转、深浅色切换、字号变化）重建，重建时 `onPause` 会写入新的
 * 「离开时间」，若只看落盘时间就会判定成「刚离开」而把锁屏放过去——转一次屏就能绕过验证。
 * 因此锁定态在进程内保留，只由验证通过和关闭设置来解除。
 */
object LockSession {

    @Volatile
    var locked: Boolean = false
}

/** 自动锁定所需的设置快照：只有「生物识别解锁 + 自动锁定」同时开启才拦截。 */
private data class AutoLockConfig(val enabled: Boolean, val minutes: Int)

/**
 * 自动锁定门控：开启「生物识别解锁 + 自动锁定」时，验证通过才渲染 [content]。
 *
 * - 冷启动 / 进程被系统回收后重开：按落盘的离开时间判断，超过 [AutoLockConfig.minutes]
 *   直接进锁屏（以前 `pausedAtMs` 初值 0 导致这种情况被跳过）；
 * - 回到前台：离开超时上锁；
 * - 取消 / 验证失败：停在锁屏，可重试（「验证身份」）或退出应用，不会落到内容页；
 * - 生物识别不可用 / 未录入：锁屏上给可读提示，不卡死；
 * - 两个开关任一关闭：不拦截，与未开启时完全一致。
 */
@Composable
fun LockGate(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val settings = ServiceLocator.settings
    val config by produceState<AutoLockConfig?>(initialValue = null) {
        combine(
            settings.biometricUnlock,
            settings.autoLock,
            settings.autoLockMinutes,
        ) { biometric, autoLock, minutes ->
            AutoLockConfig(enabled = biometric && autoLock, minutes = minutes.coerceIn(1, 60))
        }.collect { value = it }
    }
    val cfg = config
    if (cfg == null) {
        // 设置首读的这一帧：只铺品牌底色（系统启动页仍盖在上面），
        // 避免内容页先画出来一帧再被锁屏盖住。
        Box(
            Modifier
                .fillMaxSize()
                .background(colorResource(R.color.splash_background))
                // 首读空白帧给等价加载语义，读屏不会把这一帧当成无内容的空白页。
                .semantics { contentDescription = "正在加载" },
        )
        return
    }
    AutoLockContent(cfg, modifier, content)
}

/**
 * 业务子树的固定保存键。
 *
 * 锁定/解锁是同一段业务子树，只是锁屏期间停止渲染：用固定 key 而不是每次锁定生成新
 * key，才能让解锁时按同一槽位把返回栈与各页输入取回来。
 */
private const val BusinessStateKey = "union.business"

/** 锁屏副标题统一使用完整句，避免系统回调来源的标点差异直接透传到同一槽位。 */
private fun normalizeLockHint(raw: String): String {
    val text = raw.trim().trimEnd { it in "。！？.!?" }
    if (text.isEmpty()) return "验证未完成，请重试。"
    return "$text。"
}

@Composable
private fun AutoLockContent(
    config: AutoLockConfig,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val messenger = LocalPrismMessenger.current
    val current by rememberUpdatedState(config)

    // 门控外持有业务子树的保存态：上锁时业务内容离开组合，若不留这一层，
    // 解锁会重建整个导航树，回到起始页并丢掉详情、筛选、表单等可保存输入。
    // holder 自身走 rememberSaveable，Activity 因配置变更重建时同样保留。
    val businessStateHolder = rememberSaveableStateHolder()

    // 首次判定：冷启动时按落盘的离开时间，而不是 pausedAtMs 初值 0。
    // LockSession 用来抵抗配置变更（旋转等）导致的 Activity 重建。
    var locked by remember {
        mutableStateOf(
            config.enabled &&
                (LockSession.locked || AutoLockClock.awayTooLong(context, config.minutes)),
        )
    }
    // 任何一次「已上锁」都记到进程内，否则重建时会按刚刚写下的离开时间判定成「没离开过」而放行。
    LaunchedEffect(locked) { LockSession.locked = locked }
    // 每次「需要验证」都递增，用来在锁屏出现时自动弹一次验证框（取消后不再反复弹）。
    var lockSerial by remember { mutableIntStateOf(0) }
    var prompting by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }

    // 设置里刚打开开关的那一刻人就在前台（开启生物识别前刚验过），不该立刻又锁一次；
    // 顺手把基准时间前移到此刻，下次真正离开再重新计时。
    var seenEnabled by remember { mutableStateOf(config.enabled) }
    LaunchedEffect(config.enabled) {
        val previous = seenEnabled
        seenEnabled = config.enabled
        when {
            !config.enabled -> {
                locked = false
                hint = null
            }
            !previous -> {
                AutoLockClock.recordLeft(context)
                locked = false
                hint = null
            }
        }
    }

    // 回到前台：只升不降。超时即上锁；解锁只能来自验证通过。
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_START) return@LifecycleEventObserver
            val cfg = current
            if (!cfg.enabled) return@LifecycleEventObserver
            if (AutoLockClock.awayTooLong(context, cfg.minutes)) {
                locked = true
                LockSession.locked = true
                hint = null
                lockSerial++
            } else if (locked) {
                // 上次取消了验证又离开过：回前台再给一次验证机会。
                hint = null
                lockSerial++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exitApp = { MainActivityHolder.exitApp() }

    fun requestUnlock() {
        if (prompting) return
        prompting = true
        scope.launch {
            val outcome = try {
                MainActivityHolder.authenticate()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                BiometricOutcome.Unavailable("验证过程中出错，请重试")
            }
            prompting = false
            when (outcome) {
                BiometricOutcome.Success -> {
                    // 验证通过：解开锁屏，并把基准时间前移到此刻，
                    // 否则紧接着的一次回到前台会按旧时间立刻再锁一次。
                    messenger.feedback(PrismMessageTone.Success)
                    AutoLockClock.recordLeft(context)
                    locked = false
                    hint = null
                }
                BiometricOutcome.Cancelled -> {
                    messenger.feedback(PrismMessageTone.Warning)
                    hint = "已取消验证，应用仍锁定。"
                }
                is BiometricOutcome.Unavailable -> {
                    messenger.feedback(PrismMessageTone.Error)
                    hint = normalizeLockHint(outcome.message)
                }
            }
        }
    }

    LaunchedEffect(lockSerial, locked) {
        if (!locked) return@LaunchedEffect
        // 组合发生在 onCreate 内：等真正回到前台再弹验证框，
        // 否则 Fragment 事务可能在 Activity 就绪前发起。
        lifecycleOwner.lifecycle.awaitResumed()
        requestUnlock()
    }

    if (locked) {
        // 锁屏是安全门控边界，当前刻意硬切，避免解锁前短暂暴露业务内容（09-M6/Q19）。
        // 锁屏期间不让启动页一直挂着：锁屏本身就是首帧。
        LaunchedEffect(Unit) { AppState.contentReady = true }
        // 锁屏期间业务子树未组合、其 SnackbarHost 不在场，解锁三路的 feedback 需在此宿主消费，否则取消/不可用触觉无人播放（无文案时宿主不显形）。
        Box(Modifier.fillMaxSize()) {
            LockedScreen(
                minutes = config.minutes,
                hint = hint,
                prompting = prompting,
                onUnlock = { requestUnlock() },
                onExit = exitApp,
                modifier = modifier,
            )
            PrismSnackbarHost(messenger, Modifier.align(Alignment.BottomCenter))
        }
        return
    }
    // 锁定期间仍然不渲染业务内容（不给绕过的机会），只是把它的可保存状态留在 holder 里。
    businessStateHolder.SaveableStateProvider(BusinessStateKey) { content() }
}

/** 等到下次 RESUMED（已经处于该状态则立刻返回）。 */
private suspend fun Lifecycle.awaitResumed() = suspendCancellableCoroutine { cont ->
    if (currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        cont.resume(Unit)
        return@suspendCancellableCoroutine
    }
    val observer = object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            removeObserver(this)
            if (cont.isActive) cont.resume(Unit)
        }
    }
    addObserver(observer)
    cont.invokeOnCancellation { removeObserver(observer) }
}

/** 锁屏页：只有「验证身份」和「退出应用」两个出口，没有可绕过的返回。 */
@Composable
private fun LockedScreen(
    minutes: Int,
    hint: String?,
    prompting: Boolean,
    onUnlock: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 短窗口 + 大字号时图标、标题、长验证错误和两个出口会超过一屏：整页可滚动，
    // 内容不足一屏时仍居中，超出时从顶部排布，两个出口始终能滚到（也才能被聚焦到达）。
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(surfaceColorOf(SurfaceLevel.Page))
            .systemBarsPadding(),
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // 至少占满一屏：内容短时仍按居中排布，长时按内容自然高度从顶部开始。
                .heightIn(min = viewportHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            NullStatus(
                icon = Lucide.Lock,
                title = "应用已锁定",
                // 副标题改由本地结构承接：hint 变化时用 Polite 实时播报一次；
                // 默认副标题不挂 liveRegion，首次出现随页面常规朗读，不重复播报。
                subtitle = "",
                action = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = hint ?: "离开超过 $minutes 分钟，需验证身份。",
                            modifier = if (hint != null) {
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            } else {
                                Modifier
                            },
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PrismButton(onClick = onUnlock, loading = prompting) { Text("验证身份") }
                            PrismTextButton(onClick = onExit, enabled = !prompting) { Text("退出应用") }
                        }
                    }
                },
            )
        }
    }
}
