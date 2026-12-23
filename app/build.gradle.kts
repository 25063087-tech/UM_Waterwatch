import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services) apply false
}

// Web address of the photo service (tools/drive-photos). Shared privately, like
// google-services.json. Without it the app builds and photos stay on the phone.
val photoUploadUrl: String = rootProject.file("local.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) }.getProperty("photo.upload.url") }
    .orEmpty().trim()

android {
    namespace = "my.edu.um.waterwatch"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Keep this id in sync with the Android app Track 2 registers in Firebase.
        applicationId = "my.edu.um.waterwatch"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "PHOTO_UPLOAD_URL", "\"$photoUploadUrl\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.hilt.android)
    implementation(libs.maplibre.android.sdk)
    implementation(libs.coil.compose)
    ksp(libs.hilt.compiler)

    // Firebase is always on the classpath so the Firestore repositories compile on
    // every machine. FirebaseInitProvider is removed in the manifest, and
    // core/firebase/FirebaseSession initialises Firebase only when google-services.json
    // was present at build time; without it the app keeps its in-memory repositories.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.zxing.embedded)
    if (file("google-services.json").exists()) {
        implementation(libs.firebase.storage)
    }

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
