import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.thoramp"
    compileSdk = 36

    defaultConfig {
        applicationId = "tech.thorley.thoramp"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "1.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        animationsDisabled = true
    }
}

// Lock release runtime dependencies so CI can run SCA against app/gradle.lockfile.
// After changing dependencies, refresh with:
//   ./gradlew :app:dependencies --configuration releaseRuntimeClasspath --write-locks
configurations.configureEach {
    resolutionStrategy {
        // GHSA-xxph-c9ww-hj94 / CVE-2026-102554
        force("com.google.guava:guava:33.7.2-android")
    }
}

dependencyLocking {
    lockAllConfigurations()
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.common)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// Privacy Gate: verify merged manifests NEVER contain network or microphone permissions
tasks.register("verifyNoForbiddenPermissions") {
    group = "verification"
    description = "Fails the build if any telemetry, location or mic permission appears in merged manifests; verifies INTERNET is declared for user streams."
    dependsOn("processDebugMainManifest")
    doLast {
        val forbidden = listOf(
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.RECORD_AUDIO",
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION"
        )
        val mergedManifest = layout.buildDirectory
            .file("intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml")
            .get().asFile
        if (!mergedManifest.exists()) {
            throw GradleException("Merged manifest not found at ${mergedManifest.absolutePath}")
        }
        val text = mergedManifest.readText()
        val violations = forbidden.filter { text.contains(it) }
        if (violations.isNotEmpty()) {
            throw GradleException("PRIVACY VIOLATION! Forbidden permissions found in merged manifest: $violations")
        }
        if (!text.contains("android.permission.INTERNET")) {
            throw GradleException("NETWORK GATE: INTERNET permission is missing from the merged manifest.")
        }
        logger.lifecycle("Thor-Amp telemetry gate PASSED: INTERNET present, 0 telemetry/location/mic permissions.")
    }
}

tasks.matching { it.name == "testDebugUnitTest" }.configureEach {
    dependsOn("verifyNoForbiddenPermissions")
}

tasks.register("verifyReleaseNoForbiddenPermissions") {
    group = "verification"
    description = "Fails the build if any telemetry, location or mic permission appears in the release manifest; verifies INTERNET is declared."
    dependsOn("processReleaseMainManifest")
    doLast {
        val forbidden = listOf(
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.RECORD_AUDIO",
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION"
        )
        val mergedManifest = layout.buildDirectory
            .file("intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml")
            .get().asFile
        if (!mergedManifest.exists()) {
            throw GradleException("Merged release manifest not found at ${mergedManifest.absolutePath}")
        }
        val text = mergedManifest.readText()
        val violations = forbidden.filter { text.contains(it) }
        if (violations.isNotEmpty()) {
            throw GradleException("PRIVACY VIOLATION! Forbidden permissions found in release manifest: $violations")
        }
        if (!text.contains("android.permission.INTERNET")) {
            throw GradleException("NETWORK GATE: INTERNET permission is missing from the merged release manifest.")
        }
        logger.lifecycle("Thor-Amp RELEASE telemetry gate PASSED: INTERNET present, 0 telemetry/location/mic permissions.")
    }
}
