plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.celzero.bravedns.tormodule"
    compileSdk = 37

    defaultConfig {
        minSdk = 24
        targetSdk = 37
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation(libs.guardianprojectTorAndroid)
    implementation(libs.androidxCoreCoreKtx)
    implementation(libs.jetbrainsKotlinxKotlinxCoroutinesCore)
}
