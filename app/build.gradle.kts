plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.pinjambang"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.pinjambang"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // pinjambang-backend URL. 10.0.2.2 is the host machine as seen from the emulator.
        // On a physical phone, use your computer's LAN IP, e.g. "http://192.168.1.10:3001/".
        buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:3001/\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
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
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // Loads item photos from the backend (/uploads/...).
    implementation("io.coil-kt:coil:2.7.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
}