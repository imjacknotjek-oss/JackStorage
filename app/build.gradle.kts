plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}

val signingKeystorePath = System.getenv("SIGNING_KEYSTORE_PATH")
val signingKeyAlias = System.getenv("SIGNING_KEY_ALIAS")
val signingKeyPassword = System.getenv("SIGNING_KEY_PASSWORD")
val signingStorePassword = System.getenv("SIGNING_STORE_PASSWORD")
val hasReleaseSigning = !signingKeystorePath.isNullOrBlank()
    && !signingKeyAlias.isNullOrBlank()
    && !signingKeyPassword.isNullOrBlank()
    && !signingStorePassword.isNullOrBlank()

android {
 namespace = "com.jackmiller.storageid"
 compileSdk = 35
 defaultConfig {
  applicationId = "com.jackmiller.storageid"
  minSdk = 21
  targetSdk = 35
  versionCode = 1
  versionName = "1.0.0"
 }
 signingConfigs {
  if (hasReleaseSigning) {
   create("release") {
    storeFile = file(signingKeystorePath!!)
    storePassword = signingStorePassword
    keyAlias = signingKeyAlias
    keyPassword = signingKeyPassword
   }
  }
 }
 buildTypes {
  release {
   if (hasReleaseSigning) {
    signingConfig = signingConfigs.getByName("release")
   }
   isMinifyEnabled = true
   isShrinkResources = true
   proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
  }
  debug {
   applicationIdSuffix = ".debug"
  }
 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { compose = true }
 packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.9.3")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
 debugImplementation("androidx.compose.ui:ui-tooling")
}
