plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Infra de screenshots condicional (veja comentário em dependencies).
val screenshotsEnabled = project.hasProperty("screenshots")

android {
    namespace = "app.opencodex"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.opencodex"
        minSdk = 26
        // targetSdk 28 is intentional: Android >= 29 blocks execve() from
        // app-writable directories (W^X). Termux and proot-based apps use the
        // same trick so binaries extracted into filesDir can still run.
        // The app is distributed as a standalone APK, not via Play Store.
        targetSdk = 28
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signing is performed in CI with apksigner so the keystore never
            // has to be present in the repository or in this build file.
        }
        getByName("debug") {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        // proot's loader needs an executable file on a noexec-safe path.
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/*.kotlin_module",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = false
        }
    }

    lint {
        // targetSdk 28 is a deliberate, documented trade-off (see above).
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
        abortOnError = false
        checkDependencies = true
    }

    sourceSets {
        getByName("test") {
            // Testes de screenshot ficam em src/screenshots/kotlin e só entram
            // com -Pscreenshots (CI não os compila nem baixa as deps deles).
            if (screenshotsEnabled) {
                java.srcDir("src/screenshots/kotlin")
            }
        }
    }

    testOptions {
        unitTests {
            // Robolectric + Compose (screenshots via Roborazzi): precisa dos
            // recursos Android (strings/layouts) no classpath de teste JVM.
            isIncludeAndroidResources = screenshotsEnabled
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    // Screenshots reais via Robolectric + Roborazzi (renderização JVM — sem
    // emulador). Ative com `-Pscreenshots -Dscreenshot.capture=true`.
    // Versões confirmadas no Maven Central / Google Maven e compatíveis com
    // AGP 8.7.3 / Kotlin 2.0.21 / BOM 2024.10.01:
    // - roborazzi 1.40.1: https://repo1.maven.org/maven2/io/github/takahirom/roborazzi/roborazzi/1.40.1/
    // - robolectric 4.14.1 (suporta sdk 34/35 + NATIVE graphics):
    //   https://repo1.maven.org/maven2/org/robolectric/robolectric/4.14.1/
    if (screenshotsEnabled) {
        testImplementation("org.robolectric:robolectric:4.14.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
        testImplementation("androidx.compose.ui:ui-test-junit4")
        // Activity ComponentActivity usada pelo createComposeRule (manifest).
        testImplementation("androidx.compose.ui:ui-test-manifest")
        // Necessário pelo roborazzi-compose (ActivityScenario/ApplicationProvider).
        testImplementation("androidx.test:core:1.6.1")
    }
}

tasks.withType<Test>().configureEach {
    // Captura de screenshots (Roborazzi): ./gradlew :app:testDebugUnitTest
    // -Dscreenshot.capture=true — Gradle NÃO herda -D do CLI em testes
    // forkados, então a flag é encaminhada explicitamente e liga também o
    // taskType Record do Roborazzi (captureRoboImage só grava com ele).
    // Sem a flag os testes de screenshot pulam (assumeTrue) — CI intacto.
    if (System.getProperty("screenshot.capture") == "true") {
        systemProperty("screenshot.capture", "true")
        systemProperty("roborazzi.test.record", "true")
    }
}
