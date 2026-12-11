plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

val allowEmulatorBenchmarks = providers.gradleProperty("allowEmulatorBenchmarks").isPresent

// Модуль только производит baseline profile для :app. Своего кода в приложение
// он не добавляет: тестовый APK запускается на устройстве, записывает, какие
// методы нужны холодному старту, и профиль уезжает в release-сборку.
android {
    namespace = "com.pulsetimer.baselineprofile"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        if (allowEmulatorBenchmarks) {
            testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
        }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
