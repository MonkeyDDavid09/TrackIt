import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
val keystorePropsFile = System.getenv("TRACKIT_KEYSTORE_PROPERTIES")?.let { file(it) }
    ?: file((System.getenv("HOME") ?: System.getProperty("user.home")) + "/workspace/trackit-release/signing/keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val hasReleaseSigning = keystorePropsFile.exists()
android {
    namespace = "io.github.monkeyddavid09.trackit"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "36.1.0"
    defaultConfig {
        applicationId = "io.github.monkeyddavid09.trackit"
        minSdk = 26
        targetSdk = 35
        versionCode = 23
        versionName = "2.0.0-alpha21"
        vectorDrawables { useSupportLibrary = true }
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
            // Alpha20 perf round 2: R8 minify+shrink ON. material-icons-
            // extended ships thousands of unused icons; unminified dex
            // slowed cold start + class loading on every tab. Keep rules
            // in proguard-rules.pro cover Room/Work/widget/Gson/Compose.
            // Size may drop below 15 MB — smoothness wins (Rohit alpha20).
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
    buildFeatures { compose = true; buildConfig = false }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
    // Alpha21 asset pack: seed posters/backdrops/splash are already
    // compressed JPEG/WebP — store, don't deflate (faster install).
    androidResources { noCompress += listOf("jpg", "webp") }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.documentfile:documentfile:1.1.0")
    // Alpha21: Lottie empty-state/loading animations (bundled JSON).
    implementation("com.airbnb.android:lottie-compose:6.7.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Run javac in-process: Gradle worker daemons cannot connect back over
// loopback TCP in this VM (same workaround as GMtrack).
tasks.withType<org.gradle.api.tasks.compile.JavaCompile>().configureEach {
    options.isFork = false
    options.isIncremental = false
}

ksp {
    arg("room.generateKotlin", "true")
}
