import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    // baselineprofile 插件（consumer 侧）：把 :baselineprofile 在设备上采集的 profile
    // 回写到 src/release/generated/baselineProfiles/，release 构建自动打包（配合下方
    // 显式声明的 nonMinifiedRelease 变体与 baselineProfile {} 扩展）。
    alias(libs.plugins.androidx.baselineprofile)
    // 注意：不要配 aboutLibraries.offlineMode = true。开启后生成的 aboutlibraries.json
    // 里许可证 content 为空，「开源许可」页就只剩名称与链接。
    alias(libs.plugins.aboutlibraries)
}

// 签名口令与 H5 加密常量不写入仓库：优先读 local.properties（已忽略），其次读环境变量。
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun localValue(key: String, env: String): String? =
    localProperties.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.union.campus"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.union.campus"
        minSdk = 26
        targetSdk = 37
        versionCode = 91
        versionName = "0.6.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val jwH5Key = localValue("jw.h5EncryptKey", "JW_H5_ENCRYPT_KEY") ?: ""
        buildConfigField(
            "String",
            "JW_H5_ENCRYPT_KEY",
            "\"${jwH5Key.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
    }

    signingConfigs {
        create("release") {
            storeFile = file("union-release.keystore")
            storePassword = localValue("union.storePassword", "UNION_STORE_PASSWORD")
            keyAlias = localValue("union.keyAlias", "UNION_KEY_ALIAS") ?: "union"
            keyPassword = localValue("union.keyPassword", "UNION_KEY_PASSWORD")
        }
    }
    buildTypes {
        debug {
            // 和真机上的正式版共存：独立包名 → 独立安装、独立数据目录（凭证/设置/缓存互不影响）
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // 主屏与最近任务里区分：正式版「郑财校园」/ 调试版「郑财校园 Dev」
            resValue("string", "app_name", "郑财校园 Dev")
        }
        release {
            // 代码压缩/混淆 + 资源压缩：减小 APK、改善冷启、降低反编译可读性。
            // debug 保持不混淆，便于调试与堆栈定位。
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // baselineprofile 插件的非混淆变体（同名同构：initWith release、关混淆）。显式声明
        // 是为了改签名——插件要到 afterEvaluate 才创建同名变体，脚本里 getByName 拿不到。
        // 该变体只用于本机/CI 上跑 profile 生成与宏基准，永不发布，改用 debug 签名让生成
        // 链路不依赖正式签名口令（release 的签名配置保持原样，不受影响）。
        create("nonMinifiedRelease") {
            initWith(getByName("release"))
            matchingFallbacks.add("release")
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
        // debug 构建用 resValue 覆盖 app_name（郑财校园 Dev），需要显式开启
        resValues = true
    }
    androidResources {
        // 只保留实际使用的语言资源（中文 + 英文），裁掉第三方库附带的 80+ 语言翻译。
        localeFilters += listOf("zh", "en")
    }

    packaging {
        resources {
            // 库附带的 META-INF LICENSE.txt 共 11 份且多为同一份 Apache 全文重复（包内约 33.5KB）；
            // 运行期不读这些文件，许可页走 aboutlibraries.json（R.raw.aboutlibraries），排除不改变功能与外观。
            excludes += setOf("META-INF/**/LICENSE.txt")
        }
    }

    lint {
        // 0 告警门槛：warning 一律当 error（hint 同理），配合默认开启的 abortOnError，
        // 任何新告警都会让 lintDebug 直接失败——CI 的 lint job 拦的就是它。
        // 显式豁免集中在 app/lint.xml（目前仅 NewerVersionAvailable，ignore 不会被本开关升级）。
        warningsAsErrors = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    // Baseline Profile 运行时：首次启动把 APK 里 assets/dexopt/baseline.prof 安装进 ART，
    // 并在低于 Android 9 的设备上兜底；配合 src/release/generated/baselineProfiles 的产物。
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.biometric)

    // 桌面小组件（Glance）：material3 桥把工程的 teal M3 配色搬进 GlanceTheme
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.graphics.shapes)

    // Haze：Compose 毛玻璃效果（核心 + 玻璃质感层 + Material3 预设）
    implementation(libs.haze)
    implementation(libs.haze.glass)
    implementation(libs.haze.glass.material3)

    // MaterialKolor：从种子色生成 Material3 动态配色
    implementation(libs.materialkolor.material3)

    // Lucide 图标集
    implementation(libs.lucide)

    // Lottie Compose：JSON 动画
    implementation(libs.lottie.compose)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.aboutlibraries.compose.m3)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    // Baseline Profile 生产者：:baselineprofile 模块的宏基准测试（生成 profile 的场景）
    baselineProfile(project(":baselineprofile"))
}

baselineProfile {
    // 生成链路要在真实 ART（连接的设备/模拟器）上跑，不能挂进每次 assemble——profile 产物
    // 由 CI（.github/workflows/baseline-profile.yml，手动 dispatch）或本机连设备时显式执行
    // generateBaselineProfile 产出并提交进仓库，release 构建只负责打包已提交的 profile。
    automaticGenerationDuringBuild = false
    // Startup Profile → Dex 布局优化：AGP 按 startup-prof.txt 重排 dex，进一步减少冷启动
    // 时的 IO 与缺页（需在 API 33+ 的设备上采集才能产出 startup profile）。
    dexLayoutOptimization = true
}
