plugins {
  alias(libs.plugins.android.application)
}

val releaseVersionCode = (findProperty("VERSION_CODE")?.toString()?.toIntOrNull()) ?: 1001
val releaseVersionName = findProperty("VERSION_NAME")?.toString() ?: "1.0.1"

android {
  namespace = "com.asser.launcher"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.asser.launcher"
    minSdk = 19
    targetSdk = 28
    versionCode = releaseVersionCode
    versionName = releaseVersionName
  }

  signingConfigs {
    val storePath = System.getenv("SIGN_STORE_FILE")
    if (!storePath.isNullOrBlank() && file(storePath).exists()) {
      create("release") {
        storeFile = file(storePath)
        storePassword = System.getenv("SIGN_STORE_PASSWORD") ?: ""
        keyAlias = System.getenv("SIGN_KEY_ALIAS") ?: ""
        keyPassword = System.getenv("SIGN_KEY_PASSWORD") ?: ""
        enableV1Signing = true
        enableV2Signing = true
      }
    }
    getByName("debug") {
      enableV1Signing = true
      enableV2Signing = true
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      val releaseSign = signingConfigs.findByName("release")
      if (releaseSign != null) {
        signingConfig = releaseSign
      }
    }
    debug {
      isMinifyEnabled = false
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
  }

  buildFeatures {
    buildConfig = true
  }

  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }
}

// ZERO external dependencies — 100% pure Java + raw Android SDK (Zero-GMS, Zero-AndroidX)
dependencies {
}
