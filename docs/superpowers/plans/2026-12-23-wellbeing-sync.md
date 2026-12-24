# Wellbeing Sync Implementation Plan

> Written before the app was named **UsageSync**. "Wellbeing Sync" and `com.msmobile.wellbeingsync` below mean UsageSync and
> `com.msmobile.usagesync`. The setup checklist became an onboarding flow, a home screen and a settings screen.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An Android app whose widget shows one screen-time total for a phone and a tablet, counting time when both are in use once.

**Architecture:** Each device turns Android's usage events into sessions, stores them in Room, and exchanges one JSON file per device per UTC day through Google Drive's hidden app folder. A pure interval merger calculates the totals. One refresh routine (collect, sync, redraw) serves the periodic job, the widget's Refresh and the app.

**Tech Stack:** Kotlin, Compose, Hilt, Room, WorkManager, Glance, OkHttp, kotlinx.serialization, Google Identity `AuthorizationClient`, Drive REST v3.

**Spec:** `docs/superpowers/specs/2026-12-23-wellbeing-sync-design.md`

---

## Facts checked while planning

- The phone (Android 17, API 37) already logs `ACTIVITY_RESUMED`, `ACTIVITY_PAUSED`, `ACTIVITY_STOPPED`, `SCREEN_NON_INTERACTIVE` and `KEYGUARD_SHOWN`. The tablet has not been checked (Task 12).
- `drive.appdata` is a non-sensitive scope. Files in the app folder cannot be trashed, only deleted.
- An external Google Cloud app in "Testing" gets sign-ins that expire after 7 days, so it must be "In production".
- Google's docs show `authorize()` only from an Activity or Fragment and say nothing about background use. **This is the main technical risk**, so Task 6 proves it on the phone before anything depends on it.

## Differences from the spec

1. The widget always shows clock times ("Phone 14:25"), never "now". If Android stopped the background job, "now" would stay on screen and be wrong.
2. The Compose screenshot tool renders Compose UI, not Glance widgets. Widget states get Glance unit tests plus a check on the device. The setup screen gets normal screenshot tests.

## Conventions

- Package: `com.msmobile.wellbeingsync`. It is registered with Google, so settle it before Task 6.
- `SRC` = `app/src/main/java/com/msmobile/wellbeingsync`, `TEST` = `app/src/test/java/com/msmobile/wellbeingsync`.
- Run commands from the project root in Git Bash, with `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
- All timestamps are UTC epoch milliseconds (`Long`). Intervals are half-open: `[start, end)`.
- Follow the generated `AGENTS.md`: package by feature, one top-level class per file, nested ViewModel types at the bottom.
- Every commit message ends with the line `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

## File map

| File (under `SRC`) | Responsibility |
|---|---|
| `totals/Interval.kt`, `IntervalMerger.kt`, `Totals.kt`, `DayRange.kt` | Pure time calculations |
| `totals/TodaySummary.kt`, `TotalsRepository.kt` | Today's numbers for the UI |
| `usage/UsageEvent.kt`, `UsageEventType.kt`, `Session.kt`, `SessionBuilder.kt` | Events to sessions |
| `usage/UsageEventSource.kt`, `SystemUsageEventSource.kt`, `UsageCollector.kt` | Read Android's events and save sessions |
| `storage/*` | Room entities, DAO, database, `SessionStore` |
| `device/Device.kt`, `DeviceKind.kt`, `OwnDevice.kt`, `DeviceChecks.kt` | Device identity and setup checks |
| `drive/*` | Drive REST client and Google sign-in |
| `sync/UsageFile.kt`, `DeviceFile.kt`, `FileName.kt`, `SyncCodec.kt`, `SyncEngine.kt`, `SyncStatus.kt` | File format and sync rules |
| `refresh/Refresher.kt`, `RefreshWorker.kt`, `RefreshScheduler.kt` | Collect, sync, redraw |
| `widget/*` | Glance widget |
| `setup/*` | Setup and status screen |

---

### Task 1: Project and dependencies

**Files:** the whole scaffold; modify `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`; create `app/src/main/res/xml/data_extraction_rules.xml`.

- [ ] **Step 1: Scaffold with the house skill**

Invoke `/init-android --project "Wellbeing Sync" --package com.msmobile.wellbeingsync --description "One screen-time total across your Android devices."`. Set `PYTHONUTF8=1` when running its script on Windows. Copy this plan and the spec into the new project's `docs/superpowers/`.

- [ ] **Step 2: Add versions and libraries**

In `gradle/libs.versions.toml`, set `android-min-sdk = "29"` and add:

```toml
# [versions]
glance = "1.2.0"
okhttp = "5.5.1"
play-services-auth = "22.0.0"
robolectric = "4.18.1"
room = "2.8.5"
work = "2.12.0"

# [libraries]
androidx-hilt-compiler = { module = "androidx.hilt:hilt-compiler", version.ref = "hilt-androidx" }
glance-appwidget = { module = "androidx.glance:glance-appwidget", version.ref = "glance" }
glance-appwidget-testing = { module = "androidx.glance:glance-appwidget-testing", version.ref = "glance" }
glance-material3 = { module = "androidx.glance:glance-material3", version.ref = "glance" }
hilt-work = { module = "androidx.hilt:hilt-work", version.ref = "hilt-androidx" }
kotlinx-coroutines-play-services = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-play-services" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "kotlinx-serialization" }
mockwebserver = { module = "com.squareup.okhttp3:mockwebserver3", version.ref = "okhttp" }
okhttp = { module = "com.squareup.okhttp3:okhttp", version.ref = "okhttp" }
play-services-auth = { module = "com.google.android.gms:play-services-auth", version.ref = "play-services-auth" }
robolectric = { module = "org.robolectric:robolectric", version.ref = "robolectric" }
room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }
room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
work-runtime = { module = "androidx.work:work-runtime-ktx", version.ref = "work" }

# [plugins]
androidx-room = { id = "androidx.room", version.ref = "room" }
```

- [ ] **Step 3: Wire Gradle**

Root `build.gradle.kts` plugins: `alias(libs.plugins.androidx.room) apply false`.

In `app/build.gradle.kts`, add `alias(libs.plugins.androidx.room)` to `plugins`, then:

```kotlin
android {
    testOptions { unitTests.isIncludeAndroidResources = true }
}
room { schemaDirectory("$projectDir/schemas") }
dependencies {
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.hilt.work)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.play.services.auth)
    implementation(libs.room.ktx)
    implementation(libs.room.runtime)
    implementation(libs.work.runtime)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.room.compiler)
    testImplementation(libs.glance.appwidget.testing)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.robolectric)
}
```

- [ ] **Step 4: Manifest and backup rules**

Restoring this app's database onto another device would mix up device identities, so backup is off. Set `android:allowBackup="false"` and `android:dataExtractionRules="@xml/data_extraction_rules"` on `<application>`, and add above it:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" tools:ignore="ProtectedPermissions" />
<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
<queries>
    <intent>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
    </intent>
</queries>
```

`app/src/main/res/xml/data_extraction_rules.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="root" /><exclude domain="database" /><exclude domain="sharedpref" /><exclude domain="file" />
    </cloud-backup>
    <device-transfer>
        <exclude domain="root" /><exclude domain="database" /><exclude domain="sharedpref" /><exclude domain="file" />
    </device-transfer>
</data-extraction-rules>
```

- [ ] **Step 5: Build and commit**

Run: `./gradlew assembleDebug test`
Expected: `BUILD SUCCESSFUL`

```bash
git add -A && git commit -m "chore: add Wellbeing Sync dependencies"
```

---

### Task 2: Merge intervals and find day limits

**Files:** Create `SRC/totals/{Interval,Totals,IntervalMerger,DayRange}.kt`. Test: `TEST/totals/{IntervalMergerTest,DayRangeTest}.kt`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.msmobile.wellbeingsync.totals

import org.junit.Assert.assertEquals
import org.junit.Test

class IntervalMergerTest {
    private val merger = IntervalMerger()
    private val day = Interval(0, 1_000)

    @Test
    fun `spec example counts the shared 20 minutes once`() {
        val totals = merger.totals(
            mapOf("tablet" to listOf(Interval(0, 60)), "phone" to listOf(Interval(40, 90))),
            day,
        )
        assertEquals(Totals(combined = 90, perDevice = mapOf("tablet" to 60L, "phone" to 50L), overlap = 20), totals)
    }

    @Test
    fun `gaps are not counted`() = assertCombined(20, listOf(Interval(0, 10)), listOf(Interval(50, 60)))

    @Test
    fun `touching intervals join`() {
        assertEquals(listOf(Interval(0, 20)), merger.union(listOf(Interval(10, 20), Interval(0, 10))))
    }

    @Test
    fun `an interval inside another adds nothing`() = assertCombined(100, listOf(Interval(0, 100)), listOf(Interval(20, 30)))

    @Test
    fun `identical intervals count once`() = assertCombined(10, listOf(Interval(0, 10)), listOf(Interval(0, 10)))

    @Test
    fun `no sessions give zero`() = assertCombined(0, emptyList(), emptyList())

    @Test
    fun `three devices merge`() =
        assertCombined(40, listOf(Interval(0, 20)), listOf(Interval(10, 30)), listOf(Interval(20, 40)))

    @Test
    fun `split screen on one device counts once`() {
        val totals = merger.totals(mapOf("a" to listOf(Interval(0, 30), Interval(10, 20))), day)
        assertEquals(30L, totals.perDevice["a"])
        assertEquals(0L, totals.overlap)
    }

    @Test
    fun `sessions are clipped to the day`() = assertCombined(150, listOf(Interval(-50, 100)), listOf(Interval(950, 1_200)))

    private fun assertCombined(expected: Long, vararg devices: List<Interval>) {
        val byDevice = devices.withIndex().associate { (index, value) -> "d$index" to value }
        assertEquals(expected, merger.totals(byDevice, day).combined)
    }
}
```

```kotlin
package com.msmobile.wellbeingsync.totals

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DayRangeTest {
    private val hour = 3_600_000L

    @Test
    fun `local day starts at local midnight`() {
        val now = Instant.parse("2026-12-23T01:30:00Z").toEpochMilli()
        val day = DayRange.local(now, ZoneId.of("America/Sao_Paulo"))
        assertEquals(Instant.parse("2026-12-22T03:00:00Z").toEpochMilli(), day.start)
        assertEquals(24 * hour, day.length)
    }

    @Test
    fun `clock changes give 23 and 25 hour days`() {
        val zone = ZoneId.of("Europe/Lisbon")
        assertEquals(23 * hour, DayRange.local(Instant.parse("2026-03-29T12:00:00Z").toEpochMilli(), zone).length)
        assertEquals(25 * hour, DayRange.local(Instant.parse("2026-10-25T12:00:00Z").toEpochMilli(), zone).length)
    }

    @Test
    fun `utc day round trips`() {
        val date = LocalDate.of(2026, 12, 23)
        val range = DayRange.utc(date)
        assertEquals(date, DayRange.utcDate(range.start))
        assertEquals(date, DayRange.utcDate(range.end - 1))
        assertEquals(date.plusDays(1), DayRange.utcDate(range.end))
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*totals*'`
Expected: FAIL, unresolved reference `IntervalMerger`

- [ ] **Step 3: Implement**

```kotlin
// Interval.kt
package com.msmobile.wellbeingsync.totals

/** Half-open time range in UTC epoch milliseconds: [start] is included, [end] is not. */
data class Interval(val start: Long, val end: Long) {
    val length: Long get() = (end - start).coerceAtLeast(0)

    fun clipTo(range: Interval): Interval? =
        Interval(maxOf(start, range.start), minOf(end, range.end)).takeIf { it.end > it.start }
}
```

```kotlin
// Totals.kt
package com.msmobile.wellbeingsync.totals

/** Durations in milliseconds. [overlap] is the sum of [perDevice] minus [combined]. */
data class Totals(val combined: Long, val perDevice: Map<String, Long>, val overlap: Long)
```

```kotlin
// IntervalMerger.kt
package com.msmobile.wellbeingsync.totals

import javax.inject.Inject

class IntervalMerger @Inject constructor() {
    fun union(intervals: List<Interval>): List<Interval> {
        val merged = mutableListOf<Interval>()
        intervals.filter { it.end > it.start }.sortedBy { it.start }.forEach { next ->
            val last = merged.lastOrNull()
            if (last != null && next.start <= last.end) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, next.end))
            } else {
                merged += next
            }
        }
        return merged
    }

    fun totals(byDevice: Map<String, List<Interval>>, day: Interval): Totals {
        val clipped = byDevice.mapValues { (_, intervals) -> union(intervals.mapNotNull { it.clipTo(day) }) }
        val perDevice = clipped.mapValues { (_, intervals) -> intervals.sumOf { it.length } }
        val combined = union(clipped.values.flatten()).sumOf { it.length }
        return Totals(combined, perDevice, perDevice.values.sum() - combined)
    }
}
```

```kotlin
// DayRange.kt
package com.msmobile.wellbeingsync.totals

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

object DayRange {
    /** The local calendar day containing [now]; 23 or 25 hours long when clocks change. */
    fun local(now: Long, zone: ZoneId): Interval = of(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)

    fun utc(date: LocalDate): Interval = of(date, ZoneOffset.UTC)

    fun utcDate(timestamp: Long): LocalDate = Instant.ofEpochMilli(timestamp).atZone(ZoneOffset.UTC).toLocalDate()

    private fun of(date: LocalDate, zone: ZoneId) = Interval(
        date.atStartOfDay(zone).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*totals*'`
Expected: PASS

```bash
git add -A && git commit -m "feat: merge usage intervals across devices"
```

---

### Task 3: Turn events into sessions

**Files:** Create `SRC/usage/{UsageEventType,UsageEvent,Session,SessionBuilder}.kt`. Test: `TEST/usage/SessionBuilderTest.kt`.

Detail that matters: when an app opens a second screen, Android sends `PAUSED(first)`, `RESUMED(second)`, `STOPPED(first)`. If both screens use the same class, that late `STOPPED` must not close the new one. The builder therefore ignores a `STOPPED` that pairs with an earlier `PAUSED`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.msmobile.wellbeingsync.usage

import com.msmobile.wellbeingsync.usage.UsageEventType.CLOSE_ALL
import com.msmobile.wellbeingsync.usage.UsageEventType.PAUSED
import com.msmobile.wellbeingsync.usage.UsageEventType.RESUMED
import com.msmobile.wellbeingsync.usage.UsageEventType.STARTUP
import com.msmobile.wellbeingsync.usage.UsageEventType.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionBuilderTest {
    @Test
    fun `switching apps gives two sessions`() = assertSessions(
        listOf(Session("a", 10, 20), Session("b", 21, 30)),
        event(10, RESUMED, "a"), event(20, PAUSED, "a"), event(21, RESUMED, "b"), event(22, STOPPED, "a"), event(30, PAUSED, "b"),
    )

    @Test
    fun `overlapping activities of one app are one session`() = assertSessions(
        listOf(Session("a", 10, 40)),
        event(10, RESUMED, "a", "One"), event(20, RESUMED, "a", "Two"), event(21, PAUSED, "a", "One"), event(40, PAUSED, "a", "Two"),
    )

    @Test
    fun `late stop of the same activity class does not close the new one`() = assertSessions(
        listOf(Session("a", 10, 20), Session("a", 21, 50)),
        event(10, RESUMED, "a"), event(20, PAUSED, "a"), event(21, RESUMED, "a"), event(22, STOPPED, "a"), event(50, PAUSED, "a"),
    )

    @Test
    fun `split screen keeps both sessions`() = assertSessions(
        listOf(Session("a", 10, 40), Session("b", 15, 30)),
        event(10, RESUMED, "a"), event(15, RESUMED, "b"), event(30, PAUSED, "b"), event(40, PAUSED, "a"),
    )

    @Test
    fun `screen off closes everything`() = assertSessions(
        listOf(Session("a", 10, 25), Session("b", 15, 25)),
        event(10, RESUMED, "a"), event(15, RESUMED, "b"), event(25, CLOSE_ALL), event(26, PAUSED, "a"),
    )

    @Test
    fun `stop without pause closes the session`() = assertSessions(
        listOf(Session("a", 10, 30)),
        event(10, RESUMED, "a"), event(30, STOPPED, "a"),
    )

    @Test
    fun `restart without shutdown closes at the last event before it`() = assertSessions(
        listOf(Session("a", 10, 40)),
        event(10, RESUMED, "a"), event(40, PAUSED, "x"), event(900, STARTUP),
    )

    @Test
    fun `session still running is open until now`() = assertSessions(
        listOf(Session("a", 10, 1_000, open = true)),
        event(10, RESUMED, "a"),
    )

    @Test
    fun `ignored apps and unmatched closes give nothing`() = assertSessions(
        emptyList(),
        event(5, PAUSED, "a"), event(10, RESUMED, "launcher"), event(20, PAUSED, "launcher"),
    )

    private fun assertSessions(expected: List<Session>, vararg events: UsageEvent) =
        assertEquals(expected, SessionBuilder().build(events.toList(), now = 1_000, ignoredApps = setOf("launcher")))

    private fun event(at: Long, type: UsageEventType, app: String = "android", activity: String = "Main") =
        UsageEvent(at, type, app, activity)
}
```

- [ ] **Step 2: Check that it fails**

Run: `./gradlew testDebugUnitTest --tests '*SessionBuilderTest'`
Expected: FAIL, unresolved reference `SessionBuilder`

- [ ] **Step 3: Implement**

```kotlin
// UsageEventType.kt
package com.msmobile.wellbeingsync.usage

enum class UsageEventType {
    RESUMED,
    PAUSED,
    STOPPED,

    /** Screen off, lock screen shown or shutdown. */
    CLOSE_ALL,
    STARTUP,
}
```

```kotlin
// UsageEvent.kt
package com.msmobile.wellbeingsync.usage

data class UsageEvent(val timestamp: Long, val type: UsageEventType, val app: String, val activity: String)
```

```kotlin
// Session.kt
package com.msmobile.wellbeingsync.usage

import com.msmobile.wellbeingsync.totals.Interval

/** One app in the foreground during [start, end). [open] means it was still in use when recorded. */
data class Session(val app: String, val start: Long, val end: Long, val open: Boolean = false) {
    val interval: Interval get() = Interval(start, end)
}
```

```kotlin
// SessionBuilder.kt
package com.msmobile.wellbeingsync.usage

import javax.inject.Inject

/** Pairs usage events, ordered by time, into sessions. */
class SessionBuilder @Inject constructor() {
    fun build(events: List<UsageEvent>, now: Long, ignoredApps: Set<String>): List<Session> {
        val run = Run()
        events.forEach(run::accept)
        return run.finish(now).filter { it.app !in ignoredApps }.sortedWith(compareBy({ it.start }, { it.app }))
    }

    private class Run {
        private val sessions = mutableListOf<Session>()
        private val startByApp = mutableMapOf<String, Long>()
        private val resumedByApp = mutableMapOf<String, MutableSet<String>>()

        /** Activities already paused whose STOPPED event has not arrived yet. */
        private val pendingStops = mutableMapOf<Pair<String, String>, Int>()
        private var previousTimestamp = 0L

        fun accept(event: UsageEvent) {
            val key = event.app to event.activity
            when (event.type) {
                UsageEventType.RESUMED -> {
                    startByApp.getOrPut(event.app) { event.timestamp }
                    resumedByApp.getOrPut(event.app) { mutableSetOf() } += event.activity
                }
                UsageEventType.PAUSED -> {
                    pendingStops[key] = (pendingStops[key] ?: 0) + 1
                    leave(event)
                }
                UsageEventType.STOPPED -> {
                    val pending = pendingStops[key] ?: 0
                    if (pending > 0) pendingStops[key] = pending - 1 else leave(event)
                }
                UsageEventType.CLOSE_ALL -> closeAll(event.timestamp)
                UsageEventType.STARTUP -> {
                    closeAll(previousTimestamp)
                    pendingStops.clear()
                }
            }
            previousTimestamp = event.timestamp
        }

        fun finish(now: Long): List<Session> {
            startByApp.forEach { (app, start) -> add(Session(app, start, now, open = true)) }
            return sessions
        }

        private fun leave(event: UsageEvent) {
            val resumed = resumedByApp[event.app] ?: return
            resumed -= event.activity
            if (resumed.isEmpty()) close(event.app, event.timestamp)
        }

        private fun closeAll(at: Long) = startByApp.keys.toList().forEach { close(it, at) }

        private fun close(app: String, at: Long) {
            resumedByApp -= app
            startByApp.remove(app)?.let { add(Session(app, it, at)) }
        }

        private fun add(session: Session) {
            if (session.end > session.start) sessions += session
        }
    }
}
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*SessionBuilderTest'`
Expected: PASS

```bash
git add -A && git commit -m "feat: build sessions from usage events"
```

---

### Task 4: Local storage

**Files:** Create `SRC/device/{Device,DeviceKind}.kt`, `SRC/sync/SyncStatus.kt`, `SRC/storage/{SessionEntity,DeviceEntity,RemoteFileEntity,AppState,StoreDao,AppDatabase,SessionStore}.kt`; modify `SRC/di/ApplicationModule.kt`. Test: `TEST/storage/{TestStore,SessionStoreTest}.kt`.

- [ ] **Step 1: Write the test helper and failing tests**

```kotlin
// TestStore.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Room
import org.robolectric.RuntimeEnvironment

fun testStore(): SessionStore = SessionStore(
    Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build(),
)
```

```kotlin
// SessionStoreTest.kt
package com.msmobile.wellbeingsync.storage

import android.app.Application
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.totals.Interval
import com.msmobile.wellbeingsync.usage.Session
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SessionStoreTest {
    private val store = testStore()
    private val all = Interval(0, 10_000)

    @Test
    fun `saveCollected replaces only sessions starting at or after the point`() = runBlocking {
        store.saveCollected("a", 0, listOf(Session("x", 10, 40), Session("y", 20, 50, open = true))) { it }
        store.saveCollected("a", 20, listOf(Session("y", 20, 90))) { it.copy(collectedAt = 90) }

        assertEquals(listOf(Session("x", 10, 40), Session("y", 20, 90)), store.sessions("a", all))
        assertEquals(90L, store.state().collectedAt)
    }

    @Test
    fun `sessions returns those overlapping the range`() = runBlocking {
        store.insert("a", listOf(Session("x", 0, 10), Session("x", 5, 15), Session("x", 20, 30)))
        assertEquals(listOf(Session("x", 5, 15)), store.sessions("a", Interval(10, 20)))
    }

    @Test
    fun `replaceRemoteDay swaps that day and records the checksum`() = runBlocking {
        store.insert("b", listOf(Session("x", 5, 9), Session("x", 100, 110)))
        store.replaceRemoteDay("b", Interval(0, 50), listOf(Session("z", 7, 8)), "file", "md5")

        assertEquals(listOf(Session("z", 7, 8), Session("x", 100, 110)), store.sessions("b", all))
        assertEquals(mapOf("file" to "md5"), store.remoteChecksums())
    }

    @Test
    fun `deleteDevice removes everything about it`() = runBlocking {
        store.insert("b", listOf(Session("x", 5, 9)))
        store.saveDevice(Device("b", "Tablet", DeviceKind.TABLET, 1), "file", "md5")
        store.deleteDevice("b")

        assertEquals(emptyList<Session>(), store.sessions("b", all))
        assertEquals(emptyList<Device>(), store.devices())
        assertEquals(emptyMap<String, String>(), store.remoteChecksums())
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*SessionStoreTest'`
Expected: FAIL, unresolved reference `SessionStore`

- [ ] **Step 3: Implement**

```kotlin
// device/DeviceKind.kt
package com.msmobile.wellbeingsync.device

enum class DeviceKind { PHONE, TABLET }
```

```kotlin
// device/Device.kt
package com.msmobile.wellbeingsync.device

/** [updatedAt] is when this device's usage was last known to be complete. */
data class Device(val id: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
```

```kotlin
// sync/SyncStatus.kt
package com.msmobile.wellbeingsync.sync

enum class SyncStatus { NEVER, OK, NEEDS_SIGN_IN, DRIVE_FULL, NETWORK_ERROR, UNREADABLE_FILE, UPDATE_REQUIRED }
```

```kotlin
// storage/SessionEntity.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "session", primaryKeys = ["deviceId", "app", "startMs"], indices = [Index("deviceId", "startMs")])
data class SessionEntity(val deviceId: String, val app: String, val startMs: Long, val endMs: Long, val open: Boolean)
```

```kotlin
// storage/DeviceEntity.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.wellbeingsync.device.DeviceKind

@Entity(tableName = "device")
data class DeviceEntity(@PrimaryKey val id: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
```

```kotlin
// storage/RemoteFileEntity.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Checksum of the last version of another device's file that was imported. */
@Entity(tableName = "remote_file")
data class RemoteFileEntity(@PrimaryKey val name: String, val deviceId: String, val md5: String)
```

```kotlin
// storage/AppState.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.wellbeingsync.sync.SyncStatus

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
    val deviceName: String? = null,
    val autostartConfirmed: Boolean = false,
)
```

```kotlin
// storage/StoreDao.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface StoreDao {
    @Query("SELECT * FROM session WHERE deviceId = :deviceId AND startMs < :end AND endMs > :start ORDER BY startMs, app")
    suspend fun sessions(deviceId: String, start: Long, end: Long): List<SessionEntity>

    @Query("SELECT * FROM session WHERE deviceId = :deviceId AND open = 1")
    suspend fun openSessions(deviceId: String): List<SessionEntity>

    @Query("SELECT MIN(startMs) FROM session WHERE deviceId = :deviceId")
    suspend fun earliestStart(deviceId: String): Long?

    @Upsert
    suspend fun upsertSessions(sessions: List<SessionEntity>)

    @Query("DELETE FROM session WHERE deviceId = :deviceId AND startMs >= :start AND startMs < :end")
    suspend fun deleteSessionsStartingIn(deviceId: String, start: Long, end: Long)

    @Query("SELECT * FROM device ORDER BY kind, name")
    suspend fun devices(): List<DeviceEntity>

    @Upsert
    suspend fun upsertDevice(device: DeviceEntity)

    @Query("DELETE FROM device WHERE id = :deviceId")
    suspend fun deleteDevice(deviceId: String)

    @Query("SELECT * FROM remote_file")
    suspend fun remoteFiles(): List<RemoteFileEntity>

    @Upsert
    suspend fun upsertRemoteFile(file: RemoteFileEntity)

    @Query("DELETE FROM remote_file WHERE deviceId = :deviceId")
    suspend fun deleteRemoteFiles(deviceId: String)

    @Query("SELECT * FROM app_state WHERE id = 0")
    suspend fun state(): AppState?

    @Upsert
    suspend fun upsertState(state: AppState)
}
```

```kotlin
// storage/AppDatabase.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, DeviceEntity::class, RemoteFileEntity::class, AppState::class],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao
}
```

```kotlin
// storage/SessionStore.kt
package com.msmobile.wellbeingsync.storage

import androidx.room.withTransaction
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.totals.Interval
import com.msmobile.wellbeingsync.usage.Session
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStore @Inject constructor(private val database: AppDatabase) {
    private val dao = database.storeDao()

    suspend fun state(): AppState = dao.state() ?: AppState()

    suspend fun updateState(transform: (AppState) -> AppState) = database.withTransaction {
        dao.upsertState(transform(state()))
    }

    suspend fun sessions(deviceId: String, range: Interval): List<Session> =
        dao.sessions(deviceId, range.start, range.end).map { it.toSession() }

    suspend fun openSessions(deviceId: String): List<Session> = dao.openSessions(deviceId).map { it.toSession() }

    suspend fun earliestStart(deviceId: String): Long? = dao.earliestStart(deviceId)

    suspend fun insert(deviceId: String, sessions: List<Session>) =
        dao.upsertSessions(sessions.map { it.toEntity(deviceId) })

    /** Replaces the device's sessions starting at or after [from] and updates the state, all or nothing. */
    suspend fun saveCollected(
        deviceId: String,
        from: Long,
        sessions: List<Session>,
        transform: (AppState) -> AppState,
    ) = database.withTransaction {
        dao.deleteSessionsStartingIn(deviceId, from, Long.MAX_VALUE)
        insert(deviceId, sessions)
        dao.upsertState(transform(state()))
    }

    suspend fun replaceRemoteDay(
        deviceId: String,
        day: Interval,
        sessions: List<Session>,
        fileName: String,
        md5: String,
    ) = database.withTransaction {
        dao.deleteSessionsStartingIn(deviceId, day.start, day.end)
        insert(deviceId, sessions)
        dao.upsertRemoteFile(RemoteFileEntity(fileName, deviceId, md5))
    }

    suspend fun remoteChecksums(): Map<String, String> = dao.remoteFiles().associate { it.name to it.md5 }

    suspend fun devices(): List<Device> = dao.devices().map { Device(it.id, it.name, it.kind, it.updatedAt) }

    suspend fun saveDevice(device: Device, fileName: String, md5: String) = database.withTransaction {
        dao.upsertDevice(DeviceEntity(device.id, device.name, device.kind, device.updatedAt))
        dao.upsertRemoteFile(RemoteFileEntity(fileName, device.id, md5))
    }

    suspend fun deleteDevice(deviceId: String) = database.withTransaction {
        dao.deleteSessionsStartingIn(deviceId, Long.MIN_VALUE, Long.MAX_VALUE)
        dao.deleteRemoteFiles(deviceId)
        dao.deleteDevice(deviceId)
    }

    private fun SessionEntity.toSession() = Session(app, startMs, endMs, open)

    private fun Session.toEntity(deviceId: String) = SessionEntity(deviceId, app, start, end, open)
}
```

The `device` table holds only *other* devices. This device is described by `OwnDevice` (Task 5).

Add to `ApplicationModule`:

```kotlin
@Singleton
@Provides
fun appDatabase(@ApplicationContext context: Context): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, "wellbeing-sync.db").build()
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*SessionStoreTest'`
Expected: PASS, and `app/schemas/` contains `1.json`

```bash
git add -A && git commit -m "feat: store sessions and devices locally"
```

---

### Task 5: Collect usage from Android

**Files:** Create `SRC/usage/{UsageEventSource,SystemUsageEventSource,UsageCollector}.kt`, `SRC/device/{OwnDevice,DeviceChecks}.kt`, `SRC/di/BindingsModule.kt`. Test: `TEST/usage/UsageCollectorTest.kt`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.msmobile.wellbeingsync.usage

import android.app.Application
import com.msmobile.wellbeingsync.storage.testStore
import com.msmobile.wellbeingsync.totals.Interval
import com.msmobile.wellbeingsync.usage.UsageEventType.PAUSED
import com.msmobile.wellbeingsync.usage.UsageEventType.RESUMED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UsageCollectorTest {
    private val store = testStore()
    private val source = FakeSource()
    private val collector = UsageCollector(source, SessionBuilder(), store)

    @Test
    fun `open session is extended and then closed by later runs`() = runBlocking {
        source.log += event(10, RESUMED)
        collector.collect("me", 50)
        assertEquals(listOf(Session("a", 10, 50, open = true)), stored())

        collector.collect("me", 80)
        assertEquals(listOf(Session("a", 10, 80, open = true)), stored())

        source.log += event(90, PAUSED)
        collector.collect("me", 100)
        assertEquals(listOf(Session("a", 10, 90)), stored())
    }

    @Test
    fun `repeating a run changes nothing`() = runBlocking {
        source.log += listOf(event(10, RESUMED), event(20, PAUSED))
        collector.collect("me", 50)
        collector.collect("me", 50)
        assertEquals(listOf(Session("a", 10, 20)), stored())
    }

    @Test
    fun `unavailable events leave the state untouched`() = runBlocking {
        source.available = false
        assertFalse(collector.collect("me", 50))
        assertNull(store.state().collectedAt)
    }

    @Test
    fun `open session survives when Android has dropped its events`() = runBlocking {
        source.log += event(10, RESUMED)
        collector.collect("me", 50)
        source.log.clear()
        collector.collect("me", 900)
        assertEquals(listOf(Session("a", 10, 50)), stored())
    }

    @Test
    fun `first run keeps history restored from before the first event`() = runBlocking {
        store.insert("me", listOf(Session("old", 1, 5)))
        source.log += listOf(event(10, RESUMED), event(20, PAUSED))
        collector.collect("me", 50)
        assertEquals(listOf(Session("old", 1, 5), Session("a", 10, 20)), stored())
    }

    private suspend fun stored() = store.sessions("me", Interval(0, 10_000))

    private fun event(at: Long, type: UsageEventType) = UsageEvent(at, type, "a", "Main")

    private class FakeSource : UsageEventSource {
        val log = mutableListOf<UsageEvent>()
        var available = true

        override fun events(from: Long, until: Long) =
            if (available) log.filter { it.timestamp in from until until } else null

        override fun ignoredApps() = emptySet<String>()
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*UsageCollectorTest'`
Expected: FAIL, unresolved reference `UsageCollector`

- [ ] **Step 3: Implement**

```kotlin
// usage/UsageEventSource.kt
package com.msmobile.wellbeingsync.usage

interface UsageEventSource {
    /** Events in [from, until) ordered by time, or null when they cannot be read right now. */
    fun events(from: Long, until: Long): List<UsageEvent>?

    fun ignoredApps(): Set<String>
}
```

```kotlin
// usage/UsageCollector.kt
package com.msmobile.wellbeingsync.usage

import com.msmobile.wellbeingsync.storage.SessionStore
import javax.inject.Inject

class UsageCollector @Inject constructor(
    private val source: UsageEventSource,
    private val builder: SessionBuilder,
    private val store: SessionStore,
) {
    /** Returns false, changing nothing, when usage could not be read. */
    suspend fun collect(deviceId: String, now: Long): Boolean {
        val openBefore = store.openSessions(deviceId)
        val knownStart = openBefore.minOfOrNull { it.start } ?: store.state().lastEventAt
        val events = source.events(knownStart ?: 0L, now) ?: return false
        // First run: replace only the period Android still remembers, keeping restored history.
        val from = knownStart ?: events.firstOrNull()?.timestamp ?: now

        // Android may have dropped the event that opened a session: keep what was recorded.
        val orphaned = openBefore
            .filter { open ->
                events.none { it.type == UsageEventType.RESUMED && it.app == open.app && it.timestamp == open.start }
            }
            .map { it.copy(open = false) }

        val sessions = orphaned + builder.build(events, now, source.ignoredApps())
        store.saveCollected(deviceId, from, sessions) { state ->
            state.copy(
                lastEventAt = events.lastOrNull()?.timestamp ?: state.lastEventAt,
                collectedAt = now,
                dirtyFrom = minOf(state.dirtyFrom ?: from, from),
            )
        }
        return true
    }
}
```

```kotlin
// device/DeviceChecks.kt
package com.msmobile.wellbeingsync.device

import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Whether the settings this app depends on are in place. */
class DeviceChecks @Inject constructor(@ApplicationContext private val context: Context) {
    fun hasUsageAccess(): Boolean =
        context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED

    fun isBatteryUnrestricted(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun hasAutomaticTime(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 0) == 1

    fun isXiaomi(): Boolean = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)
}
```

```kotlin
// usage/SystemUsageEventSource.kt
package com.msmobile.wellbeingsync.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserManager
import com.msmobile.wellbeingsync.device.DeviceChecks
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemUsageEventSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val checks: DeviceChecks,
) : UsageEventSource {

    override fun events(from: Long, until: Long): List<UsageEvent>? {
        val unlocked = context.getSystemService(UserManager::class.java).isUserUnlocked
        if (!unlocked || !checks.hasUsageAccess()) return null

        val raw = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, until) ?: return null
        val events = mutableListOf<UsageEvent>()
        val event = UsageEvents.Event()
        while (raw.getNextEvent(event)) {
            val type = typeOf(event.eventType) ?: continue
            events += UsageEvent(event.timeStamp, type, event.packageName.orEmpty(), event.className.orEmpty())
        }
        return events.sortedBy { it.timestamp }
    }

    /** Only the default launcher: Android's Settings app also declares itself as a home screen. */
    override fun ignoredApps(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return setOfNotNull(launcher?.activityInfo?.packageName, "com.android.systemui")
    }

    private fun typeOf(eventType: Int): UsageEventType? = when (eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOPPED
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.KEYGUARD_SHOWN,
        UsageEvents.Event.DEVICE_SHUTDOWN,
        -> UsageEventType.CLOSE_ALL
        UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
        else -> null
    }
}
```

```kotlin
// device/OwnDevice.kt
package com.msmobile.wellbeingsync.device

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.msmobile.wellbeingsync.storage.SessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OwnDevice @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: SessionStore,
) {
    /** Hash of ANDROID_ID, which stays the same after reinstalling with the same signing key. */
    @SuppressLint("HardwareIds")
    val id: String = MessageDigest.getInstance("SHA-256")
        .digest(Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).encodeToByteArray())
        .take(8)
        .joinToString("") { "%02x".format(it) }

    suspend fun current(): Device {
        val state = store.state()
        val isTablet = context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
        return Device(
            id = id,
            name = state.deviceName ?: Build.MODEL,
            kind = if (isTablet) DeviceKind.TABLET else DeviceKind.PHONE,
            updatedAt = state.collectedAt ?: 0L,
        )
    }

    private companion object {
        const val TABLET_MIN_WIDTH_DP = 600
    }
}
```

```kotlin
// di/BindingsModule.kt
package com.msmobile.wellbeingsync.di

import com.msmobile.wellbeingsync.usage.SystemUsageEventSource
import com.msmobile.wellbeingsync.usage.UsageEventSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@InstallIn(SingletonComponent::class)
@Module
interface BindingsModule {
    @Binds
    fun usageEventSource(source: SystemUsageEventSource): UsageEventSource
}
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*UsageCollectorTest'`
Expected: PASS

```bash
git add -A && git commit -m "feat: collect usage sessions from Android"
```

---

### Task 6: Google Cloud and the Drive client

**Files:** Create `SRC/drive/{DriveFile,DriveClient,DriveAuthException,DriveFullException,AccessTokenProvider,GoogleAuthorization,RestDriveClient}.kt`; modify both `di` modules. Test: `TEST/drive/RestDriveClientTest.kt`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.msmobile.wellbeingsync.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class RestDriveClientTest {
    private val server = MockWebServer()
    private val tokens = FakeTokens()
    private lateinit var client: RestDriveClient

    @Before
    fun setUp() {
        server.start()
        client = RestDriveClient(OkHttpClient(), tokens, server.url("/"), Dispatchers.Unconfined)
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `list follows pages and asks for the app folder`() = runBlocking {
        respond(200, """{"nextPageToken":"p2","files":[{"id":"1","name":"a","md5Checksum":"x","modifiedTime":"2026-01-01T00:00:00Z"}]}""")
        respond(200, """{"files":[{"id":"2","name":"b","modifiedTime":"2026-01-02T00:00:00Z"}]}""")

        assertEquals(listOf("1", "2"), client.list().map { it.id })
        val first = server.takeRequest()
        assertEquals("appDataFolder", first.url.queryParameter("spaces"))
        assertEquals("Bearer token-1", first.headers["Authorization"])
        assertEquals("p2", server.takeRequest().url.queryParameter("pageToken"))
    }

    @Test
    fun `create puts the file in the app folder`() = runBlocking {
        respond(200, "{}")
        client.create("a.json", "{\"x\":1}")
        val body = server.takeRequest().body!!.utf8()
        assertTrue(body.contains("\"parents\":[\"appDataFolder\"]"))
        assertTrue(body.contains("{\"x\":1}"))
    }

    @Test
    fun `expired token is replaced once`() = runBlocking {
        respond(401, "")
        respond(200, "content")
        assertEquals("content", client.download("1"))
        assertEquals(listOf("token-1"), tokens.invalidated)
    }

    @Test
    fun `repeated 401 means sign-in is needed`() {
        respond(401, "")
        respond(401, "")
        assertThrows(DriveAuthException::class.java) { runBlocking { client.download("1") } }
    }

    @Test
    fun `full storage and server errors are told apart`() {
        respond(403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""")
        respond(503, "")
        assertThrows(DriveFullException::class.java) { runBlocking { client.update("1", "x") } }
        assertThrows(IOException::class.java) { runBlocking { client.update("1", "x") } }
    }

    private fun respond(code: Int, body: String) = server.enqueue(MockResponse(code = code, body = body))

    private class FakeTokens : AccessTokenProvider {
        val invalidated = mutableListOf<String>()
        override suspend fun token() = "token-${invalidated.size + 1}"
        override suspend fun invalidate(token: String) { invalidated += token }
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*RestDriveClientTest'`
Expected: FAIL, unresolved reference `RestDriveClient`

- [ ] **Step 3: Implement**

```kotlin
// DriveFile.kt
package com.msmobile.wellbeingsync.drive

import kotlinx.serialization.Serializable

/** [modifiedTime] is RFC 3339 in UTC, so it sorts correctly as text. */
@Serializable
data class DriveFile(val id: String, val name: String, val md5Checksum: String = "", val modifiedTime: String = "")
```

```kotlin
// DriveClient.kt
package com.msmobile.wellbeingsync.drive

/** Files in this app's hidden Drive folder. Calls throw [DriveAuthException], [DriveFullException] or IOException. */
interface DriveClient {
    suspend fun list(): List<DriveFile>
    suspend fun download(id: String): String
    suspend fun create(name: String, content: String)
    suspend fun update(id: String, content: String)
    suspend fun delete(id: String)
}
```

```kotlin
// DriveAuthException.kt
package com.msmobile.wellbeingsync.drive

/** The user has to sign in or approve access again. */
class DriveAuthException : Exception("Google Drive access is required")
```

```kotlin
// DriveFullException.kt
package com.msmobile.wellbeingsync.drive

class DriveFullException : Exception("Google Drive storage is full")
```

```kotlin
// AccessTokenProvider.kt
package com.msmobile.wellbeingsync.drive

interface AccessTokenProvider {
    /** Throws [DriveAuthException] when the user must act. */
    suspend fun token(): String
    suspend fun invalidate(token: String)
}
```

```kotlin
// GoogleAuthorization.kt
package com.msmobile.wellbeingsync.drive

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleAuthorization @Inject constructor(@ApplicationContext context: Context) : AccessTokenProvider {
    private val client = Identity.getAuthorizationClient(context)
    private val request = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
        .build()

    override suspend fun token(): String {
        val result = authorize()
        if (result.hasResolution()) throw DriveAuthException()
        return result.accessToken ?: throw DriveAuthException()
    }

    override suspend fun invalidate(token: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (e: ApiException) {
            throw IOException(e)
        }
    }

    /** The consent screen to show, or null when access is already granted. */
    suspend fun consentRequest(): PendingIntent? = authorize().takeIf { it.hasResolution() }?.pendingIntent

    /** Whether the user granted access on the consent screen. */
    fun isGranted(data: Intent?): Boolean = try {
        client.getAuthorizationResultFromIntent(data).accessToken != null
    } catch (_: ApiException) {
        false
    }

    private suspend fun authorize(): AuthorizationResult = try {
        client.authorize(request).await()
    } catch (e: ApiException) {
        throw IOException(e)
    }
}
```

```kotlin
// RestDriveClient.kt
package com.msmobile.wellbeingsync.drive

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class RestDriveClient(
    private val http: OkHttpClient,
    private val tokens: AccessTokenProvider,
    private val baseUrl: HttpUrl,
    private val dispatcher: CoroutineDispatcher,
) : DriveClient {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun list(): List<DriveFile> {
        val files = mutableListOf<DriveFile>()
        var pageToken: String? = null
        do {
            val url = url("drive/v3/files") {
                addQueryParameter("spaces", "appDataFolder")
                addQueryParameter("pageSize", "1000")
                addQueryParameter("fields", "nextPageToken,files(id,name,md5Checksum,modifiedTime)")
                pageToken?.let { addQueryParameter("pageToken", it) }
            }
            val page = try {
                json.decodeFromString<Page>(execute(Request.Builder().url(url)))
            } catch (e: SerializationException) {
                throw IOException(e)
            }
            files += page.files
            pageToken = page.nextPageToken
        } while (pageToken != null)
        return files
    }

    override suspend fun download(id: String): String =
        execute(Request.Builder().url(url("drive/v3/files/$id") { addQueryParameter("alt", "media") }))

    override suspend fun create(name: String, content: String) {
        val metadata = json.encodeToString(Metadata(name, listOf("appDataFolder")))
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody(JSON))
            .addPart(content.toRequestBody(JSON))
            .build()
        val url = url("upload/drive/v3/files") { addQueryParameter("uploadType", "multipart") }
        execute(Request.Builder().url(url).post(body))
    }

    override suspend fun update(id: String, content: String) {
        val url = url("upload/drive/v3/files/$id") { addQueryParameter("uploadType", "media") }
        execute(Request.Builder().url(url).patch(content.toRequestBody(JSON)))
    }

    override suspend fun delete(id: String) {
        execute(Request.Builder().url(url("drive/v3/files/$id") {}).delete())
    }

    private fun url(path: String, configure: HttpUrl.Builder.() -> Unit): HttpUrl =
        baseUrl.newBuilder().addPathSegments(path).apply(configure).build()

    private suspend fun execute(request: Request.Builder): String {
        val token = tokens.token()
        val first = send(request, token)
        if (first.code != 401) return first.bodyOrThrow()

        tokens.invalidate(token)
        return send(request, tokens.token()).bodyOrThrow()
    }

    private suspend fun send(request: Request.Builder, token: String): Reply = withContext(dispatcher) {
        http.newCall(request.header("Authorization", "Bearer $token").build()).execute()
            .use { Reply(it.code, it.body.string()) }
    }

    private class Reply(val code: Int, private val body: String) {
        fun bodyOrThrow(): String = when {
            code in 200..299 -> body
            code == 401 -> throw DriveAuthException()
            code == 403 && "storageQuotaExceeded" in body -> throw DriveFullException()
            else -> throw IOException("Drive returned HTTP $code")
        }
    }

    @Serializable
    private data class Page(val nextPageToken: String? = null, val files: List<DriveFile> = emptyList())

    @Serializable
    private data class Metadata(val name: String, val parents: List<String>)

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
```

Add to `BindingsModule`:

```kotlin
@Binds
fun accessTokenProvider(authorization: GoogleAuthorization): AccessTokenProvider
```

Add to `ApplicationModule`:

```kotlin
@Singleton
@Provides
fun driveClient(tokens: AccessTokenProvider, dispatcherProvider: DispatcherProvider): DriveClient =
    RestDriveClient(OkHttpClient(), tokens, "https://www.googleapis.com/".toHttpUrl(), dispatcherProvider.io)
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*RestDriveClientTest'`
Expected: PASS

```bash
git add -A && git commit -m "feat: add Google Drive app-folder client"
```

- [ ] **Step 5: Google Cloud setup (the user does this, guided)**

1. Choose the signing key. The same one must sign every install on both devices. Keep it and its password out of the repo.
2. The user prints its SHA-1 and types the password themself: `"$JAVA_HOME/bin/keytool" -list -v -keystore <keystore path> -alias <alias>`.
3. In [Google Cloud Console](https://console.cloud.google.com/), create a project and enable **Google Drive API**.
4. Set up the consent screen: External, with only `https://www.googleapis.com/auth/drive.appdata`.
5. Create an OAuth client of type **Android** with package `com.msmobile.wellbeingsync` and that SHA-1. The app needs no client ID or secret in its code.
6. Set the publishing status to **In production**.

Only the release build can sign in, because the debug build has another package name and key. Use release builds on real devices.

- [ ] **Step 6: Prove background sign-in works on the phone**

This is a throwaway check; do not commit it. In `MainActivity`, inject `GoogleAuthorization` and `DriveClient`. On launch, start the consent screen if `consentRequest()` is not null. Then enqueue a temporary worker with a 2-minute delay that calls `driveClient.list()` and logs the number of files.

The user sets `KEYSTORE_FILE`, `KEYSTORE_PASSWORD` and `KEYSTORE_ALIAS` in their own terminal, then runs:

```bash
./gradlew assembleRelease && adb install -r app/build/outputs/apk/release/app-release.apk
```

Approve access, press Home, swipe the app away, and wait.
Expected: the worker logs `0` files with no exception, while no screen of the app is open.

If `authorize()` fails in the background, **stop and tell the user**: the sync design would need another sign-in method. If it passes, run `git checkout -- .` to remove the check.

---

### Task 7: File format

**Files:** Create `SRC/sync/{UsageFile,DeviceFile,FileName,SyncCodec,NewerSchemaException}.kt`. Test: `TEST/sync/SyncCodecTest.kt`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.msmobile.wellbeingsync.sync

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.totals.DayRange
import com.msmobile.wellbeingsync.usage.Session
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class SyncCodecTest {
    private val codec = SyncCodec()
    private val date = LocalDate.of(2026, 12, 23)
    private val day = DayRange.utc(date)

    @Test
    fun `sessions crossing midnight are split between days`() {
        val session = Session("a", day.end - 10, day.end + 20, open = true)
        val first = codec.decodeUsage(codec.encodeUsage("ab12", date, listOf(session)))
        val second = codec.decodeUsage(codec.encodeUsage("ab12", date.plusDays(1), listOf(session)))
        assertEquals(listOf(Session("a", day.end - 10, day.end)), first)
        assertEquals(listOf(Session("a", day.end, day.end + 20, open = true)), second)
    }

    @Test
    fun `encoding does not depend on input order`() {
        val sessions = listOf(Session("b", day.start, day.start + 5), Session("a", day.start, day.start + 9))
        assertEquals(codec.encodeUsage("ab12", date, sessions), codec.encodeUsage("ab12", date, sessions.reversed()))
    }

    @Test
    fun `device round trips`() {
        val device = Device("ab12", "My tablet", DeviceKind.TABLET, 42)
        assertEquals(device, codec.decodeDevice(codec.encodeDevice(device)))
    }

    @Test
    fun `newer schema and damaged files are told apart`() {
        assertThrows(NewerSchemaException::class.java) { codec.decodeUsage("""{"schema":2,"other":true}""") }
        assertThrows(SerializationException::class.java) { codec.decodeUsage("not json") }
    }

    @Test
    fun `file names round trip`() {
        assertEquals(FileName.Usage("ab12", date), FileName.parse(FileName.Usage("ab12", date).value))
        assertEquals(FileName.DeviceInfo("ab12"), FileName.parse(FileName.DeviceInfo("ab12").value))
        assertNull(FileName.parse("something-else.json"))
        assertNull(FileName.parse("usage_ab12_2026-99-99.json"))
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*SyncCodecTest'`
Expected: FAIL, unresolved reference `SyncCodec`

- [ ] **Step 3: Implement**

```kotlin
// NewerSchemaException.kt
package com.msmobile.wellbeingsync.sync

/** The file was written by a newer version of the app. */
class NewerSchemaException : Exception()
```

```kotlin
// UsageFile.kt
package com.msmobile.wellbeingsync.sync

import kotlinx.serialization.Serializable

@Serializable
data class UsageFile(val schema: Int, val deviceId: String, val utcDate: String, val sessions: List<Entry>) {
    @Serializable
    data class Entry(val app: String, val start: Long, val end: Long, val open: Boolean)
}
```

```kotlin
// DeviceFile.kt
package com.msmobile.wellbeingsync.sync

import com.msmobile.wellbeingsync.device.DeviceKind
import kotlinx.serialization.Serializable

@Serializable
data class DeviceFile(val schema: Int, val deviceId: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
```

```kotlin
// FileName.kt
package com.msmobile.wellbeingsync.sync

import java.time.DateTimeException
import java.time.LocalDate

sealed interface FileName {
    val deviceId: String
    val value: String

    data class Usage(override val deviceId: String, val date: LocalDate) : FileName {
        override val value get() = "usage_${deviceId}_$date.json"
    }

    data class DeviceInfo(override val deviceId: String) : FileName {
        override val value get() = "device_$deviceId.json"
    }

    companion object {
        private val USAGE = Regex("""usage_([0-9a-f]+)_(\d{4}-\d{2}-\d{2})\.json""")
        private val DEVICE = Regex("""device_([0-9a-f]+)\.json""")

        fun parse(name: String): FileName? {
            DEVICE.matchEntire(name)?.let { return DeviceInfo(it.groupValues[1]) }
            val match = USAGE.matchEntire(name) ?: return null
            return try {
                Usage(match.groupValues[1], LocalDate.parse(match.groupValues[2]))
            } catch (_: DateTimeException) {
                null
            }
        }
    }
}
```

```kotlin
// SyncCodec.kt
package com.msmobile.wellbeingsync.sync

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.totals.DayRange
import com.msmobile.wellbeingsync.usage.Session
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject

class SyncCodec @Inject constructor() {
    private val json = Json { ignoreUnknownKeys = true }

    /** The part of [sessions] inside the UTC [date]. Equal input always gives identical text. */
    fun encodeUsage(deviceId: String, date: LocalDate, sessions: List<Session>): String {
        val day = DayRange.utc(date)
        val entries = sessions.mapNotNull { session ->
            session.interval.clipTo(day)?.let {
                UsageFile.Entry(session.app, it.start, it.end, session.open && it.end == session.end)
            }
        }.sortedWith(compareBy({ it.start }, { it.app }))
        return json.encodeToString(UsageFile(SCHEMA, deviceId, date.toString(), entries))
    }

    fun decodeUsage(text: String): List<Session> {
        checkSchema(text)
        return json.decodeFromString<UsageFile>(text).sessions.map { Session(it.app, it.start, it.end, it.open) }
    }

    fun encodeDevice(device: Device): String =
        json.encodeToString(DeviceFile(SCHEMA, device.id, device.name, device.kind, device.updatedAt))

    fun decodeDevice(text: String): Device {
        checkSchema(text)
        return json.decodeFromString<DeviceFile>(text).let { Device(it.deviceId, it.name, it.kind, it.updatedAt) }
    }

    private fun checkSchema(text: String) {
        if (json.decodeFromString<Header>(text).schema > SCHEMA) throw NewerSchemaException()
    }

    @Serializable
    private data class Header(val schema: Int)

    private companion object {
        const val SCHEMA = 1
    }
}
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*SyncCodecTest'`
Expected: PASS

```bash
git add -A && git commit -m "feat: define the sync file format"
```

---

### Task 8: Sync engine

**Files:** Create `SRC/sync/SyncEngine.kt`. Test: `TEST/sync/{FakeDrive,SyncEngineTest}.kt`.

- [ ] **Step 1: Write the fake Drive and failing tests**

```kotlin
// FakeDrive.kt
package com.msmobile.wellbeingsync.sync

import com.msmobile.wellbeingsync.drive.DriveClient
import com.msmobile.wellbeingsync.drive.DriveFile

class FakeDrive : DriveClient {
    private data class Stored(val name: String, val content: String, val revision: Int)

    private val files = linkedMapOf<String, Stored>()
    private var revision = 0
    var failure: Exception? = null
    var writes = 0
        private set
    var downloads = 0
        private set

    fun content(name: String): String? = files.values.filter { it.name == name }.maxByOrNull { it.revision }?.content
    fun count(name: String): Int = files.values.count { it.name == name }

    fun put(name: String, content: String) {
        files["id${++revision}"] = Stored(name, content, revision)
    }

    override suspend fun list(): List<DriveFile> {
        failure?.let { throw it }
        return files.map { (id, file) ->
            DriveFile(id, file.name, SyncEngine.md5(file.content), "%08d".format(file.revision))
        }
    }

    override suspend fun download(id: String): String {
        downloads++
        return files.getValue(id).content
    }

    override suspend fun create(name: String, content: String) {
        writes++
        put(name, content)
    }

    override suspend fun update(id: String, content: String) {
        writes++
        files[id] = Stored(files.getValue(id).name, content, ++revision)
    }

    override suspend fun delete(id: String) {
        files -= id
    }
}
```

```kotlin
// SyncEngineTest.kt
package com.msmobile.wellbeingsync.sync

import android.app.Application
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.drive.DriveAuthException
import com.msmobile.wellbeingsync.drive.DriveFullException
import com.msmobile.wellbeingsync.storage.SessionStore
import com.msmobile.wellbeingsync.storage.testStore
import com.msmobile.wellbeingsync.totals.DayRange
import com.msmobile.wellbeingsync.totals.Interval
import com.msmobile.wellbeingsync.usage.Session
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SyncEngineTest {
    private val drive = FakeDrive()
    private val codec = SyncCodec()
    private val date = LocalDate.of(2026, 12, 23)
    private val start = DayRange.utc(date).start
    private val now = start + 10_000
    private val everything = Interval(0, Long.MAX_VALUE)
    private val phone = Device("aa", "Phone", DeviceKind.PHONE, now)
    private val tablet = Device("bb", "Tablet", DeviceKind.TABLET, now)

    @Test
    fun `two devices see each other's sessions`() = runBlocking {
        val phoneStore = storeWith(phone, session(100, 200))
        val tabletStore = storeWith(tablet, session(150, 300))

        assertEquals(SyncStatus.OK, engine(phoneStore).sync(phone, now))
        engine(tabletStore).sync(tablet, now)
        engine(phoneStore).sync(phone, now)

        assertEquals(listOf(session(150, 300)), phoneStore.sessions("bb", everything))
        assertEquals(listOf(session(100, 200)), tabletStore.sessions("aa", everything))
        assertEquals(listOf(tablet), phoneStore.devices())
        assertNull(phoneStore.state().dirtyFrom)
    }

    @Test
    fun `unchanged data is neither uploaded nor downloaded again`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        drive.put("usage_bb_$date.json", codec.encodeUsage("bb", date, listOf(session(1, 2))))
        engine(store).sync(phone, now)
        val writes = drive.writes
        val downloads = drive.downloads

        store.updateState { it.copy(dirtyFrom = start) }
        engine(store).sync(phone, now)

        assertEquals(writes, drive.writes)
        assertEquals(downloads, drive.downloads)
    }

    @Test
    fun `days recorded offline are uploaded later`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        engine(store).sync(phone, now)

        val nextDay = DayRange.utc(date.plusDays(1)).start
        store.saveCollected("aa", now, listOf(Session("app", nextDay + 5, nextDay + 9))) { it.copy(dirtyFrom = now) }
        drive.failure = IOException()
        assertEquals(SyncStatus.NETWORK_ERROR, engine(store).sync(phone, nextDay + 20))
        assertNotNull(store.state().dirtyFrom)

        drive.failure = null
        engine(store).sync(phone, nextDay + 20)
        assertNotNull(drive.content("usage_aa_${date.plusDays(1)}.json"))
    }

    @Test
    fun `reinstall restores history before uploading`() = runBlocking {
        val oldDate = date.minusDays(30)
        val old = DayRange.utc(oldDate).start.let { Session("app", it, it + 50) }
        drive.put("usage_aa_$oldDate.json", codec.encodeUsage("aa", oldDate, listOf(old)))
        drive.put("usage_aa_$date.json", codec.encodeUsage("aa", date, listOf(session(10, 20), session(100, 200))))

        val reinstalled = storeWith(phone, session(100, 200), session(300, 400))
        engine(reinstalled).sync(phone, now)

        val expected = listOf(old, session(10, 20), session(100, 200), session(300, 400))
        assertEquals(expected, reinstalled.sessions("aa", everything))
        assertEquals(expected.drop(1), codec.decodeUsage(drive.content("usage_aa_$date.json")!!))
    }

    @Test
    fun `a day that became empty is cleared on Drive`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        engine(store).sync(phone, now)
        store.saveCollected("aa", start, emptyList()) { it.copy(dirtyFrom = start) }
        engine(store).sync(phone, now)
        assertEquals(emptyList<Session>(), codec.decodeUsage(drive.content("usage_aa_$date.json")!!))
    }

    @Test
    fun `own duplicate files are reduced to the newest`() = runBlocking {
        repeat(2) { drive.put("usage_aa_$date.json", codec.encodeUsage("aa", date, listOf(session(100, 200)))) }
        engine(storeWith(phone, session(100, 200))).sync(phone, now)
        assertEquals(1, drive.count("usage_aa_$date.json"))
    }

    @Test
    fun `damaged or newer files keep the last good copy`() = runBlocking {
        val store = storeWith(phone)
        drive.put("usage_bb_$date.json", codec.encodeUsage("bb", date, listOf(session(1, 2))))
        engine(store).sync(phone, now)

        drive.put("usage_bb_$date.json", "broken")
        assertEquals(SyncStatus.UNREADABLE_FILE, engine(store).sync(phone, now))
        drive.put("usage_bb_$date.json", """{"schema":9}""")
        assertEquals(SyncStatus.UPDATE_REQUIRED, engine(store).sync(phone, now))
        assertEquals(listOf(session(1, 2)), store.sessions("bb", everything))
    }

    @Test
    fun `sign-in and storage problems are reported`() = runBlocking {
        val store = storeWith(phone)
        drive.failure = DriveAuthException()
        assertEquals(SyncStatus.NEEDS_SIGN_IN, engine(store).sync(phone, now))
        drive.failure = DriveFullException()
        assertEquals(SyncStatus.DRIVE_FULL, engine(store).sync(phone, now))
        assertNull(store.state().lastSyncAt)
    }

    @Test
    fun `removing a device clears it everywhere`() = runBlocking {
        val phoneStore = storeWith(phone, session(100, 200))
        val tabletStore = storeWith(tablet, session(150, 300))
        engine(tabletStore).sync(tablet, now)
        engine(phoneStore).sync(phone, now)
        engine(tabletStore).sync(tablet, now)

        engine(phoneStore).removeDevice("bb")

        assertEquals(emptyList<Device>(), phoneStore.devices())
        assertNull(drive.content("device_bb.json"))
        assertNull(drive.content("usage_bb_$date.json"))

        engine(tabletStore).removeDevice("aa")
        assertEquals(emptyList<Device>(), tabletStore.devices())
    }

    private fun engine(store: SessionStore) = SyncEngine(drive, store, codec)

    private fun session(from: Long, to: Long) = Session("app", start + from, start + to)

    private suspend fun storeWith(device: Device, vararg sessions: Session) = testStore().also { store ->
        store.saveCollected(device.id, 0, sessions.toList()) { state ->
            state.copy(collectedAt = now, dirtyFrom = sessions.minOfOrNull { it.start })
        }
    }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*SyncEngineTest'`
Expected: FAIL, unresolved reference `SyncEngine`

- [ ] **Step 3: Implement**

```kotlin
package com.msmobile.wellbeingsync.sync

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.drive.DriveAuthException
import com.msmobile.wellbeingsync.drive.DriveClient
import com.msmobile.wellbeingsync.drive.DriveFile
import com.msmobile.wellbeingsync.drive.DriveFullException
import com.msmobile.wellbeingsync.storage.SessionStore
import com.msmobile.wellbeingsync.totals.DayRange
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject

/** Exchanges files with the other devices. A device only ever writes its own files. */
class SyncEngine @Inject constructor(
    private val drive: DriveClient,
    private val store: SessionStore,
    private val codec: SyncCodec,
) {
    suspend fun sync(own: Device, now: Long): SyncStatus {
        val status = try {
            exchange(own, now)
        } catch (_: DriveAuthException) {
            SyncStatus.NEEDS_SIGN_IN
        } catch (_: DriveFullException) {
            SyncStatus.DRIVE_FULL
        } catch (_: NewerSchemaException) {
            SyncStatus.UPDATE_REQUIRED
        } catch (_: IOException) {
            SyncStatus.NETWORK_ERROR
        }
        val completed = status in COMPLETED
        store.updateState { it.copy(syncStatus = status, lastSyncAt = if (completed) now else it.lastSyncAt) }
        return status
    }

    /** Deletes another device's files and its local copy. It returns if that device syncs again. */
    suspend fun removeDevice(deviceId: String) {
        drive.list().filter { FileName.parse(it.name)?.deviceId == deviceId }.forEach { drive.delete(it.id) }
        store.deleteDevice(deviceId)
    }

    private suspend fun exchange(own: Device, now: Long): SyncStatus {
        val remote = newestByName(drive.list(), own.id)
        val ownFiles = remote.filterKeys { it.deviceId == own.id }
        val otherFiles = remote.filterKeys { it.deviceId != own.id }

        if (!store.state().restored) restoreOwnHistory(own.id, ownFiles)
        uploadOwnDays(own.id, ownFiles, now)
        val status = importOthers(otherFiles)
        forgetRemovedDevices(otherFiles.keys)
        upload(FileName.DeviceInfo(own.id), codec.encodeDevice(own), ownFiles)
        return status
    }

    private suspend fun newestByName(files: List<DriveFile>, ownId: String): Map<FileName, DriveFile> {
        val newest = mutableMapOf<FileName, DriveFile>()
        files.sortedByDescending { it.modifiedTime }.forEach { file ->
            val name = FileName.parse(file.name) ?: return@forEach
            if (name !in newest) newest[name] = file else if (name.deviceId == ownId) drive.delete(file.id)
        }
        return newest
    }

    /** After a reinstall, brings back sessions older than what this install has collected itself. */
    private suspend fun restoreOwnHistory(ownId: String, ownFiles: Map<FileName, DriveFile>) {
        val collectedFrom = store.earliestStart(ownId) ?: Long.MAX_VALUE
        val history = ownFiles.filterKeys { it is FileName.Usage }.values.flatMap { file ->
            try {
                codec.decodeUsage(drive.download(file.id))
            } catch (_: SerializationException) {
                emptyList()
            }
        }
        store.insert(
            ownId,
            history.filter { it.start < collectedFrom }
                .map { it.copy(end = minOf(it.end, collectedFrom), open = false) },
        )
        store.updateState { it.copy(restored = true) }
    }

    private suspend fun uploadOwnDays(ownId: String, ownFiles: Map<FileName, DriveFile>, now: Long) {
        val hasNoUsageOnDrive = ownFiles.keys.none { it is FileName.Usage }
        val from = (if (hasNoUsageOnDrive) store.earliestStart(ownId) else store.state().dirtyFrom) ?: return

        val lastDate = DayRange.utcDate(now)
        var date = DayRange.utcDate(from)
        while (date <= lastDate) {
            val name = FileName.Usage(ownId, date)
            val sessions = store.sessions(ownId, DayRange.utc(date))
            if (sessions.isNotEmpty() || name in ownFiles) {
                upload(name, codec.encodeUsage(ownId, date, sessions), ownFiles)
            }
            date = date.plusDays(1)
        }
        store.updateState { it.copy(dirtyFrom = null) }
    }

    private suspend fun upload(name: FileName, content: String, existing: Map<FileName, DriveFile>) {
        val current = existing[name]
        when {
            current == null -> drive.create(name.value, content)
            current.md5Checksum != md5(content) -> drive.update(current.id, content)
        }
    }

    private suspend fun importOthers(files: Map<FileName, DriveFile>): SyncStatus {
        var status = SyncStatus.OK
        val known = store.remoteChecksums()
        files.filter { (name, file) -> known[name.value] != file.md5Checksum }.forEach { (name, file) ->
            val text = drive.download(file.id)
            try {
                when (name) {
                    is FileName.DeviceInfo -> store.saveDevice(codec.decodeDevice(text), name.value, file.md5Checksum)
                    is FileName.Usage -> store.replaceRemoteDay(
                        deviceId = name.deviceId,
                        day = DayRange.utc(name.date),
                        sessions = codec.decodeUsage(text),
                        fileName = name.value,
                        md5 = file.md5Checksum,
                    )
                }
            } catch (_: NewerSchemaException) {
                status = SyncStatus.UPDATE_REQUIRED
            } catch (_: SerializationException) {
                if (status == SyncStatus.OK) status = SyncStatus.UNREADABLE_FILE
            }
        }
        return status
    }

    private suspend fun forgetRemovedDevices(present: Set<FileName>) {
        val presentIds = present.map { it.deviceId }.toSet()
        store.devices().filter { it.id !in presentIds }.forEach { store.deleteDevice(it.id) }
    }

    companion object {
        private val COMPLETED = setOf(SyncStatus.OK, SyncStatus.UNREADABLE_FILE, SyncStatus.UPDATE_REQUIRED)

        fun md5(content: String): String = MessageDigest.getInstance("MD5")
            .digest(content.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest --tests '*SyncEngineTest'`
Expected: PASS

```bash
git add -A && git commit -m "feat: sync usage through Google Drive"
```

---

### Task 9: Today's totals and background refresh

**Files:** Create `SRC/totals/{TodaySummary,TotalsRepository}.kt`, `SRC/refresh/{Refresher,RefreshWorker,RefreshScheduler,WidgetUpdater}.kt`; modify `SRC/WellbeingSyncApp.kt`, the manifest. Test: `TEST/totals/TotalsRepositoryTest.kt`.

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.wellbeingsync.totals

import android.app.Application
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceChecks
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.device.OwnDevice
import com.msmobile.wellbeingsync.storage.testStore
import com.msmobile.wellbeingsync.usage.Session
import com.msmobile.wellbeingsync.util.DateTimeProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TotalsRepositoryTest {
    private val minute = 60_000L

    @Test
    fun `reload merges both devices for the local day`() = runBlocking {
        val now = Instant.parse("2026-12-24T01:00:00Z").toEpochMilli() // 22:00 in Sao Paulo
        val evening = now - 120 * minute
        val phone = Device("aa", "Phone", DeviceKind.PHONE, now)
        val tablet = Device("bb", "Tablet", DeviceKind.TABLET, now)
        val store = testStore()
        store.insert("bb", listOf(Session("youtube", evening, evening + 60 * minute)))
        store.insert("aa", listOf(Session("browser", evening + 40 * minute, evening + 90 * minute)))
        store.saveDevice(tablet, "device_bb.json", "x")

        val ownDevice = mock<OwnDevice> { onBlocking { current() } doReturn phone }
        val checks = mock<DeviceChecks> { on { hasUsageAccess() } doReturn true }
        val time = mock<DateTimeProvider> {
            on { nowDate() } doReturn Date(now)
            on { zoneId() } doReturn ZoneId.of("America/Sao_Paulo")
        }
        val repository = TotalsRepository(store, ownDevice, checks, IntervalMerger(), time)
        repository.reload()

        val summary = requireNotNull(repository.today.value)
        assertEquals(90 * minute, summary.combined)
        assertEquals(20 * minute, summary.overlap)
        assertEquals(listOf(50 * minute, 60 * minute), summary.devices.map { it.total })
        assertEquals(listOf(phone, tablet), summary.devices.map { it.device })
    }
}
```

- [ ] **Step 2: Check that it fails**

Run: `./gradlew testDebugUnitTest --tests '*TotalsRepositoryTest'`
Expected: FAIL, unresolved reference `TotalsRepository`

- [ ] **Step 3: Implement**

```kotlin
// totals/TodaySummary.kt
package com.msmobile.wellbeingsync.totals

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.sync.SyncStatus

/** Everything the widget needs. This device is always first in [devices]. */
data class TodaySummary(
    val combined: Long,
    val overlap: Long,
    val devices: List<DeviceTotal>,
    val dayStart: Long,
    val calculatedAt: Long,
    val hasUsageAccess: Boolean,
    val syncStatus: SyncStatus,
) {
    data class DeviceTotal(val device: Device, val total: Long)
}
```

```kotlin
// totals/TotalsRepository.kt
package com.msmobile.wellbeingsync.totals

import com.msmobile.wellbeingsync.device.DeviceChecks
import com.msmobile.wellbeingsync.device.OwnDevice
import com.msmobile.wellbeingsync.storage.SessionStore
import com.msmobile.wellbeingsync.util.DateTimeProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TotalsRepository @Inject constructor(
    private val store: SessionStore,
    private val ownDevice: OwnDevice,
    private val checks: DeviceChecks,
    private val merger: IntervalMerger,
    private val dateTimeProvider: DateTimeProvider,
) {
    private val _today = MutableStateFlow<TodaySummary?>(null)
    val today: StateFlow<TodaySummary?> = _today

    suspend fun reload() {
        val now = dateTimeProvider.nowDate().time
        val day = DayRange.local(now, dateTimeProvider.zoneId())
        val devices = listOf(ownDevice.current()) + store.devices()
        val totals = merger.totals(
            devices.associate { device -> device.id to store.sessions(device.id, day).map { it.interval } },
            day,
        )
        _today.value = TodaySummary(
            combined = totals.combined,
            overlap = totals.overlap,
            devices = devices.map { TodaySummary.DeviceTotal(it, totals.perDevice.getValue(it.id)) },
            dayStart = day.start,
            calculatedAt = now,
            hasUsageAccess = checks.hasUsageAccess(),
            syncStatus = store.state().syncStatus,
        )
    }
}
```

```kotlin
// refresh/WidgetUpdater.kt
package com.msmobile.wellbeingsync.refresh

fun interface WidgetUpdater {
    suspend fun update()
}
```

```kotlin
// refresh/Refresher.kt
package com.msmobile.wellbeingsync.refresh

import com.msmobile.wellbeingsync.device.OwnDevice
import com.msmobile.wellbeingsync.sync.SyncEngine
import com.msmobile.wellbeingsync.sync.SyncStatus
import com.msmobile.wellbeingsync.totals.TotalsRepository
import com.msmobile.wellbeingsync.usage.UsageCollector
import com.msmobile.wellbeingsync.util.DateTimeProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Collect, sync, redraw. The lock keeps the periodic job and a manual refresh from overlapping. */
@Singleton
class Refresher @Inject constructor(
    private val collector: UsageCollector,
    private val syncEngine: SyncEngine,
    private val ownDevice: OwnDevice,
    private val totals: TotalsRepository,
    private val widgetUpdater: WidgetUpdater,
    private val dateTimeProvider: DateTimeProvider,
) {
    private val lock = Mutex()

    suspend fun refresh(): SyncStatus = lock.withLock {
        try {
            val now = dateTimeProvider.nowDate().time
            collector.collect(ownDevice.id, now)
            redraw() // Local numbers appear without waiting for the network.
            syncEngine.sync(ownDevice.current(), now)
        } finally {
            redraw()
        }
    }

    private suspend fun redraw() {
        totals.reload()
        widgetUpdater.update()
    }
}
```

```kotlin
// refresh/RefreshWorker.kt
package com.msmobile.wellbeingsync.refresh

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.msmobile.wellbeingsync.sync.SyncStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val refresher: Refresher,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val status = refresher.refresh()
        val shouldRetry = status == SyncStatus.NETWORK_ERROR && runAttemptCount < MAX_RETRIES
        return if (shouldRetry) Result.retry() else Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
```

```kotlin
// refresh/RefreshScheduler.kt
package com.msmobile.wellbeingsync.refresh

import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class RefreshScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    fun schedulePeriodic() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "periodic-refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    fun refreshNow() {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>().apply {
            // Before Android 12, expedited work would need a notification.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
        }.build()
        // REPLACE, so a tap is not ignored while an earlier attempt waits to retry.
        WorkManager.getInstance(context).enqueueUniqueWork("refresh-now", ExistingWorkPolicy.REPLACE, request)
    }
}
```

Replace the application class:

```kotlin
package com.msmobile.wellbeingsync

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.msmobile.wellbeingsync.refresh.RefreshScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class WellbeingSyncApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scheduler: RefreshScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        scheduler.schedulePeriodic()
    }
}
```

Inside `<application>` in the manifest, turn off WorkManager's own start-up so it uses Hilt's factory:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data android:name="androidx.work.WorkManagerInitializer" android:value="androidx.startup" tools:node="remove" />
</provider>
```

Add a temporary binding to `ApplicationModule`; Task 10 replaces it:

```kotlin
@Provides
fun widgetUpdater(): WidgetUpdater = WidgetUpdater { }
```

- [ ] **Step 4: Run and commit**

Run: `./gradlew testDebugUnitTest assembleDebug`
Expected: `BUILD SUCCESSFUL`

```bash
git add -A && git commit -m "feat: calculate today's totals and refresh in the background"
```

---

### Task 10: Widget

**Files:** Create `SRC/widget/{WidgetUiState,WidgetUiStateMapper,TotalsWidget,TotalsWidgetContent,TotalsWidgetReceiver,RefreshAction,WidgetEntryPoint,GlanceWidgetUpdater}.kt`, `app/src/main/res/xml/totals_widget_info.xml`; modify `strings.xml`, the manifest, both `di` modules. Test: `TEST/widget/{WidgetUiStateMapperTest,TotalsWidgetContentTest}.kt`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// WidgetUiStateMapperTest.kt
package com.msmobile.wellbeingsync.widget

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.sync.SyncStatus
import com.msmobile.wellbeingsync.totals.TodaySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class WidgetUiStateMapperTest {
    private val dayStart = Instant.parse("2026-12-23T00:00:00Z").toEpochMilli()
    private val minute = 60_000L
    private val now = dayStart + 14 * 60 * minute + 25 * minute

    @Test
    fun `durations and times are formatted`() {
        val state = map(summary(tabletUpdatedAt = now - 15 * minute))
        assertEquals("3h 42m", state.combined)
        assertEquals("20m", state.overlap)
        assertEquals(WidgetUiState.DeviceRow("Phone", "2h 10m", "14:25", isStale = false), state.devices[0])
        assertEquals("14:10", state.devices[1].updatedAt)
        assertEquals(WidgetUiState.Notice.NONE, state.notice)
    }

    @Test
    fun `other device is stale after an hour`() {
        assertFalse(map(summary(tabletUpdatedAt = now - 60 * minute)).devices[1].isStale)
        assertTrue(map(summary(tabletUpdatedAt = now - 61 * minute)).devices[1].isStale)
    }

    @Test
    fun `other device without data today has no total`() {
        val row = map(summary(tabletUpdatedAt = dayStart - 1)).devices[1]
        assertEquals(null, row.total)
        assertTrue(row.isStale)
    }

    @Test
    fun `notices follow priority`() {
        val base = summary(tabletUpdatedAt = now)
        assertEquals(
            WidgetUiState.Notice.USAGE_ACCESS,
            map(base.copy(hasUsageAccess = false, syncStatus = SyncStatus.NEEDS_SIGN_IN)).notice,
        )
        assertEquals(WidgetUiState.Notice.SIGN_IN, map(base.copy(syncStatus = SyncStatus.NEEDS_SIGN_IN)).notice)
        assertEquals(WidgetUiState.Notice.SIGN_IN, map(base.copy(syncStatus = SyncStatus.NEVER)).notice)
        assertEquals(WidgetUiState.Notice.OTHER_DEVICE, map(base.copy(devices = base.devices.take(1))).notice)
    }

    @Test
    fun `no overlap hides the overlap line`() {
        assertEquals(null, map(summary(tabletUpdatedAt = now).copy(overlap = 0)).overlap)
    }

    private fun map(summary: TodaySummary) = WidgetUiStateMapper().map(summary, ZoneOffset.UTC)

    private fun summary(tabletUpdatedAt: Long) = TodaySummary(
        combined = 222 * minute,
        overlap = 20 * minute,
        devices = listOf(
            TodaySummary.DeviceTotal(Device("aa", "Phone", DeviceKind.PHONE, now), 130 * minute),
            TodaySummary.DeviceTotal(Device("bb", "Tablet", DeviceKind.TABLET, tabletUpdatedAt), 112 * minute),
        ),
        dayStart = dayStart,
        calculatedAt = now,
        hasUsageAccess = true,
        syncStatus = SyncStatus.OK,
    )
}
```

```kotlin
// TotalsWidgetContentTest.kt
package com.msmobile.wellbeingsync.widget

import android.app.Application
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TotalsWidgetContentTest {
    private val full = WidgetUiState(
        combined = "3h 42m",
        overlap = "20m",
        devices = listOf(
            WidgetUiState.DeviceRow("Phone", "2h 10m", "14:25", isStale = false),
            WidgetUiState.DeviceRow("Tablet", null, "09:00", isStale = true),
        ),
        notice = WidgetUiState.Notice.NONE,
    )

    @Test
    fun `large size shows totals, overlap and missing data`() =
        check(TotalsWidget.LARGE, full, shown = listOf("3h 42m", "20m overlap", "2h 10m", "No data today", "14:25"))

    @Test
    fun `small size shows only the combined total`() =
        check(TotalsWidget.SMALL, full, shown = listOf("3h 42m"), hidden = listOf("2h 10m"))

    @Test
    fun `usage access notice`() = check(
        TotalsWidget.LARGE, full.copy(notice = WidgetUiState.Notice.USAGE_ACCESS), shown = listOf("Allow usage access"),
    )

    @Test
    fun `sign-in notice`() = check(
        TotalsWidget.LARGE, full.copy(notice = WidgetUiState.Notice.SIGN_IN), shown = listOf("Sign in to Drive"),
    )

    @Test
    fun `other device notice`() = check(
        TotalsWidget.LARGE, full.copy(notice = WidgetUiState.Notice.OTHER_DEVICE), shown = listOf("Set up your other device"),
    )

    private fun check(size: DpSize, state: WidgetUiState, shown: List<String>, hidden: List<String> = emptyList()) =
        runGlanceAppWidgetUnitTest {
            setContext(RuntimeEnvironment.getApplication())
            setAppWidgetSize(size)
            provideComposable { TotalsWidgetContent(state) }
            shown.forEach { onNode(hasText(it)).assertExists() }
            hidden.forEach { onNode(hasText(it)).assertDoesNotExist() }
        }
}
```

- [ ] **Step 2: Check that they fail**

Run: `./gradlew testDebugUnitTest --tests '*widget*'`
Expected: FAIL, unresolved reference `WidgetUiState`

- [ ] **Step 3: Implement the state**

```kotlin
// WidgetUiState.kt
package com.msmobile.wellbeingsync.widget

data class WidgetUiState(
    val combined: String,
    /** Null when nothing overlapped. */
    val overlap: String?,
    val devices: List<DeviceRow>,
    val notice: Notice,
) {
    /** [total] is null when the device has sent nothing today. */
    data class DeviceRow(val name: String, val total: String?, val updatedAt: String, val isStale: Boolean)

    enum class Notice { NONE, USAGE_ACCESS, SIGN_IN, OTHER_DEVICE }
}
```

```kotlin
// WidgetUiStateMapper.kt
package com.msmobile.wellbeingsync.widget

import com.msmobile.wellbeingsync.sync.SyncStatus
import com.msmobile.wellbeingsync.totals.TodaySummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class WidgetUiStateMapper @Inject constructor() {
    fun map(summary: TodaySummary, zone: ZoneId) = WidgetUiState(
        combined = duration(summary.combined),
        overlap = summary.overlap.takeIf { it >= MINUTE }?.let(::duration),
        devices = summary.devices.map { (device, total) ->
            val hasDataToday = device.updatedAt >= summary.dayStart
            WidgetUiState.DeviceRow(
                name = device.name,
                total = if (hasDataToday) duration(total) else null,
                updatedAt = if (device.updatedAt == 0L) "–" else time(device.updatedAt, zone, hasDataToday),
                isStale = !hasDataToday || summary.calculatedAt - device.updatedAt > STALE_AFTER,
            )
        },
        notice = when {
            !summary.hasUsageAccess -> WidgetUiState.Notice.USAGE_ACCESS
            summary.syncStatus in NOT_SIGNED_IN -> WidgetUiState.Notice.SIGN_IN
            summary.devices.size < 2 -> WidgetUiState.Notice.OTHER_DEVICE
            else -> WidgetUiState.Notice.NONE
        },
    )

    private fun duration(millis: Long): String {
        val minutes = millis / MINUTE
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }

    private fun time(timestamp: Long, zone: ZoneId, isToday: Boolean): String =
        (if (isToday) TIME else DATE_TIME).format(Instant.ofEpochMilli(timestamp).atZone(zone))

    private companion object {
        const val MINUTE = 60_000L
        const val STALE_AFTER = 60 * MINUTE
        val NOT_SIGNED_IN = setOf(SyncStatus.NEVER, SyncStatus.NEEDS_SIGN_IN)
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")
    }
}
```

- [ ] **Step 4: Implement the widget**

Add to `strings.xml`:

```xml
<string name="widget_today">Today</string>
<string name="widget_refresh">Refresh</string>
<string name="widget_overlap">%1$s overlap</string>
<string name="widget_no_data">No data today</string>
<string name="widget_notice_usage_access">Allow usage access</string>
<string name="widget_notice_sign_in">Sign in to Drive</string>
<string name="widget_notice_other_device">Set up your other device</string>
<string name="widget_description">Screen time across your devices</string>
```

```kotlin
// TotalsWidgetContent.kt
package com.msmobile.wellbeingsync.widget

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.msmobile.wellbeingsync.MainActivity
import com.msmobile.wellbeingsync.R

@Composable
internal fun TotalsWidgetContent(state: WidgetUiState) {
    val isLarge = LocalSize.current.height >= TotalsWidget.LARGE.height
    Column(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .clickable(actionStartActivity<MainActivity>())
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLarge) Header()
        Text(
            text = state.combined,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold),
        )
        if (isLarge) Details(state)
    }
}

@Composable
private fun Header() {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        Label(string(R.string.widget_today), GlanceModifier.defaultWeight())
        Label(
            text = string(R.string.widget_refresh),
            modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>()).padding(horizontal = 8.dp, vertical = 4.dp),
            color = GlanceTheme.colors.primary,
        )
    }
}

@Composable
private fun Details(state: WidgetUiState) {
    state.overlap?.let { Label(string(R.string.widget_overlap, it)) }
    state.devices.forEach { device ->
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Label(device.name, GlanceModifier.defaultWeight())
            Label(device.total ?: string(R.string.widget_no_data), color = GlanceTheme.colors.onSurface)
            Spacer(GlanceModifier.width(8.dp))
            Label(
                text = device.updatedAt,
                color = if (device.isStale) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
            )
        }
    }
    noticeText(state.notice)?.let { Label(string(it), color = GlanceTheme.colors.error) }
}

@Composable
private fun Label(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    color: ColorProvider = GlanceTheme.colors.onSurfaceVariant,
) = Text(text = text, modifier = modifier, style = TextStyle(color = color, fontSize = 13.sp), maxLines = 1)

@Composable
private fun string(@StringRes id: Int, vararg arguments: Any): String = LocalContext.current.getString(id, *arguments)

@StringRes
private fun noticeText(notice: WidgetUiState.Notice): Int? = when (notice) {
    WidgetUiState.Notice.NONE -> null
    WidgetUiState.Notice.USAGE_ACCESS -> R.string.widget_notice_usage_access
    WidgetUiState.Notice.SIGN_IN -> R.string.widget_notice_sign_in
    WidgetUiState.Notice.OTHER_DEVICE -> R.string.widget_notice_other_device
}
```

```kotlin
// WidgetEntryPoint.kt
package com.msmobile.wellbeingsync.widget

import com.msmobile.wellbeingsync.refresh.RefreshScheduler
import com.msmobile.wellbeingsync.totals.TotalsRepository
import com.msmobile.wellbeingsync.util.DateTimeProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun totalsRepository(): TotalsRepository
    fun mapper(): WidgetUiStateMapper
    fun dateTimeProvider(): DateTimeProvider
    fun refreshScheduler(): RefreshScheduler
}
```

```kotlin
// TotalsWidget.kt
package com.msmobile.wellbeingsync.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import dagger.hilt.android.EntryPointAccessors

class TotalsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val totals = entryPoint.totalsRepository()
        totals.reload()
        provideContent {
            // Collected here because Glance can reuse a running session without calling provideGlance again.
            val summary by totals.today.collectAsState()
            GlanceTheme {
                summary?.let { TotalsWidgetContent(entryPoint.mapper().map(it, entryPoint.dateTimeProvider().zoneId())) }
            }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 40.dp)
        val LARGE = DpSize(220.dp, 140.dp)
    }
}
```

```kotlin
// TotalsWidgetReceiver.kt
package com.msmobile.wellbeingsync.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class TotalsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TotalsWidget()
}
```

```kotlin
// RefreshAction.kt
package com.msmobile.wellbeingsync.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.android.EntryPointAccessors

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).refreshScheduler().refreshNow()
    }
}
```

```kotlin
// GlanceWidgetUpdater.kt
package com.msmobile.wellbeingsync.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.msmobile.wellbeingsync.refresh.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class GlanceWidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) : WidgetUpdater {
    override suspend fun update() = TotalsWidget().updateAll(context)
}
```

Remove the temporary `widgetUpdater()` from `ApplicationModule` and add to `BindingsModule`:

```kotlin
@Binds
fun widgetUpdater(updater: GlanceWidgetUpdater): WidgetUpdater
```

`res/xml/totals_widget_info.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:description="@string/widget_description"
    android:initialLayout="@layout/glance_default_loading_layout"
    android:minWidth="220dp"
    android:minHeight="140dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="40dp"
    android:resizeMode="horizontal|vertical"
    android:targetCellWidth="4"
    android:targetCellHeight="2"
    android:widgetCategory="home_screen" />
```

Manifest, inside `<application>`:

```xml
<receiver android:name=".widget.TotalsWidgetReceiver" android:exported="true">
    <intent-filter>
        <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
    </intent-filter>
    <meta-data android:name="android.appwidget.provider" android:resource="@xml/totals_widget_info" />
</receiver>
```

- [ ] **Step 5: Run and commit**

Run: `./gradlew testDebugUnitTest assembleDebug`
Expected: `BUILD SUCCESSFUL`

```bash
git add -A && git commit -m "feat: add the combined screen time widget"
```

---

### Task 11: Setup and status screen

**Files:** Create `SRC/setup/{SetupViewModel,SetupScreen,SetupPreviewConfigProvider,SystemSettings}.kt`; modify `SRC/navigation/AppDestination.kt`, `SRC/Main.kt`, `strings.xml`; delete `SRC/home/`, `HomeViewModelTest`, `HomeScreenshotTest`, their reference images and the `home_*` strings. Tests: `TEST/setup/SetupViewModelTest.kt`, `app/src/screenshotTest/kotlin/com/msmobile/wellbeingsync/setup/SetupScreenshotTest.kt`.

- [ ] **Step 1: Write the failing test**

```kotlin
package com.msmobile.wellbeingsync.setup

import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceChecks
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.device.OwnDevice
import com.msmobile.wellbeingsync.drive.GoogleAuthorization
import com.msmobile.wellbeingsync.refresh.Refresher
import com.msmobile.wellbeingsync.storage.AppState
import com.msmobile.wellbeingsync.storage.SessionStore
import com.msmobile.wellbeingsync.sync.SyncEngine
import com.msmobile.wellbeingsync.sync.SyncStatus
import com.msmobile.wellbeingsync.util.MainDispatcherRule
import com.msmobile.wellbeingsync.util.MockReferenceHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking
import java.io.IOException

class SetupViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val tablet = Device("bb", "Tablet", DeviceKind.TABLET, 5)

    @Test
    fun `onEvent with Resumed shows checks and devices`() {
        val viewModel = createViewModel(hasUsageAccess = true, status = SyncStatus.OK)
        viewModel.onEvent(SetupViewModel.UiEvent.Resumed)
        val state = viewModel.uiState.value
        assertTrue(state.hasUsageAccess)
        assertTrue(state.isSignedIn)
        assertEquals(listOf(tablet), state.otherDevices)
        assertEquals("Phone", state.deviceName)
        assertFalse(state.isSyncing)
    }

    @Test
    fun `sign-in is pending until Drive has answered`() {
        listOf(SyncStatus.NEVER, SyncStatus.NEEDS_SIGN_IN).forEach { status ->
            val viewModel = createViewModel(status = status)
            viewModel.onEvent(SetupViewModel.UiEvent.Resumed)
            assertFalse(viewModel.uiState.value.isSignedIn)
        }
    }

    @Test
    fun `removing a device needs confirmation`() {
        val engineRef = MockReferenceHolder<SyncEngine>()
        val viewModel = createViewModel(engineRef = engineRef)
        viewModel.onEvent(SetupViewModel.UiEvent.RemoveClicked(tablet))
        assertEquals(tablet, viewModel.uiState.value.deviceToRemove)
        viewModel.onEvent(SetupViewModel.UiEvent.RemoveConfirmed)
        assertEquals(null, viewModel.uiState.value.deviceToRemove)
        verifyBlocking(requireNotNull(engineRef.value)) { removeDevice("bb") }
    }

    @Test
    fun `failed removal is reported`() {
        val viewModel = createViewModel(removalFails = true)
        viewModel.onEvent(SetupViewModel.UiEvent.RemoveClicked(tablet))
        viewModel.onEvent(SetupViewModel.UiEvent.RemoveConfirmed)
        assertEquals(SetupViewModel.UiEventState.ActionFailed, viewModel.uiState.value.eventState)
    }

    private fun createViewModel(
        hasUsageAccess: Boolean = false,
        status: SyncStatus = SyncStatus.NEVER,
        removalFails: Boolean = false,
        engineRef: MockReferenceHolder<SyncEngine>? = null,
    ): SetupViewModel {
        val checks = mock<DeviceChecks> { on { hasUsageAccess() } doReturn hasUsageAccess }
        val store = mock<SessionStore> {
            onBlocking { state() } doReturn AppState(syncStatus = status)
            onBlocking { devices() } doReturn listOf(tablet)
        }
        val ownDevice = mock<OwnDevice> {
            onBlocking { current() } doReturn Device("aa", "Phone", DeviceKind.PHONE, 1)
        }
        val engine = mock<SyncEngine> {
            onBlocking { removeDevice(any()) } doSuspendableAnswer { if (removalFails) throw IOException() }
        }
        engineRef?.value = engine
        val refresher = mock<Refresher> { onBlocking { refresh() } doReturn status }
        return SetupViewModel(checks, store, ownDevice, engine, refresher, mock<GoogleAuthorization>())
    }
}
```

- [ ] **Step 2: Check that it fails**

Run: `./gradlew testDebugUnitTest --tests '*SetupViewModelTest'`
Expected: FAIL, unresolved reference `SetupViewModel`

- [ ] **Step 3: Implement the ViewModel**

```kotlin
package com.msmobile.wellbeingsync.setup

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceChecks
import com.msmobile.wellbeingsync.device.OwnDevice
import com.msmobile.wellbeingsync.drive.DriveAuthException
import com.msmobile.wellbeingsync.drive.GoogleAuthorization
import com.msmobile.wellbeingsync.refresh.Refresher
import com.msmobile.wellbeingsync.storage.SessionStore
import com.msmobile.wellbeingsync.sync.SyncEngine
import com.msmobile.wellbeingsync.sync.SyncStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val checks: DeviceChecks,
    private val store: SessionStore,
    private val ownDevice: OwnDevice,
    private val syncEngine: SyncEngine,
    private val refresher: Refresher,
    private val authorization: GoogleAuthorization,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed, UiEvent.SyncClicked -> refresh()
            UiEvent.SignInClicked -> onSignInClicked()
            is UiEvent.SignInFinished -> onSignInFinished(event.data)
            is UiEvent.NameSaved -> onNameSaved(event.name)
            is UiEvent.AutostartConfirmed -> onAutostartConfirmed(event.confirmed)
            is UiEvent.RemoveClicked -> _uiState.update { it.copy(deviceToRemove = event.device) }
            UiEvent.RemoveCancelled -> _uiState.update { it.copy(deviceToRemove = null) }
            UiEvent.RemoveConfirmed -> onRemoveConfirmed()
            UiEvent.EventStateHandled -> _uiState.update { it.copy(eventState = UiEventState.Idle) }
        }
    }

    private fun refresh() {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            load()
            refresher.refresh()
            load()
            _uiState.update { it.copy(isSyncing = false) }
        }
    }

    private fun onSignInClicked() = launchAction {
        val consent = authorization.consentRequest()
        if (consent == null) refresh() else _uiState.update { it.copy(eventState = UiEventState.ShowConsent(consent)) }
    }

    private fun onSignInFinished(data: Intent?) {
        if (authorization.isGranted(data)) refresh() else _uiState.update { it.copy(eventState = UiEventState.ActionFailed) }
    }

    private fun onNameSaved(name: String) = launchAction {
        store.updateState { it.copy(deviceName = name.trim().ifEmpty { null }) }
        refresh()
    }

    private fun onAutostartConfirmed(confirmed: Boolean) = launchAction {
        store.updateState { it.copy(autostartConfirmed = confirmed) }
        load()
    }

    private fun onRemoveConfirmed() {
        val device = _uiState.value.deviceToRemove ?: return
        _uiState.update { it.copy(deviceToRemove = null) }
        launchAction {
            syncEngine.removeDevice(device.id)
            refresh()
        }
    }

    private fun launchAction(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                _uiState.update { it.copy(eventState = UiEventState.ActionFailed) }
            } catch (_: DriveAuthException) {
                _uiState.update { it.copy(eventState = UiEventState.ActionFailed) }
            }
        }
    }

    private suspend fun load() {
        val state = store.state()
        val own = ownDevice.current()
        val others = store.devices()
        _uiState.update {
            it.copy(
                hasUsageAccess = checks.hasUsageAccess(),
                isSignedIn = state.syncStatus != SyncStatus.NEVER && state.syncStatus != SyncStatus.NEEDS_SIGN_IN,
                isBatteryUnrestricted = checks.isBatteryUnrestricted(),
                showAutostart = checks.isXiaomi(),
                isAutostartConfirmed = state.autostartConfirmed,
                hasAutomaticTime = checks.hasAutomaticTime(),
                deviceName = own.name,
                otherDevices = others,
                syncStatus = state.syncStatus,
                lastSyncAt = state.lastSyncAt,
            )
        }
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object Resumed : UiEvent()
        data object SyncClicked : UiEvent()
        data object SignInClicked : UiEvent()
        data class SignInFinished(val data: Intent?) : UiEvent()
        data class NameSaved(val name: String) : UiEvent()
        data class AutostartConfirmed(val confirmed: Boolean) : UiEvent()
        data class RemoveClicked(val device: Device) : UiEvent()
        data object RemoveCancelled : UiEvent()
        data object RemoveConfirmed : UiEvent()
        data object EventStateHandled : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()
        data class ShowConsent(val intent: PendingIntent) : UiEventState()
        data object ActionFailed : UiEventState()
    }

    data class UiState(
        val hasUsageAccess: Boolean = false,
        val isSignedIn: Boolean = false,
        val isBatteryUnrestricted: Boolean = false,
        val showAutostart: Boolean = false,
        val isAutostartConfirmed: Boolean = false,
        val hasAutomaticTime: Boolean = false,
        val deviceName: String = "",
        val otherDevices: List<Device> = emptyList(),
        val syncStatus: SyncStatus = SyncStatus.NEVER,
        val lastSyncAt: Long? = null,
        val isSyncing: Boolean = false,
        val deviceToRemove: Device? = null,
        val eventState: UiEventState = UiEventState.Idle,
    )
}
```

- [ ] **Step 4: Implement the screen**

Add to `strings.xml`, and delete the `home_*` strings:

```xml
<string name="setup_title">Wellbeing Sync</string>
<string name="setup_open">Open</string>
<string name="setup_done">Done</string>
<string name="setup_usage_access">Allow usage access</string>
<string name="setup_sign_in">Sign in to Google Drive</string>
<string name="setup_sign_in_hint">Use the same account on both devices.</string>
<string name="setup_battery">Remove battery restrictions</string>
<string name="setup_autostart">Turn on autostart</string>
<string name="setup_autostart_hint">Tick this once you have turned it on.</string>
<string name="setup_time">Use automatic date and time</string>
<string name="setup_time_hint">A wrong clock distorts the overlap.</string>
<string name="setup_device_name">This device\'s name</string>
<string name="setup_save">Save</string>
<string name="setup_other_devices">Other devices</string>
<string name="setup_no_devices">None found yet. Set up the app on your other device with the same Google account.</string>
<string name="setup_last_update">Updated %1$s</string>
<string name="setup_sync_now">Sync now</string>
<string name="setup_syncing">Syncing…</string>
<string name="setup_remove">Remove</string>
<string name="setup_cancel">Cancel</string>
<string name="setup_remove_title">Remove %1$s?</string>
<string name="setup_remove_text">Its usage history is permanently deleted from Google Drive and this device. It comes back if that device syncs again.</string>
<string name="setup_failed">That didn\'t work. Check your connection and Drive sign-in, then try again.</string>
<string name="status_never">Not synced yet</string>
<string name="status_ok">Synced</string>
<string name="status_sign_in">Drive sign-in needed</string>
<string name="status_full">Google Drive is full</string>
<string name="status_network">Could not reach Google Drive. It will retry.</string>
<string name="status_unreadable">A file from another device could not be read</string>
<string name="status_update">Update the app on this device</string>
```

```kotlin
// SystemSettings.kt
package com.msmobile.wellbeingsync.setup

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Opens system screens, falling back to this app's details page when a brand lacks one. */
internal class SystemSettings(private val context: Context) {
    private val packageUri = Uri.fromParts("package", context.packageName, null)

    fun usageAccess() = open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

    @SuppressLint("BatteryLife") // Installed directly, not through the Play Store.
    fun battery() = open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri))

    fun autostart() = open(
        Intent().setComponent(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
        ),
    )

    fun dateTime() = open(Intent(Settings.ACTION_DATE_SETTINGS))

    private fun open(intent: Intent) = try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openDetails()
    } catch (_: SecurityException) {
        openDetails()
    }

    private fun openDetails() =
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
}
```

```kotlin
// SetupScreen.kt
package com.msmobile.wellbeingsync.setup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.wellbeingsync.R
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.setup.SetupViewModel.UiEvent
import com.msmobile.wellbeingsync.setup.SetupViewModel.UiEventState
import com.msmobile.wellbeingsync.setup.SetupViewModel.UiState
import com.msmobile.wellbeingsync.sync.SyncStatus
import com.msmobile.wellbeingsync.ui.theme.PreviewPhoneTall
import com.msmobile.wellbeingsync.ui.theme.WellbeingSyncTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SetupScreen(viewModel: SetupViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = remember(context) { SystemSettings(context) }
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.setup_failed)
    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onEvent(UiEvent.SignInFinished(it.data))
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UiEvent.Resumed)
        onPauseOrDispose { }
    }
    LaunchedEffect(uiState.eventState) {
        when (val eventState = uiState.eventState) {
            UiEventState.Idle -> Unit
            is UiEventState.ShowConsent -> {
                viewModel.onEvent(UiEvent.EventStateHandled)
                consentLauncher.launch(IntentSenderRequest.Builder(eventState.intent.intentSender).build())
            }
            UiEventState.ActionFailed -> {
                snackbar.showSnackbar(failedText)
                viewModel.onEvent(UiEvent.EventStateHandled)
            }
        }
    }
    SetupScreenContent(uiState, snackbar, settings, viewModel::onEvent)
}

@Composable
private fun SetupScreenContent(
    uiState: UiState,
    snackbar: SnackbarHostState,
    settings: SystemSettings,
    onEvent: (UiEvent) -> Unit,
) {
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
            Checklist(uiState, settings, onEvent)
            DeviceName(uiState.deviceName, onSave = { onEvent(UiEvent.NameSaved(it)) })
            OtherDevices(uiState.otherDevices, onRemove = { onEvent(UiEvent.RemoveClicked(it)) })
            SyncSection(uiState, onSync = { onEvent(UiEvent.SyncClicked) })
        }
    }
    uiState.deviceToRemove?.let { RemoveDialog(it, onEvent) }
}

@Composable
private fun Checklist(uiState: UiState, settings: SystemSettings, onEvent: (UiEvent) -> Unit) {
    ChecklistItem(R.string.setup_usage_access, null, uiState.hasUsageAccess, settings::usageAccess)
    ChecklistItem(R.string.setup_sign_in, R.string.setup_sign_in_hint, uiState.isSignedIn) {
        onEvent(UiEvent.SignInClicked)
    }
    ChecklistItem(R.string.setup_battery, null, uiState.isBatteryUnrestricted, settings::battery)
    if (uiState.showAutostart) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = uiState.isAutostartConfirmed,
                onCheckedChange = { onEvent(UiEvent.AutostartConfirmed(it)) },
            )
            ItemText(R.string.setup_autostart, R.string.setup_autostart_hint, Modifier.weight(1f))
            TextButton(onClick = settings::autostart) { Text(stringResource(R.string.setup_open)) }
        }
    }
    ChecklistItem(R.string.setup_time, R.string.setup_time_hint, uiState.hasAutomaticTime, settings::dateTime)
}

@Composable
private fun ChecklistItem(@StringRes title: Int, @StringRes hint: Int?, isDone: Boolean, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ItemText(title, hint, Modifier.weight(1f))
        if (isDone) {
            Text(stringResource(R.string.setup_done), color = MaterialTheme.colorScheme.primary)
        } else {
            TextButton(onClick = onOpen) { Text(stringResource(R.string.setup_open)) }
        }
    }
}

@Composable
private fun ItemText(@StringRes title: Int, @StringRes hint: Int?, modifier: Modifier) {
    Column(modifier) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        hint?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun DeviceName(savedName: String, onSave: (String) -> Unit) {
    var name by remember(savedName) { mutableStateOf(savedName) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(MAX_NAME_LENGTH) },
            label = { Text(stringResource(R.string.setup_device_name)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { onSave(name) }, enabled = name != savedName) { Text(stringResource(R.string.setup_save)) }
    }
}

@Composable
private fun OtherDevices(devices: List<Device>, onRemove: (Device) -> Unit) {
    Text(stringResource(R.string.setup_other_devices), style = MaterialTheme.typography.titleMedium)
    if (devices.isEmpty()) Text(stringResource(R.string.setup_no_devices))
    devices.forEach { device ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(device.name)
                Text(
                    stringResource(R.string.setup_last_update, formatTime(device.updatedAt)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = { onRemove(device) }) { Text(stringResource(R.string.setup_remove)) }
        }
    }
}

@Composable
private fun SyncSection(uiState: UiState, onSync: () -> Unit) {
    Column {
        Text(stringResource(statusText(uiState.syncStatus)))
        uiState.lastSyncAt?.let {
            Text(stringResource(R.string.setup_last_update, formatTime(it)), style = MaterialTheme.typography.bodySmall)
        }
    }
    Button(onClick = onSync, enabled = !uiState.isSyncing, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (uiState.isSyncing) R.string.setup_syncing else R.string.setup_sync_now))
    }
}

@Composable
private fun RemoveDialog(device: Device, onEvent: (UiEvent) -> Unit) = AlertDialog(
    onDismissRequest = { onEvent(UiEvent.RemoveCancelled) },
    title = { Text(stringResource(R.string.setup_remove_title, device.name)) },
    text = { Text(stringResource(R.string.setup_remove_text)) },
    confirmButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveConfirmed) }) { Text(stringResource(R.string.setup_remove)) }
    },
    dismissButton = {
        TextButton(onClick = { onEvent(UiEvent.RemoveCancelled) }) { Text(stringResource(R.string.setup_cancel)) }
    },
)

@StringRes
private fun statusText(status: SyncStatus): Int = when (status) {
    SyncStatus.NEVER -> R.string.status_never
    SyncStatus.OK -> R.string.status_ok
    SyncStatus.NEEDS_SIGN_IN -> R.string.status_sign_in
    SyncStatus.DRIVE_FULL -> R.string.status_full
    SyncStatus.NETWORK_ERROR -> R.string.status_network
    SyncStatus.UNREADABLE_FILE -> R.string.status_unreadable
    SyncStatus.UPDATE_REQUIRED -> R.string.status_update
}

private fun formatTime(timestamp: Long): String =
    DateTimeFormatter.ofPattern("dd/MM HH:mm").format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))

private const val MAX_NAME_LENGTH = 20

@PreviewPhoneTall
@Composable
internal fun SetupScreenPreview(@PreviewParameter(SetupPreviewConfigProvider::class) config: SetupPreviewConfig) {
    WellbeingSyncTheme(dynamicColor = false) {
        SetupScreenContent(config.uiState, remember { SnackbarHostState() }, SystemSettings(LocalContext.current)) {}
    }
}
```

```kotlin
// SetupPreviewConfigProvider.kt
package com.msmobile.wellbeingsync.setup

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.wellbeingsync.device.Device
import com.msmobile.wellbeingsync.device.DeviceKind
import com.msmobile.wellbeingsync.sync.SyncStatus

private val previewTablet = Device("bb", "Tablet", DeviceKind.TABLET, 1_798_066_800_000)

/** Shared base state. Never edit it to show a new case; add a variant with `.copy(...)` at the end. */
internal val previewSetupUiState = SetupViewModel.UiState(showAutostart = true, deviceName = "Phone")

internal class SetupPreviewConfigProvider : PreviewParameterProvider<SetupPreviewConfig> {
    private val ready = previewSetupUiState.copy(
        hasUsageAccess = true,
        isSignedIn = true,
        isBatteryUnrestricted = true,
        isAutostartConfirmed = true,
        hasAutomaticTime = true,
        otherDevices = listOf(previewTablet),
        syncStatus = SyncStatus.OK,
        lastSyncAt = 1_798_066_800_000,
    )

    override val values = sequenceOf(
        SetupPreviewConfig("First run", previewSetupUiState),
        SetupPreviewConfig("Ready", ready),
        SetupPreviewConfig("Syncing", ready.copy(isSyncing = true)),
        SetupPreviewConfig("Drive full", ready.copy(syncStatus = SyncStatus.DRIVE_FULL)),
        SetupPreviewConfig("Remove device", ready.copy(deviceToRemove = previewTablet)),
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the setup screen. */
internal data class SetupPreviewConfig(val configName: String, val uiState: SetupViewModel.UiState)
```

In `AppDestination`, replace `Home` with `Setup`. In `Main.kt`, use `rememberNavBackStack(AppDestination.Setup)` and `entry<AppDestination.Setup> { SetupScreen() }`. Update `AGENTS.md` so its reference implementation is `setup/`.

- [ ] **Step 5: Add the screenshot test**

```kotlin
package com.msmobile.wellbeingsync.setup

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import com.msmobile.wellbeingsync.ui.theme.PreviewPhoneTall

class SetupScreenshotTest {
    @PreviewTest
    @PreviewPhoneTall
    @Composable
    internal fun SetupScreenPreviewTest(
        @PreviewParameter(SetupPreviewConfigProvider::class) config: SetupPreviewConfig,
    ) {
        SetupScreenPreview(config)
    }
}
```

`formatTime` uses the machine's time zone, so pin it for repeatable images. In `app/build.gradle.kts`:

```kotlin
tasks.withType<Test>().configureEach { systemProperty("user.timezone", "UTC") }
```

- [ ] **Step 6: Run, look at the images, commit**

Run: `./gradlew updateDebugScreenshotTest validateDebugScreenshotTest test assembleDebug`
Expected: `BUILD SUCCESSFUL`. Open each new reference image and check for cut-off text.

```bash
git add -A && git commit -m "feat: add the setup and status screen"
```

---

### Task 12: Check on the real devices

**Files:** Create `docs/device-checks.md` with the measured results.

- [ ] **Step 1: Check the tablet's event log**

With the tablet connected through adb, run (`<tablet>` comes from `adb devices`):

```bash
adb -s <tablet> shell getprop ro.build.version.sdk
adb -s <tablet> shell dumpsys usagestats | grep -oE 'type=(ACTIVITY_[A-Z]+|SCREEN_NON_INTERACTIVE|KEYGUARD_SHOWN)' | sort | uniq -c
```

Expected: SDK 29 or higher, and a count above zero for `ACTIVITY_RESUMED`, `ACTIVITY_PAUSED` and `SCREEN_NON_INTERACTIVE`. Do this as early as the tablet is available.

- [ ] **Step 2: Install and set up both devices**

Build the release APK as in Task 6 and install it with `adb -s <device> install -r`. The user completes the checklist on each device with the same Google account and adds the widget. Check small and large sizes, light and dark.

- [ ] **Step 3: Overlap**

Note both totals. Start the tablet, start the phone 5 minutes later, and use each for 10 minutes. Refresh the tablet, then the phone.
Expected on the phone: the combined total rises by 15 minutes and overlap by 5, each within 1 minute.

- [ ] **Step 4: Compare with Digital Wellbeing**

At the end of a full day, compare each device's total.
Expected: within 5% or 10 minutes, whichever is larger. For a bigger gap, compare app by app to find the cause before changing code. Known differences are picture-in-picture and the launcher.

- [ ] **Step 5: Offline catch-up**

Keep one device in airplane mode for a day, then reconnect.
Expected: its missing usage appears on the other device after both sync.

- [ ] **Step 6: Overnight background sync**

Leave both devices overnight without opening the app.
Expected in the morning: each widget's times moved forward during the night. If one stopped, check its autostart and battery settings, then the job state with `adb shell dumpsys jobscheduler | grep -A 20 com.msmobile.wellbeingsync`.

- [ ] **Step 7: Reinstall**

First confirm with the user, since this erases the app's local data. Uninstall from one device, install again, and complete setup.
Expected: the same device appears, not a second one, and today's total matches the earlier value. A temporary drop before the first sync is normal.

- [ ] **Step 8: Record and commit**

Write each expected and measured result in `docs/device-checks.md`, including failures.

```bash
git add docs/device-checks.md && git commit -m "docs: record device checks"
```

---

## Spec coverage

| Spec section | Task |
|---|---|
| 2 Merge rule, local day | 2, 9 |
| 3 Architecture | 1, file map |
| 4 Collecting usage | 3, 5 |
| 5 Drive storage | 6, 7 |
| 6 Sync, triggers, duplicates, schema | 8, 9, 10, 11 |
| 7 Widget | 10 |
| 8 Setup and status | 11 |
| 9 Errors | 6, 8, 9, 11 |
| 10 Google Cloud | 6 |
| 11 Tests and acceptance | 2–11, 12 |
