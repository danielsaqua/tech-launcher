plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.techlauncher.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.techlauncher.tv"
        minSdk = 28
        targetSdk = 34
        // No GitHub, cada compilação ganha um número maior (para a atualização automática)
        val build = System.getenv("VC")?.toIntOrNull() ?: 100
        versionCode = build
        versionName = "2.3 (build $build)"
    }

    signingConfigs {
        create("fixa") {
            // Chave fixa: cada novo APK instala por cima do anterior
            storeFile = file("techlauncher.keystore")
            storePassword = "techlauncher"
            keyAlias = "techlauncher"
            keyPassword = "techlauncher"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixa")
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
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
