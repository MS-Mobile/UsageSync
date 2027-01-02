import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.com.google.devtools.ksp)
    alias(libs.plugins.androidx.room)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    android {
        namespace = "com.msmobile.usagesync.shared"
        compileSdk {
            val level = libs.versions.android.compile.sdk.get()
            version = release(level.substringBefore('.').toInt()) {
                minorApiLevel = level.substringAfter('.', missingDelimiterValue = "").toIntOrNull()
            }
        }
        minSdk = libs.versions.android.min.sdk.get().toInt()
        // Dagger generates Java.
        withJava()
        androidResources { enable = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.mp.resources)
        }
        // Both targets run on a JVM, so shared code can use java.time, OkHttp and Dagger.
        val jvmShared = create("jvmShared") {
            dependsOn(commonMain.get())
            dependencies {
                api(project.dependencies.platform(libs.kotlinx.coroutines.bom))
                api(libs.kotlinx.coroutines.core)
                api(libs.compose.mp.icons)
                api(libs.compose.mp.material3)
                api(libs.compose.mp.tooling.preview)
                api(libs.compose.mp.ui)
                api(libs.dagger)
                api(libs.jb.lifecycle.compose)
                api(libs.jb.lifecycle.navigation3)
                api(libs.jb.navigation3.ui)
                api(libs.kotlinx.serialization.json)
                api(libs.okhttp)
                api(libs.room.runtime)
            }
        }
        androidMain.get().dependsOn(jvmShared)
        androidMain.dependencies {
            implementation(libs.activity.compose)
        }
        jvmMain.get().dependsOn(jvmShared)
        jvmTest.dependencies {
            implementation(libs.junit)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.mockito.core)
            implementation(libs.mockito.kotlin)
            implementation(libs.mockwebserver)
            implementation(libs.sqlite.bundled)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.msmobile.usagesync.resources"
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    listOf("kspAndroid", "kspJvm").forEach { target ->
        add(target, libs.dagger.compiler)
        add(target, libs.room.compiler)
        constraints {
            // Same reason as in :app: https://github.com/google/dagger/issues/5415
            add(target, libs.kotlin.metadata.jvm)
        }
    }
}

// Rendered times must not depend on the machine running the tests.
tasks.withType<Test>().configureEach {
    systemProperty("user.timezone", "UTC")
}
