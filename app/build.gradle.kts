plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val starDemo = providers.gradleProperty("starDemo").orNull == "true"

android {
    // Keep the competition build and its assets unchanged unless explicitly opted in.
    sourceSets.getByName("main").java.srcDir(if (starDemo) "src/starDemo/java" else "src/routes/java")
    if (starDemo) {
        // Build-type overlays take priority over main's materials and models.
        for (name in listOf("debug", "release")) {
            sourceSets.getByName(name).assets.srcDir("src/starDemo/assets")
        }
        sourceSets.getByName("debug").apply {
            java.srcDir("src/starDemoDebug/java")
            manifest.srcFile("src/starDemoDebug/AndroidManifest.xml")
        }
    }
    namespace = "com.trae.pico.christmas"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.trae.pico.christmas"
        minSdk = 35
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters.add("arm64-v8a")
            if (providers.gradleProperty("emulator").orNull == "true") abiFilters.add("x86_64")
        }
    }

    buildTypes {
        debug {
            if (starDemo) applicationIdSuffix = ".demo"
            else if (providers.gradleProperty("routesPreview").orNull == "true") applicationIdSuffix = ".routes"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        noCompress += listOf("glb", "gltf", "bin", "usdz")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)
    implementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.tooling.preview)
}

configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
