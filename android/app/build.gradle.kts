plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}

android {
  namespace = "stripes.android"
  compileSdk = 35

  defaultConfig {
    applicationId = "stripes.android"
    minSdk = 26
    targetSdk = 35
    versionCode = 1
    versionName = "0.1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      // signed with the debug key so the APK installs directly; use your own key for the Play Store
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
}

dependencies {
  // Android ships org.json itself
  implementation(project(":stripecore")) {
    exclude(group = "org.json", module = "json")
  }
}
