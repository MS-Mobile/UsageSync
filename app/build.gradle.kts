import com.project.starter.easylauncher.filter.ColorRibbonFilter
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.com.android.application)
    alias(libs.plugins.com.google.devtools.ksp)
    alias(libs.plugins.com.google.dagger.hilt.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.screenshot)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.easylauncher)
}

android {
    namespace = "com.msmobile.usagesync"
    compileSdk {
        // Accepts a major level ("37") or a minor SDK release ("37.1").
        val compileSdkLevel = libs.versions.android.compile.sdk.get()
        val majorLevel = compileSdkLevel.substringBefore('.').toInt()
        val minorLevel = compileSdkLevel.substringAfter('.', missingDelimiterValue = "").toIntOrNull()
        version = release(majorLevel) {
            minorApiLevel = minorLevel
        }
    }

    defaultConfig {
        applicationId = "com.msmobile.usagesync"
        minSdk = libs.versions.android.min.sdk.get().toInt()
        targetSdk = libs.versions.android.target.sdk.get().toInt()
        versionCode = System.getenv(EnvKeys.VERSION_CODE)?.toIntOrNull() ?: 1
        versionName = requireVersionName()

        testInstrumentationRunner = "com.msmobile.usagesync.HiltTestRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystoreFile = System.getenv(EnvKeys.KEYSTORE_FILE)
            if (!keystoreFile.isNullOrBlank()) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv(EnvKeys.KEYSTORE_PASSWORD)
                keyAlias = System.getenv(EnvKeys.KEYSTORE_ALIAS)
                keyPassword = System.getenv(EnvKeys.KEYSTORE_PASSWORD)
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isDefault = true
        }
        release {
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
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
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Marks the debug icon, so it can't be mistaken for the release installed next to it.
easylauncher {
    buildTypes {
        create("debug") {
            filters(customRibbon(gravity = ColorRibbonFilter.Gravity.BOTTOM, label = "DEV"))
        }
        create("release") {
            enable(false)
        }
    }
}

// Rendered times must not depend on the machine running the tests.
tasks.withType<Test>().configureEach {
    systemProperty("user.timezone", "UTC")
}

// A blank variable looks set, and the signing error it causes doesn't name it.
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    description = "Fails when a variable that release signing needs is missing or blank."
    val variables = listOf(EnvKeys.KEYSTORE_FILE, EnvKeys.KEYSTORE_PASSWORD, EnvKeys.KEYSTORE_ALIAS)
        .associateWith { providers.environmentVariable(it) }
    doLast {
        val unusable = variables.filterValues { it.orNull.isNullOrBlank() }.keys
        if (unusable.isNotEmpty()) {
            throw GradleException(
                "Can't sign the release: ${unusable.joinToString()} missing or blank. " +
                    "See \"Signing a release locally\" in AGENTS.md."
            )
        }
    }
}

// R8 comes first and is slow, so the check runs before it. Debug builds and tests don't need the key.
tasks.matching { it.name in setOf("minifyReleaseWithR8", "packageRelease", "packageReleaseBundle") }
    .configureEach { dependsOn(checkReleaseSigning) }

dependencies {
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.hilt.work)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.play.services.auth)
    implementation(libs.room.ktx)
    implementation(libs.room.runtime)
    implementation(libs.work.runtime)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.room.compiler)
    testImplementation(libs.glance.appwidget.testing)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.robolectric)

    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.compose)
    implementation(libs.activity.compose)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.material3)
    implementation(libs.material.icons)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(libs.hilt.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)
    constraints {
        // Dagger lags behind Kotlin releases, and its bundled kotlin-metadata-jvm rejects classes
        // compiled by a newer Kotlin: https://github.com/google/dagger/issues/5415
        ksp(libs.kotlin.metadata.jvm)
        kspAndroidTest(libs.kotlin.metadata.jvm)
    }

    testImplementation(platform(libs.kotlinx.coroutines.bom))
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.kotlinx.coroutines.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.hilt.android.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.android.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    kspAndroidTest(libs.hilt.android.compiler)

    debugImplementation(libs.ui.tooling)
    screenshotTestImplementation(libs.screenshot.validation.api)
    screenshotTestImplementation(libs.ui.tooling)
}

private object EnvKeys {
    const val VERSION_CODE = "VERSION_CODE"
    const val KEYSTORE_FILE = "KEYSTORE_FILE"
    const val KEYSTORE_PASSWORD = "KEYSTORE_PASSWORD"
    const val KEYSTORE_ALIAS = "KEYSTORE_ALIAS"
}

private fun requireVersionName(): String {
    val versionPropsFile = file("${rootProject.projectDir}/version.properties")
    check(versionPropsFile.exists()) { "version.properties not found at ${versionPropsFile.absolutePath}" }
    val versionProps = Properties().apply { versionPropsFile.inputStream().use { load(it) } }
    return versionProps.getProperty("versionName")
        ?: error("versionName property not found in version.properties")
}
