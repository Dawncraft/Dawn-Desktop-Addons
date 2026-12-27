plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.live2d.sdk.cubism.framework"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    api(files("libs/live2d_android.jar"))
    compileOnly(files("libs/Live2DCubismCore.aar"))
}
