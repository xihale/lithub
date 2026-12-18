import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

val githubClientId = (
    localProperties.getProperty("lithub.github.clientId")
        ?: System.getenv("LITHUB_GITHUB_CLIENT_ID")
        ?: ""
    ).trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.lithub.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lithub.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.0.1-beta.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    androidResources {
        localeFilters += listOf("en", "zh")
    }

    val releaseStoreFilePath = (
        localProperties.getProperty("lithub.release.storeFile")
            ?: System.getenv("LITHUB_RELEASE_STORE_FILE")
            ?: ""
        ).trim()
    val releaseStorePassword = (
        localProperties.getProperty("lithub.release.storePassword")
            ?: System.getenv("LITHUB_RELEASE_STORE_PASSWORD")
            ?: ""
        )
    val releaseKeyAlias = (
        localProperties.getProperty("lithub.release.keyAlias")
            ?: System.getenv("LITHUB_RELEASE_KEY_ALIAS")
            ?: ""
        ).trim()
    val releaseKeyPassword = (
        localProperties.getProperty("lithub.release.keyPassword")
            ?: System.getenv("LITHUB_RELEASE_KEY_PASSWORD")
            ?: ""
        )
    val hasReleaseSigningConfig = releaseStoreFilePath.isNotEmpty() &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty() &&
        file(releaseStoreFilePath).isFile

    if (hasReleaseSigningConfig) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/androidx/**",
                "/META-INF/*.version",
                "kotlin/**/*.kotlin_builtins",
                "DebugProbesKt.bin",
            )
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("compose_compiler_config.conf")
    )
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:data"))
    implementation(project(":feature:today"))
    implementation(project(":feature:inbox"))
    implementation(project(":feature:repo"))
    implementation(project(":feature:pr"))
    implementation(project(":feature:search"))
    implementation(project(":feature:user"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.browser)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.timber)

    testImplementation(libs.junit)
}
