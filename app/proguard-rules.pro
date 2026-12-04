# =============================================================================
# Union 校园 release 混淆规则（R8 + 资源压缩）
#
# release 已开启 isMinifyEnabled / isShrinkResources。业务代码不写 @Keep，
# 交给 R8 正常裁剪；这里只补充第三方库在 R8 full mode 下需要的保留规则。
# 修改后请跑 `./gradlew :app:assembleRelease` 验证：R8 报缺类/缺方法再往里补。
# =============================================================================

# 本项目开源，混淆（重命名）没有实际收益，还会让崩溃堆栈变成 a.b.c。
# 只保留 R8 的 shrinking + optimization + 资源压缩；类名/方法名/字段名保持可读。
-dontobfuscate

# 保留运行时可见注解（kotlinx.serialization 依赖 @Serializable/@Polymorphic 判断多态）
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepattributes *Annotation*,InnerClasses

# -----------------------------------------------------------------------------
# kotlinx.serialization
# 库自带 consumer 规则，但这里显式兜底：保留 @Serializable 类、生成的
# `$$serializer`（含 descriptor 字段）与 Companion.serializer()，
# 否则 R8 可能裁掉/改坏 serializer，导致缓存读写、接口解析在 release 直接崩。
# -----------------------------------------------------------------------------
-if @kotlinx.serialization.Serializable class **
-keep,allowshrinking,allowoptimization,allowobfuscation,allowaccessmodification class <1>

# 工程内所有生成的 serializer：整体保留（含 descriptor），保证序列化 JSON 结构稳定
-keep,includedescriptorclasses class com.union.campus.**$$serializer { *; }
-keepclassmembers class com.union.campus.** {
    *** Companion;
}
-keepclasseswithmembers class com.union.campus.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 通用兜底：任何 @Serializable 类的 Companion 与 serializer() 不被裁掉
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# 生成的 serializer 的 descriptor 字段禁用优化（部分 R8 版本优化后会字节码校验失败）
-keepclassmembers class **$$serializer {
    private ** descriptor;
}
-dontnote kotlinx.serialization.**

# -----------------------------------------------------------------------------
# aboutLibraries（开源许可页）
# 运行时用 kotlinx.serialization 解析构建期生成的 aboutlibraries.json，
# 实体与 serializer 一旦被裁或改名，许可页会空白/崩溃。这里整体保留实体。
# -----------------------------------------------------------------------------
-keep class com.mikepenz.aboutlibraries.entity.** { *; }
-keep class com.mikepenz.aboutlibraries.Libs { *; }
-keep class com.mikepenz.aboutlibraries.Libs$* { *; }
-keep class com.mikepenz.aboutlibraries.**$$serializer { *; }
-keepclassmembers class com.mikepenz.aboutlibraries.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# -----------------------------------------------------------------------------
# Compose
# Compose 的 AAR 自带 consumer 规则（runtime/ui 里的 proguard.txt 已包含
# throw*Exception、ModifierNodeElement 反射、hidden 类 -dontwarn 等）。
# 这里只需兜底 -dontwarn；不再额外 -keep 所有 @Composable 方法，避免妨碍 R8 优化。
# -----------------------------------------------------------------------------
-dontwarn androidx.compose.**
