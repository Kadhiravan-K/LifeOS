import java.io.FileInputStream
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.example"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.aistudio.lifeos.vtrqkx"
    minSdk = 24
    targetSdk = 36
    versionCode = 40001
    versionName = "4.0.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    val keystorePropsFile = rootProject.file("keystore.properties")
    if (keystorePropsFile.exists()) {
      val props = Properties().apply {
        load(FileInputStream(keystorePropsFile))
      }
      val keyPath = props.getProperty("storeFile") ?: "${rootDir}/release.keystore"
      val keyFile = run {
        val candidate = file(keyPath)
        if (candidate.exists()) candidate else rootProject.file(keyPath)
      }
      if (keyFile.exists()) {
        create("release") {
          storeFile = keyFile
          storePassword = props.getProperty("storePassword")
          keyAlias = props.getProperty("keyAlias") ?: "lifeos"
          keyPassword = props.getProperty("keyPassword") ?: props.getProperty("storePassword")
        }
      }
    } else {
      val releaseKeyPath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/release.keystore"
      val releaseKeyFile = run {
        val candidate = file(releaseKeyPath)
        if (candidate.exists()) candidate else rootProject.file(releaseKeyPath)
      }
      val storePass = System.getenv("STORE_PASSWORD")
      if (releaseKeyFile.exists() && storePass != null) {
        create("release") {
          storeFile = releaseKeyFile
          storePassword = storePass
          keyAlias = System.getenv("KEY_ALIAS") ?: "lifeos"
          keyPassword = System.getenv("KEY_PASSWORD") ?: storePass
        }
      }
    }
    val debugKeyFile = file("${rootDir}/debug.keystore")
    if (debugKeyFile.exists()) {
      create("debugConfig") {
        storeFile = debugKeyFile
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfigs.findByName("release")?.let {
        signingConfig = it
      }
    }
    debug {
      signingConfigs.findByName("debugConfig")?.let {
        signingConfig = it
      }
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  lint {
    abortOnError = true
    checkReleaseBuilds = true
    baseline = file("lint-baseline.xml")
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  sourceSets {
    getByName("androidTest").assets.srcDirs("$projectDir/schemas")
    getByName("test").assets.srcDirs("$projectDir/schemas")
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.play.billing.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)

  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)

  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)

  "ksp"(libs.androidx.room.compiler)
}
