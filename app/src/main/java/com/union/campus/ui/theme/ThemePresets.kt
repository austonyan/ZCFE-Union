package com.union.campus.ui.theme

import androidx.compose.material3.ColorScheme
import com.union.campus.domain.ThemePreferences

/** 设置页与主题装配共享的预设元数据；只保存稳定id与展示名，不保存用户选择。 */
data class ThemePresetMetadata(
    val id: String,
    val label: String,
)

object ThemePresets {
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
    }

    fun labelFor(rawPresetId: String?): String {
        val resolvedId = ThemePreferences.resolvePresetId(rawPresetId)
        return metadata.first { it.id == resolvedId }.label
    }

    fun scheme(rawPresetId: String?, dark: Boolean): ColorScheme {
        val resolvedId = ThemePreferences.resolvePresetId(rawPresetId)
        return when (resolvedId) {
            "teal" -> if (dark) DarkColors else LightColors
            else -> PresetPalettes.scheme(resolvedId, dark)
                ?: if (dark) DarkColors else LightColors
        }
    }
}
