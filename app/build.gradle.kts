plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.androidx.baselineprofile)
}

android {
  namespace = "com.movieapp.tv"
  compileSdk {
    version = release(37) { minorApiLevel = 2 }
  }

  defaultConfig {
    // Same id and signing certificate as the React Native 1.0.2 build, so this
    // app installs over it and keeps its MMKV data (docs/migration/mmkv-layout.md).
    applicationId = "com.movieapp.tv"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "2.0.0"
  }

  signingConfigs {
    // 1.0.2 shipped signed with this debug certificate (SHA-256 FA:C6:17:45:...:03:3B:9C).
    // A different key makes Android refuse the install-over.
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = signingConfigs.getByName("debug")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    buildConfig = false
  }

  testOptions {
    unitTests.isReturnDefaultValues = true
    unitTests.all { test ->
      // The source tests read recorded responses from outside the module; declared, a re-recorded fixture reruns them.
      test.inputs.dir(rootProject.layout.projectDirectory.dir("fixtures/source-responses"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("sourceResponseFixtures")
    }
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
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.tv.material)
  implementation(libs.androidx.compose.material.icons)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.datasource.okhttp)
  implementation(libs.androidx.media3.ui.compose)
  implementation(libs.androidx.profileinstaller)
  baselineProfile(project(":baselineprofile"))
  implementation(libs.coil.compose)
  implementation(libs.coil.network.okhttp)
  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.mmkv)
  debugImplementation(libs.androidx.compose.ui.tooling)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
}
