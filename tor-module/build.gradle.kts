plugins {
    id("com.android.library")
}

android {
    namespace = "com.celzero.bravedns.tormodule"
    compileSdk = 37

    defaultConfig {
        minSdk = 24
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
}

dependencies {
    implementation(libs.guardianprojectTorAndroid)
    implementation(libs.androidxCoreCoreKtx)
    implementation(libs.jetbrainsKotlinxKotlinxCoroutinesCore)
}
