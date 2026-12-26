plugins {
id("com.android.application")
kotlin("android")
}
android {
namespace = "dev.noah.waqt"
compileSdk = 34
defaultConfig {
applicationId = "dev.noah.waqt"
minSdk = 26
targetSdk = 34
versionCode = 2
versionName = "1.0.0"
}
// One keystore, kept only in an Actions secret, so every build carries the same
// signature and a phone can update the app in place instead of refusing it.
// Without the secret (a local build) the debug keystore signs and nothing changes.
val ksPath = System.getenv("WAQT_KEYSTORE") ?: ""
signingConfigs {
if (ksPath.isNotEmpty()) {
create("waqt") {
storeFile = file(ksPath)
storePassword = System.getenv("WAQT_STORE_PASSWORD")
keyAlias = System.getenv("WAQT_KEY_ALIAS") ?: "waqt"
keyPassword = System.getenv("WAQT_KEY_PASSWORD")
}
}
}
buildTypes {
getByName("debug") {
signingConfig = signingConfigs.findByName("waqt") ?: signingConfigs.getByName("debug")
}
}
compileOptions {
sourceCompatibility = JavaVersion.VERSION_17
targetCompatibility = JavaVersion.VERSION_17
}
kotlinOptions { jvmTarget = "17" }
testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
testImplementation("junit:junit:4.13.2")
}
