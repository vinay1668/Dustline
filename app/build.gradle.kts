plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "io.dustline.game"
    compileSdk = 34
    defaultConfig {
        applicationId = "io.dustline.game"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "0.3.1"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
}
