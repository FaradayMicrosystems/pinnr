plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.pinnr.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pinnr.app"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.7.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        buildConfigField("String", "UPDATE_REPO", "\"FaradayMicrosystems/pinnr\"")
        // true only in the Google Play build (see the "play" build type below).
        buildConfigField("boolean", "PLAY_BUILD", "false")
    }

    // Fixed key from GitHub secrets so each build can install over the last one
    // (Android refuses updates signed with a different key; uninstalling deletes pins).
    val ksFile = System.getenv("PINNR_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (ksFile != null) create("pinnr") {
            storeFile = ksFile
            storePassword = System.getenv("PINNR_KEY_PASSWORD")
            keyAlias = "pinnr"
            keyPassword = System.getenv("PINNR_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            if (ksFile != null) signingConfig = signingConfigs.getByName("pinnr")
        }
        release {
            isMinifyEnabled = false
            if (ksFile != null) signingConfig = signingConfigs.getByName("pinnr")
        }
        // Google Play build (same approach as Truckie): gradle bundlePlay -> app/build/outputs/bundle/play/app-play.aab
        // Signed with the same fixed Pinnr key, which Play uses as the UPLOAD key (Play re-signs installs
        // with its own app signing key). Differences from the GitHub APK, both Play policy:
        //  - no GitHub update check or self-install (Play apps update only through Play), and
        //  - no REQUEST_INSTALL_PACKAGES permission (removed in src/play/AndroidManifest.xml).
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "PLAY_BUILD", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Show the full failure message in the CI log, not just "AssertionError at line N".
        unitTests.all {
            it.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    // UI tests that run on the build machine (Robolectric), no phone needed.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("androidx.car.app:app:1.4.0")
    implementation("androidx.car.app:app-projected:1.4.0")

    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Some libraries pull in an old Fragment; ActivityResult permission requests need 1.3+ (release lint).
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Drag to reorder tag tiles on the Tag Now screen.
    implementation("sh.calvin.reorderable:reorderable:2.4.3")
    // Map view (OpenStreetMap, free, no API key). Same library as Truckie.
    implementation("org.osmdroid:osmdroid-android:6.1.20")
}
