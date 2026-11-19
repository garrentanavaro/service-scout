import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Push notifications need apps/android/app/google-services.json (never committed). Without it the app still
// builds and runs, just without push, which is what CI does.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

/*
 * Machine-specific settings, read from apps/android/local.properties (never committed) or -P on the command line:
 *   servicescout.devApiUrl=http://192.168.1.20:4000/   debug builds on a phone on the same Wi-Fi (default: the emulator)
 *   servicescout.apiUrl=https://api.example.com/        release builds; must be HTTPS
 * Release signing comes from apps/android/keystore.properties (see keystore.properties.example).
 */
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun setting(name: String): String? = (project.findProperty(name) as String?) ?: localProps.getProperty(name)

val devApiUrl = setting("servicescout.devApiUrl") ?: "http://10.0.2.2:4000/"
// A placeholder that can't resolve, so a release built without a real address fails loudly instead of calling a dev server
val releaseApiUrl = setting("servicescout.apiUrl") ?: "https://api.servicescout.invalid/"
require(releaseApiUrl.startsWith("https://")) { "servicescout.apiUrl must start with https:// (release builds block plain HTTP)" }

android {
    namespace = "com.servicescout.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.servicescout.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$devApiUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiUrl\"")
            // Unsigned until keystore.properties exists (Play Store needs a signed bundle)
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // R8 stays off: Retrofit + kotlinx.serialization need keep rules that haven't been tested yet
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    
    kotlinOptions {
        jvmTarget = "17"
    }
    
    buildFeatures {
        compose = true
        buildConfig = true
    }
    
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)
    implementation("androidx.compose.material:material-icons-extended")
    
    androidTestImplementation(composeBom)
    
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.8.2")
    // Custom Tabs: opens the Midtrans payment page in the browser, on top of the app
    implementation("androidx.browser:browser:1.8.0")
    
    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.7.7")
    
    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    
    // Hilt
    implementation("com.google.dagger:hilt-android:2.50")
    ksp("com.google.dagger:hilt-compiler:2.50")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    
    // Retrofit & OkHttp
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    
    // Kotlinx Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    
    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    
    // Coil
    implementation("io.coil-kt:coil-compose:2.5.0")
    
    // Play Services Location
    implementation("com.google.android.gms:play-services-location:21.2.0")

    // Push notifications
    implementation("com.google.firebase:firebase-messaging:24.0.3")

    // OpenStreetMap tiles for the live tracking map (free, no API key)
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    // Unit tests on the JVM, no emulator: ./gradlew :app:testDebugUnitTest
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    // The real org.json (android.jar only has stubs that throw in unit tests)
    testImplementation("org.json:json:20240303")
    
}
