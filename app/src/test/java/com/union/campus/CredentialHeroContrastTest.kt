package com.union.campus

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.union.campus.ui.screens.me.CredentialHeroScrimAlphaDark
import com.union.campus.ui.screens.me.CredentialHeroScrimAlphaLight
import com.union.campus.ui.theme.ThemePresets
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 凭证中心图片 Hero 卡的前景对比度守门（纯 JVM，不依赖 Android runtime）。
 *
 * 平台卡把 primaryContainer 以固定 alpha（[CredentialHeroScrimAlphaLight] / [CredentialHeroScrimAlphaDark]）
 * 叠在平台底片上。单测按最坏情况「底片为纯白像素」计算合成后的卡面底色（sRGB 通道 alpha 混合
 * out = pc·α + white·(1-α)），再与 onPrimaryContainer 做 WCAG 2.x 对比度比较，要求 9 套预设 × 亮暗
 * 共 18 套全部 ≥4.5（目标 ≥4.6 留余量）。
 *
 * 同时评估按钮/退出文字落在 primaryContainer 卡面上的候选配色：primary 作文字、outline 作边框、
 * error 作退出文字。实测它们在多数预设下不达标（primary 3.5~、outline 1.5~3.3、error 2.1~4.98），
 * 因此 [PlatformCard] 把已绑定次级按钮改为 inverse tonal filled、退出文字改用 onPrimaryContainer；
 * 本测最终守住「实际生效」的颜色对（反相按钮 / 退出文字 / 未绑定主按钮），确保换色后不掉档。
 */
class CredentialHeroContrastTest {

    private val presets = listOf("teal", "blue", "purple", "pink", "red", "orange", "yellow", "green", "gray")

    private fun srgbToLinear(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

    private fun luminance(color: Color): Double =
        0.2126 * srgbToLinear(color.red.toDouble()) +
            0.7152 * srgbToLinear(color.green.toDouble()) +
            0.0722 * srgbToLinear(color.blue.toDouble())

    private fun ratio(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** sRGB 通道 alpha 混合：src 以 alpha 叠在 dst 之上，返回不透明结果（与 Compose 的 sRGB 直混一致）。 */
    private fun compositeOver(src: Color, alpha: Float, dst: Color): Color = Color(
        red = src.red * alpha + dst.red * (1f - alpha),
        green = src.green * alpha + dst.green * (1f - alpha),
        blue = src.blue * alpha + dst.blue * (1f - alpha),
        alpha = 1f,
    )

    /** 合成后的卡面底色：primaryContainer 的 scrim 叠在纯白底片像素上（最坏情况）。 */
    private fun heroSurface(scheme: ColorScheme, dark: Boolean): Color {
        val alpha = if (dark) CredentialHeroScrimAlphaDark else CredentialHeroScrimAlphaLight
        return compositeOver(scheme.primaryContainer, alpha, Color.White)
    }

    @Test
    fun heroScrimKeepsOnPrimaryContainerReadable() {
        val failures = mutableListOf<String>()
        val summary = mutableListOf<String>()
        val minText = 4.5
        for (id in presets) {
            for (dark in listOf(false, true)) {
                val scheme = ThemePresets.scheme(id, dark)
                val mode = if (dark) "dark" else "light"
                val surface = heroSurface(scheme, dark)
                val r = ratio(scheme.onPrimaryContainer, surface)
                val tag = "$id-$mode"
                val alpha = if (dark) CredentialHeroScrimAlphaDark else CredentialHeroScrimAlphaLight
                summary += "HERO %-11s onPrimaryContainer/hero = %.3f (a=%.2f)".format(tag, r, alpha)
                if (r < minText) {
                    failures += "$tag onPrimaryContainer/hero = %.3f (< %.1f)".format(r, minText)
                }
            }
        }
        summary.forEach { println(it) }
        if (failures.isNotEmpty()) {
            throw AssertionError(
                "onPrimaryContainer 在合成 Hero 卡面上对比度不足 ${failures.size} 项:\n" +
                    failures.joinToString("\n"),
            )
        }
    }

    @Test
    fun cardForegroundPairsMeetThresholds() {
        // 原始候选配色（已绑定次级按钮的 primary 文字 / outline 边框、退出 error 文字）在多数预设的
        // primaryContainer 上不达标（实测 primary 3.5~、outline 1.5~3.3、error 2.1~4.98），据此在
        // PlatformCard 内改为「inverse tonal filled」次级按钮（onPrimaryContainer 底 + primaryContainer
        // 文字）并把退出/解绑文字改用 onPrimaryContainer。这里守住改动后「实际生效」的颜色对，
        // 并把原始候选值打印出来便于追溯（原始对已不再直接使用，故只记录、不据此断言）。
        val failures = mutableListOf<String>()
        val summary = mutableListOf<String>()
        for (id in presets) {
            for (dark in listOf(false, true)) {
                val scheme = ThemePresets.scheme(id, dark)
                val mode = if (dark) "dark" else "light"
                val tag = "$id-$mode"
                val bg = scheme.primaryContainer
                val heroBg = heroSurface(scheme, dark)

                // 原始候选（仅记录）：多数低于阈值，正是改成下面反相 / onPrimaryContainer 的原因。
                val rawPrimary = ratio(scheme.primary, bg)
                val rawOutline = ratio(scheme.outline, bg)
                val rawError = ratio(scheme.error, bg)
                summary += "RAW  %-11s primary=%.2f outline=%.2f error=%.2f".format(tag, rawPrimary, rawOutline, rawError)

                // 实际生效：反相按钮（primaryContainer 文字 / onPrimaryContainer 底）、退出文字
                // （onPrimaryContainer 落在合成 Hero 卡面上）、未绑定主按钮（onPrimary / primary）。
                val inverseBtn = ratio(scheme.primaryContainer, scheme.onPrimaryContainer)
                val logout = ratio(scheme.onPrimaryContainer, heroBg)
                val filledMain = ratio(scheme.onPrimary, scheme.primary)
                summary += "USED %-11s inverseBtn=%.2f logout(hero)=%.2f filledMain=%.2f".format(tag, inverseBtn, logout, filledMain)

                if (inverseBtn < 4.5) failures += "$tag primaryContainer/onPrimaryContainer = %.3f (< 4.5)".format(inverseBtn)
                if (logout < 4.5) failures += "$tag onPrimaryContainer/hero = %.3f (< 4.5)".format(logout)
                if (filledMain < 4.5) failures += "$tag onPrimary/primary = %.3f (< 4.5)".format(filledMain)
            }
        }
        summary.forEach { println(it) }
        if (failures.isNotEmpty()) {
            throw AssertionError(
                "卡面前景颜色对未达标 ${failures.size} 项:\n" + failures.joinToString("\n"),
            )
        }
    }

    /** 校准辅助：打印亮/暗各自「onPrimaryContainer 在合成卡面 ≥4.6」所需的最小 alpha，便于设定常量。 */
    @Test
    fun reportRequiredScrimAlpha() {
        for (dark in listOf(false, true)) {
            var worst = 0f
            var worstPreset = ""
            for (id in presets) {
                val scheme = ThemePresets.scheme(id, dark)
                var a = 0f
                while (a <= 1.0f) {
                    val surface = compositeOver(scheme.primaryContainer, a, Color.White)
                    if (ratio(scheme.onPrimaryContainer, surface) >= 4.6) break
                    a += 0.005f
                }
                if (a > worst) {
                    worst = a
                    worstPreset = id
                }
            }
            println(
                "REQUIRED scrim alpha ${if (dark) "dark" else "light"} for >=4.6 = %.3f (%s)".format(
                    worst, worstPreset,
                ),
            )
        }
        assertTrue(true)
    }
}
