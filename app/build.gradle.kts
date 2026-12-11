plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Só para o widget (Glance).
    id("org.jetbrains.kotlin.plugin.compose")
}

val musixVersion = providers.gradleProperty("musixVersion").get()
val (major, minor, patch) = musixVersion.split(".").map(String::toInt)
val keystorePath: String? = System.getenv("MUSIX_KEYSTORE_PATH")

android {
    namespace = "musix.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "musix.android"
        minSdk = 33
        // 32 de propósito: do 33 em diante o Android não deixa o app ligar o Bluetooth.
        targetSdk = 32
        versionCode = major * 10_000 + minor * 100 + patch
        versionName = musixVersion
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("MUSIX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MUSIX_KEY_ALIAS")
                keyPassword = System.getenv("MUSIX_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Convive no aparelho com o app publicado, que tem outra assinatura.
            applicationIdSuffix = ".dev"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    lint {
        // Distribuído fora da Play Store: o targetSdk antigo é uma decisão, não um descuido.
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    testImplementation("junit:junit:4.13.2")
}
