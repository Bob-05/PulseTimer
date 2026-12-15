import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Room экспортирует схему в app/schemas: по ней проверяются миграции и
// следующие изменения схемы опираются на зафиксированную версию.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Копируем юридические документы из корня репозитория в сгенерированный
// assets-каталог. В самом репозитории дубликаты не храним.
//
// Явно указываем тип Provider<Directory>: layout.buildDirectory.dir()
// возвращает платформенный тип, и без явной аннотации Kotlin выводит
// его как «тип с платформенной nullability» — это даёт weak warning в IDE.
val legalAssetsDir: Provider<Directory> =
    layout.buildDirectory.dir("generated/legalAssets")

// Параметры подписи релиза читаем из keystore.properties в корне проекта.
// Файл не коммитится (см. .gitignore), поэтому секреты в репозиторий не попадают.
// Если файла нет, release собирается без подписи — его можно подписать вручную
// через Android Studio → Build → Generate Signed Bundle / APK.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

val copyLegalDocs by tasks.registering(Copy::class) {
    from(rootProject.file("PRIVACY_POLICY.md")) { into("legal") }
    from(rootProject.file("TERMS_OF_USE.md")) { into("legal") }
    into(legalAssetsDir)
}

tasks.named("preBuild") { dependsOn(copyLegalDocs) }

android {
    namespace = "com.pulsetimer"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.bahtiarazizov.pulsetimer"
        minSdk = 28
        targetSdk = 36
        versionCode = 3
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Конфигурация создаётся только при наличии keystore.properties,
        // иначе release остаётся неподписанным — как было раньше.
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // R8 включён. Раньше он был отключён, и в APK попадал весь dex
            // зависимостей целиком — без шринка и без удаления мёртвого кода.
            // Правила проекта — в proguard-rules.pro; Room, Compose, coroutines
            // и profileinstaller приносят свои consumer-правила сами.
            isMinifyEnabled = true
            // Убирает неиспользуемые ресурсы (иконки, строки, layout),
            // на которые больше нет ссылок после шринка кода.
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // Вариант для генерации baseline profile: тот же код, что release, но с
        // отладочной подписью. Без подписи `:app:generateBaselineProfile` не
        // может установить APK на устройство — release здесь не подписан.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // Тесты контроллера обучения гоняют корутины подготовки на JVM: без этого
        // android.util.Log из них бросает «not mocked».
        unitTests.isReturnDefaultValues = true
    }

    sourceSets {
        getByName("main") {
            // Каталог сгенерирован до сборки APK зависимостью preBuild → copyLegalDocs.
            // Добавляем File через directories, чтобы не использовать устаревший srcDir API.
            assets.directories.add(legalAssetsDir.get().asFile.absolutePath)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.media3.exoplayer)
    add("benchmarkImplementation", libs.androidx.compose.runtime.tracing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
    baselineProfile(project(":baselineprofile"))
}