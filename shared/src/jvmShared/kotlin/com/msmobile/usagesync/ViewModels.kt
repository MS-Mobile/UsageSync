package com.msmobile.usagesync

import com.msmobile.usagesync.apps.DeviceAppsViewModel
import com.msmobile.usagesync.drive.DriveConnectViewModel
import com.msmobile.usagesync.home.HomeViewModel
import com.msmobile.usagesync.onboarding.OnboardingViewModel
import com.msmobile.usagesync.settings.SettingsViewModel

/** Implemented by the dependency graph of each platform. */
interface ViewModels {
    fun main(): MainViewModel
    fun home(): HomeViewModel
    fun settings(): SettingsViewModel
    fun onboarding(): OnboardingViewModel
    fun deviceApps(): DeviceAppsViewModel.Factory
    fun driveConnect(): DriveConnectViewModel
}
