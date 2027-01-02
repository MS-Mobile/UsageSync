package com.msmobile.usagesync.apps

import androidx.room.Entity
import androidx.room.PrimaryKey

/** [app] is the file name in lower case, such as "chrome.exe". It stays the same when an update moves the file. */
@Entity(tableName = "seen_app")
data class SeenApp(@PrimaryKey val app: String, val name: String, val path: String)
