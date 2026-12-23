plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.chohrhaen.diary"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.chohrhaen.diary"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.5.0"

        // v1.5.0: Supabase config + first-launch PIN hash are injected ONLY from GitHub Actions Secrets.
        // Never hard-coded in source — empty safe defaults for local builds.
        fun buildConfigQuote(value: String): String {
            val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
            return "\"$escaped\""
        }
        val envSupabaseUrl = (System.getenv("SUPABASE_URL") ?: "").trim()
        val envSupabaseAnonKey = (System.getenv("SUPABASE_ANON_KEY") ?: "").trim()
        val envCoupleCode = (System.getenv("COUPLE_CODE") ?: "").trim()
        val envSetupPinHash = (System.getenv("APP_SETUP_PIN_HASH") ?: "").trim().lowercase()
        buildConfigField("String", "SUPABASE_URL", buildConfigQuote(envSupabaseUrl))
        buildConfigField("String", "SUPABASE_ANON_KEY", buildConfigQuote(envSupabaseAnonKey))
        buildConfigField("String", "COUPLE_CODE", buildConfigQuote(envCoupleCode))
        buildConfigField("String", "APP_SETUP_PIN_HASH", buildConfigQuote(envSetupPinHash))
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
