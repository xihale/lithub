import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.lithub.kotlin.strict)
    alias(libs.plugins.lithub.android.lint)
}

abstract class VerifyReleaseSigningTask : DefaultTask() {
    @get:Input
    abstract val releaseSigningConfigured: Property<Boolean>

    @get:Input
    abstract val debugReleaseSigningAllowed: Property<Boolean>

    @get:Input
    abstract val missingCredentials: ListProperty<String>

    @get:Input
    abstract val unreadableStoreFile: Property<Boolean>

    @TaskAction
    fun verify() {
        if (!releaseSigningConfigured.get() && !debugReleaseSigningAllowed.get()) {
            val details =
                buildList {
                    val missing = missingCredentials.get()
                    if (missing.isNotEmpty()) {
                        add("Missing properties: ${missing.joinToString(", ")}")
                    }
                    if (unreadableStoreFile.get()) {
                        add(
                            "Configured keystore file (lithub.release.storeFile / LITHUB_RELEASE_STORE_FILE) " +
                                "does not exist or is not readable",
                        )
                    }
                }.joinToString(". ")

            throw GradleException(
                "Release signing credentials are not configured. $details. " +
                    "Configure LITHUB_RELEASE_STORE_FILE (lithub.release.storeFile), " +
                    "LITHUB_RELEASE_STORE_PASSWORD (lithub.release.storePassword), " +
                    "LITHUB_RELEASE_KEY_ALIAS (lithub.release.keyAlias), and " +
                    "LITHUB_RELEASE_KEY_PASSWORD (lithub.release.keyPassword), " +
                    "or pass -Plithub.allowDebugReleaseSigning=true for local debug-signed release testing.",
            )
        }
    }
}

abstract class VerifyReleaseVersionTask : DefaultTask() {
    @get:Input
    abstract val resolvedVersionName: Property<String>

    @get:Input
    abstract val resolvedVersionCode: Property<Int>

    @get:Input
    @get:Optional
    abstract val expectedVersionName: Property<String>

    @get:Input
    @get:Optional
    abstract val expectedVersionCode: Property<String>

    @TaskAction
    fun verify() {
        val actualName = resolvedVersionName.get().trim()
        if (actualName.isBlank()) {
            throw GradleException("Resolved release versionName must not be blank.")
        }

        val expectedName = expectedVersionName.orNull?.trim().orEmpty()
        if (expectedName.isBlank()) {
            throw GradleException(
                "Release versionName input is missing or blank. " +
                    "Configure LITHUB_VERSION_NAME (or -Plithub.versionName=<version>).",
            )
        }
        if (actualName != expectedName) {
            throw GradleException(
                "Resolved release versionName '$actualName' does not match expected '$expectedName'.",
            )
        }

        val actualCode = resolvedVersionCode.get()
        val expectedCodeRaw = expectedVersionCode.orNull?.trim().orEmpty()
        if (expectedCodeRaw.isBlank()) {
            throw GradleException(
                "Release versionCode input is missing or blank. " +
                    "Configure LITHUB_VERSION_CODE (or -Plithub.versionCode=<positive int>).",
            )
        }
        val expectedCode = expectedCodeRaw.toIntOrNull()
        if (expectedCode == null || expectedCode <= 0) {
            throw GradleException(
                "Expected release versionCode '$expectedCodeRaw' is invalid. " +
                    "Expected a positive 32-bit integer (1..${Int.MAX_VALUE}).",
            )
        }
        if (actualCode <= 0 || actualCode != expectedCode) {
            throw GradleException(
                "Resolved release versionCode '$actualCode' does not match expected '$expectedCode'.",
            )
        }

        logger.lifecycle(
            "Verified release version metadata: versionName='{}', versionCode={}",
            actualName,
            actualCode,
        )
    }
}

val localPropertiesText =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText
        .orNull

val localProperties =
    Properties().apply {
        if (!localPropertiesText.isNullOrEmpty()) {
            load(StringReader(localPropertiesText))
        }
    }

fun resolveConfigProperty(
    localKey: String,
    envKey: String,
): String =
    localProperties.getProperty(localKey)
        ?: providers.gradleProperty(localKey).orNull
        ?: providers.environmentVariable(envKey).orNull
        ?: ""

fun resolveVersionInput(
    propertyKey: String,
    envKey: String,
): String? =
    providers.gradleProperty(propertyKey).orNull?.takeUnless { it.isBlank() }
        ?: providers.environmentVariable(envKey).orNull?.takeUnless { it.isBlank() }

fun resolveVersionCode(defaultValue: Int): Int {
    val rawValue =
        resolveVersionInput("lithub.versionCode", "LITHUB_VERSION_CODE")
            ?: return defaultValue
    val trimmed = rawValue.trim()
    val parsed = trimmed.toIntOrNull()
    if (parsed == null || parsed <= 0) {
        throw GradleException(
            "Invalid versionCode '$trimmed' from lithub.versionCode / LITHUB_VERSION_CODE. " +
                "Expected a positive 32-bit integer (1..${Int.MAX_VALUE}).",
        )
    }
    return parsed
}

fun resolveVersionName(defaultValue: String): String {
    val rawValue =
        resolveVersionInput("lithub.versionName", "LITHUB_VERSION_NAME")
            ?: return defaultValue
    if (rawValue.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) {
        throw GradleException(
            "Invalid versionName from lithub.versionName / LITHUB_VERSION_NAME: " +
                "must not contain control characters or newlines.",
        )
    }
    return rawValue.trim()
}

val appVersionCode = resolveVersionCode(defaultValue = 1)
val appVersionName = resolveVersionName(defaultValue = "0.0.1-beta.1")

val githubClientId =
    resolveConfigProperty("lithub.github.clientId", "LITHUB_GITHUB_CLIENT_ID")
        .trim()
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

val releaseStoreFilePath = resolveConfigProperty("lithub.release.storeFile", "LITHUB_RELEASE_STORE_FILE").trim()
val releaseStorePassword = resolveConfigProperty("lithub.release.storePassword", "LITHUB_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = resolveConfigProperty("lithub.release.keyAlias", "LITHUB_RELEASE_KEY_ALIAS").trim()
val releaseKeyPassword = resolveConfigProperty("lithub.release.keyPassword", "LITHUB_RELEASE_KEY_PASSWORD")

val releaseStoreFile =
    releaseStoreFilePath
        .takeIf { it.isNotEmpty() }
        ?.let { layout.projectDirectory.file(it).asFile }
val isReleaseStoreFileReadable =
    releaseStoreFile != null &&
        releaseStoreFile.isFile &&
        releaseStoreFile.canRead()

val missingReleaseSigningCredentials =
    buildList {
        if (releaseStoreFilePath.isEmpty()) add("LITHUB_RELEASE_STORE_FILE (lithub.release.storeFile)")
        if (releaseStorePassword.isEmpty()) add("LITHUB_RELEASE_STORE_PASSWORD (lithub.release.storePassword)")
        if (releaseKeyAlias.isEmpty()) add("LITHUB_RELEASE_KEY_ALIAS (lithub.release.keyAlias)")
        if (releaseKeyPassword.isEmpty()) add("LITHUB_RELEASE_KEY_PASSWORD (lithub.release.keyPassword)")
    }
val isReleaseStoreFileUnreadable = releaseStoreFilePath.isNotEmpty() && !isReleaseStoreFileReadable
val hasReleaseSigningConfig = missingReleaseSigningCredentials.isEmpty() && isReleaseStoreFileReadable
val allowDebugReleaseSigning =
    providers
        .gradleProperty("lithub.allowDebugReleaseSigning")
        .map { it.equals("true", ignoreCase = true) }
        .getOrElse(false)

android {
    namespace = "com.lithub.android"
    compileSdk {
        version =
            release(
                libs.versions.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.compileSdkMinor
                        .get()
                        .toInt()
            }
    }

    defaultConfig {
        applicationId = "com.lithub.android"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"$githubClientId\"")
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    androidResources {
        localeFilters += listOf("en", "zh")
    }

    lint {
        checkDependencies = true
    }

    if (hasReleaseSigningConfig) {
        signingConfigs {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig =
                when {
                    hasReleaseSigningConfig -> signingConfigs.getByName("release")
                    allowDebugReleaseSigning -> signingConfigs.getByName("debug")
                    else -> null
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes +=
                setOf(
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

val verifyReleaseSigning =
    tasks.register<VerifyReleaseSigningTask>("verifyReleaseSigning") {
        releaseSigningConfigured.set(hasReleaseSigningConfig)
        debugReleaseSigningAllowed.set(allowDebugReleaseSigning)
        missingCredentials.set(missingReleaseSigningCredentials)
        unreadableStoreFile.set(isReleaseStoreFileUnreadable)
    }

val configuredVersionNameInput = resolveVersionInput("lithub.versionName", "LITHUB_VERSION_NAME")
val configuredVersionCodeInput = resolveVersionInput("lithub.versionCode", "LITHUB_VERSION_CODE")
val expectedReleaseVersionName =
    providers.gradleProperty("lithub.expectedVersionName").orNull
        ?: providers.environmentVariable("LITHUB_EXPECTED_VERSION_NAME").orNull
        ?: configuredVersionNameInput
val expectedReleaseVersionCode =
    providers.gradleProperty("lithub.expectedVersionCode").orNull
        ?: providers.environmentVariable("LITHUB_EXPECTED_VERSION_CODE").orNull
        ?: configuredVersionCodeInput

tasks.register<VerifyReleaseVersionTask>("verifyReleaseVersion") {
    resolvedVersionName.set(appVersionName)
    resolvedVersionCode.set(appVersionCode)
    expectedVersionName.set(expectedReleaseVersionName)
    expectedVersionCode.set(expectedReleaseVersionCode)
}

val releasePackagingTasks =
    setOf(
        "assembleRelease",
        "bundleRelease",
        "packageRelease",
        "packageReleaseBundle",
    )

tasks.configureEach {
    if (name in releasePackagingTasks) {
        dependsOn(verifyReleaseSigning)
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("compose_compiler_config.conf"),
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
    implementation(libs.androidx.lifecycle.process)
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
    implementation(libs.okhttp)
    implementation(libs.timber)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
}
