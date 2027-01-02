import java.util.Properties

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

// The environment first, for CI, and then local.properties, which git ignores. Without either, the app can't connect Drive.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

fun oauthValue(name: String): String =
    providers.environmentVariable(name).orNull ?: localProperties.getProperty(name).orEmpty()

tasks.processResources {
    val oauthValues = mapOf(
        "clientId" to oauthValue("GOOGLE_DESKTOP_CLIENT_ID"),
        "clientSecret" to oauthValue("GOOGLE_DESKTOP_CLIENT_SECRET"),
    )
    inputs.properties(oauthValues)
    filesMatching("oauth.properties") { expand(oauthValues) }
}

compose.desktop {
    application {
        mainClass = "com.msmobile.usagesync.DesktopMainKt"
        // SQLite and JNA load native libraries.
        jvmArgs += "--enable-native-access=ALL-UNNAMED"
    }
}
