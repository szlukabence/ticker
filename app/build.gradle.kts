plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "dev.ticker.converter"
    compileSdk = 37

    androidResources {
        // Lists the app's languages for Android 13+'s per-app language setting.
        generateLocaleConfig = true
        localeFilters += listOf("en", "hu", "de", "fr", "es", "it", "pt-rBR", "pl", "nl", "tr", "cs", "ru", "uk")
    }

    defaultConfig {
        applicationId = "io.github.szlukabence.ticker"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "0.7.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // F-Droid builds one APK per processor type with -Pabi=<abi>. Each gets versionCode*10 + n; the
        // 64-bit builds get the higher codes so phones that run both pick them.
        providers.gradleProperty("abi").orNull?.let { abi ->
            val n = listOf("armeabi-v7a", "x86", "arm64-v8a", "x86_64").indexOf(abi)
            require(n >= 0) { "Unknown abi '$abi'" }
            versionCode = versionCode!! * 10 + n
            ndk { abiFilters += abi }
        }
    }

    val storeFile = providers.gradleProperty("TICKER_STORE_FILE").orNull
    signingConfigs {
        if (storeFile != null) {
            create("release") {
                this.storeFile = file(storeFile)
                storePassword = providers.gradleProperty("TICKER_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("TICKER_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("TICKER_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            if (storeFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.reorderable)
    implementation(libs.tesseract4android)
    implementation(libs.glance.appwidget)
    implementation(libs.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
