plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.serenade.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.serenade.app"
        minSdk = 33
        targetSdk = 36
        versionCode = 8
        versionName = "1.5"
        vectorDrawables { useSupportLibrary = true }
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
    }
}

dependencies {
    // ── miuix: komponen & tema MIUI / HyperOS ──
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")

    // ── Liquid Glass asli (blur + lens refraction) ──
    implementation("io.github.kyant0:backdrop-android:2.0.1")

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
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    implementation("com.google.protobuf:protobuf-javalite:4.36.2")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.mozilla:rhino-engine:1.8.1")

    // ── Artwork ──
    implementation("io.coil-kt:coil-compose:2.7.0")

    // ── Google account picker native (login tanpa WebView) ──
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("androidx.media:media:1.7.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
}