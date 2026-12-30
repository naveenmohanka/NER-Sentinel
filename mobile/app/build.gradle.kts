plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.kiit.nersentinel"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.kiit.nersentinel"
        minSdk = 26
        targetSdk = 36
        val fcmApp = providers.gradleProperty("FCM_APP_ID").orNull
        val fcmKey = providers.gradleProperty("FCM_API_KEY").orNull
        val fcmSender = providers.gradleProperty("FCM_SENDER_ID").orNull
        val fcmProject = providers.gradleProperty("FCM_PROJECT_ID").orNull
        if (listOf(fcmApp, fcmKey, fcmSender, fcmProject).all { !it.isNullOrBlank() }) {
            resValue("string", "google_app_id", fcmApp!!)
            resValue("string", "google_api_key", fcmKey!!)
            resValue("string", "gcm_defaultSenderId", fcmSender!!)
            resValue("string", "project_id", fcmProject!!)
        }
        versionCode = 1
        versionName = "1.0"
        val endpoint = providers.gradleProperty("NER_API_BASE_URL").orElse("http://10.0.2.2:8080/").get()
        buildConfigField("String", "API_BASE_URL", "\"$endpoint\"")
        manifestPlaceholders["allowCleartext"] = "false"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["allowCleartext"] = "true"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        resValues = true
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.12.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation(libs.androidx.room.runtime)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.android.gms:play-services-nearby:19.5.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
