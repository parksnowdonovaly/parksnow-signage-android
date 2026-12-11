plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "sk.parksnow.signage"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "sk.parksnow.signage"
        minSdk = 26
        targetSdk = 37
        versionCode = providers.gradleProperty("parksnowVersionCode").orElse("4").get().toInt()
        versionName = providers.gradleProperty("parksnowVersionName").orElse("1.0.2").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testBuildType = "verification"

    signingConfigs {
        create("distribution") {
            val keyFile = providers.environmentVariable("PARKSNOW_KEYSTORE").orNull
            if (keyFile != null) {
                storeFile = file(keyFile)
                storePassword = providers.environmentVariable("PARKSNOW_STORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("PARKSNOW_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("PARKSNOW_KEY_PASSWORD").orNull
            }
        }
    }
    buildTypes {
        create("verification") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".verification"
            versionNameSuffix = "-verification"
            matchingFallbacks += "debug"
        }
        release {
            if (providers.environmentVariable("PARKSNOW_KEYSTORE").isPresent) signingConfig = signingConfigs.getByName("distribution")
            optimization {
                // Scoped R8 output failed at startup with IllegalAccessError in Kotlin
                // collections on the release TV smoke test. Keep this release unshrunk
                // until optimized output passes the same clean-device test.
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
    }
}

dependencies {
    implementation("com.android.tools.build:apksig:9.5.3")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}