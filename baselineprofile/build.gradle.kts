plugins {
    // com.android.test：整模块就是 instrumented-test APK；AGP 9 内置 Kotlin，无需再挂 kotlin-android
    alias(libs.plugins.android.test)
    // baselineprofile 插件（producer 侧）：跑测试采集 profile 并回写 target（:app）源集
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.union.campus.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // 生成/测量的对象是 :app 的非混淆 release 变体
    targetProjectPath = ":app"
    // 测试 APK 自身承载 BaselineProfileRule，不往 :app 里塞测试代码
    experimentalProperties["android.experimental.self-instrumenting"] = true

    // 与 :app 对齐的宏基准变体（baselineprofile 插件会自动生成 nonMinifiedRelease 变体，
    // 这里只需补上跑基准测量用的 benchmark 变体；两者统一 debug 签名——模块产物从不发布，
    // 生成链路因此不依赖正式签名口令。
    buildTypes {
        create("benchmark") {
            isDebuggable = false
            matchingFallbacks.add("release")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

baselineProfile {
    // 走连接设备/模拟器（本机 MUMU、CI 的 android-emulator-runner 都是这条路），
    // 不配置 Gradle Managed Device。
    useConnectedDevices = true
}

dependencies {
    // BaselineProfileRule + MacrobenchmarkScope（冷启动采集场景）
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
}
