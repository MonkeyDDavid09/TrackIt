import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    // Pins built-in Kotlin to 2.3.21 under AGP 9; runtime dep below is
    // required by the compose compiler and is shrunk out by R8 (unused).
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing (optional): point TRACKIT_KEYSTORE_PROPERTIES at a
// properties file outside the repo with storeFile/storePassword/keyAlias/keyPassword.
// Without it the release build is unsigned; debug builds use the debug key.
val keystorePropsFile = System.getenv("TRACKIT_KEYSTORE_PROPERTIES")?.let { file(it) }
val keystoreProps = Properties().apply {
    if (keystorePropsFile != null && keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = keystorePropsFile != null && keystorePropsFile.exists()

// Bundle the web app from the repo root into the APK assets (www/).
val webAssetsDir = layout.buildDirectory.dir("generated/webAssets").get().asFile
val copyWebAssets by tasks.registering(Sync::class) {
    from(rootProject.projectDir.parentFile) {
        include("index.html", "styles.css", "app.js", "data.js", "icon.svg", "manifest.webmanifest")
    }
    into(File(webAssetsDir, "www"))
}

android {
    namespace = "io.github.monkeyddavid09.trackit"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "io.github.monkeyddavid09.trackit"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
        debug { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", webAssetsDir)
        }
    }
}

tasks.named("preBuild") { dependsOn(copyWebAssets) }


kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}


dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.runtime:runtime")
}
