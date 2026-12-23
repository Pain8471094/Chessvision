plugins {
id("com.android.application") version "8.7.3" apply false
id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}
android {
    namespace = "com.chessvision.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.chessvision.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
}
