plugins {
    id("com.android.application")
}

android {
    namespace = "org.trailedger.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.trailedger.launcher"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
