plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.serenade.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.serenade.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 42
        versionName = "1.34"
        val socialUrl = providers.gradleProperty("SERENADE_SOCIAL_URL").orElse("").get()
        val socialKey = providers.gradleProperty("SERENADE_SOCIAL_KEY").orElse("").get()
        buildConfigField("String", "SOCIAL_URL", "\"${socialUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "SOCIAL_KEY", "\"${socialKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        vectorDrawables { useSupportLibrary = true }
        // ML Kit membawa native lib besar; hanya ARM (buang x86 emulator).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Dua APK terpisah (jangan digabung):
    // - modern: Android 13+ (minSdk 33), liquid glass penuh.
    // - legacy: Android 10–12 (minSdk 29), UI solid tanpa efek kaca.
    flavorDimensions += "era"
    productFlavors {
        create("modern") {
            dimension = "era"
            minSdk = 33
        }
        create("legacy") {
            dimension = "era"
            minSdk = 29
        }
    }

    // Keystore TETAP di repo: semua build (debug & release, CI maupun lokal)
    // ditandatangani kunci yang sama → update bisa langsung install, tidak
    // perlu uninstall. (Dulu: debug key CI acak per build → signature mismatch.)
    signingConfigs {
        create("shared") {
            storeFile = rootProject.file("keystore/serenade.keystore")
            storePassword = "serenade123"
            keyAlias = "serenade"
            keyPassword = "serenade123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("shared")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        // Backport Java library APIs used by the stream extractor to Android 10-12.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/INDEX.LIST", "**/module-info.class")
        }
        // Kompres .so di dalam APK (unduh lebih kecil; diekstrak saat install).
        jniLibs { useLegacyPackaging = true }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    // Varian _nio wajib: konfigurasinya yang memuat retarget java.net.URLDecoder
    // (decode(String, Charset) = API 33). Tanpa ini NewPipeExtractor crash
    // NoSuchMethodError di Android 10-12.
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
    // ── miuix: komponen & tema MIUI / HyperOS ──
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")

    // ── Liquid Glass asli (blur + lens refraction) ──
    "modernImplementation"("io.github.kyant0:backdrop-android:2.0.1")

    // ── Compose / Material3 (versi sejalan dengan miuix 0.9.4) ──
    implementation("androidx.compose.material3:material3:1.5.0-alpha22")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")

    // ── MVVM ──
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")

    // ── Playback: Media3 ExoPlayer + MediaSession (notifikasi / lockscreen) ──
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
    implementation("androidx.media3:media3-datasource:1.8.0")

    // ──Sumber stream: NewPipeExtractor (decipher signature + n-transform YouTube) ──
    // The legacy APK targets Android 10–12. v0.27 requires Java 17 runtime APIs;
    // keep the Java 11-built extractor on legacy while modern uses the current release.
    "modernImplementation"("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    "legacyImplementation"("com.github.TeamNewPipe:NewPipeExtractor:v0.26.5")
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    implementation("com.google.protobuf:protobuf-javalite:4.36.2")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.mozilla:rhino-engine:1.8.1")

    // ── Artwork ──
    implementation("io.coil-kt:coil-compose:2.7.0")

    // ── MediaStyle notification + MediaButtonReceiver (legacy media compat) ──
    implementation("androidx.media:media:1.7.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
}
