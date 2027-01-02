package com.msmobile.usagesync.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.usagesync.sync.SyncStatus

/** Single row holding the app's own state. */
@Entity(tableName = "app_state")
data class AppState(
    @PrimaryKey val id: Int = 0,
    val lastEventAt: Long? = null,
    val collectedAt: Long? = null,
    /** Own sessions starting at or after this point may not be on Drive yet. */
    val dirtyFrom: Long? = null,
    /** This device's own history was read back from Drive after an install. */
    val restored: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.NEVER,
    val lastSyncAt: Long? = null,
    /** Whether this device's usage is on Drive. Without it, the other devices are still shown here. */
    @ColumnInfo(defaultValue = "1") val isDeviceAdded: Boolean = true,
    /** The autostart screen was opened; Android offers no way to read the setting itself. */
    val autostartOpened: Boolean = false,
    val onboardingDone: Boolean = false,
    /** How solid the widget's background is, in percent. */
    @ColumnInfo(defaultValue = "100") val widgetOpacity: Int = 100,
)
