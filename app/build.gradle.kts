import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}



val coreDir = (project.findProperty("coreDir") as String?)
    ?: rootProject.file("core").absolutePath

android {
    namespace = "com.seedlessds.app"
    compileSdk = 36
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "com.seedlessds.app"
        minSdk = 21
        targetSdk = 36
        versionCode = 115
        versionName = "1.0.4"

        ndk {
            abiFilters += "arm64-v8a"
        }

        externalNativeBuild {
            cmake {
                arguments += "-DSEEDLESS_CORE_DIR=$coreDir"
                System.getenv("SEEDLESS_THIRD_PARTY_DIR")?.let { arguments += "-DSEEDLESS_THIRD_PARTY_DIR=$it" }
                project.findProperty("nativePgo")?.let { arguments += "-DSEEDLESS_USE_PGO=$it" }
                cppFlags += "-std=c++17"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }



    val qaSigning = providers.gradleProperty("qaSigning").orNull == "true"
    signingConfigs {
        val local = Properties()
        val localFile = rootProject.file("local.properties")
        if (localFile.isFile) localFile.inputStream().use { local.load(it) }

        create("playUpload") {
            fun uploadProperty(localKey: String, environmentKey: String): String? =
                local.getProperty(localKey)?.takeIf(String::isNotBlank)
                    ?: providers.environmentVariable(environmentKey).orNull

            uploadProperty("PLAY_UPLOAD_KEYSTORE", "SEEDLESS_PLAY_UPLOAD_STORE")?.let { storeFile = file(it) }
            storePassword = uploadProperty("PLAY_UPLOAD_STORE_PASSWORD", "SEEDLESS_PLAY_UPLOAD_STORE_PASSWORD")
            keyAlias = uploadProperty("PLAY_UPLOAD_KEY_ALIAS", "SEEDLESS_PLAY_UPLOAD_ALIAS")
            keyPassword = uploadProperty("PLAY_UPLOAD_KEY_PASSWORD", "SEEDLESS_PLAY_UPLOAD_KEY_PASSWORD")
        }
        create("release") {
            local.getProperty("MELONDS_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = local.getProperty("MELONDS_KEYSTORE_PASSWORD") ?: ""
            keyAlias = local.getProperty("MELONDS_KEY_ALIAS") ?: ""
            keyPassword = local.getProperty("MELONDS_KEY_PASSWORD") ?: ""
        }
        create("shared") {



            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            buildConfigField("boolean", "FRAME_CONTROLS", (project.findProperty("frameControls") == "true").toString())

            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (qaSigning) "shared" else "release")
        }
        create("playStore") {
            initWith(getByName("release"))
            applicationIdSuffix = ".playstore"
            signingConfig = signingConfigs.getByName(if (qaSigning) "shared" else "playUpload")
            matchingFallbacks += "release"
        }
        debug {
            isMinifyEnabled = false
            buildConfigField("boolean", "FRAME_CONTROLS", "true")
            signingConfig = signingConfigs.getByName("shared")
            applicationIdSuffix = ".debug"
        }
    }

    buildFeatures {
        viewBinding = true
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs { useLegacyPackaging = false }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("playStore")) {
        it.minSdk = 24
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.window:window:1.4.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.annotation:annotation:1.8.2")
    implementation("com.google.android.material:material:1.12.0")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("com.google.code.gson:gson:2.14.0")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
}
