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
            // Standard optimized release configuration.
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
    // HTML parsing compatibility library.
    implementation("org.jsoup:jsoup:1.14.3")
    // Device integrity diagnostics.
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
