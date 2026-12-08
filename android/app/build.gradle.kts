plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.simastore"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.simastore"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            // Standard release build; M8 training focuses on the exported protected Activity.
            isDebuggable = false
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // M2: deliberately vulnerable dependency; no exploit flow wired yet.
    implementation("org.jsoup:jsoup:1.14.3")
    // M7: app-level bypassable root diagnostics.
    implementation("com.scottyab:rootbeer-lib:0.1.2")
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.recyclerview)
    implementation(libs.constraintlayout)
    implementation(libs.swiperefreshlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
