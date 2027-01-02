package com.msmobile.usagesync.di

import androidx.compose.ui.window.TrayState
import com.msmobile.usagesync.AppDirectories
import com.msmobile.usagesync.ViewModels
import com.msmobile.usagesync.platform.AutoStart
import com.msmobile.usagesync.platform.Platform
import com.msmobile.usagesync.refresh.RefreshLoop
import com.msmobile.usagesync.usage.RecordingService
import com.msmobile.usagesync.widget.TotalsWidgetModel
import com.msmobile.usagesync.widget.WidgetPlacement
import dagger.BindsInstance
import dagger.Component
import javax.inject.Singleton

@Singleton
@Component(modules = [DesktopModule::class])
interface DesktopComponent : ViewModels {
    fun recordingService(): RecordingService
    fun refreshLoop(): RefreshLoop
    fun widgetModel(): TotalsWidgetModel
    fun widgetPlacement(): WidgetPlacement
    fun platform(): Platform
    fun trayState(): TrayState
    fun autoStart(): AutoStart

    @Component.Factory
    interface Factory {
        fun create(@BindsInstance directories: AppDirectories): DesktopComponent
    }
}
