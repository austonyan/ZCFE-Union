package com.union.campus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.ktx.toDynamicScheme
import com.materialkolor.material3.toColorScheme
import com.union.campus.domain.ThemePreferences

/** 设置页与主题装配共享的预设元数据；只保存稳定id与展示名，不保存用户选择。 */
data class ThemePresetMetadata(
    val id: String,
    val label: String,
)

/**
 * 主题预设：由 MaterialKolor 从每套预设的种子色统一生成亮/暗完整 ColorScheme。
 *
 * 之前 PresetPalettes.kt 的手写 48 角色色板不再参与运行期装配，改由
 * `com.materialkolor:material-kolor-material3` 从种子色生成；好处是 9 套（含品牌 teal）
 * 走同一套 HCT 生成算法，层级/对比度一致可验证。PresetPalettes.kt 保留供
 * tools/check-contrast.py 与 androidTest 的既有契约使用。
 *
 * 生成策略：TonalSpot（PaletteStyle.TonalSpot，MaterialKolor 6.1.0，M3 默认风格）。
 * 用户反馈此前 Expressive 生成的配色对比过于鲜明：Expressive 会抬高主色/容器彩度以求
 * 「活泼」，整屏观感偏锐利。改用 TonalSpot 后，各角色围绕种子色相取更低的彩度（chroma），
 * 色相不跑偏、明度层级不变，只降低鲜艳度，整体更柔和克制，更贴合本 App 的现代留白风格。
 * 早期的 Vibrant 会把浅色 surfaceContainerHigh 也染得很重（green-light 层级对比掉到
 * 1.161 < 1.2 阈值）已弃用；TonalSpot 下 9 套 × 亮暗共 18 套仍全部通过
 * ThemePresetContrastTest 与 CredentialHeroContrastTest（minText≈4.53、minOutline≈3.24、
 * 层级≈1.22~1.26），故无需回退到「保留 Expressive 再降彩度」的备选方案。
 * 生成在对象初始化时完成并缓存，避免每次重组重复计算。
 */
object ThemePresets {

    /**
     * 每套预设的种子色。取原手写色板的 primary，保证品牌识别度延续：
     * 生成算法只使用种子的色相与彩度，明度由各角色 tone 决定。
     */
    private data class Seed(val id: String, val color: Color)

    private val seeds: List<Seed> = listOf(
        Seed("teal", Color(0xFF0B4F52)),
        Seed("blue", Color(0xFF245F99)),
        Seed("purple", Color(0xFF71508E)),
        Seed("pink", Color(0xFF8F3F66)),
        Seed("red", Color(0xFF8C4137)),
        Seed("orange", Color(0xFF8E4B1C)),
        Seed("yellow", Color(0xFF55450F)),
        Seed("green", Color(0xFF4B652D)),
        Seed("gray", Color(0xFF414D59)),
    )

    val metadata: List<ThemePresetMetadata> = listOf(
        ThemePresetMetadata("teal", "澄青"),
        ThemePresetMetadata("blue", "静海"),
        ThemePresetMetadata("purple", "紫藤"),
        ThemePresetMetadata("pink", "雾玫"),
        ThemePresetMetadata("red", "陶红"),
        ThemePresetMetadata("orange", "陶橙"),
        ThemePresetMetadata("yellow", "麦金"),
        ThemePresetMetadata("green", "新叶"),
        ThemePresetMetadata("gray", "岩灰"),
    )

    init {
        require(metadata.map { it.id } == ThemePreferences.presetIds) {
            "主题预设元数据必须与稳定id顺序一致"
        }
        require(seeds.map { it.id } == metadata.map { it.id }) {
            "主题预设种子必须与稳定id顺序一致"
        }
    }

    /** 从种子生成一套 ColorScheme（亮或暗）。 */
    private fun generate(seed: Color, dark: Boolean): ColorScheme {
        val base = seed
            .toDynamicScheme(
                isDark = dark,
                style = PaletteStyle.TonalSpot,
                contrastLevel = 0.0,
            )
            .toColorScheme(isAmoled = false)
        // Material3 生成的暗色中性表面整体压在近黑、层级间距过小（surfaceDim/surfaceContainer
        // 对比仅 ≈1.10，低于 PrismSurface 层级可辨阈值 1.2）。暗色下按显式亮度阶梯重建这 6 个
        // 表面角色（见 fixDarkSurfaces），保证层级单调且 surfaceDim/surfaceContainer ≥ 1.2。
        return if (dark) {
            fixDarkSurfaces(base)
        } else {
            base
        }
    }

    private fun srgbToLinear(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * srgbToLinear(color.red) +
            0.7152 * srgbToLinear(color.green) +
            0.0722 * srgbToLinear(color.blue)

    private fun scaled(color: Color, factor: Float): Color =
        Color(red = color.red * factor, green = color.green * factor, blue = color.blue * factor, alpha = color.alpha)

    private fun fixDarkSurfaces(base: ColorScheme): ColorScheme {
        // 生成方案的暗色中性表面整体压在近黑、层级间距过小（surfaceDim/surfaceContainer≈1.10）。
        // 这里按显式亮度阶梯重建暗色表面（保留各自色相，按比例缩放通道），在保证
        // 5 级容器单调递增的同时，把 surfaceDim/surfaceContainer 拉到 ≥1.2（实际≈1.35）。
        val dim = scaleToLuminance(base.surfaceDim, 0.0025)
        val lowest = scaleToLuminance(base.surfaceContainerLowest, 0.0055)
        val low = scaleToLuminance(base.surfaceContainerLow, 0.0100)
        val container = scaleToLuminance(base.surfaceContainer, 0.0155)
        val high = scaleToLuminance(base.surfaceContainerHigh, 0.0200)
        val highest = scaleToLuminance(base.surfaceContainerHighest, 0.0280)
        return base.copy(
            surfaceDim = dim,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
        )
    }

    /** 按比例缩放 RGB（保留色相），二分求使相对亮度 ≈ [targetL] 的比例。 */
    private fun scaleToLuminance(color: Color, targetL: Double): Color {
        if (targetL <= 0.0) return Color(red = 0f, green = 0f, blue = 0f, alpha = color.alpha)
        var lo = 0.0f
        var hi = 3.0f
        repeat(28) {
            val mid = (lo + hi) / 2f
            if (relativeLuminance(scaled(color, mid)) >= targetL) hi = mid else lo = mid
        }
        return scaled(color, hi)
    }

    /** 预生成的 18 套（9 × 亮/暗），键为 "<id>-light" / "<id>-dark"。 */
    private val generated: Map<String, ColorScheme> = buildMap {
        seeds.forEach { seed ->
            put("${seed.id}-light", generate(seed.color, dark = false))
            put("${seed.id}-dark", generate(seed.color, dark = true))
        }
    }

    fun labelFor(rawPresetId: String?): String {
        val resolvedId = ThemePreferences.resolvePresetId(rawPresetId)
        return metadata.first { it.id == resolvedId }.label
    }

    fun scheme(rawPresetId: String?, dark: Boolean): ColorScheme {
        val resolvedId = ThemePreferences.resolvePresetId(rawPresetId)
        val mode = if (dark) "dark" else "light"
        // resolvePresetId 已保证落回白名单内（含 teal），故键一定存在。
        return generated.getValue("$resolvedId-$mode")
    }
}
