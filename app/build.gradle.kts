import java.util.Locale

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val tag = (System.getenv("VERSION_TAG") ?: "v1.0.0").removePrefix("v")
val parts = tag.split(".").map { it.trim().toIntOrNull() }
val versionOk = parts.size >= 3 && parts.all { it != null }
val vName = if (versionOk) tag else "1.0.0"
val vCode = if (versionOk) (parts[0]!!.toInt() * 10000) + (parts[1]!!.toInt() * 100) + (parts[2]!!.toInt()) else 1

android {
    namespace = "com.imfliby.luauui"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.imfliby.luauui"
        minSdk = 24
        targetSdk = 34
        versionCode = vCode
        versionName = vName
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("org.luaj:luaj-jse:3.0.1")
}
