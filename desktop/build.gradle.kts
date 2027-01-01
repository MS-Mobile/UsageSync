plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.com.google.devtools.ksp)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.dagger)
    implementation(libs.jna.platform)
    // Dispatchers.Main, which every ViewModel needs.
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.sqlite.bundled)
    ksp(libs.dagger.compiler)
    constraints {
        ksp(libs.kotlin.metadata.jvm)
    }
}

compose.desktop {
    application {
        mainClass = "com.msmobile.usagesync.DesktopMainKt"
        // SQLite and JNA load native libraries.
        jvmArgs += "--enable-native-access=ALL-UNNAMED"
    }
}
