import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.matguitarist.orchard"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.matguitarist.orchard"
        minSdk = 33
        targetSdk = 37
        versionCode = 7
        versionName = "1.1.0"
        // The release's name; debug and test copies set their own below.
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // The benchmark copy skips the welcome cards: it never holds the Home role.
        buildConfigField("boolean", "SKIP_WELCOME", "false")
        buildConfigField("boolean", "BENCHMARK", "false")
    }
    // The release key lives outside the repo, in ~/Library/Developer/Orchard/; keystore.properties
    // (git-ignored) points to it. Without the file, release builds come out unsigned.
    val keystoreFile = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // The owner's Home app (io.github.matguitarist.orchard), signed with the release key.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // A release build signed with the debug key, as its own app, for the macrobenchmarks (S-005).
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            applicationIdSuffix = ".benchmark"
            manifestPlaceholders["appLabel"] = "Orchard Bench"
            proguardFiles("benchmark-rules.pro")
            buildConfigField("boolean", "SKIP_WELCOME", "true")
            buildConfigField("boolean", "BENCHMARK", "true")
        }
        // The copy the owner uses as Home app (.test), built like a release for speed: R8, not debuggable, and
        // signed with the debug key so it installs over the debug .test copy and keeps its layout.
        create("daily") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            applicationIdSuffix = ".test"
            manifestPlaceholders["appLabel"] = "Orchard Test"
        }
        debug {
            // Its own id, so a test build never replaces the copy the owner uses as Home app.
            applicationIdSuffix = if (project.hasProperty("testCopy")) ".test" else ".debug"
            // Never mistaken for the release: its own name, and amber stripes behind the icon (src/debug/res).
            manifestPlaceholders["appLabel"] = if (project.hasProperty("testCopy")) "Orchard Test" else "Orchard Debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    // shared/categories.json, read by AppsRepository.
    sourceSets.getByName("main").assets.directories.add("../../shared")
}

dependencies {
    implementation("io.github.matguitarist.androidlib:shell:0.1.0")
    implementation("io.github.matguitarist.androidlib:glass:0.1.0")
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // Names each composable in the benchmark's traces (with fullTracing.enable), to find what recomposes in a slow frame.
    "benchmarkImplementation"("androidx.compose.runtime:runtime-tracing")
    // Packaged, not side-loaded: Android 17 refuses to load the side-loaded copy (a writable file).
    "benchmarkImplementation"("androidx.tracing:tracing-perfetto:1.0.1")
    "benchmarkImplementation"("androidx.tracing:tracing-perfetto-binary:1.0.1")
    testImplementation("junit:junit:4.13.2")
    // Android's own org.json, for the unit tests of the layout backup (S-044); the app uses the phone's.
    testImplementation("org.json:json:20250517")
}
