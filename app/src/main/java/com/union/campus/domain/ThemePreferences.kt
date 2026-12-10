package com.union.campus.domain

/**
 * 主题三轴的纯配置解析：只负责稳定id、模式与来源生效规则，不依赖 Android 或 Compose。
 *
 * 原始偏好与实际生效值分离：未知旧值在本设备回退，但解析本身不写存储，
 * 只有设置页在用户主动选择后才持久化新值。
 */
object ThemePreferences {
    const val DefaultMode = "system"
    const val DefaultPresetId = "teal"

    val modes: List<String> = listOf("system", "light", "dark")
    val presetIds: List<String> = listOf(
        "teal",
        "blue",
        "purple",
        "pink",
        "red",
        "orange",
        "yellow",
        "green",
        "gray",
    )

    fun resolveMode(rawMode: String?): String = rawMode?.takeIf { it in modes } ?: DefaultMode

    fun isKnownPresetId(rawPresetId: String?): Boolean =
        rawPresetId?.let { it in presetIds } ?: false

    fun resolvePresetId(rawPresetId: String?): String =
        rawPresetId?.takeIf { it in presetIds } ?: DefaultPresetId

    /** 新写入统一走白名单；空白与未知值归一为品牌青。 */
    fun normalizePresetWrite(rawPresetId: String?): String = resolvePresetId(rawPresetId)

    fun resolve(
        rawMode: String?,
        rawPresetId: String?,
        requestedDynamicColor: Boolean,
        supportsDynamicColor: Boolean,
        systemDark: Boolean,
    ): ResolvedThemePreferences = ResolvedThemePreferences(
        rawMode = rawMode,
        rawPresetId = rawPresetId,
        requestedDynamicColor = requestedDynamicColor,
        supportsDynamicColor = supportsDynamicColor,
        systemDark = systemDark,
    )
}

data class ResolvedThemePreferences(
    val rawMode: String?,
    val rawPresetId: String?,
    val requestedDynamicColor: Boolean,
    val supportsDynamicColor: Boolean,
    val systemDark: Boolean,
) {
    val resolvedMode: String = ThemePreferences.resolveMode(rawMode)
    val resolvedPresetId: String = ThemePreferences.resolvePresetId(rawPresetId)
    val presetIsKnown: Boolean = ThemePreferences.isKnownPresetId(rawPresetId)
    val effectiveDynamicColor: Boolean = requestedDynamicColor && supportsDynamicColor
    val usesWallpaperColor: Boolean = effectiveDynamicColor
    val wallpaperRequestedButUnsupported: Boolean = requestedDynamicColor && !supportsDynamicColor
    val resolvedDark: Boolean = when (resolvedMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
}
