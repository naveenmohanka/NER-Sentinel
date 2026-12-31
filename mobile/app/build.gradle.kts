import java.net.URI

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
        val propertyConfig = listOf("FCM_APP_ID", "FCM_API_KEY", "FCM_SENDER_ID", "FCM_PROJECT_ID")
            .map { providers.gradleProperty(it).orNull }
        val configFile = file("google-services.json")
        val clientConfig = if (propertyConfig.all { !it.isNullOrBlank() }) {
            propertyConfig.map { it!! }
        } else if (configFile.exists()) {
            val json = groovy.json.JsonSlurper().parse(configFile) as Map<*, *>
            val projectInfo = json["project_info"] as Map<*, *>
            val clients = json["client"] as List<*>
            val client = clients.map { it as Map<*, *> }.firstOrNull {
                val info = it["client_info"] as? Map<*, *>
                val androidInfo = info?.get("android_client_info") as? Map<*, *>
                androidInfo?.get("package_name") == "com.kiit.nersentinel"
            } ?: error("google-services.json does not contain com.kiit.nersentinel")
            val info = client["client_info"] as Map<*, *>
            val keys = client["api_key"] as List<*>
            val key = keys.map { it as Map<*, *> }.firstNotNullOfOrNull { it["current_key"] as? String }
            listOf(info["mobilesdk_app_id"] as String, key ?: error("Missing Firebase API key"),
                projectInfo["project_number"].toString(), projectInfo["project_id"] as String)
        } else null
        if (clientConfig != null) {
            require(clientConfig.all { it.isNotBlank() }) { "Incomplete Firebase client configuration" }
            resValue("string", "google_app_id", clientConfig[0])
            resValue("string", "google_api_key", clientConfig[1])
            resValue("string", "gcm_defaultSenderId", clientConfig[2])
            resValue("string", "project_id", clientConfig[3])
        }
        versionCode = 1
        versionName = "1.0"
        val endpoint = providers.gradleProperty("NER_API_BASE_URL").orElse("http://10.0.2.2:8080/").get()
        buildConfigField("String", "API_BASE_URL", "\"$endpoint\"")
        buildConfigField("boolean", "FIELD_TEST", "false")
        val oidcIssuer = providers.gradleProperty("NER_OIDC_ISSUER").orElse("").get().trim()
        val oidcClient = providers.gradleProperty("NER_OIDC_CLIENT_ID").orElse("").get().trim()
        val oidcScope = providers.gradleProperty("NER_OIDC_SCOPE").orElse("openid").get().trim()
        require(oidcIssuer.isBlank() == oidcClient.isBlank()) { "Set both OIDC issuer and client ID" }
        if (oidcIssuer.isNotBlank()) {
            val issuerUri = URI(oidcIssuer)
            require(issuerUri.scheme == "https" && issuerUri.host != null && issuerUri.userInfo == null &&
                issuerUri.query == null && issuerUri.fragment == null) { "OIDC issuer must be an HTTPS URL" }
        }
        buildConfigField("boolean", "OIDC_ENABLED", (oidcIssuer.isNotBlank()).toString())
        buildConfigField("String", "OIDC_ISSUER", groovy.json.JsonOutput.toJson(oidcIssuer))
        buildConfigField("String", "OIDC_CLIENT_ID", groovy.json.JsonOutput.toJson(oidcClient))
        buildConfigField("String", "OIDC_SCOPE", groovy.json.JsonOutput.toJson(oidcScope))
        manifestPlaceholders["appAuthRedirectScheme"] = "com.kiit.nersentinel"
        manifestPlaceholders["allowCleartext"] = "false"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["allowCleartext"] = "true"
        }
        // A separate installation with its own database and no live push path.
        create("fieldTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".fieldtest"
            manifestPlaceholders["appAuthRedirectScheme"] = "com.kiit.nersentinel.fieldtest"
            buildConfigField("boolean", "OIDC_ENABLED", "false")
            versionNameSuffix = "-field-test"
            matchingFallbacks += listOf("debug")
            buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:18765/\"")
            buildConfigField("boolean", "FIELD_TEST", "true")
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
    testOptions { unitTests.isIncludeAndroidResources = true }
    buildFeatures {
        resValues = true
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("net.openid:appauth:0.11.1")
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
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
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
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.withType<Test>().configureEach {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
