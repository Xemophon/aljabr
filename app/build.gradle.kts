val isCI = providers.environmentVariable("CI").orNull == "true"

fun getGitTag(): String {
    val envVersion = providers.environmentVariable("VERSION_NAME").orNull?.trim()
    if (!envVersion.isNullOrEmpty()) {
        return envVersion.removePrefix("v")
    }
    return try {
        val execOutput = providers.exec {
            commandLine("git", "describe", "--tags", "--abbrev=0")
            isIgnoreExitValue = true
        }
        if (execOutput.result.get().exitValue == 0) {
            execOutput.standardOutput.asText.get().trim().removePrefix("v").ifEmpty { "1.0.0" }
        } else {
            "1.0.0"
        }
    } catch (_: Exception) {
        "1.0.0"
    }
}

fun getGitCommitCount(): Int {
    return try {
        val execOutput = providers.exec {
            commandLine("git", "rev-list", "--count", "HEAD")
            isIgnoreExitValue = true
        }
        if (execOutput.result.get().exitValue == 0) {
            execOutput.standardOutput.asText.get().trim().toIntOrNull() ?: 1
        } else {
            1
        }
    } catch (_: Exception) {
        1
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.xemophon.aljabr"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.xemophon.aljabr"
        minSdk = 33
        //noinspection OldTargetApi
        targetSdk = 36
        if (isCI) {
            versionCode = getGitCommitCount()
            versionName = getGitTag()
        } else {
            versionCode = 1
            versionName = "1.0.0"
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            // Read environment variables (used by CI/CD like GitHub Actions)
            val keystoreFile = providers.environmentVariable("KEYSTORE_FILE").orNull

            if (!keystoreFile.isNullOrEmpty()) {
                storeFile = file(keystoreFile)
                storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true // R8 code shrinking and optimization
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep"
            )
            // Apply release signing config if available (e.g. on CI)
            // Otherwise, fall back to debug signing ONLY locally
            val releaseSigningConfig = signingConfigs.getByName("release")
            if (releaseSigningConfig.storeFile != null) {
                signingConfig = releaseSigningConfig
            } else if (!isCI) {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }


    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/NOTICE.txt"
            excludes += "META-INF/INDEX.LIST"
            pickFirsts += "**/*.xsd"
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.matheclipse.core)
    implementation(libs.apfloat)
    implementation(libs.latex.base)
    implementation(libs.latex.parser)
    implementation(libs.latex.renderer)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
