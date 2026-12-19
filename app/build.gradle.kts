import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

// The signing key is deliberately not in this repository: a published key would
// let anyone sign an update that installs over the app. There is no working
// default here. The key is supplied either through the PAPERINK_* environment
// variables or through a local signing.properties at the repo root, which is
// gitignored. See docs/signing.md.
val signingPropertiesFile = rootProject.file("signing.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.exists()) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}

fun signingValue(envName: String, propertyName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: signingProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

// Shrinking is opt-in and off by default: a minified build has to be measured and run on a
// phone before it becomes the build that ships. `-PpaperinkShrink` produces one for comparing.
val shrinkRelease = providers.gradleProperty("paperinkShrink").orNull?.toBoolean() ?: false

val keyStorePath = signingValue("PAPERINK_KEYSTORE", "storeFile")
val storePasswordValue = signingValue("PAPERINK_STORE_PASSWORD", "storePassword")
val keyAliasValue = signingValue("PAPERINK_KEY_ALIAS", "keyAlias")
val keyPasswordValue = signingValue("PAPERINK_KEY_PASSWORD", "keyPassword")
val hasSigningKey = keyStorePath != null &&
    storePasswordValue != null &&
    keyAliasValue != null &&
    keyPasswordValue != null

android {
    namespace = "com.paperink.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.paperink"
        minSdk = 26
        targetSdk = 35
        // Tesseract ships native libraries for four architectures. The phone is arm64, so the
        // other three are left out rather than carried in the APK.
        ndk { abiFilters += listOf("arm64-v8a") }
        versionCode = 29
        versionName = "0.7.18"
    }

    signingConfigs {
        if (hasSigningKey) {
            create("release") {
                storeFile = file(keyStorePath!!)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = shrinkRelease
            isShrinkResources = shrinkRelease
            if (shrinkRelease) {
                proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro",
                )
            }
            if (hasSigningKey) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // The OCR and translation engines are native libraries of 24 MB together. Packing them
        // compressed makes the file he downloads smaller; the installer unpacks them once.
        jniLibs { useLegacyPackaging = true }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // The Compose UI tests drive real screens through Robolectric. Paparazzi's layoutlib runs
        // in the same JVM for the screenshot tests and starves the Compose clock, so the two kinds
        // of test are kept apart: the default task runs the screenshots, and the UI tests run in
        // their own JVM with `--tests '*ScreenUiTest'`. See docs/testing.md.
        unitTests.all { test ->
            test.filter { excludeTestsMatching("com.paperink.app.ScreenUiTest") }
            // The build machine is small: a test JVM that grows past this gets killed by the
            // kernel (exit 137) instead of failing a test.
            test.maxHeapSize = "500m"
        }
    }
}

tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    doFirst {
        if (!hasSigningKey) {
            throw GradleException(
                "No signing key. Set PAPERINK_KEYSTORE, PAPERINK_STORE_PASSWORD, PAPERINK_KEY_ALIAS " +
                    "and PAPERINK_KEY_PASSWORD, or create a gitignored signing.properties at the repo " +
                    "root. See docs/signing.md. A release build is never signed with a default key.",
            )
        }
    }
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "1100m"
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    // Per-app locales on API 29: the platform only has LocaleManager from API 33.
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:details"))
    implementation(project(":feature:collections"))

    testImplementation("junit:junit:4.13.2")
    testImplementation("app.cash.paparazzi:paparazzi:1.3.5")
    // A real activity on the JVM, so a language change can be tested the way the phone does it.
    testImplementation("org.robolectric:robolectric:4.12.2")
    // Screens driven by real gestures and real composition, not by reading the source.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("androidx.test:core:1.5.0")
}
