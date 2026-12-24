plugins {
    alias(libs.plugins.com.android.application) apply false
    alias(libs.plugins.org.jetbrains.kotlin.android) apply false
    alias(libs.plugins.com.google.devtools.ksp) apply false
    alias(libs.plugins.com.google.dagger.hilt.android) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.screenshot) apply false
    alias(libs.plugins.androidx.room) apply false
    alias(libs.plugins.easylauncher) apply false
}

buildscript {
    dependencies {
        // Hilt's Gradle plugin needs a newer JavaPoet than AGP brings in.
        classpath(libs.javapoet)
    }
}
