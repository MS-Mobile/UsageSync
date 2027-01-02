import org.jetbrains.compose.desktop.application.dsl.TargetFormat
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

// The same version as the Android app.
val versionName: String = Properties().apply {
    rootProject.file("version.properties").inputStream().use(::load)
}.getProperty("versionName")

compose.desktop {
    application {
        mainClass = "com.msmobile.usagesync.DesktopMainKt"
        // SQLite and JNA load native libraries.
        jvmArgs += "--enable-native-access=ALL-UNNAMED"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "UsageSync"
            packageVersion = versionName
            vendor = "MS Mobile"
            description = "One screen-time total across your devices"
            // suggestRuntimeModules finds the first two. Nothing in the code names the others: screen readers, other languages.
            modules("java.instrument", "jdk.unsupported", "jdk.accessibility", "jdk.localedata")
            windows {
                iconFile.set(project.file("icon.ico"))
                menuGroup = "UsageSync"
                perUserInstall = true
                // Relative to %LOCALAPPDATA%. The default holds the app's data, and uninstalling deletes the whole folder.
                // Only one level: the installer's validation rejects a parent folder that it can't remove.
                installationPath = "UsageSyncApp"
                // Never change it: Windows uses it to recognize an update.
                upgradeUuid = "ce4aecd2-abe7-4202-b899-9f3d29a7aa60"
            }
        }
    }
}
