import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val appVersion = providers.gradleProperty("appVersion").get()
val appAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

// Holds passwords, so git ignores it. Without it the release build is left unsigned.
val signingFile = rootProject.file("keystore.properties")

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

android {
    namespace = "com.jaqscanner.app"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }
    ndkVersion = libs.versions.android.ndk.get()

    defaultConfig {
        applicationId = "com.jaqscanner.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // 1.2.3 becomes 10203: Android installs an update only when this number grows.
        versionCode = appVersion.split(".").fold(0) { code, part -> code * 100 + part.toInt() }
        versionName = appVersion

        ndk {
            abiFilters += appAbis
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_shared"
                cppFlags += "-std=c++17"
            }
        }
    }

    signingConfigs {
        if (signingFile.exists()) {
            val signing = Properties().apply { signingFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        prefab = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Built here because the multiplatform library plugin has no CMake support. The sources live in :shared.
    externalNativeBuild {
        cmake {
            path = file("../shared/src/cpp/CMakeLists.txt")
            version = libs.versions.android.cmake.get()
        }
    }

    packaging {
        // OpenCV's AAR and our own library ship the same NDK runtime.
        jniLibs.pickFirsts += "**/libc++_shared.so"
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

base {
    archivesName = "JaQScanner-$appVersion"
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.opencv)
}

// The script skips what is already built.
val buildTesseractAndroid = tasks.register<Exec>("buildTesseractAndroid") {
    environment("ANDROID_NDK", androidComponents.sdkComponents.ndkDirectory.get().asFile.path)
    commandLine(listOf(rootProject.file("scripts/build-tesseract.sh").path) + appAbis)
}
tasks.matching { it.name.startsWith("configureCMake") }.configureEach { dependsOn(buildTesseractAndroid) }
