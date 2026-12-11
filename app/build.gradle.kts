import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firebase opsional: plugin google-services hanya dipasang kalau file konfigurasinya sudah ada.
// Tanpa file ini aplikasi tetap bisa di-build & jalan offline (data hanya di HP sendiri).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// API key opsional dibaca dari local.properties (file ini tidak di-commit).
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localKey(name: String): String = (localProps.getProperty(name) ?: "").trim()

android {
    namespace = "com.example.skedarfppemob"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.skedarfppemob"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GOOGLE_PLACES_API_KEY", "\"${localKey("GOOGLE_PLACES_API_KEY")}\"")
        buildConfigField("String", "TICKETMASTER_API_KEY", "\"${localKey("TICKETMASTER_API_KEY")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    
    // Lifecycle ViewModel Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    
    // Location
    implementation("com.google.android.gms:play-services-location:21.1.0")
    
    // Compose Material Icons Extended
    implementation("androidx.compose.material:material-icons-extended:1.6.0")
    
    // Graphic Paths 16KB Fix
    implementation("androidx.graphics:graphics-path:1.1.0")
    
    // CameraX
    val camerax_version = "1.4.1"
    implementation("androidx.camera:camera-core:${camerax_version}")
    implementation("androidx.camera:camera-camera2:${camerax_version}")
    implementation("androidx.camera:camera-lifecycle:${camerax_version}")
    implementation("androidx.camera:camera-video:${camerax_version}")
    implementation("androidx.camera:camera-view:${camerax_version}")
    implementation("androidx.camera:camera-extensions:${camerax_version}")
    
    // Accompanist Permissions
    implementation("com.google.accompanist:accompanist-permissions:0.34.0")
    
    // OSMDroid Maps
    implementation("org.osmdroid:osmdroid-android:6.1.18")

    // Coil — memuat foto cafe (Google Places) & poster acara (Ticketmaster)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Firebase (paket Spark, gratis): login anonim + Firestore untuk profil, spill & ulasan bersama
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}