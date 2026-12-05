import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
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
        versionCode = 76
        versionName = "0.3.9"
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
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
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
}
