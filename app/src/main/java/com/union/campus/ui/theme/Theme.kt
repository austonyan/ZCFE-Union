package com.union.campus.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.LocalPressLook
import com.union.campus.ui.prism.LocalSurfaceLevel
import com.union.campus.ui.prism.PressLook
import com.union.campus.ui.prism.PrismMessenger
import com.union.campus.ui.prism.PrismMotionProvider
import com.union.campus.ui.prism.PrismPressIndication
import com.union.campus.ui.prism.PrismMaterialShapes
import com.union.campus.ui.prism.SurfaceLevel

/**
 * 字号缩放策略 token。
 *
 * 正文/列表跟随系统字号放大到 [Body] = 2.0（对应 WCAG 1.4.4 文本放大 200%），
 * 超过按 2.0 处理；[Min] 兜底极小字号。
 *
 * 固定网格（课表、教室座位）与图表是例外：行高/列宽是按 dp 算死的，这些页面
 * 各自按 fontScale 反算 dp 把字号锁在单元格里，上限取 [Grid] = 1.6；
 * 未同步改这些页面之前不要把 [Body] 直接套进网格，否则会挤破行高。
 */
object PrismFontScale {
    const val Min = 0.8f
    const val Body = 2.0f
    const val Grid = 1.6f
}

/**
 * Union 主题：M3 动态取色 + Teal 备用；交互/形状/色阶复刻 FlClash prism_ui：
 * Prism 按压反馈 + M3 三态叠加、SurfaceLevel 体系、expressive 动效。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UnionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 默认走品牌预设：动态取色在不同壁纸下会生成发灰/发绿的 surface，校园 App 的识别度
    // 比"跟随壁纸"更重要；需要个性化时由设置页显式开启。
    dynamicColor: Boolean = false,
    presetColor: String = "teal",
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val messenger = remember { PrismMessenger() }
    // 字号策略见 [PrismFontScale]：正文放开到 2.0 倍，固定网格/图表另按 1.6 锁死。
    val density = LocalDensity.current
    val clampedDensity = remember(density) {
        Density(
            density.density,
            density.fontScale.coerceIn(PrismFontScale.Min, PrismFontScale.Body),
        )
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> PresetPalettes.scheme(presetColor, darkTheme)
            ?: if (darkTheme) DarkColors else LightColors
    }

    // 边到边：状态栏/导航栏图标明暗跟随主题，避免浅色主题下白图标不可见
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(darkTheme) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(
        LocalDensity provides clampedDensity,
        // Prism 按压反馈作为默认 indication；不屏蔽 ripple，保证键盘/指针状态下有三态叠加
        LocalIndication provides PrismPressIndication,
        LocalPrismDark provides darkTheme,
        LocalSurfaceLevel provides SurfaceLevel.Page,
        LocalPressLook provides PressLook.Ink,
        LocalPrismMessenger provides messenger,
    ) {
        // 系统动效开关在这里观察一次，经 CompositionLocal 下发：
        // 控件、按压指示与骨架读同一份配置，不再每个组件各注册一遍 ContentObserver。
        PrismMotionProvider {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = UnionTypography,
                shapes = PrismMaterialShapes,
                motionScheme = MotionScheme.expressive(),
                content = content,
            )
        }
    }
}
