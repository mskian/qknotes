import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProps = Properties().apply {
    val propCandidates = listOf(
        rootProject.file("keystore.properties"),
        file("keystore.properties"),
        rootProject.file("local.properties")
    )
    propCandidates.firstOrNull { it.exists() && it.isFile }?.inputStream()?.use { load(it) }
}

fun configValue(vararg names: String): String? =
    names.firstNotNullOfOrNull { name ->
        providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }
            ?: providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
            ?: System.getenv(name)?.takeIf { it.isNotBlank() }
            ?: keystoreProps.getProperty(name)?.takeIf { it.isNotBlank() }
    }

fun resolveKeystoreFile(rawPath: String?): File? {
    if (rawPath.isNullOrBlank()) return null
    val candidates = listOf(
        File(rawPath),
        rootProject.file(rawPath),
        file(rawPath)
    )
    return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0L }
}

val rawKeystorePath: String? = configValue(
    "ANDROID_KEYSTORE_FILE",
    "QKNOTES_KEYSTORE_FILE",
    "KEYSTORE_FILE",
    "storeFile"
)
val resolvedKeystoreFile: File? = resolveKeystoreFile(rawKeystorePath)
val keystorePassword: String? = configValue(
    "ANDROID_KEYSTORE_PASSWORD",
    "QKNOTES_KEYSTORE_PASSWORD",
    "KEYSTORE_PASSWORD",
    "storePassword"
)
val keystoreAlias: String? = configValue(
    "ANDROID_KEY_ALIAS",
    "ANDROID_KEYSTORE_ALIAS",
    "QKNOTES_KEY_ALIAS",
    "QKNOTES_KEYSTORE_ALIAS",
    "KEY_ALIAS",
    "keyAlias"
)
val keystoreKeyPassword: String? = configValue(
    "ANDROID_KEY_PASSWORD",
    "QKNOTES_KEY_PASSWORD",
    "KEY_PASSWORD",
    "keyPassword"
)

val hasValidReleaseKeystore: Boolean =
    resolvedKeystoreFile != null &&
        !keystorePassword.isNullOrBlank() &&
        !keystoreAlias.isNullOrBlank() &&
        !keystoreKeyPassword.isNullOrBlank()

val isReleasePackageRequested: Boolean = gradle.startParameter.taskNames.any { task ->
    task.contains("assembleRelease", ignoreCase = true) ||
        task.contains("bundleRelease", ignoreCase = true) ||
        task.contains("packageRelease", ignoreCase = true)
}

if (isReleasePackageRequested && !hasValidReleaseKeystore) {
    throw GradleException(
        "Release signing keystore is required for release APK/AAB builds. " +
            "Set ANDROID_KEYSTORE_FILE, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, and ANDROID_KEY_PASSWORD " +
            "(or provide keystore.properties). Refusing to fall back to debug signing."
    )
}

android {
    namespace = "com.santhoshveer.qknotes"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.santhoshveer.qknotes"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        androidResources {
            localeFilters += listOf("en", "ta")
        }
    }

    signingConfigs {
        if (hasValidReleaseKeystore) {
            create("release") {
                storeFile = resolvedKeystoreFile
                storePassword = keystorePassword
                keyAlias = keystoreAlias
                keyPassword = keystoreKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
        }
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            isCrunchPngs = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasValidReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = false
        warningsAsErrors = false
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/DEPENDENCIES",
                "/META-INF/*.kotlin_module",
                "/META-INF/*.version",
                "/META-INF/version-control-info.textproto",
                "/kotlin/**",
                "/kotlin-tooling-metadata.json",
                "/DebugProbesKt.bin"
            )
        }
        jniLibs {
            useLegacyPackaging = false
            keepDebugSymbols.add("**/libandroidx.graphics.path.so")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi"
        )
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.profileinstaller)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
}
