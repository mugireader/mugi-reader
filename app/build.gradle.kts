plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.mugi.reader"
    ndkVersion = "29.0.14206865"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "app.mugi.reader"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        externalNativeBuild {
            cmake { targets += listOf("hoshidicts_jni") }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "Mugi Debug"
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            // Signed with the debug key unless a real keystore is configured, so the APK installs on the owner's phone.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            manifestPlaceholders["appLabel"] = "Mugi Reader"
            // arm64 for phones; `-PreleaseAbis=arm64-v8a,x86_64` adds the emulator ABI for release smoke tests.
            ndk { abiFilters += (providers.gradleProperty("releaseAbis").orNull ?: "arm64-v8a").split(",") }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }
    // The JNI class de.manhhao.hoshi.HoshiDicts must keep its package, so its source is used in place.
    sourceSets["main"].kotlin.directories.add(
        rootProject.file("third_party/hoshidicts-kotlin-bridge/app/src/main/java").absolutePath
    )
    // Personal build content (tools/bundle/): dictionaries and sample clips, gitignored. Absent in a clean clone.
    file("bundled").takeIf { it.isDirectory }?.let { sourceSets["main"].assets.directories.add(it.absolutePath) }
    androidResources { noCompress += listOf("zip", "mkv") }
    sourceSets["androidTest"].assets.directories.add(rootProject.file("tools/fixtures/out").absolutePath)
    sourceSets["test"].resources.directories.add(rootProject.file("tools/fixtures/out").absolutePath)
    testOptions { unitTests.isReturnDefaultValues = true }
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mpv.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
