package com.msmobile.usagesync

import java.nio.file.Files
import java.nio.file.Path

/** A build run from Gradle keeps its own data, like the debug build on Android. */
class AppDirectories private constructor(val isInstalled: Boolean, val data: Path) {
    companion object {
        fun current(): AppDirectories {
            val isInstalled = System.getProperty("jpackage.app-path") != null
            val name = if (isInstalled) "UsageSync" else "UsageSync-dev"
            return AppDirectories(isInstalled, Files.createDirectories(Path.of(System.getenv("LOCALAPPDATA"), name)))
        }
    }
}
