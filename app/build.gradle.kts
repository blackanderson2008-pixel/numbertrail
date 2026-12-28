import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

// Optional local AdMob production IDs (never committed to Git).
// Debug builds ALWAYS force Google's official test IDs.
val admobPropertiesFile = rootProject.file("admob.properties")
val admobProperties = Properties().apply {
    if (admobPropertiesFile.exists()) {
        admobPropertiesFile.inputStream().use { load(it) }
    }
}

val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
val testRewardedUnitId = "ca-app-pub-3940256099942544/5224354917"

val releaseAdMobAppId = admobProperties.getProperty("ADMOB_APP_ID")
    ?.takeIf { it.isNotBlank() } ?: testAdMobAppId
val releaseHintUnitId = admobProperties.getProperty("ADMOB_REWARDED_HINT_UNIT_ID")
    ?.takeIf { it.isNotBlank() } ?: testRewardedUnitId
val releaseRescueUnitId = admobProperties.getProperty("ADMOB_REWARDED_RESCUE_UNIT_ID")
    ?.takeIf { it.isNotBlank() } ?: releaseHintUnitId

android {
    namespace = "com.jchuang1977.numbertrail"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jchuang1977.numbertrail"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                val storeFilePath = keystoreProperties.getProperty("storeFile")
                if (!storeFilePath.isNullOrBlank()) {
                    storeFile = rootProject.file(storeFilePath)
                    storePassword = keystoreProperties.getProperty("storePassword")
                    keyAlias = keystoreProperties.getProperty("keyAlias")
                    keyPassword = keystoreProperties.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["ADMOB_APP_ID"] = testAdMobAppId
            buildConfigField("String", "ADMOB_REWARDED_HINT_UNIT_ID", "\"$testRewardedUnitId\"")
            buildConfigField("String", "ADMOB_REWARDED_RESCUE_UNIT_ID", "\"$testRewardedUnitId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            manifestPlaceholders["ADMOB_APP_ID"] = releaseAdMobAppId
            buildConfigField("String", "ADMOB_REWARDED_HINT_UNIT_ID", "\"$releaseHintUnitId\"")
            buildConfigField("String", "ADMOB_REWARDED_RESCUE_UNIT_ID", "\"$releaseRescueUnitId\"")
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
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

    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.google.play.services.ads)
    implementation(libs.google.ump)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
