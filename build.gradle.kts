plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
}
android {
    namespace = "app.repeatreader"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.repeatreader"
        minSdk = 30
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.$versionCode"
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("release.keystore")
            storePassword = System.getenv("KEY_PASSWORD")
            keyAlias = "app"
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("fixed") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
}
