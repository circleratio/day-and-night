import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
}

// The web version bundled in this app (doc/android/spec.md).
val webDir: File = rootProject.projectDir.resolve("../web").canonicalFile
val webVersion: String = (JsonSlurper().parse(webDir.resolve("package.json")) as Map<*, *>)["version"] as String
val webVersionCode: Int = webVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
    major * 10000 + minor * 100 + patch
}

android {
    namespace = "io.github.circleratio.dayandnight"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.circleratio.dayandnight"
        minSdk = 26
        targetSdk = 37
        // Same as the web version (web/package.json).
        versionCode = webVersionCode
        versionName = webVersion
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            // Bundle web/public as is, without copying it.
            assets.directories.add(webDir.resolve("public").path)
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("web.dir", webDir.path)
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
