import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

fun signingProp(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.omnislate.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.omnislate.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 9
        versionName = "1.0.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseKeystorePath = signingProp("OMNISLATE_KEYSTORE_PATH")
    val releaseKeystorePassword = signingProp("OMNISLATE_KEYSTORE_PASSWORD")
    val releaseKeyAlias = signingProp("OMNISLATE_KEY_ALIAS")
    val releaseKeyPassword = signingProp("OMNISLATE_KEY_PASSWORD")
    val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
        !releaseKeystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseKeystorePath).isFile

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "ADS_ENABLED", "false")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "ADS_ENABLED", "true")
            // Defaults to Google's official test AdMob IDs until real IDs are set in local.properties / CI env
            val admobAppId = signingProp("OMNISLATE_ADMOB_APP_ID")
                ?: "ca-app-pub-3940256099942544~3347511713"
            val admobBannerUnitId = signingProp("OMNISLATE_ADMOB_BANNER_AD_UNIT_ID")
                ?: "ca-app-pub-3940256099942544/9214589741"
            manifestPlaceholders["admobAppId"] = admobAppId
            buildConfigField(
                "String",
                "ADMOB_BANNER_AD_UNIT_ID",
                "\"$admobBannerUnitId\""
            )
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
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
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.stream.webrtc.android)

    "playImplementation"(libs.play.services.ads)
    "playImplementation"(libs.user.messaging.platform)
    constraints {
        "playImplementation"(libs.androidx.fragment) {
            because("Upgrade transitive androidx.fragment:1.1.0 pulled by play-services-basement")
        }
    }

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
