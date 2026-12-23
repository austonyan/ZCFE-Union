package com.union.campus

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.prismMeshText
import androidx.compose.ui.graphics.toArgb
import com.union.campus.ui.theme.ThemePresets
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 校验 MaterialKolor 生成的 9 套预设（亮/暗共 18 套）满足与 tools/check-contrast.py
 * 相同的 WCAG 门槛。纯 JVM 单元测试：不依赖 Android runtime，直接读 ThemePresets.scheme。
 *
 * 阈值（与脚本一致）：
 *   * on{Primary,Secondary,Tertiary} / {role}、on*Container / *Container >= 4.5
 *   * {primary,secondary,tertiary} 作文字色：亮 vs surfaceContainerHigh、暗 vs surface >= 4.5
 *   * on*Fixed / *Fixed、on*FixedVariant / *FixedDim >= 4.5
 *   * onError/error、onErrorContainer/errorContainer >= 4.5
 *   * onSurface/onSurfaceVariant 在页面/卡片/分组表面 >= 4.5
 *   * outline vs surface、vs surfaceContainerHigh >= 3.0
 *   * surfaceDim/surfaceContainer >= 1.2（层级可辨）且表面明度排序单调
 */
class ThemePresetContrastTest {

    private val presetIds = listOf("teal", "blue", "purple", "pink", "red", "orange", "yellow", "green", "gray")
    private val layerRoles = listOf(
        "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer",
        "surfaceContainerHigh", "surfaceContainerHighest",
    )
    private val minText = 4.5
    private val minOutline = 3.0
    private val minLayer = 1.2

    // sRGB 相对亮度，与 tools/check-contrast.py 完全一致
    private fun srgbToLinear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun luminance(color: Color): Double {
        val argb = color.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * srgbToLinear(r) + 0.7152 * srgbToLinear(g) + 0.0722 * srgbToLinear(b)
    }

    private fun ratio(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun role(scheme: ColorScheme, name: String): Color = when (name) {
        "primary" -> scheme.primary
        "onPrimary" -> scheme.onPrimary
        "primaryContainer" -> scheme.primaryContainer
        "onPrimaryContainer" -> scheme.onPrimaryContainer
        "secondary" -> scheme.secondary
        "onSecondary" -> scheme.onSecondary
        "secondaryContainer" -> scheme.secondaryContainer
        "onSecondaryContainer" -> scheme.onSecondaryContainer
        "tertiary" -> scheme.tertiary
        "onTertiary" -> scheme.onTertiary
        "tertiaryContainer" -> scheme.tertiaryContainer
        "onTertiaryContainer" -> scheme.onTertiaryContainer
        "error" -> scheme.error
        "onError" -> scheme.onError
        "errorContainer" -> scheme.errorContainer
        "onErrorContainer" -> scheme.onErrorContainer
        "onSurface" -> scheme.onSurface
        "onSurfaceVariant" -> scheme.onSurfaceVariant
        "surface" -> scheme.surface
        "surfaceDim" -> scheme.surfaceDim
        "surfaceContainerLowest" -> scheme.surfaceContainerLowest
        "surfaceContainerLow" -> scheme.surfaceContainerLow
        "surfaceContainer" -> scheme.surfaceContainer
        "surfaceContainerHigh" -> scheme.surfaceContainerHigh
        "surfaceContainerHighest" -> scheme.surfaceContainerHighest
        "outline" -> scheme.outline
        "primaryFixed" -> scheme.primaryFixed
        "primaryFixedDim" -> scheme.primaryFixedDim
        "onPrimaryFixed" -> scheme.onPrimaryFixed
        "onPrimaryFixedVariant" -> scheme.onPrimaryFixedVariant
        "secondaryFixed" -> scheme.secondaryFixed
        "secondaryFixedDim" -> scheme.secondaryFixedDim
        "onSecondaryFixed" -> scheme.onSecondaryFixed
        "onSecondaryFixedVariant" -> scheme.onSecondaryFixedVariant
        "tertiaryFixed" -> scheme.tertiaryFixed
        "tertiaryFixedDim" -> scheme.tertiaryFixedDim
        "onTertiaryFixed" -> scheme.onTertiaryFixed
        "onTertiaryFixedVariant" -> scheme.onTertiaryFixedVariant
        else -> throw IllegalArgumentException("unknown role $name")
    }

    @Test
    fun prismTextOnCardsAndLayeredContainers() {
        for (dark in listOf(false, true)) {
            val schemes = presetIds.map { ThemePresets.scheme(it, dark) }
            fun meshMinimum(highContrast: Boolean) = schemes.minOf { s ->
                val alpha = if (highContrast) PrismMesh.TextContainerAlpha else PrismMesh.SurfaceAlpha
                // 渐变各端点与径向高光峰值同时叠加，保守估算最不利底色。
                val seeds = listOf(s.primary, s.tertiary, s.secondary, s.primaryContainer, s.secondaryContainer, s.tertiaryContainer)
                listOf(s.primaryContainer to s.onPrimaryContainer, s.errorContainer to s.onErrorContainer).minOf { (bg, fg) ->
                    seeds.minOf { seed ->
                        val linear = seed.copy(alpha = alpha).compositeOver(bg)
                        ratio(if (highContrast) prismMeshText(dark) else fg, s.primary.copy(alpha = alpha / 2).compositeOver(linear))
                    }
                }
            }
            fun card(s: ColorScheme) = if (dark) s.surfaceContainer else s.surfaceContainerLowest
            val before = schemes.minOf { ratio(it.onSurfaceVariant, card(it)) }
            val after = schemes.minOf { ratio(it.onSurface, card(it)) }
            fun faint(alpha: Float) = schemes.minOf { s ->
                val page = if (dark) s.surfaceDim else s.surfaceContainerHigh
                ratio(s.onSurfaceVariant.copy(alpha = alpha).compositeOver(page), page)
            }
            val mesh = meshMinimum(true)
            println("dark=$dark card=$before -> $after faint=${faint(0.85f)} -> ${faint(1f)} mesh=${meshMinimum(false)} -> $mesh")
            assertTrue(minOf(after, faint(1f), mesh) >= minText)
        }
    }

    @Test
    fun allGeneratedPresetsMeetWcag() {
        val failures = mutableListOf<String>()
        val summary = mutableListOf<String>()
        for (id in presetIds) {
            for (dark in listOf(false, true)) {
                val scheme = ThemePresets.scheme(id, dark)
                val mode = if (dark) "dark" else "light"
                val tag = "$id-$mode"
                val pageBg = if (dark) "surface" else "surfaceContainerHigh"
                val textRatios = mutableListOf<Double>()
                val outlineRatios = mutableListOf<Double>()

                fun check(fg: String, bg: String, threshold: Double) {
                    val r = ratio(role(scheme, fg), role(scheme, bg))
                    if (threshold == minOutline) outlineRatios += r else textRatios += r
                    if (r < threshold) {
                        failures += "$tag $fg/$bg = %.3f (< %.1f)".format(r, threshold)
                    }
                }

                for (r in listOf("primary", "secondary", "tertiary")) {
                    val cap = r.replaceFirstChar { it.uppercase() }
                    check("on$cap", r, minText)
                    check("on${cap}Container", "${r}Container", minText)
                    check(r, pageBg, minText)
                    check("on${cap}Fixed", "${r}Fixed", minText)
                    check("on${cap}FixedVariant", "${r}FixedDim", minText)
                }
                check("onError", "error", minText)
                check("onErrorContainer", "errorContainer", minText)

                for (bg in listOf("surface", "surfaceDim") + layerRoles) {
                    check("onSurface", bg, minText)
                    check("onSurfaceVariant", bg, minText)
                }
                check("outline", "surface", minOutline)
                check("outline", "surfaceContainerHigh", minOutline)

                val layerPair = if (dark) "surfaceDim" to "surfaceContainer"
                else "surfaceContainerHigh" to "surfaceContainerLowest"
                val layerRatio = ratio(role(scheme, layerPair.first), role(scheme, layerPair.second))
                if (layerRatio < minLayer) {
                    failures += "$tag ${layerPair.first}/${layerPair.second} (layer) = %.3f (< %.1f)"
                        .format(layerRatio, minLayer)
                }

                val luminances = layerRoles.map { luminance(role(scheme, it)) }
                val orderingOk = if (dark) {
                    luminances.zipWithNext().all { (a, b) -> a < b }
                } else {
                    luminances.zipWithNext().all { (a, b) -> a > b }
                }
                if (!orderingOk) {
                    failures += "$tag surface container ordering not monotonic: $luminances"
                }

                summary += "SUMMARY %-12s minText=%.2f minOutline=%.2f layer=%.2f ordering=%s"
                    .format(tag, textRatios.min(), outlineRatios.min(), layerRatio, if (orderingOk) "PASS" else "FAIL")
            }
        }
        summary.forEach { println(it) }
        if (failures.isNotEmpty()) {
            throw AssertionError("WCAG 未达标 ${failures.size} 项:\n" + failures.joinToString("\n"))
        }
    }
}
