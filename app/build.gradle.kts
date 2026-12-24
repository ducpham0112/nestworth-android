plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// The repository is public, so google-services.json is not committed (CI writes it from a secret).
// Without it the app builds and runs, only push is unavailable.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "dev.ducpham.nestworth"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.ducpham.nestworth"
        minSdk = 26
        targetSdk = 35
        // CI passes the run number so every build installs over the previous one.
        versionCode = (System.getenv("NESTWORTH_VERSION_CODE") ?: "4").toInt()
        versionName = System.getenv("NESTWORTH_VERSION_NAME") ?: "1.4.0"
    }

    // Release signing comes from environment variables (set by CI from repository secrets).
    // Without them, assembleRelease produces an unsigned APK.
    val keystorePath = System.getenv("NESTWORTH_KEYSTORE_PATH")
    val releaseSigning = if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
        signingConfigs.create("release") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("NESTWORTH_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("NESTWORTH_KEY_ALIAS")
            keyPassword = System.getenv("NESTWORTH_KEY_PASSWORD")
        }
    } else null

    buildTypes {
        debug {
            // Lets a debug build sit next to the release build; debug builds never self-update.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.webkit:webkit:1.12.1")

    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-base:18.5.0") // GoogleApiAvailability

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
