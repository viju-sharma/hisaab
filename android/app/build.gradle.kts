import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

/// Keys and endpoints come from local.properties or the environment, never from
/// the repository. See android/README.md for the full list.
val local =
  Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
  }

fun setting(name: String, default: String = ""): String =
  local.getProperty(name) ?: providers.environmentVariable(name).orNull ?: default

fun String.quoted() = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
  namespace = "site.hisaab.app"
  compileSdk { version = release(37) { minorApiLevel = 2 } }

  defaultConfig {
    applicationId = "site.hisaab.app"
    minSdk = 26
    targetSdk = 37
    versionCode = setting("HISAAB_VERSION_CODE", "1").toInt()
    versionName = "1.0.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    buildConfigField("String", "FIREBASE_PROJECT_ID", setting("FIREBASE_PROJECT_ID").quoted())
    buildConfigField("String", "FIREBASE_APP_ID", setting("FIREBASE_APP_ID").quoted())
    buildConfigField("String", "FIREBASE_API_KEY", setting("FIREBASE_API_KEY").quoted())
    buildConfigField("String", "FIREBASE_SENDER_ID", setting("FIREBASE_SENDER_ID").quoted())
  }

  signingConfigs {
    create("release") {
      setting("HISAAB_KEYSTORE").takeIf { it.isNotEmpty() }?.let {
        storeFile = file(it)
        storePassword = setting("HISAAB_KEYSTORE_PASSWORD")
        keyAlias = setting("HISAAB_KEY_ALIAS")
        keyPassword = setting("HISAAB_KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    debug {
      // Installs beside the released app and never talks to production.
      applicationIdSuffix = ".debug"
      buildConfigField("String", "API_URL", setting("HISAAB_DEBUG_API_URL", "http://localhost:3000").quoted())
      buildConfigField("String", "CLERK_KEY", setting("CLERK_TEST_PUBLISHABLE_KEY").quoted())
      manifestPlaceholders["appLabel"] = "Hisaab Dev"
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      buildConfigField("String", "API_URL", setting("HISAAB_API_URL", "https://www.hisaab.site").quoted())
      buildConfigField("String", "CLERK_KEY", setting("CLERK_LIVE_PUBLISHABLE_KEY").quoted())
      manifestPlaceholders["appLabel"] = "Hisaab"
      signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
    }
    // The release build with debug signing and the local server, for measuring
    // speed and catching anything R8 breaks before it reaches anyone.
    create("staging") {
      initWith(getByName("release"))
      matchingFallbacks += "release"
      applicationIdSuffix = ".debug"
      signingConfig = signingConfigs.getByName("debug")
      buildConfigField("String", "API_URL", setting("HISAAB_DEBUG_API_URL", "http://localhost:3000").quoted())
      buildConfigField("String", "CLERK_KEY", setting("CLERK_TEST_PUBLISHABLE_KEY").quoted())
      manifestPlaceholders["appLabel"] = "Hisaab Staging"
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1,versions/**}" } }
  androidResources { generateLocaleConfig = false }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

kotlin { jvmToolchain(17) }

dependencies {
  implementation(platform(libs.compose.bom))
  implementation(libs.compose.ui)
  implementation(libs.compose.material3)
  implementation(libs.compose.tooling.preview)
  debugImplementation(libs.compose.tooling)

  implementation(libs.core.ktx)
  implementation(libs.splash)
  implementation(libs.activity.compose)
  implementation(libs.lifecycle.runtime)
  implementation(libs.lifecycle.viewmodel)
  implementation(libs.lifecycle.viewmodel.nav3)
  implementation(libs.lifecycle.process)
  implementation(libs.nav3.runtime)
  implementation(libs.nav3.ui)
  implementation(libs.profileinstaller)

  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)
  implementation(libs.work)
  implementation(libs.datastore)

  implementation(libs.serialization.json)
  implementation(platform(libs.okhttp.bom))
  implementation(libs.okhttp)
  implementation(libs.coil.compose)
  implementation(libs.coil.okhttp)

  implementation(libs.clerk.ui)
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.messaging)

  testImplementation(libs.junit)
  testImplementation(libs.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
  androidTestImplementation(libs.test.runner)
  androidTestImplementation(libs.test.ext)
  // For LookTest, which draws the restyled pieces on a device so they can be looked at.
  androidTestImplementation(platform(libs.compose.bom))
  androidTestImplementation(libs.compose.ui.test.junit4)
  debugImplementation(libs.compose.ui.test.manifest)
}
