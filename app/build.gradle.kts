plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

val fdroidBuild = providers.gradleProperty("fdroid").map { it.toBooleanStrict() }.orElse(false).get()

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.chatso.vxpqmr"
    minSdk = 24
    targetSdk = 36
    versionCode = 25
    versionName = "1.2.13"
    buildConfigField("boolean", "ENABLE_GITHUB_UPDATES", (!fdroidBuild).toString())
    if (fdroidBuild) ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  sourceSets.named("main") {
    kotlin.directories.add(if (fdroidBuild) "src/fdroid/java" else "src/standard/java")
  }
  if (fdroidBuild) {
    sourceSets.named("release") { manifest.srcFile("src/fdroid/AndroidManifest.xml") }
    sourceSets.named("debug") { manifest.srcFile("src/fdroid/AndroidManifest.xml") }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      if (!fdroidBuild) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  val isReleaseTask = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
  }
  splits {
    abi {
      isEnable = isReleaseTask && !fdroidBuild
      reset()
      include("arm64-v8a", "armeabi-v7a", "x86_64")
      isUniversalApk = true
    }
  }
  androidResources {
    localeFilters += listOf("en", "pt", "es", "fr", "de", "ja", "zh")
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  packaging {
    jniLibs {
      // Keep the published native libraries identical with or without an installed NDK.
      if (fdroidBuild) keepDebugSymbols += "**/*.so"
      pickFirsts += listOf("lib/**/libjnidispatch.so")
      excludes += listOf(
        "lib/armeabi/**",
        "lib/mips/**",
        "lib/mips64/**",
        "lib/x86/**"
      )
    }
    resources {
      excludes += listOf(
        "/META-INF/{AL2.0,LGPL2.1}",
        "META-INF/LICENSE*",
        "META-INF/NOTICE*",
        "META-INF/*.version",
        "kotlin-tooling-metadata.json",
        "DebugProbesKt.bin"
      )
    }
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  // Internal CameraX preview removed; app uses external system camera via TakePicture
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.mlkit.vision)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  // Unused in main source set (@Preview annotations are not used)
  // implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.effect)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.transformer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.coil.gif)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.zxing.core)
  // implementation(libs.play.services.code.scanner)
  if (!fdroidBuild) {
    implementation(libs.mlkit.barcode.scanning)
  }
  implementation(libs.iroh.kmp)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
