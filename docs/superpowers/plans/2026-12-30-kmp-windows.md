# KMP and Windows Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** UsageSync also runs on Windows, records which app is in use from Windows events, and adds that time to the same total as the Android devices.

**Architecture:** The KMP module `:shared` is the app: all logic, every screen and the widget. `:app` (Android) and `:desktop` (Windows) only start it and implement a few small interfaces that report what the system says or ask the system to do something. On Windows, foreground, lock and display changes go to an event log, and `UsageEventSource` reads that log, so collecting, merging and syncing are the same code as on Android.

**Tech Stack:** Kotlin Multiplatform (Android + JVM), Room 2.8.5 with the bundled SQLite driver, Dagger (Hilt on Android), JNA, Compose Multiplatform 1.13.0, Glance (Android home screen only), OkHttp, jpackage (MSI).

**Order:** one pull request per task, stacked with `gh stack` (see "Stacked pull requests"). The Android app keeps working after each one. Windows records usage from Task 6 and syncs from Task 7.

| Task | Result |
|---|---|
| 1 | Proof that Windows can see the phone's files on Drive |
| 2 | Android release that understands Windows devices |
| 3 | Platform code behind interfaces |
| 4 | `:shared` module with all logic |
| 5 | Shared screens and widget |
| 6 | Windows app that records usage |
| 7 | Google sign-in and sync on Windows |
| 8 | Installer, CI and docs |

---

## Rules

1. **Logic exists once, as plain Kotlin in `:shared`.** If a platform class decides, calculates, formats, retries or keeps state that another platform would need too, that part moves to `:shared`.
2. **A screen exists once, as an adaptive component.** It adapts to the space it gets and to its `UiState`. It never asks which platform it runs on, and no platform has its own copy.
3. **A platform class only delegates.** It turns one system API into one shared interface.

What is left per platform:

| Shared interface | Android (`:app`) | Windows (`:desktop`) |
|---|---|---|
| `UsageEventSource` | `UsageStatsManager` | shared recorder, fed by `UsageMonitor` |
| `UsageMonitor` | not needed, Android records by itself | `SetWinEventHook`, lock and display messages, last input, display kept on |
| `AppCatalog` | `PackageManager` | shared catalog of the programs seen |
| `DeviceIdentity` | `ANDROID_ID`, model, screen size | `MachineGuid`, computer name |
| `DeviceChecks` | permissions and settings | nothing to set up |
| `Platform` | settings screens, pin widget, toast, consent | show widget, notification |
| `DriveSignIn`, `AccessTokenProvider` | Google Identity | shared browser sign-in |
| `TokenVault` | not needed, Google keeps the token | DPAPI |
| `RefreshScheduler` | WorkManager | shared loop |
| `WidgetKit` | Glance | shared Compose kit |
| `WidgetUpdater` | tells Glance to redraw | nothing, the widget is live |
| Entry point | activity, receiver, Hilt | tray, windows, Dagger component |

`expect`/`actual` is used twice: for the back button, and for the database constructor that Room generates.

## Facts checked while planning

Tested in a throwaway project with this repo's versions at the time (Kotlin 2.5.0, AGP 9.5.3, Gradle 9.9.3), against `5b2f5b6`. Where code here and newer code on `master` differ, `master` wins:

- **Module setup.** An intermediate source set `jvmShared` between `commonMain` and both targets can use `java.time`, `javax.inject`, OkHttp and Dagger. So `java.time` stays and Hilt stays; no Koin. The Android target needs `withJava()`, or the Java files Dagger generates are not compiled.
- **Room.** `useWriterConnection { it.immediateTransaction { } }` rolls back correctly on Windows with the bundled driver and on Android with no driver set (Robolectric). A second database can live in `jvmMain`.
- **Dagger.** Hilt and a plain Dagger component both build ViewModels that live in `:shared`, including assisted ones, if `dagger-compiler` also runs on `:shared`. A Hilt module can include a plain Dagger module from `:shared`.
- **Shared widget.** The code in Task 5 drew the same `TotalsWidgetContent` through Glance, in Android previews and in a frameless window on Windows. All 10 tests of `TotalsWidgetContentTest` passed through Glance. Of its 8 reference images, 2 were identical and 6 differed only at the edges of the bar (at most 171 pixels). **Not tested:** a real launcher, and dragging the widget on Windows.
- **Screenshot tests** in `:app` can render composables and strings from `:shared`.
- **Compose resources print `%%` as `%%`.** `settings_percent` must become `%1$d%`.
- **Windows events.** The recorder in Task 6 passed its 13 tests from `:shared` and recorded the real window in use. Windows reported the time of the last input, and a display kept on by another program through either API (`SetThreadExecutionState`, `PowerSetRequest`). Registering for lock events succeeded and the display state arrived. **Not tested:** an actual lock, display off, sleep or video player (Task 6, Step 9).
- **Google sign-in.** The code in Task 7 passed its 5 tests against a fake server, not against Google.

Code marked **(prototyped)** compiled in that project. Everything else in this plan has not been compiled.

From the docs:

- Google's docs **don't say** whether two OAuth clients of one Cloud project share `appDataFolder`. **They do:** on 2027-01-01, Task 1's script signed in with the Desktop client and listed the 2 device files and 35 usage files that the Android app wrote.
- Installed apps sign in through the browser with a `127.0.0.1` redirect and PKCE ([docs](https://developers.google.com/identity/protocols/oauth2/native-app)).
- `SetWinEventHook` needs a message loop on the thread that calls it ([docs](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-setwineventhook)).
- An Android application module can't be a KMP module, which is why `:shared` is separate ([docs](https://developer.android.com/kotlin/multiplatform/plugin)).

## Decisions

1. **Usage on Windows** means the display is on and the session is unlocked, the same rule as on Android, and that somebody is there: counting stops 5 minutes after the last mouse, keyboard or touch input, and goes on with the next one. Those 5 minutes count. Watching a video counts without input, because the player keeps the display on. Any other program that keeps the display on also counts. The limit is fixed, with no setting.
2. **App ids** on Windows are file names in lower case (`chrome.exe`). Chrome on the phone and on the PC stay two entries in the app list.
3. **Only names are stored**: file name, path (local only) and program description. Never window titles.
4. **No iOS and no web**, so shared code may use JVM libraries.
5. **Room stays on 2.8.5.** Room 3 is a separate change.
6. **The widget on Windows is a small frameless window** on the desktop, not an entry in Windows' own widgets board, which can't show Compose. The desktop owns it, so "Show desktop" doesn't hide it.

## Stacked pull requests

Each task is a branch on top of the previous task's branch, so work goes on while earlier pull requests are in review.

| Branch, bottom to top | Contents |
|---|---|
| `feature/windows-plan` | This plan |
| `feature/computer-device-kind` | Task 2 |
| `feature/platform-interfaces` | Task 3 |
| `feature/shared-module` | Task 4 |
| `feature/shared-screens` | Task 5 |
| `feature/windows-app` | Task 6 |
| `feature/windows-sync` | Task 7 |
| `feature/windows-installer` | Task 8 |

- Start a task with `gh stack add <branch>` at the top of the stack, and publish with `gh stack submit --auto`. Then fill in the pull request template.
- Fix a problem on the branch that introduced it, then run `gh stack rebase` and `gh stack push`, so that later branches get the fix.
- After a merge or a change on `master`, run `gh stack sync`.
- Merge from the bottom up, squashed. CI runs on every pull request in the stack.
- Task 1 has no code. **Don't merge `feature/windows-sync` before Task 1 has passed**, and don't connect a computer to Drive before Task 2 is released and installed on every Android device.

## Conventions

- `PKG` = `com/msmobile/usagesync`. `APP` = `app/src/main/java/PKG`, `DESK` = `desktop/src/main/kotlin/PKG`.
- `SHARED` = `shared/src/jvmShared/kotlin/PKG`, used by both platforms. `SHARED_PC` = `shared/src/jvmMain/kotlin/PKG`, logic only a computer needs. It has no Windows API, and the APK doesn't contain it.
- Git Bash from the project root, with `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
- Move files with `git mv` and keep their packages, so imports don't change and history is kept.
- Every commit message ends with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

---

### Task 1: Prove that Windows sees the phone's Drive files

If this fails, stop: syncing needs another design (for example a visible Drive folder, which needs a broader scope).

- [x] **Step 1 (owner): Create the OAuth client.** In the Google Cloud project the Android app already uses, create an OAuth client of type **Desktop app**. Keep its ID and secret out of the repo.

- [x] **Step 2: Save this throwaway script outside the repo as `check-drive.ps1`**

```powershell
param([Parameter(Mandatory)] [string] $ClientId, [Parameter(Mandatory)] [string] $ClientSecret)
$port = Get-Random -Minimum 49152 -Maximum 65535
$redirect = "http://localhost:$port/"
$listener = New-Object System.Net.HttpListener
$listener.Prefixes.Add($redirect)
$listener.Start()
$scope = [uri]::EscapeDataString('https://www.googleapis.com/auth/drive.appdata')
$target = [uri]::EscapeDataString($redirect)
Start-Process "https://accounts.google.com/o/oauth2/v2/auth?client_id=$ClientId&redirect_uri=$target&response_type=code&scope=$scope"
$context = $listener.GetContext()
$code = $context.Request.QueryString['code']
$context.Response.Close()
$listener.Stop()
$token = Invoke-RestMethod -Method Post -Uri 'https://oauth2.googleapis.com/token' -Body @{
    client_id = $ClientId; client_secret = $ClientSecret; code = $code
    redirect_uri = $redirect; grant_type = 'authorization_code'
}
$files = Invoke-RestMethod -Headers @{ Authorization = "Bearer $($token.access_token)" } `
    -Uri 'https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&pageSize=1000&fields=files(name)'
$files.files.name | Group-Object { ($_ -split '_')[0] } | Select-Object Name, Count
```

- [x] **Step 3 (owner): Run it and sign in with the account the phone uses**

Expected: a `device` row with one file per Android device, and a `usage` row. An empty result means the folder is not shared.

- [x] **Step 4: Write the result under "Facts checked while planning" and delete the script.**

---

### Task 2: Teach Android about computers

Released versions can't read a device file with an unknown kind: the device would not appear, and the sync status would say that a file couldn't be read. **Release this and update every Android device before Windows syncs for the first time.** From then on, an unknown kind becomes `OTHER`, so this can't happen again.

**Files:** modify `APP/device/DeviceKind.kt`, `APP/sync/DeviceFile.kt`, `APP/sync/SyncCodec.kt`, `APP/home/HomeScreen.kt`, `APP/home/HomePreviewConfigProvider.kt`; test `SyncCodecTest.kt`.

- [ ] **Step 1: Write the failing tests** in `SyncCodecTest`:

```kotlin
@Test
fun `computer round trips`() {
    val device = Device("ab12", "My PC", DeviceKind.COMPUTER, 42)
    assertEquals(device, codec.decodeDevice(codec.encodeDevice(device)))
}

@Test
fun `a kind from a newer version becomes other`() {
    val text = """{"schema":1,"deviceId":"ab12","name":"My watch","kind":"WATCH","updatedAt":42}"""
    assertEquals(Device("ab12", "My watch", DeviceKind.OTHER, 42), codec.decodeDevice(text))
}
```

- [ ] **Step 2: Implement.** `enum class DeviceKind { PHONE, TABLET, COMPUTER, OTHER }`, `val kind: DeviceKind = DeviceKind.OTHER` in `DeviceFile`, and `coerceInputValues = true` in the codec's `Json`. In `HomeScreen`, the icon comes from a `when` over the kind: `Smartphone`, `TabletAndroid`, `Computer` and `Devices`.
- [ ] **Step 3: Cover the icon** with one variant at the end of `HomePreviewConfigProvider`, and add its two references.
- [ ] **Step 4: Run `./gradlew test validateDebugScreenshotTest`.** Expected: PASS, and no existing reference changed.
- [ ] **Step 5: Commit** `Support computers as devices` and open the PR. After merging: release, and install it on every Android device.

---

### Task 3: Put platform code behind interfaces

No behavior changes. Everything stays in `:app`. The interfaces keep today's names, so most tests stay as they are.

**Files**

| Interface or shared class | Android implementation |
|---|---|
| `apps/AppCatalog.kt` | `apps/SystemAppCatalog.kt` (today's `AppCatalog`) |
| `device/DeviceChecks.kt` | `device/SystemDeviceChecks.kt` (today's `DeviceChecks`) |
| `device/DeviceIdentity.kt` (new) | `device/SystemDeviceIdentity.kt` (from `OwnDevice`) |
| `refresh/RefreshScheduler.kt` | `refresh/WorkRefreshScheduler.kt` (today's `RefreshScheduler`) |
| `util/Logger.kt` (new) | `util/SystemLogger.kt` |

- [ ] **Step 1: Write the interfaces.** One file each:

```kotlin
/** Names and icons of the apps installed on this device; null for any other app. */
interface AppCatalog {
    fun name(app: String): String?
    fun icon(app: String): ImageBitmap?
}

/** Whether the settings this app depends on are in place. */
interface DeviceChecks {
    fun hasUsageAccess(): Boolean
    fun isBatteryUnrestricted(): Boolean
    fun hasAutomaticTime(): Boolean
    fun isXiaomi(): Boolean
}

/** What the platform knows about this device. [rawId] survives a reinstall and never leaves the device. */
interface DeviceIdentity {
    val rawId: String
    val defaultName: String
    val kind: DeviceKind
}

interface RefreshScheduler {
    fun refreshNow()
}

fun interface Logger {
    fun log(message: String, cause: Throwable?)
}
```

- [ ] **Step 2: Rename the Android classes as in the table and make them implement the interfaces.** Their bodies don't change; add `override`. `WorkRefreshScheduler` keeps `schedulePeriodic()`, and `UsageSyncApp` injects that class. New ones:

```kotlin
class SystemDeviceIdentity @Inject constructor(@ApplicationContext private val context: Context) : DeviceIdentity {
    /** Stays the same after reinstalling with the same signing key. */
    @SuppressLint("HardwareIds")
    override val rawId: String = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)

    override val defaultName: String = Build.MODEL

    override val kind: DeviceKind
        get() {
            val isTablet = context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
            return if (isTablet) DeviceKind.TABLET else DeviceKind.PHONE
        }

    private companion object {
        const val TABLET_MIN_WIDTH_DP = 600
    }
}

class SystemLogger @Inject constructor() : Logger {
    override fun log(message: String, cause: Throwable?) {
        Log.w("UsageSync", message, cause)
    }
}
```

`OwnDevice` no longer needs Android. The ID stays what it is today, or the phone would appear as a new device:

```kotlin
@Singleton
class OwnDevice @Inject constructor(private val identity: DeviceIdentity, private val store: SessionStore) {
    /** Hash of what the platform uses to recognize this device. */
    val id: String = MessageDigest.getInstance("SHA-256")
        .digest(identity.rawId.encodeToByteArray())
        .take(8)
        .joinToString("") { "%02x".format(it) }

    suspend fun current(): Device {
        val state = store.state()
        return Device(id, state.deviceName ?: identity.defaultName, identity.kind, state.collectedAt ?: 0L)
    }
}
```

- [ ] **Step 3: Bind them** in `BindingsModule`:

```kotlin
@Binds fun appCatalog(catalog: SystemAppCatalog): AppCatalog
@Binds fun deviceChecks(checks: SystemDeviceChecks): DeviceChecks
@Binds fun deviceIdentity(identity: SystemDeviceIdentity): DeviceIdentity
@Binds fun refreshScheduler(scheduler: WorkRefreshScheduler): RefreshScheduler
@Binds fun logger(logger: SystemLogger): Logger
```

- [ ] **Step 4: Replace `android.util.Log`.** Add `private val logger: Logger` as the last constructor parameter of `SyncEngine` and `RestDriveClient`, call `logger.log("Sync failed", e)` and `logger.log("${call.request().method} $path took $millis ms", null)`, and pass it in `ApplicationModule.driveClient`. Tests pass `Logger { _, _ -> }`.

- [ ] **Step 5: Make reading events suspend**, because Windows reads them from a database. In `UsageEventSource`, `SystemUsageEventSource`, `UsageCollector.eventsWithLockState` and the test's `FakeSource`, `fun events` becomes `suspend fun events` (and `eventsWithLockState` becomes `suspend`). `SystemUsageEventSourceTest` calls it inside `runBlocking`.

- [ ] **Step 6: Add the heartbeat event, test first.** In `SessionBuilderTest`:

```kotlin
@Test
fun `after a crash the session ends at the last heartbeat`() = assertSessions(
    listOf(Session("a", 10, 60)),
    event(10, RESUMED, "a"), event(60, HEARTBEAT), event(500, STARTUP),
)
```

It fails to compile until `UsageEventType` has the new value:

```kotlin
    STARTUP,

    /** Written while an app stays open, so that a crash loses at most the time since the last one. */
    HEARTBEAT,
```

and `SessionBuilder.accept` handles it. `previousTimestamp`, set after the `when`, does the work:

```kotlin
UsageEventType.HEARTBEAT -> Unit
```

- [ ] **Step 7: Take the refresh rules out of WorkManager.** `APP/refresh/RefreshPolicy.kt`, test first in `RefreshPolicyTest`:

```kotlin
@Test
fun `only a network error is tried again, three times`() {
    assertEquals(listOf(true, true, true, false), (0..3).map { RefreshPolicy.shouldRetry(SyncStatus.NETWORK_ERROR, it) })
    assertFalse(RefreshPolicy.shouldRetry(SyncStatus.DRIVE_FULL, 0))
}
```

```kotlin
/** When to refresh, whatever does the scheduling. */
object RefreshPolicy {
    val PERIOD = 15.minutes
    private const val MAX_RETRIES = 3

    /** [attempt] starts at 0. */
    fun shouldRetry(status: SyncStatus, attempt: Int): Boolean = status == SyncStatus.NETWORK_ERROR && attempt < MAX_RETRIES
}
```

`RefreshWorker` returns `Result.retry()` when `RefreshPolicy.shouldRetry(refresher.refresh(), runAttemptCount)`, and `WorkRefreshScheduler` uses `RefreshPolicy.PERIOD.toJavaDuration()`. WorkManager's own first delay is 30 seconds; Task 6 adds `val RETRY_DELAY = 30.seconds` to `RefreshPolicy` for Windows.

- [ ] **Step 8: Run `./gradlew assembleDebug test validateDebugScreenshotTest`.** Expected: PASS with no changed references.
- [ ] **Step 9: Commit** `Put platform code behind interfaces` and open the PR.

---

### Task 4: Create the `:shared` module

ViewModels and screens stay in `:app` until Task 5.

- [ ] **Step 1: Add to `gradle/libs.versions.toml`**

```toml
# [versions]
compose-multiplatform = "1.13.0"
sqlite = "2.6.2"

# [libraries]
compose-mp-ui = { module = "org.jetbrains.compose.ui:ui", version.ref = "compose-multiplatform" }
dagger = { module = "com.google.dagger:dagger", version.ref = "dagger-hilt" }
dagger-compiler = { module = "com.google.dagger:dagger-compiler", version.ref = "dagger-hilt" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core" }
sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }

# [plugins]
compose-multiplatform = { id = "org.jetbrains.compose", version.ref = "compose-multiplatform" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-multiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
android-kmp-library = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
```

Add the four plugins to the root `build.gradle.kts` with `apply false`, `include(":app", ":shared")` to `settings.gradle.kts`, and to `gradle.properties`:

```properties
# :shared connects its source sets by hand.
kotlin.mpp.applyDefaultHierarchyTemplate=false
```

- [ ] **Step 2: Create `shared/build.gradle.kts`**

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.com.google.devtools.ksp)
    alias(libs.plugins.androidx.room)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    android {
        namespace = "com.msmobile.usagesync.shared"
        compileSdk {
            val level = libs.versions.android.compile.sdk.get()
            version = release(level.substringBefore('.').toInt()) {
                minorApiLevel = level.substringAfter('.', missingDelimiterValue = "").toIntOrNull()
            }
        }
        minSdk = libs.versions.android.min.sdk.get().toInt()
        // Dagger generates Java.
        withJava()
        androidResources { enable = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }
    jvm()

    sourceSets {
        // Both targets run on a JVM, so shared code can use java.time, OkHttp and Dagger.
        val jvmShared = create("jvmShared") {
            dependsOn(commonMain.get())
            dependencies {
                api(project.dependencies.platform(libs.kotlinx.coroutines.bom))
                api(libs.kotlinx.coroutines.core)
                api(libs.compose.mp.ui)
                api(libs.dagger)
                api(libs.kotlinx.serialization.json)
                api(libs.okhttp)
                api(libs.room.runtime)
            }
        }
        androidMain.get().dependsOn(jvmShared)
        jvmMain.get().dependsOn(jvmShared)
        jvmTest.dependencies {
            implementation(libs.junit)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.mockito.core)
            implementation(libs.mockito.kotlin)
            implementation(libs.mockwebserver)
            implementation(libs.sqlite.bundled)
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    listOf("kspAndroid", "kspJvm").forEach { target ->
        add(target, libs.dagger.compiler)
        add(target, libs.room.compiler)
        constraints {
            // Same reason as in :app: https://github.com/google/dagger/issues/5415
            add(target, libs.kotlin.metadata.jvm)
        }
    }
}

// Rendered times must not depend on the machine running the tests.
tasks.withType<Test>().configureEach {
    systemProperty("user.timezone", "UTC")
}
```

In `:app`, add `implementation(project(":shared"))`, and remove the Room plugin, the `room { }` block and `ksp(libs.room.compiler)`. Keep `ksp(libs.hilt.compiler)`.

- [ ] **Step 3: Move the code** with `git mv`:

| To `SHARED` | Files |
|---|---|
| `apps/` | `AppCatalog`, `AppSlice`, `AppUsage`, `AppUsageRepository`, `TopApps` |
| `device/` | `Device`, `DeviceChecks`, `DeviceIdentity`, `DeviceKind`, `OwnDevice` |
| `drive/` | `AccessTokenProvider`, `DriveAuthException`, `DriveClient`, `DriveFile`, `DriveFullException`, `RestDriveClient` |
| `refresh/` | `Refresher`, `RefreshPolicy`, `RefreshScheduler`, `WidgetUpdater` |
| `storage/`, `sync/`, `totals/`, `today/` | everything |
| `usage/` | everything except `SystemUsageEventSource` |
| `util/` | `DateTimeProvider`, `DispatcherProvider`, `IdProvider`, `LocaleProvider`, `Logger` |

Also `git mv app/schemas shared/schemas`. Declarations marked `internal` that `:app` still uses, such as `previewTodayUiState`, become public.

- [ ] **Step 4: Make the database multiplatform.** In `AppDatabase.kt`, add the annotation; put the constructor in `AppDatabaseConstructor.kt`:

```kotlin
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao
}
```

```kotlin
/** Room generates the actual objects. */
@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
```

In `SessionStore`, replace the import of `androidx.room.withTransaction` with one private function and use it in place of every `database.withTransaction`:

```kotlin
/** All or nothing. */
private suspend fun <T> transaction(block: suspend () -> T): T =
    database.useWriterConnection { connection -> connection.immediateTransaction { block() } }
```

The database version stays 3. `git diff --stat shared/schemas` must show only renames.

- [ ] **Step 5: Share the wiring.** `SHARED/di/SharedModule.kt`. It has no `@InstallIn`, so both Hilt and a plain Dagger component can include it:

```kotlin
/** Everything a platform doesn't have to provide itself. */
@Module
class SharedModule {
    @Provides @Singleton fun dispatcherProvider(): DispatcherProvider = DispatcherProvider()
    @Provides @Singleton fun dateTimeProvider(): DateTimeProvider = DateTimeProvider()
    @Provides @Singleton fun idProvider(): IdProvider = IdProvider()
    @Provides @Singleton fun localeProvider(): LocaleProvider = LocaleProvider()

    /** The platform says where the file is and which SQLite opens it. */
    @Provides @Singleton fun appDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase = builder.build()

    @Provides
    @Singleton
    fun driveClient(tokens: AccessTokenProvider, dispatchers: DispatcherProvider, logger: Logger): DriveClient =
        RestDriveClient(
            // The default of 10 seconds has been too short for some Drive answers.
            http = OkHttpClient.Builder().readTimeout(30.seconds).build(),
            tokens = tokens,
            baseUrl = "https://www.googleapis.com/".toHttpUrl(),
            dispatcher = dispatchers.io,
            logger = logger,
        )
}
```

`ApplicationModule` becomes:

```kotlin
@InstallIn(SingletonComponent::class)
@Module(includes = [SharedModule::class])
class ApplicationModule {
    @Provides
    fun appDatabase(@ApplicationContext context: Context): RoomDatabase.Builder<AppDatabase> =
        Room.databaseBuilder(context, AppDatabase::class.java, "usagesync.db")
}
```

- [ ] **Step 6: Move the tests** to `shared/src/jvmTest/kotlin/PKG`: `AppUsageRepositoryTest`, `OwnDeviceTest`, `RestDriveClientTest`, `RefresherTest`, `RefreshPolicyTest`, `SessionStoreTest`, `FakeDrive`, `SyncCodecTest`, `SyncEngineTest`, `TodayUiStateMapperTest`, everything in `totals/`, `SessionBuilderTest`, `UsageCollectorTest`. Remove `@RunWith(RobolectricTestRunner::class)` and `@Config` from them. **Copy** `MainDispatcherRule`; the ViewModel tests still in `:app` need it until Task 5. `shared` gets its own `TestStore.kt`:

```kotlin
fun testStore(): SessionStore = SessionStore(
    Room.inMemoryDatabaseBuilder<AppDatabase>().setDriver(BundledSQLiteDriver()).build(),
)
```

- [ ] **Step 7: Keep one Android database test.** `:app` keeps its Robolectric `TestStore.kt`. Add `app/src/test/java/PKG/storage/SessionStoreAndroidTest.kt`, because Android runs Room without the bundled driver:

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SessionStoreAndroidTest {
    private val store = testStore()

    @Test
    fun `a failed update leaves the sessions as they were`() = runBlocking {
        store.insert("me", listOf(Session("a", 1, 5)))
        assertThrows(IllegalStateException::class.java) {
            runBlocking { store.saveCollected("me", 0, emptyList()) { error("fails after deleting") } }
        }
        assertEquals(listOf(Session("a", 1, 5)), store.sessions("me", Interval(0, 10)))
    }
}
```

- [ ] **Step 8: Run it all.** A KMP module has no `test` task, so CI needs the extra name too. Change the command in `.github/workflows/pull-request-build.yml` to:

```bash
./gradlew assembleDebug test :shared:jvmTest validateDebugScreenshotTest
```

Expected: PASS with no changed references, and as many tests in total as before plus one.

- [ ] **Step 9: Check the upgrade and the release build.** On an emulator, install the current release, let it collect usage, then install a release build of this branch signed with the same key over it (see "Signing a release locally" in `AGENTS.md`). Expected: the history is still there, and Drive syncs. R8 now sees classes from another module, so a debug build doesn't prove this.

- [ ] **Step 10: Update `AGENTS.md`**: the package structure (modules, `jvmShared`), the build commands, where tests go, and that `expect`/`actual` is only for what an injected interface can't do.
- [ ] **Step 11: Commit** `Move platform-independent code to a shared module` and open the PR.

---

### Task 5: Share the screens and the widget

Android only; Windows gets them in Task 6. Nothing may look different except what Steps 2 and 7 name.

- [ ] **Step 1: Add the UI libraries to `jvmShared`** (`api`), with catalog entries:

```toml
components-resources = { module = "org.jetbrains.compose.components:components-resources", version.ref = "compose-multiplatform" }
compose-mp-material3 = { module = "org.jetbrains.compose.material3:material3", version.ref = "compose-multiplatform" }
compose-mp-icons = { module = "org.jetbrains.compose.material:material-icons-extended", version = "1.7.3" }
compose-mp-tooling-preview = { module = "org.jetbrains.compose.ui:ui-tooling-preview", version.ref = "compose-multiplatform" }
jb-lifecycle-compose = { module = "org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose", version = "2.11.0" }
jb-lifecycle-navigation3 = { module = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3", version = "2.11.0" }
jb-navigation3-ui = { module = "org.jetbrains.androidx.navigation3:navigation3-ui", version = "1.2.0" }
```

`components-resources` goes into `commonMain`, where the resources live. In `shared/build.gradle.kts`:

```kotlin
compose.resources {
    publicResClass = true
    packageOfResClass = "com.msmobile.usagesync.resources"
}
```

- [ ] **Step 2: Move the strings** to `shared/src/commonMain/composeResources/values/strings.xml` and `values-pt/`, the widget's included. Without a region, because Compose resources would show English to somebody with Portuguese from Portugal, where Android falls back to `pt-rBR`. Only `app_name` and `widget_description` stay in `:app`, because the manifest and the widget's XML read them; `app_name` exists in both places. In the moved files, write `'` instead of `\'` and `%1$d%` instead of `%1$d%%`. In code, `R.string.x` becomes `Res.string.x`, `stringResource` comes from `org.jetbrains.compose.resources`, and `@StringRes Int` becomes `StringResource`.

Two texts name the home screen, which a computer doesn't have. Change them for everyone instead of adding a second version:

| Key | English | Portuguese |
|---|---|---|
| `onboarding_widget_title` | Keep it in sight | Deixe sempre à vista |
| `settings_widget` | Widget | Widget |

- [ ] **Step 3: Put what a screen asks of the system behind one interface (prototyped).** In `SHARED/platform/`:

`SHARED/platform/SystemPage.kt`:

```kotlin
package com.msmobile.usagesync.platform

/** Settings of the system that the app can send the user to. */
enum class SystemPage { USAGE_ACCESS, BATTERY, AUTOSTART, DATE_TIME }
```

`SHARED/platform/Platform.kt`:

```kotlin
package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.msmobile.usagesync.drive.Consent

/** What a screen asks the system to do. It decides nothing: which buttons exist is up to the ViewModels. */
interface Platform {
    fun open(page: SystemPage)
    suspend fun addWidget()
    fun showMessage(text: String)

    /** Returns the action that shows a consent screen. [onResult] receives whether the user agreed. */
    @Composable
    fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit
}

val LocalPlatform = staticCompositionLocalOf<Platform> { error("No Platform provided") }
```

`APP/platform/AndroidPlatform.kt`. `SystemSettings` stays as it is, and `PinWidget.kt` is deleted:

`APP/platform/AndroidPlatform.kt`:

```kotlin
package com.msmobile.usagesync.platform

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.drive.GoogleAuthorization
import com.msmobile.usagesync.drive.GoogleConsent
import com.msmobile.usagesync.util.SystemSettings
import com.msmobile.usagesync.widget.TotalsWidgetReceiver

class AndroidPlatform(
    private val context: Context,
    private val authorization: GoogleAuthorization,
) : Platform {
    private val settings = SystemSettings(context)

    override fun open(page: SystemPage) = when (page) {
        SystemPage.USAGE_ACCESS -> settings.usageAccess()
        SystemPage.BATTERY -> settings.battery()
        SystemPage.AUTOSTART -> settings.autostart()
        SystemPage.DATE_TIME -> settings.dateTime()
    }

    override suspend fun addWidget() {
        GlanceAppWidgetManager(context).requestPinGlanceAppWidget(TotalsWidgetReceiver::class.java)
    }

    override fun showMessage(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    @Composable
    override fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            onResult(authorization.isGranted(it.data))
        }
        return { launcher.launch(IntentSenderRequest.Builder((it as GoogleConsent).intent.intentSender).build()) }
    }
}
```

- [ ] **Step 4: Share connecting to Drive.** In `SHARED/drive/` (prototyped):

`SHARED/drive/DriveSignIn.kt`:

```kotlin
package com.msmobile.usagesync.drive

interface DriveSignIn {
    /**
     * Asks for access to Google Drive. Returns null once access is granted, or the consent screen the app has to show
     * first. Throws IOException when Google can't be reached or the user refused.
     */
    suspend fun connect(): Consent?
}
```

`SHARED/drive/Consent.kt`:

```kotlin
package com.msmobile.usagesync.drive

/** A consent screen that only the platform knows how to show. */
interface Consent
```

`GoogleAuthorization` also implements `DriveSignIn`; its `consentRequest()` becomes:

```kotlin
override suspend fun connect(): Consent? = authorize().takeIf { it.hasResolution() }?.pendingIntent?.let(::GoogleConsent)
```

`APP/drive/GoogleConsent.kt`:

```kotlin
class GoogleConsent(val intent: PendingIntent) : Consent
```

Move `DriveConnectViewModel` and `DriveConnect.kt` to `SHARED/drive`. The ViewModel takes `signIn: DriveSignIn` instead of `authorization`, `ConsentFinished` carries `isGranted: Boolean`, and `ShowConsent` carries a `Consent`:

```kotlin
private fun onConnectClicked() {
    viewModelScope.launch {
        _uiState.value = try {
            signIn.connect()?.let(UiState::ShowConsent) ?: connected()
        } catch (_: IOException) {
            UiState.Failed
        }
    }
}

private fun onConsentFinished(isGranted: Boolean) {
    viewModelScope.launch { _uiState.value = if (isGranted) connected() else UiState.Failed }
}
```

```kotlin
/** Returns the action that starts connecting Google Drive. Failures are shown to the user here. */
@Composable
fun rememberDriveConnect(
    onConnected: () -> Unit,
    viewModel: DriveConnectViewModel = sharedViewModel { driveConnect() },
): () -> Unit {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnConnected by rememberUpdatedState(onConnected)
    val platform = LocalPlatform.current
    val failed = stringResource(Res.string.drive_failed)
    val showConsent = platform.rememberConsentLauncher { viewModel.onEvent(UiEvent.ConsentFinished(it)) }
    LaunchedEffect(uiState) {
        val state = uiState
        if (state == UiState.Idle) return@LaunchedEffect
        viewModel.onEvent(UiEvent.StateHandled)
        when (state) {
            UiState.Idle -> Unit
            is UiState.ShowConsent -> showConsent(state.consent)
            UiState.Connected -> currentOnConnected()
            UiState.Failed -> platform.showMessage(failed)
        }
    }
    return { viewModel.onEvent(UiEvent.ConnectClicked) }
}
```

`DriveConnectViewModelTest` moves to `jvmTest`. Its helper sends `ConsentFinished(isGranted)` and passes a `DriveSignIn` that is never called, so the `GoogleAuthorization` mock goes away.

- [ ] **Step 5: Leave out the setup a platform doesn't need.** Add to `DeviceChecks`; `SystemDeviceChecks` returns `true`:

```kotlin
/** Whether the user must change system settings before the app works. */
val needsSetup: Boolean
```

Settings gets `needsSetup` in its `UiState` (default `true`, so the previews don't change), filled in `load()`. It hides the usage access, background and date cards when it is `false`.

Test first, in `OnboardingViewModelTest`. `createViewModel` gets the parameter `needsSetup: Boolean = true` and stubs it, because a mock would answer `false`:

```kotlin
@Test
fun `onEvent with NextClicked goes straight to the widget when nothing needs setup`() {
    val viewModel = createViewModel(usageAccess = listOf(true), needsSetup = false)
    val visited = List(3) {
        viewModel.uiState.value.step.also { viewModel.onEvent(UiEvent.NextClicked) }
    }
    assertEquals(listOf(Step.WELCOME, Step.DRIVE, Step.WIDGET), visited)
}
```

In `OnboardingViewModel`, one list of steps replaces both `when` blocks:

```kotlin
private val steps = if (checks.needsSetup) Step.entries else listOf(Step.WELCOME, Step.DRIVE, Step.WIDGET)
private val _uiState = MutableStateFlow(UiState(steps = steps))

private fun onNext() = moveToFirst(steps.dropWhile { it <= _uiState.value.step })

private fun onBack() = moveToFirst(steps.takeWhile { it < _uiState.value.step }.asReversed())

/** The usage step has nothing to do once access is granted. Without candidates the step stays. */
private fun moveToFirst(candidates: List<Step>) {
    val step = candidates.firstOrNull { it != Step.USAGE || !checks.hasUsageAccess() } ?: return
    _uiState.update { it.copy(step = step) }
}
```

`UiState` gets `val steps: List<Step> = Step.entries`, and the screen's `Progress` draws `uiState.steps.drop(1)`.

- [ ] **Step 6: Move the ViewModels and the screens.** Hilt's annotation is Android-only, so remove `@HiltViewModel` and get the ViewModels from one interface, `SHARED/ViewModels.kt`:

```kotlin
/** Implemented by the dependency graph of each platform. */
interface ViewModels {
    fun main(): MainViewModel
    fun home(): HomeViewModel
    fun settings(): SettingsViewModel
    fun onboarding(): OnboardingViewModel
    fun deviceApps(): DeviceAppsViewModel.Factory
    fun driveConnect(): DriveConnectViewModel
}
```

`SHARED/SharedViewModel.kt` (prototyped):

`SHARED/SharedViewModel.kt`:

```kotlin
package com.msmobile.usagesync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

val LocalViewModels = staticCompositionLocalOf<ViewModels> { error("No ViewModels provided") }

/** What `hiltViewModel()` does on Android, for every platform. */
@Composable
inline fun <reified VM : ViewModel> sharedViewModel(crossinline create: ViewModels.() -> VM): VM {
    val viewModels = LocalViewModels.current
    return viewModel { viewModels.create() }
}
```

In `:app`:

```kotlin
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AndroidViewModels : ViewModels
```

Move `MainViewModel`, `home/`, `settings/`, `onboarding/`, the rest of `apps/`, `ui/`, `navigation/` and `Main.kt`, with their tests to `jvmTest`. Move `MockReferenceHolder` too, and delete the copy of `MainDispatcherRule` in `:app` when nothing there uses it. In the screens:

| Today | Shared |
|---|---|
| `hiltViewModel()` | `sharedViewModel { home() }`, and `sharedViewModel { deviceApps().create(deviceId) }` |
| `SystemSettings(context)::battery` | `{ platform.open(SystemPage.BATTERY) }` with `val platform = LocalPlatform.current` |
| `requestPinTotalsWidget(context)` | `platform.addWidget()` |
| `Toast.makeText(…)` | `platform.showMessage(text)` |
| `BackHandler` | `PlatformBackHandler(enabled, onBack)`, an `expect` composable: `androidx.activity.compose.BackHandler` on Android and empty on Windows |

`Main` provides both:

```kotlin
@Composable
fun Main(viewModels: ViewModels, platform: Platform, openApps: Boolean, onAppsOpened: () -> Unit) {
    CompositionLocalProvider(LocalViewModels provides viewModels, LocalPlatform provides platform) {
        val viewModel = sharedViewModel { main() }
        val start by viewModel.start.collectAsStateWithLifecycle()
        UsageSyncTheme {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                start?.let { AppNavigation(it, openApps, onAppsOpened) }
            }
        }
    }
}

/** Android finds the serializers of navigation keys by reflection; other platforms need the list. */
private val navigationState = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AppDestination.Onboarding::class, AppDestination.Onboarding.serializer())
            subclass(AppDestination.Home::class, AppDestination.Home.serializer())
            subclass(AppDestination.Settings::class, AppDestination.Settings.serializer())
            subclass(AppDestination.DeviceApps::class, AppDestination.DeviceApps.serializer())
        }
    }
}
```

The back stack becomes `rememberNavBackStack(navigationState, start)`. `MainActivity` injects `GoogleAuthorization`, gets `AndroidViewModels` with `EntryPointAccessors.fromApplication` and calls `Main` with `AndroidPlatform(this, authorization)`.

The screens already limit their width (600 dp, onboarding 520 dp) and scroll, so they fit a wide window without a second layout.

- [ ] **Step 7: Share the widget (prototyped).** Today each element in `WidgetElements.kt` and `WidgetModifier.kt` switches between Glance and a Compose copy for previews. That switch becomes an interface, `WidgetKit`: the Compose kit is the normal one, and only Android's home screen replaces it with Glance. Previews and screenshot tests then draw exactly what Windows draws.

Move `TotalsWidgetPreviewConfig` and its provider to `SHARED/widget`. Create there:

`SHARED/widget/WidgetKit.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import org.jetbrains.compose.resources.StringResource

/**
 * Draws the elements the widget is built from. Compose draws them on Windows, in previews and in screenshot tests.
 * Android's home screen accepts only Glance's own elements, so there `:app` provides another kit.
 */
interface WidgetKit {
    @Composable
    fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit)

    /** Centers its content vertically. */
    @Composable
    fun Row(modifier: WidgetModifier, content: @Composable () -> Unit)

    @Composable
    fun Box(modifier: WidgetModifier, content: @Composable () -> Unit)

    /** A single line. */
    @Composable
    fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean)

    /** Decoration, so screen readers skip it. */
    @Composable
    fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit)

    @Composable
    fun string(resource: StringResource, vararg arguments: Any): String
}

val LocalWidgetKit = staticCompositionLocalOf<WidgetKit> { ComposeWidgetKit }
```

`SHARED/widget/WidgetTarget.kt`:

```kotlin
package com.msmobile.usagesync.widget

/** What a click on the widget opens. */
enum class WidgetTarget { HOME, APPS }
```

`SHARED/widget/WidgetSize.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.ui.unit.Dp

sealed interface WidgetSize {
    data object Wrap : WidgetSize
    data object Fill : WidgetSize

    /** Only for the width of an element in a row. */
    data object Share : WidgetSize
    data class Fixed(val size: Dp) : WidgetSize
}
```

`SHARED/widget/WidgetColor.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.ui.graphics.Color

data class WidgetColor(val day: Color, val night: Color = day)
```

`SHARED/widget/WidgetColors.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.ui.graphics.Color
import com.msmobile.usagesync.ui.theme.AlertDark
import com.msmobile.usagesync.ui.theme.AlertLight
import com.msmobile.usagesync.ui.theme.Ink
import com.msmobile.usagesync.ui.theme.InkMuted
import com.msmobile.usagesync.ui.theme.Mist
import com.msmobile.usagesync.ui.theme.MistMuted
import com.msmobile.usagesync.ui.theme.NightCard
import com.msmobile.usagesync.ui.theme.Snow

internal object WidgetColors {
    val text = WidgetColor(day = Ink, night = Mist)
    val muted = WidgetColor(day = InkMuted, night = MistMuted)
    val alert = WidgetColor(day = AlertLight, night = AlertDark)

    /** [opacity] is in percent. It applies to backgrounds only: text, icons and bars stay solid. */
    fun background(opacity: Int) = WidgetColor(day = Snow.faded(opacity), night = NightCard.faded(opacity))

    private fun Color.faded(opacity: Int) = copy(alpha = opacity / 100f)
}
```

`SHARED/widget/WidgetModifier.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.ui.unit.Dp

/** What an element looks like. Each [WidgetKit] applies it from the outside in: size, corners, background, click, padding. */
data class WidgetModifier(
    val width: WidgetSize = WidgetSize.Wrap,
    val height: WidgetSize = WidgetSize.Wrap,
    val cornerRadius: Dp? = null,
    val background: WidgetColor? = null,
    val target: WidgetTarget? = null,
    val horizontalPadding: Dp? = null,
    val verticalPadding: Dp? = null,
) {
    fun fillMaxSize() = copy(width = WidgetSize.Fill, height = WidgetSize.Fill)
    fun fillMaxWidth() = copy(width = WidgetSize.Fill)
    fun width(width: Dp) = copy(width = WidgetSize.Fixed(width))
    fun height(height: Dp) = copy(height = WidgetSize.Fixed(height))
    fun size(size: Dp) = copy(width = WidgetSize.Fixed(size), height = WidgetSize.Fixed(size))
    fun cornerRadius(radius: Dp) = copy(cornerRadius = radius)
    fun background(color: WidgetColor) = copy(background = color)
    fun opens(target: WidgetTarget) = copy(target = target)
    fun padding(horizontal: Dp, vertical: Dp) = copy(horizontalPadding = horizontal, verticalPadding = vertical)

    /** An equal share of what the other elements of the row leave free. */
    fun shareOfRow() = copy(width = WidgetSize.Share)
}
```

`SHARED/widget/WidgetElements.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import org.jetbrains.compose.resources.StringResource

@Composable
internal fun WidgetColumn(
    modifier: WidgetModifier = WidgetModifier(),
    isCentered: Boolean = false,
    content: @Composable () -> Unit,
) = LocalWidgetKit.current.Column(modifier, isCentered, content)

@Composable
internal fun WidgetRow(modifier: WidgetModifier = WidgetModifier(), content: @Composable () -> Unit) =
    LocalWidgetKit.current.Row(modifier, content)

@Composable
internal fun WidgetBox(modifier: WidgetModifier, content: @Composable () -> Unit = {}) =
    LocalWidgetKit.current.Box(modifier, content)

@Composable
internal fun WidgetText(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean = false) =
    LocalWidgetKit.current.Text(text, color, fontSize, isBold)

@Composable
internal fun WidgetDrawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) =
    LocalWidgetKit.current.Drawing(size, modifier, draw)

@Composable
internal fun widgetString(resource: StringResource, vararg arguments: Any): String =
    LocalWidgetKit.current.string(resource, *arguments)
```

`SHARED/widget/ComposeWidgetKit.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Does nothing in previews. */
val LocalWidgetClick = staticCompositionLocalOf<(WidgetTarget) -> Unit> { {} }

object ComposeWidgetKit : WidgetKit {
    private val LocalRow = compositionLocalOf<RowScope?> { null }

    @Composable
    override fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit) =
        Column(modifier.compose(), if (isCentered) Arrangement.Center else Arrangement.Top) { content() }

    @Composable
    override fun Row(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Row(modifier.compose(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalRow provides this, content = content)
        }

    @Composable
    override fun Box(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Box(modifier.compose()) { content() }

    @Composable
    override fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean) = BasicText(
        text = text,
        style = TextStyle(color.now(), fontSize, if (isBold) FontWeight.Bold else null),
        maxLines = 1,
    )

    @Composable
    override fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) =
        Canvas(modifier.compose(), draw)

    @Composable
    override fun string(resource: StringResource, vararg arguments: Any): String = stringResource(resource, *arguments)

    @Composable
    private fun WidgetColor.now(): Color = if (isSystemInDarkTheme()) night else day

    @Composable
    private fun WidgetModifier.compose(): Modifier {
        val click = LocalWidgetClick.current
        val row = LocalRow.current
        var modifier: Modifier = when (val width = width) {
            WidgetSize.Wrap -> Modifier
            WidgetSize.Fill -> Modifier.fillMaxWidth()
            WidgetSize.Share -> with(checkNotNull(row) { "Only an element of a row can share it" }) { Modifier.weight(1f) }
            is WidgetSize.Fixed -> Modifier.width(width.size)
        }
        modifier = when (val height = height) {
            WidgetSize.Wrap, WidgetSize.Share -> modifier
            WidgetSize.Fill -> modifier.fillMaxHeight()
            is WidgetSize.Fixed -> modifier.height(height.size)
        }
        cornerRadius?.let { modifier = modifier.clip(RoundedCornerShape(it)) }
        background?.let { modifier = modifier.background(it.now()) }
        target?.let { modifier = modifier.clickable { click(it) } }
        return modifier.padding(horizontalPadding ?: 0.dp, verticalPadding ?: 0.dp)
    }
}
```

`SHARED/widget/TotalsWidgetContent.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.status_full
import com.msmobile.usagesync.resources.status_update
import com.msmobile.usagesync.resources.widget_drive
import com.msmobile.usagesync.resources.widget_first_sync
import com.msmobile.usagesync.resources.widget_other
import com.msmobile.usagesync.resources.widget_other_apps
import com.msmobile.usagesync.resources.widget_today
import com.msmobile.usagesync.resources.widget_today_silent
import com.msmobile.usagesync.resources.widget_usage
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import com.msmobile.usagesync.ui.theme.appColor
import org.jetbrains.compose.resources.StringResource

/** From this size up there is room for the bar and the apps. */
val LARGE_WIDGET = DpSize(200.dp, 140.dp)

@Composable
fun TotalsWidgetContent(state: TodayUiState, size: DpSize, opacity: Int = 100) {
    val isLarge = size.height >= LARGE_WIDGET.height && size.width >= LARGE_WIDGET.width
    WidgetColumn(
        modifier = WidgetModifier().fillMaxSize()
            .cornerRadius(28.dp)
            .background(WidgetColors.background(opacity))
            // A notice is something to fix, and Home is where the fix is.
            .opens(if (state.notice == TodayUiState.Notice.NONE) WidgetTarget.APPS else WidgetTarget.HOME)
            .padding(horizontal = if (isLarge) 20.dp else 16.dp, vertical = 12.dp),
        isCentered = true,
    ) {
        if (isLarge) Large(state, barWidth = size.width - 40.dp) else Total(state, isLarge = false)
    }
}

@Composable
private fun Total(state: TodayUiState, isLarge: Boolean) {
    val silent = state.devices.firstOrNull { state.notice == TodayUiState.Notice.SILENT_DEVICE && it.silence != null }
    WidgetColumn {
        if (isLarge && silent != null) {
            Label(widgetString(Res.string.widget_today_silent, silent.name))
        } else {
            Label(widgetString(Res.string.widget_today))
        }
        WidgetText(
            text = state.combined,
            color = WidgetColors.text,
            fontSize = if (isLarge) 30.sp else 24.sp,
            isBold = true,
        )
    }
}

@Composable
private fun Large(state: TodayUiState, barWidth: Dp) {
    Total(state, isLarge = true)
    WidgetBox(WidgetModifier().height(8.dp))
    if (state.topApps.isNotEmpty()) {
        // The legend below says the same in words.
        WidgetDrawing(DpSize(barWidth, 10.dp), WidgetModifier().fillMaxWidth().height(10.dp)) { shareBar(state.topApps) }
    }
    WidgetBox(WidgetModifier().height(8.dp))
    val notice = noticeText(state.notice)
    if (notice == null) {
        Legend(state.topApps)
    } else {
        Label(widgetString(notice), color = WidgetColors.alert)
    }
}

/** How the time splits between apps. */
private fun DrawScope.shareBar(apps: List<TodayUiState.AppShare>) {
    val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2))) }
    val gap = size.height / 5
    clipPath(outline) {
        var x = 0f
        apps.forEachIndexed { index, app ->
            val end = x + app.share * size.width
            val right = if (index == apps.lastIndex) size.width else maxOf(end - gap, x + 1)
            drawRect(appColor(app.rank), Offset(x, 0f), Size(right - x, size.height))
            x = end
        }
    }
}

@Composable
private fun Legend(apps: List<TodayUiState.AppShare>) {
    apps.chunked(2).forEach { pair ->
        WidgetRow(WidgetModifier().fillMaxWidth()) {
            LegendItem(pair[0])
            WidgetBox(WidgetModifier().width(14.dp))
            if (pair.size > 1) LegendItem(pair[1]) else WidgetBox(WidgetModifier().shareOfRow())
        }
    }
}

@Composable
private fun LegendItem(app: TodayUiState.AppShare) {
    WidgetRow(WidgetModifier().shareOfRow()) {
        WidgetBox(WidgetModifier().size(9.dp).cornerRadius(3.dp).background(WidgetColor(appColor(app.rank))))
        WidgetBox(WidgetModifier().width(6.dp))
        WidgetBox(WidgetModifier().shareOfRow()) { Label(app.name ?: widgetString(Res.string.widget_other_apps)) }
        WidgetBox(WidgetModifier().width(4.dp))
        Label(app.time, color = WidgetColors.text)
    }
}

@Composable
private fun Label(text: String, color: WidgetColor = WidgetColors.muted) =
    WidgetText(text = text, color = color, fontSize = 13.sp)

/** What replaces the apps. A silent device is named above the total instead, so the apps stay. */
private fun noticeText(notice: TodayUiState.Notice): StringResource? = when (notice) {
    TodayUiState.Notice.NONE, TodayUiState.Notice.SILENT_DEVICE -> null
    TodayUiState.Notice.USAGE_ACCESS -> Res.string.widget_usage
    TodayUiState.Notice.CONNECT_DRIVE -> Res.string.widget_drive
    TodayUiState.Notice.UPDATE_REQUIRED -> Res.string.status_update
    TodayUiState.Notice.DRIVE_FULL -> Res.string.status_full
    TodayUiState.Notice.FIRST_SYNC -> Res.string.widget_first_sync
    TodayUiState.Notice.OTHER_DEVICE -> Res.string.widget_other
}

@Composable
fun TotalsWidgetPreview(config: TotalsWidgetPreviewConfig) {
    UsageSyncTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.padding(16.dp)) {
                Box(Modifier.size(config.size)) { TotalsWidgetContent(config.state, config.size, config.opacity) }
            }
        }
    }
}
```

What the widget shows is also shared, `SHARED/widget/TotalsWidgetModel.kt` (not prototyped):

```kotlin
/** What every widget shows, and when it changes. */
class TotalsWidgetModel @Inject constructor(
    private val totals: TotalsRepository,
    private val mapper: TodayUiStateMapper,
    private val dateTimeProvider: DateTimeProvider,
    store: SessionStore,
) {
    val content: Flow<Content> = combine(totals.today.filterNotNull(), store.widgetOpacity) { summary, opacity ->
        Content(mapper.map(summary, dateTimeProvider.zoneId()), opacity)
    }

    suspend fun reload() = totals.reload()

    data class Content(val state: TodayUiState, val opacity: Int)
}
```

In `:app`, delete `ShareBar`, `WidgetColors`, `WidgetElements`, `WidgetModifier` and the old `TotalsWidgetContent`. What stays is Glance:

`APP/widget/GlanceWidgetKit.kt`:

```kotlin
package com.msmobile.usagesync.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.msmobile.usagesync.MainActivity
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

object GlanceWidgetKit : WidgetKit {
    private val LocalRow = compositionLocalOf<RowScope?> { null }

    @Composable
    override fun Column(modifier: WidgetModifier, isCentered: Boolean, content: @Composable () -> Unit) =
        Column(modifier.glance(), if (isCentered) Alignment.CenterVertically else Alignment.Top) { content() }

    @Composable
    override fun Row(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Row(modifier.glance(), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalRow provides this, content = content)
        }

    @Composable
    override fun Box(modifier: WidgetModifier, content: @Composable () -> Unit) =
        Box(modifier.glance(), content = content)

    @Composable
    override fun Text(text: String, color: WidgetColor, fontSize: TextUnit, isBold: Boolean) = Text(
        text = text,
        style = TextStyle(color.glance(), fontSize, if (isBold) FontWeight.Bold else null),
        maxLines = 1,
    )

    /** Glance can't draw, so this becomes a picture. */
    @Composable
    override fun Drawing(size: DpSize, modifier: WidgetModifier, draw: DrawScope.() -> Unit) {
        val density = Density(LocalContext.current)
        val (width, height) = with(density) { size.width.roundToPx().coerceAtLeast(1) to size.height.roundToPx().coerceAtLeast(1) }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(width.toFloat(), height.toFloat()), draw)
        Image(ImageProvider(bitmap), null, modifier.glance(), contentScale = ContentScale.FillBounds)
    }

    /** `stringResource` needs a Compose window, which a widget doesn't have. */
    @Composable
    override fun string(resource: StringResource, vararg arguments: Any): String =
        remember(resource, *arguments) { runBlocking { getString(resource, *arguments) } }

    private fun WidgetColor.glance() = ColorProvider(day, night)

    @Composable
    private fun WidgetModifier.glance(): GlanceModifier {
        val context = LocalContext.current
        val row = LocalRow.current
        var modifier: GlanceModifier = when (val width = width) {
            WidgetSize.Wrap -> GlanceModifier
            WidgetSize.Fill -> GlanceModifier.fillMaxWidth()
            WidgetSize.Share ->
                with(checkNotNull(row) { "Only an element of a row can share it" }) { GlanceModifier.defaultWeight() }
            is WidgetSize.Fixed -> GlanceModifier.width(width.size)
        }
        modifier = when (val height = height) {
            WidgetSize.Wrap, WidgetSize.Share -> modifier
            WidgetSize.Fill -> modifier.fillMaxHeight()
            is WidgetSize.Fixed -> modifier.height(height.size)
        }
        cornerRadius?.let { modifier = modifier.cornerRadius(it) }
        background?.let { modifier = modifier.background(it.glance()) }
        target?.let {
            modifier = modifier.clickable(actionStartActivity(MainActivity.intent(context, it == WidgetTarget.APPS)))
        }
        val horizontal = horizontalPadding ?: return modifier
        return modifier.padding(horizontal, verticalPadding ?: return modifier)
    }
}
```

`APP/widget/GlanceTotalsWidget.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import com.msmobile.usagesync.today.TodayUiState

/** The shared widget, drawn by Glance. */
@Composable
internal fun GlanceTotalsWidget(state: TodayUiState, opacity: Int = 100) {
    CompositionLocalProvider(LocalWidgetKit provides GlanceWidgetKit) {
        Box(GlanceModifier.fillMaxSize().appWidgetBackground()) { TotalsWidgetContent(state, LocalSize.current, opacity) }
    }
}
```

`TotalsWidget.provideGlance`, with `WidgetEntryPoint` reduced to `fun model(): TotalsWidgetModel`:

```kotlin
override suspend fun provideGlance(context: Context, id: GlanceId) {
    val model = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).model()
    model.reload()
    val first = model.content.first()
    provideContent {
        // Collected here because Glance can reuse a running session without calling provideGlance again.
        val content by model.content.collectAsState(first)
        GlanceTotalsWidget(content.state, content.opacity)
    }
}
```

`TotalsWidgetContentTest` stays in `:app`, so that it checks Glance: it calls `GlanceTotalsWidget(state)` and uses `LARGE_WIDGET`. Nothing else in it changes.

The onboarding draws its own imitation of the widget. Replace the body of `WidgetIllustration` with the real one:

```kotlin
@Composable
private fun WidgetIllustration() {
    val size = DpSize(300.dp, 160.dp)
    Box(Modifier.size(size).clearAndSetSemantics { }) { TotalsWidgetContent(previewTodayUiState, size) }
}
```

- [ ] **Step 8: Keep the screenshot tests in `:app`.** `PreviewAnnotations.kt` stays in `:app` because it uses Android's `Configuration`. Previews in `:shared` use plain `@Preview` and become public, because the tests are in another module. Paths and names of the references don't change.

Run `./gradlew validateDebugScreenshotTest`. Expected differences, and no others: the onboarding's widget step (Steps 2 and 7), the widget's title in the settings, and the edges of the widget's bar. Look at each one before regenerating; `\'` or `%%` on screen means Step 2 missed a string.

- [ ] **Step 9: Check what tests can't**, on a phone: each screen once, including rotation and going back; connecting Drive, also when refusing; the widget on the home screen in both sizes and themes, with each kind of click; and the widget's language after changing the phone's language.
- [ ] **Step 10: Update `AGENTS.md`**: the three rules of this plan, `sharedViewModel` in the Screen and ViewModel examples, `StringResource`, and the steps to add a screen.
- [ ] **Step 11: Commit** `Share the screens and the widget` and open the PR.

---

### Task 6: Windows app that records usage

Turning signals into events is logic, so it goes to `SHARED_PC`. `:desktop` only listens to Windows.

- [ ] **Step 1: Create the module.** Add `jna-platform = { module = "net.java.dev.jna:jna-platform", version = "5.19.1" }` and `kotlinx-coroutines-swing = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-swing" }` to the catalog and `":desktop"` to `settings.gradle.kts`. `desktop/build.gradle.kts`:

```kotlin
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
```

`compose.desktop.currentOs` is deprecated in 1.13.0 but works.

- [ ] **Step 2: Write the recorder's test, then the recorder (prototyped).** Run `./gradlew :shared:jvmTest` after the test (fails to compile) and again at the end of this step (13 more tests PASS).

`shared/src/jvmTest/kotlin/PKG/usage/UsageRecorderTest.kt`:

```kotlin
package com.msmobile.usagesync.usage

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.apps.SeenAppCatalog
import com.msmobile.usagesync.usage.UsageSignal.DisplayOff
import com.msmobile.usagesync.usage.UsageSignal.DisplayOn
import com.msmobile.usagesync.usage.UsageSignal.ForegroundChanged
import com.msmobile.usagesync.usage.UsageSignal.Locked
import com.msmobile.usagesync.usage.UsageSignal.Tick
import com.msmobile.usagesync.usage.UsageSignal.Unlocked
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks the sessions that result, because that is what the rest of the app sees. */
class UsageRecorderTest {
    private val dao = Room.inMemoryDatabaseBuilder<RecorderDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
        .recorderDao()
    private val recorder = createRecorder()

    @Test
    fun `switching windows gives one session per app`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("b.exe", 20, 30)),
        ForegroundChanged(10, A), ForegroundChanged(20, B), ForegroundChanged(30, null),
    )

    @Test
    fun `another window of the same app continues its session`() = assertSessions(
        listOf(Session("a.exe", 10, 30)),
        ForegroundChanged(10, A), ForegroundChanged(20, A), ForegroundChanged(30, null),
    )

    @Test
    fun `locked time does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 40, 50)),
        ForegroundChanged(10, A), Locked(20), ForegroundChanged(21, null), ForegroundChanged(39, A), Unlocked(40),
        ForegroundChanged(50, null),
    )

    @Test
    fun `display off time does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 40, 50)),
        ForegroundChanged(10, A), DisplayOff(20), DisplayOn(40), ForegroundChanged(50, null),
    )

    @Test
    fun `display on while still locked does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 20), Session("a.exe", 60, 70)),
        ForegroundChanged(10, A), Locked(20), DisplayOff(30), DisplayOn(40), Unlocked(60), ForegroundChanged(70, null),
    )

    @Test
    fun `sleep ends the session at the last heartbeat`() = assertSessions(
        listOf(Session("a.exe", 10, 60_000), Session("a.exe", HOUR, HOUR + 5)),
        ForegroundChanged(10, A), inUse(60_000), inUse(HOUR), ForegroundChanged(HOUR + 5, null),
    )

    @Test
    fun `a killed app loses only the time since the last heartbeat`() = runBlocking {
        recorder.start(0)
        listOf(ForegroundChanged(10, A), inUse(60_000), inUse(120_000)).forEach { recorder.accept(it) }
        val restarted = createRecorder()
        restarted.start(HOUR)
        restarted.accept(ForegroundChanged(HOUR + 1, B))
        restarted.accept(ForegroundChanged(HOUR + 9, null))
        assertEquals(listOf(Session("a.exe", 10, 120_000), Session("b.exe", HOUR + 1, HOUR + 9)), sessions())
    }

    @Test
    fun `heartbeats take one row`() = runBlocking {
        recorder.start(0)
        listOf(ForegroundChanged(10, A), inUse(60_000), inUse(120_000), inUse(180_000)).forEach { recorder.accept(it) }
        assertEquals(1, dao.events(0, HOUR).count { it.type == UsageEventType.HEARTBEAT })
    }

    @Test
    fun `counting stops 5 minutes after the last input`() = assertSessions(
        listOf(Session("a.exe", 10, 5 * MINUTE + 10), Session("a.exe", 20 * MINUTE, 21 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..19, lastInput = 10), inUse(20 * MINUTE),
        ForegroundChanged(21 * MINUTE, null),
    )

    @Test
    fun `a video counts without input`() = assertSessions(
        listOf(Session("a.exe", 10, 20 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..19, lastInput = 10, isDisplayKeptOn = true),
        ForegroundChanged(20 * MINUTE, null),
    )

    @Test
    fun `after a video ends without input counting stops at once`() = assertSessions(
        listOf(Session("a.exe", 10, 10 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..10, lastInput = 10, isDisplayKeptOn = true),
        *unused(11..19, lastInput = 10),
    )

    @Test
    fun `an app that opens while nobody is there does not count`() = assertSessions(
        listOf(Session("a.exe", 10, 5 * MINUTE + 10), Session("b.exe", 12 * MINUTE, 13 * MINUTE)),
        ForegroundChanged(10, A), *unused(1..10, lastInput = 10), ForegroundChanged(10 * MINUTE + 1, B),
        *unused(11..11, lastInput = 10), inUse(12 * MINUTE), ForegroundChanged(13 * MINUTE, null),
    )

    @Test
    fun `waking up without input does not count`() = assertSessions(
        listOf(Session("a.exe", 10, MINUTE)),
        ForegroundChanged(10, A), inUse(MINUTE), *unused(60..65, lastInput = MINUTE),
    )

    private fun inUse(at: Long) = Tick(at, lastInput = at, isDisplayKeptOn = false)

    /** One tick at each of [minutes]. */
    private fun unused(minutes: IntRange, lastInput: Long, isDisplayKeptOn: Boolean = false): Array<UsageSignal> =
        minutes.map { Tick(it * MINUTE, lastInput, isDisplayKeptOn) }.toTypedArray()

    private fun createRecorder() = UsageRecorder(dao, SeenAppCatalog(dao))

    private fun assertSessions(expected: List<Session>, vararg signals: UsageSignal) = runBlocking {
        recorder.start(0)
        signals.forEach { recorder.accept(it) }
        assertEquals(expected, sessions())
    }

    private suspend fun sessions(): List<Session> =
        SessionBuilder().build(RecordedUsageEventSource(dao).events(0, 2 * HOUR), 2 * HOUR, emptySet())

    private companion object {
        const val MINUTE = 60 * 1000L
        const val HOUR = 60 * MINUTE
        val A = SeenApp("a.exe", "A", "C:\\a.exe")
        val B = SeenApp("b.exe", "B", "C:\\b.exe")
    }
}
```

`SHARED_PC/apps/SeenApp.kt`:

```kotlin
package com.msmobile.usagesync.apps

import androidx.room.Entity
import androidx.room.PrimaryKey

/** [app] is the file name in lower case, such as "chrome.exe". It stays the same when an update moves the file. */
@Entity(tableName = "seen_app")
data class SeenApp(@PrimaryKey val app: String, val name: String, val path: String)
```

`SHARED_PC/usage/UsageSignal.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp

/** Something Windows reported at [at]. */
sealed interface UsageSignal {
    val at: Long

    /** [app] is null while the desktop, the taskbar, Start or an overlay has the focus. */
    data class ForegroundChanged(override val at: Long, val app: SeenApp?) : UsageSignal
    data class Locked(override val at: Long) : UsageSignal
    data class Unlocked(override val at: Long) : UsageSignal
    data class DisplayOff(override val at: Long) : UsageSignal
    data class DisplayOn(override val at: Long) : UsageSignal

    /**
     * Sent every 10 seconds, to notice that nobody is there, the computer slept or the app was killed. [lastInput] is
     * when the mouse or keyboard was last used. A program that plays a video keeps the display on.
     */
    data class Tick(override val at: Long, val lastInput: Long, val isDisplayKeptOn: Boolean) : UsageSignal
}
```

`SHARED_PC/usage/UsageMonitor.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp

/** The only thing a desktop system has to provide for usage to be recorded. */
interface UsageMonitor {
    /** The app in use, or null when the window in use belongs to the system or is an overlay. */
    fun currentApp(): SeenApp?

    /** When the mouse, keyboard or touchscreen was last used. Never what was typed. */
    fun lastInput(): Long

    /** Whether a program asks for the display to stay on, as video players do. */
    fun isDisplayKeptOn(): Boolean

    /** Calls [onSignal] from any thread, starting with the app in use. */
    fun start(onSignal: (UsageSignal) -> Unit)
}
```

`SHARED_PC/usage/RecordedEventEntity.kt`:

```kotlin
package com.msmobile.usagesync.usage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recorded_event", indices = [Index("timestamp")])
data class RecordedEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val type: UsageEventType,
    val app: String = "",
)
```

`SHARED_PC/usage/RecorderDao.kt`:

```kotlin
package com.msmobile.usagesync.usage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.msmobile.usagesync.apps.SeenApp

@Dao
interface RecorderDao {
    @Insert
    suspend fun insert(event: RecordedEventEntity)

    /** Moves the newest event when it is a heartbeat already. Returns how many rows changed. */
    @Query(
        "UPDATE recorded_event SET timestamp = :at " +
            "WHERE id = (SELECT MAX(id) FROM recorded_event) AND type = 'HEARTBEAT'",
    )
    suspend fun moveHeartbeat(at: Long): Int

    @Query("SELECT * FROM recorded_event WHERE timestamp >= :from AND timestamp < :until ORDER BY timestamp, id")
    suspend fun events(from: Long, until: Long): List<RecordedEventEntity>

    @Query("DELETE FROM recorded_event WHERE timestamp < :before")
    suspend fun deleteEventsBefore(before: Long)

    @Query("SELECT * FROM seen_app")
    suspend fun apps(): List<SeenApp>

    @Upsert
    suspend fun upsertApp(app: SeenApp)
}
```

`SHARED_PC/usage/RecorderDatabase.kt`:

```kotlin
package com.msmobile.usagesync.usage

import androidx.room.Database
import androidx.room.RoomDatabase
import com.msmobile.usagesync.apps.SeenApp

/** What Windows reported. Separate from AppDatabase, which every platform shares. */
@Database(entities = [RecordedEventEntity::class, SeenApp::class], version = 1)
abstract class RecorderDatabase : RoomDatabase() {
    abstract fun recorderDao(): RecorderDao
}
```

`SHARED_PC/apps/SeenAppCatalog.kt`:

```kotlin
package com.msmobile.usagesync.apps

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.msmobile.usagesync.usage.RecorderDao
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import javax.swing.filechooser.FileSystemView

/** Every program seen in use on this computer. */
@Singleton
class SeenAppCatalog @Inject constructor(private val dao: RecorderDao) : AppCatalog {
    private val apps = ConcurrentHashMap<String, SeenApp>()

    suspend fun load() = dao.apps().forEach { apps[it.app] = it }

    suspend fun remember(app: SeenApp) {
        if (apps.put(app.app, app) != app) dao.upsertApp(app)
    }

    override fun name(app: String): String? = apps[app]?.name

    override fun icon(app: String): ImageBitmap? {
        val file = apps[app]?.path?.let(::File)?.takeIf { it.exists() } ?: return null
        val icon = FileSystemView.getFileSystemView().getSystemIcon(file, ICON_SIZE, ICON_SIZE) ?: return null
        val image = BufferedImage(icon.iconWidth, icon.iconHeight, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        icon.paintIcon(null, graphics, 0, 0)
        graphics.dispose()
        return image.toComposeImageBitmap()
    }

    private companion object {
        const val ICON_SIZE = 64
    }
}
```

`SHARED_PC/usage/UsageRecorder.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.apps.SeenAppCatalog
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes what Windows reports as the same events Android records. Time counts while the display is on, the session is
 * unlocked and somebody is there. Must be called from one coroutine at a time.
 */
@Singleton
class UsageRecorder @Inject constructor(
    private val dao: RecorderDao,
    private val catalog: SeenAppCatalog,
) {
    private var foreground: String? = null
    private var isLocked = false
    private var isDisplayOff = false
    private var isIdle = false
    private var lastSeen = 0L
    private val isCounting get() = !isLocked && !isDisplayOff && !isIdle

    /** STARTUP ends whatever an earlier run left open, at its last heartbeat. */
    suspend fun start(at: Long) {
        dao.deleteEventsBefore(at - RETENTION_MS)
        write(UsageEventType.STARTUP, at)
        lastSeen = at
    }

    suspend fun accept(signal: UsageSignal) {
        if (signal.at - lastSeen > SLEEP_GAP_MS) {
            write(UsageEventType.STARTUP, signal.at)
            resume(signal.at)
            lastSeen = signal.at
        }
        val previous = lastSeen
        lastSeen = signal.at
        when (signal) {
            is UsageSignal.ForegroundChanged -> onForegroundChanged(signal.app, signal.at)
            is UsageSignal.Locked -> {
                isLocked = true
                write(UsageEventType.LOCKED, signal.at)
            }
            is UsageSignal.Unlocked -> {
                isLocked = false
                write(UsageEventType.UNLOCKED, signal.at)
                resume(signal.at)
            }
            is UsageSignal.DisplayOff -> {
                isDisplayOff = true
                write(UsageEventType.CLOSE_ALL, signal.at)
            }
            is UsageSignal.DisplayOn -> {
                // Windows also reports the current state right after registering.
                if (!isDisplayOff) return
                isDisplayOff = false
                resume(signal.at)
            }
            is UsageSignal.Tick -> onTick(signal, previous)
        }
    }

    private suspend fun onTick(tick: UsageSignal.Tick, previous: Long) {
        val idleFrom = tick.lastInput + IDLE_LIMIT_MS
        val wasCounting = isCounting
        isIdle = tick.at > idleFrom && !tick.isDisplayKeptOn
        when {
            // Never before the previous signal: until then a video may have kept the display on.
            wasCounting && isIdle -> write(UsageEventType.CLOSE_ALL, maxOf(idleFrom, previous))
            !wasCounting && isCounting -> resume(tick.at)
            isCounting && foreground != null && dao.moveHeartbeat(tick.at) == 0 ->
                write(UsageEventType.HEARTBEAT, tick.at)
        }
    }

    private suspend fun onForegroundChanged(app: SeenApp?, at: Long) {
        if (app?.app == foreground) return
        app?.let { catalog.remember(it) }
        if (isCounting) foreground?.let { write(UsageEventType.PAUSED, at, it) }
        foreground = app?.app
        resume(at)
    }

    private suspend fun resume(at: Long) {
        if (isCounting) foreground?.let { write(UsageEventType.RESUMED, at, it) }
    }

    private suspend fun write(type: UsageEventType, at: Long, app: String = "") =
        dao.insert(RecordedEventEntity(timestamp = at, type = type, app = app))

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L

        /** The collector reads up to a week back. */
        const val RETENTION_MS = 30 * DAY_MS

        const val IDLE_LIMIT_MS = 5 * 60 * 1000L

        /** Ticks come every 10 seconds, so a longer silence means the computer was asleep. */
        const val SLEEP_GAP_MS = 3 * 60 * 1000L
    }
}
```

`SHARED_PC/usage/RecordedUsageEventSource.kt`:

```kotlin
package com.msmobile.usagesync.usage

import javax.inject.Inject

class RecordedUsageEventSource @Inject constructor(
    private val dao: RecorderDao,
) : UsageEventSource {
    override suspend fun events(from: Long, until: Long): List<UsageEvent> =
        dao.events(from, until).map { UsageEvent(it.timestamp, it.type, it.app, activity = "") }

    /** Only apps the user opened are recorded in the first place. */
    override fun ignoredApps(apps: Set<String>): Set<String> = emptySet()
}
```

`SHARED_PC/usage/RecordingService.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenAppCatalog
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Records usage for as long as [run] is active. */
class RecordingService @Inject constructor(
    private val monitor: UsageMonitor,
    private val recorder: UsageRecorder,
    private val catalog: SeenAppCatalog,
    private val dateTimeProvider: DateTimeProvider,
) {
    suspend fun run() = coroutineScope {
        val signals = Channel<UsageSignal>(Channel.UNLIMITED)
        catalog.load()
        recorder.start(now())
        monitor.start { signals.trySend(it) }
        launch {
            while (true) {
                delay(TICK_MS)
                signals.send(UsageSignal.Tick(now(), monitor.lastInput(), monitor.isDisplayKeptOn()))
                // The app behind a window is not always known the moment it opens, so look again.
                signals.send(UsageSignal.ForegroundChanged(now(), monitor.currentApp()))
            }
        }
        for (signal in signals) recorder.accept(signal)
    }

    private fun now(): Long = dateTimeProvider.nowDate().time

    private companion object {
        const val TICK_MS = 10_000L
    }
}
```

- [ ] **Step 3: Listen to Windows (prototyped)**

`DESK/usage/PowerNotifications.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

/** The part of user32 that JNA doesn't declare. */
@Suppress("FunctionName") // Must match the Windows function.
interface PowerNotifications : StdCallLibrary {
    fun RegisterPowerSettingNotification(recipient: WinNT.HANDLE, setting: Guid.GUID, flags: Int): Pointer?

    companion object {
        val INSTANCE: PowerNotifications =
            Native.load("user32", PowerNotifications::class.java, W32APIOptions.DEFAULT_OPTIONS)

        /** GUID_CONSOLE_DISPLAY_STATE: 0 is off, 1 is on, 2 is dimmed. */
        val DISPLAY_STATE = Guid.GUID("{6FE69556-704A-47A0-8F24-C28D936FDA47}")
    }
}
```

`DESK/apps/ForegroundAppReader.kt`:

```kotlin
package com.msmobile.usagesync.apps

import com.sun.jna.Memory
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.Version
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.io.File
import javax.inject.Inject

/** Finds the program behind the window in use, or nothing when that window is not an app the user opened. */
class ForegroundAppReader @Inject constructor() {
    fun read(): SeenApp? =
        User32.INSTANCE.GetForegroundWindow()?.takeIf(User32.INSTANCE::IsWindowVisible)?.let(::appOf)

    /** [window] may still be invisible: Windows brings a new window to the front just before showing it. */
    fun appOf(window: HWND): SeenApp? {
        // A dialog counts for the app that opened it, even when another program draws it.
        val main = User32.INSTANCE.GetAncestor(window, WinUser.GA_ROOTOWNER) ?: window
        if (isPartOfWindows(main)) return null
        if (processId(main) == ProcessHandle.current().pid().toInt()) return OWN_APP
        val path = processPath(main) ?: return null
        val isStoreApp = File(path).name.equals(STORE_APP_FRAME, ignoreCase = true)
        // A Store app that is still opening has only the frame.
        val file = File(if (isStoreApp) storeAppPath(main) ?: return null else path)
        return SeenApp(file.name.lowercase(), description(file.path) ?: file.nameWithoutExtension, file.path)
    }

    /**
     * Tells by the window, not by the program. Windows leaves tool windows out of the taskbar and Alt+Tab: overlays, the
     * desktop, the taskbar itself. Start, Search, notifications and the lock screen are bare core windows, while a Store
     * app always has a frame around its own.
     */
    private fun isPartOfWindows(window: HWND): Boolean {
        val style = User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE)
        val isTool = style and (WS_EX_TOOLWINDOW or WS_EX_NOACTIVATE) != 0 && style and WS_EX_APPWINDOW == 0
        return isTool || className(window) == CORE_WINDOW
    }

    /** Some Store apps run inside a frame that belongs to Windows: the app itself owns a window within it. */
    private fun storeAppPath(frame: HWND): String? {
        var path: String? = null
        val visitor = WinUser.WNDENUMPROC { child, _ ->
            path = processPath(child)?.takeUnless { File(it).name.equals(STORE_APP_FRAME, ignoreCase = true) }
            path == null
        }
        User32.INSTANCE.EnumChildWindows(frame, visitor, null)
        return path
    }

    private fun className(window: HWND): String {
        val buffer = CharArray(256)
        return String(buffer, 0, User32.INSTANCE.GetClassName(window, buffer, buffer.size).coerceAtLeast(0))
    }

    private fun processId(window: HWND): Int =
        IntByReference().also { User32.INSTANCE.GetWindowThreadProcessId(window, it) }.value

    private fun processPath(window: HWND): String? {
        val access = WinNT.PROCESS_QUERY_LIMITED_INFORMATION
        val process = Kernel32.INSTANCE.OpenProcess(access, false, processId(window)) ?: return null
        return try {
            val buffer = CharArray(1024)
            val length = IntByReference(buffer.size)
            val found = Kernel32.INSTANCE.QueryFullProcessImageName(process, 0, buffer, length)
            if (found) String(buffer, 0, length.value) else null
        } finally {
            Kernel32.INSTANCE.CloseHandle(process)
        }
    }

    /** The name shown in Task Manager, such as "Google Chrome". */
    private fun description(path: String): String? {
        val api = Version.INSTANCE
        val size = api.GetFileVersionInfoSize(path, IntByReference())
        if (size == 0) return null
        val info = Memory(size.toLong())
        if (!api.GetFileVersionInfo(path, 0, size, info)) return null

        val value = PointerByReference()
        val length = IntByReference()
        if (!api.VerQueryValue(info, "\\VarFileInfo\\Translation", value, length) || length.value < 4) return null
        val language = value.value.getShort(0).toInt() and 0xffff
        val codePage = value.value.getShort(2).toInt() and 0xffff
        val key = "\\StringFileInfo\\%04x%04x\\FileDescription".format(language, codePage)
        if (!api.VerQueryValue(info, key, value, length) || length.value == 0) return null
        return value.value.getWideString(0).trim().ifEmpty { null }
    }

    private companion object {
        const val STORE_APP_FRAME = "ApplicationFrameHost.exe"
        const val CORE_WINDOW = "Windows.UI.Core.CoreWindow"
        const val WS_EX_TOOLWINDOW = 0x00000080
        const val WS_EX_APPWINDOW = 0x00040000
        const val WS_EX_NOACTIVATE = 0x08000000

        /** Run from Gradle, this app's program is java.exe. */
        val OWN_APP = SeenApp("usagesync.exe", "UsageSync", ProcessHandle.current().info().command().orElse(""))
    }
}
```

`DESK/usage/WindowsUsageMonitor.kt`:

```kotlin
package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.ForegroundAppReader
import com.msmobile.usagesync.apps.SeenApp
import com.msmobile.usagesync.util.DateTimeProvider
import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.PowrProf
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.platform.win32.Wtsapi32
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.thread

/** Turns Windows notifications into [UsageSignal]s. Windows delivers them to the thread that registered for them. */
@Singleton
class WindowsUsageMonitor @Inject constructor(
    private val reader: ForegroundAppReader,
    private val dateTimeProvider: DateTimeProvider,
) : UsageMonitor {
    // Windows keeps only a native pointer to these, so they must stay referenced here or they are garbage collected.
    private var windowProcedure: WinUser.WindowProc? = null
    private var foregroundHook: WinUser.WinEventProc? = null

    override fun currentApp(): SeenApp? = reader.read()

    /** Windows counts in milliseconds since it started, in 32 bits. Subtracting is right even after an overflow. */
    override fun lastInput(): Long {
        val info = WinUser.LASTINPUTINFO()
        check(User32.INSTANCE.GetLastInputInfo(info)) { "GetLastInputInfo failed: ${Kernel32.INSTANCE.GetLastError()}" }
        return now() - (Kernel32.INSTANCE.GetTickCount() - info.dwTime)
    }

    override fun isDisplayKeptOn(): Boolean = Memory(Int.SIZE_BYTES.toLong()).use { state ->
        val status = PowrProf.INSTANCE
            .CallNtPowerInformation(SYSTEM_EXECUTION_STATE, null, 0, state, Int.SIZE_BYTES)
        check(status == 0) { "CallNtPowerInformation failed: $status" }
        state.getInt(0) and ES_DISPLAY_REQUIRED != 0
    }

    override fun start(onSignal: (UsageSignal) -> Unit) {
        thread(name = "windows-events", isDaemon = true) {
            registerWindow(onSignal)
            registerForegroundHook(onSignal)
            onSignal(UsageSignal.ForegroundChanged(now(), currentApp()))

            val message = WinUser.MSG()
            while (User32.INSTANCE.GetMessage(message, null, 0, 0) > 0) {
                User32.INSTANCE.TranslateMessage(message)
                User32.INSTANCE.DispatchMessage(message)
            }
        }
    }

    private fun registerForegroundHook(onSignal: (UsageSignal) -> Unit) {
        val hook = WinUser.WinEventProc { _, _, window, _, _, _, _ ->
            onSignal(UsageSignal.ForegroundChanged(now(), window?.let(reader::appOf)))
        }
        foregroundHook = hook
        val handle = User32.INSTANCE.SetWinEventHook(
            EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_FOREGROUND, null, hook, 0, 0, WINEVENT_OUTOFCONTEXT,
        )
        checkNotNull(handle) { "SetWinEventHook failed: ${Kernel32.INSTANCE.GetLastError()}" }
    }

    /** A window that is never shown, because lock and display changes are sent to windows. */
    private fun registerWindow(onSignal: (UsageSignal) -> Unit) {
        val procedure = object : WinUser.WindowProc {
            override fun callback(window: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT {
                signalOf(message, wParam.toInt(), lParam)?.let(onSignal)
                return User32.INSTANCE.DefWindowProc(window, message, wParam, lParam)
            }
        }
        windowProcedure = procedure
        val module = Kernel32.INSTANCE.GetModuleHandle(null)
        val windowClass = WinUser.WNDCLASSEX().apply {
            hInstance = module
            lpfnWndProc = procedure
            lpszClassName = WINDOW_CLASS
        }
        User32.INSTANCE.RegisterClassEx(windowClass)
        val window = User32.INSTANCE.CreateWindowEx(0, WINDOW_CLASS, "", 0, 0, 0, 0, 0, null, null, module, null)
        checkNotNull(window) { "CreateWindowEx failed: ${Kernel32.INSTANCE.GetLastError()}" }
        Wtsapi32.INSTANCE.WTSRegisterSessionNotification(window, Wtsapi32.NOTIFY_FOR_THIS_SESSION)
        PowerNotifications.INSTANCE.RegisterPowerSettingNotification(window, PowerNotifications.DISPLAY_STATE, 0)
    }

    /** Display changes are the only power setting registered, so its GUID needs no check. */
    private fun signalOf(message: Int, wParam: Int, lParam: LPARAM): UsageSignal? = when {
        message == WM_WTSSESSION_CHANGE && wParam == WTS_SESSION_LOCK -> UsageSignal.Locked(now())
        message == WM_WTSSESSION_CHANGE && wParam == WTS_SESSION_UNLOCK -> UsageSignal.Unlocked(now())
        message == WM_POWERBROADCAST && wParam == PBT_POWERSETTINGCHANGE -> {
            val isOff = Pointer(lParam.toLong()).getInt(POWER_SETTING_DATA_OFFSET) == 0
            if (isOff) UsageSignal.DisplayOff(now()) else UsageSignal.DisplayOn(now())
        }
        else -> null
    }

    private fun now(): Long = dateTimeProvider.nowDate().time

    private companion object {
        const val WINDOW_CLASS = "UsageSyncEvents"
        const val EVENT_SYSTEM_FOREGROUND = 0x0003
        const val WINEVENT_OUTOFCONTEXT = 0x0000
        const val WM_POWERBROADCAST = 0x0218
        const val PBT_POWERSETTINGCHANGE = 0x8013
        const val WM_WTSSESSION_CHANGE = 0x02B1
        const val WTS_SESSION_LOCK = 0x7
        const val WTS_SESSION_UNLOCK = 0x8
        const val SYSTEM_EXECUTION_STATE = 16
        const val ES_DISPLAY_REQUIRED = 0x2

        /** POWERBROADCAST_SETTING: a 16-byte GUID and a 4-byte length come before the value. */
        const val POWER_SETTING_DATA_OFFSET = 20L
    }
}
```

- [ ] **Step 4: Describe this computer**

(prototyped)

`DESK/AppDirectories.kt`:

```kotlin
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
```

`DESK/device/WindowsDeviceIdentity.kt`:

```kotlin
class WindowsDeviceIdentity @Inject constructor(directories: AppDirectories) : DeviceIdentity {
    /** The ID Windows got when it was installed. A development build must not write to the real files. */
    override val rawId: String = Advapi32Util.registryGetStringValue(
        WinReg.HKEY_LOCAL_MACHINE,
        "SOFTWARE\\Microsoft\\Cryptography",
        "MachineGuid",
        WinNT.KEY_READ or WinNT.KEY_WOW64_64KEY,
    ) + if (directories.isInstalled) "" else "-dev"

    override val defaultName: String = System.getenv("COMPUTERNAME") ?: "Windows"
    override val kind = DeviceKind.COMPUTER
}
```

`DESK/device/WindowsDeviceChecks.kt`:

```kotlin
/** Windows needs no permission to see the window in use and doesn't stop background apps. */
class WindowsDeviceChecks @Inject constructor() : DeviceChecks {
    override val needsSetup = false
    override fun hasUsageAccess() = true
    override fun isBatteryUnrestricted() = true
    override fun hasAutomaticTime() = true
    override fun isXiaomi() = false
}
```

`DESK/AutoStart.kt`:

```kotlin
/** Opens the app when the user signs in to Windows. Only an installed app has a file to open. */
class AutoStart @Inject constructor() {
    private val command = System.getProperty("jpackage.app-path")?.let { "\"$it\" $BACKGROUND" }
    val isAvailable = command != null

    fun isEnabled(): Boolean = Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME)

    fun setEnabled(isEnabled: Boolean) = when {
        isEnabled && command != null ->
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME, command)
        isEnabled() -> Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, NAME)
        else -> Unit
    }

    companion object {
        /** Starts without opening the window. */
        const val BACKGROUND = "--background"
        private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        private const val NAME = "UsageSync"
    }
}
```

- [ ] **Step 5: Put the shared widget on the desktop (prototyped)**

`DESK/widget/WidgetPlacement.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.WindowPosition
import com.msmobile.usagesync.AppDirectories
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.path.exists
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream

/** Whether the widget is on the desktop, and where. Android's launcher remembers the same for its widgets. */
@Singleton
class WidgetPlacement @Inject constructor(directories: AppDirectories) {
    private val file = directories.data.resolve("widget.properties")
    private val saved = Properties().apply { if (file.exists()) file.inputStream().use(::load) }

    var isShown by mutableStateOf(saved.getProperty("shown").toBoolean())
        private set

    val window = DialogState(
        position = position(),
        size = DpSize(number("width", 300f).dp, number("height", 160f).dp),
    )

    fun show(isShown: Boolean) {
        this.isShown = isShown
        save()
    }

    fun save() {
        saved.setProperty("shown", isShown.toString())
        saved.setProperty("x", window.position.x.value.toString())
        saved.setProperty("y", window.position.y.value.toString())
        saved.setProperty("width", window.size.width.value.toString())
        saved.setProperty("height", window.size.height.value.toString())
        file.outputStream().use { saved.store(it, null) }
    }

    private fun position(): WindowPosition {
        val x = number("x", Float.NaN)
        val y = number("y", Float.NaN)
        return if (x.isNaN() || y.isNaN()) WindowPosition.PlatformDefault else WindowPosition(x.dp, y.dp)
    }

    private fun number(name: String, default: Float): Float = saved.getProperty(name)?.toFloatOrNull() ?: default
}
```

`DESK/widget/WidgetWindow.kt`:

```kotlin
package com.msmobile.usagesync.widget

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.DialogState
import androidx.compose.ui.window.DialogWindow
import com.msmobile.usagesync.today.TodayUiState
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Window

/** The shared widget in a window without a frame. It moves by dragging and is resized at its edges. */
@Composable
fun WidgetWindow(state: TodayUiState, opacity: Int, window: DialogState, onOpen: (WidgetTarget) -> Unit) {
    DialogWindow(onCloseRequest = {}, state = window, title = "UsageSync", undecorated = true, transparent = true) {
        val frame = this.window
        LaunchedEffect(frame) { frame.attachToDesktop() }
        val drag = Modifier.pointerInput(Unit) {
            var grip = Point()
            detectDragGestures(
                onDragStart = {
                    val mouse = MouseInfo.getPointerInfo().location
                    grip = Point(mouse.x - frame.x, mouse.y - frame.y)
                },
            ) { change, _ ->
                change.consume()
                val mouse = MouseInfo.getPointerInfo().location
                frame.setLocation(mouse.x - grip.x, mouse.y - grip.y)
            }
        }
        CompositionLocalProvider(LocalWidgetClick provides onOpen) {
            Box(Modifier.fillMaxSize().then(drag)) { TotalsWidgetContent(state, window.size, opacity) }
        }
    }
}

/** "Show desktop" hides every window except those the desktop owns. */
private fun Window.attachToDesktop() {
    val desktop = User32.INSTANCE.FindWindow("Progman", null) ?: return
    User32.INSTANCE.SetWindowLongPtr(HWND(Native.getWindowPointer(this)), GWLP_HWNDPARENT, desktop.pointer)
}

private const val GWLP_HWNDPARENT = -8
```

`DESK/platform/DesktopPlatform.kt`:

```kotlin
package com.msmobile.usagesync.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.TrayState
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.widget.WidgetPlacement
import javax.inject.Inject

class DesktopPlatform @Inject constructor(
    private val tray: TrayState,
    private val placement: WidgetPlacement,
) : Platform {
    /** Nothing in Windows needs to be allowed, so no screen offers this. */
    override fun open(page: SystemPage) = Unit

    override suspend fun addWidget() = placement.show(true)

    override fun showMessage(text: String) = tray.sendNotification(Notification("UsageSync", text))

    /** The browser shows Google's consent page. */
    @Composable
    override fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (Consent) -> Unit = {}
}
```

- [ ] **Step 6: Refresh in the background.** `SHARED_PC/refresh/RefreshLoop.kt`, with the policy both platforms use:

```kotlin
/** Does what WorkManager does on Android: refreshes periodically, when asked, and again after a network error. */
@Singleton
class RefreshLoop @Inject constructor(private val refresher: Refresher) : RefreshScheduler {
    private val requests = Channel<Unit>(Channel.CONFLATED)

    override fun refreshNow() {
        requests.trySend(Unit)
    }

    suspend fun run() {
        var attempt = 0
        while (true) {
            val shouldRetry = RefreshPolicy.shouldRetry(refresher.refresh(), attempt)
            attempt = if (shouldRetry) attempt + 1 else 0
            withTimeoutOrNull(if (shouldRetry) RefreshPolicy.RETRY_DELAY else RefreshPolicy.PERIOD) { requests.receive() }
        }
    }
}
```

- [ ] **Step 7: Wire it up.** `DESK/di/DesktopModule.kt`. Until Task 7, Drive always answers that nobody is signed in, which the app already handles:

```kotlin
@Module(includes = [SharedModule::class])
interface DesktopModule {
    @Binds fun usageMonitor(monitor: WindowsUsageMonitor): UsageMonitor
    @Binds fun usageEventSource(source: RecordedUsageEventSource): UsageEventSource
    @Binds fun appCatalog(catalog: SeenAppCatalog): AppCatalog
    @Binds fun deviceChecks(checks: WindowsDeviceChecks): DeviceChecks
    @Binds fun deviceIdentity(identity: WindowsDeviceIdentity): DeviceIdentity
    @Binds fun refreshScheduler(loop: RefreshLoop): RefreshScheduler
    @Binds fun platform(platform: DesktopPlatform): Platform

    companion object {
        /** The widget follows the totals by itself. */
        @Provides fun widgetUpdater() = WidgetUpdater { }

        @Provides @Singleton fun trayState() = TrayState()

        @Provides
        fun logger() = Logger { message, cause ->
            System.err.println(message)
            cause?.printStackTrace()
        }

        @Provides
        fun appDatabase(directories: AppDirectories): RoomDatabase.Builder<AppDatabase> =
            Room.databaseBuilder<AppDatabase>(directories.data.resolve("usagesync.db").toString())
                .setDriver(BundledSQLiteDriver())

        @Provides
        @Singleton
        fun recorderDao(directories: AppDirectories): RecorderDao =
            Room.databaseBuilder<RecorderDatabase>(directories.data.resolve("usage_events.db").toString())
                .setDriver(BundledSQLiteDriver())
                .build()
                .recorderDao()

        @Provides
        fun accessTokenProvider(): AccessTokenProvider = object : AccessTokenProvider {
            override suspend fun token(): String = throw DriveAuthException()
            override suspend fun invalidate(token: String) = Unit
        }

        @Provides
        fun driveSignIn(): DriveSignIn = object : DriveSignIn {
            override suspend fun connect(): Consent? = throw IOException("Not available yet")
        }
    }
}
```

`DESK/di/DesktopComponent.kt`:

```kotlin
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
```

`DESK/DesktopMain.kt` (`:shared` already has a `Main.kt` in this package, and the class names would clash). New strings, in both languages: `tray_open` (Open / Abrir), `tray_refresh` (Refresh / Atualizar), `tray_widget` (Show widget / Mostrar widget), `tray_autostart` (Open at sign-in / Abrir ao entrar no Windows), `tray_quit` (Quit / Sair).

```kotlin
package com.msmobile.usagesync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.msmobile.usagesync.di.DaggerDesktopComponent
import com.msmobile.usagesync.di.DesktopComponent
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.tray_autostart
import com.msmobile.usagesync.resources.tray_open
import com.msmobile.usagesync.resources.tray_quit
import com.msmobile.usagesync.resources.tray_refresh
import com.msmobile.usagesync.resources.tray_widget
import com.msmobile.usagesync.resources.widget_today
import com.msmobile.usagesync.ui.theme.PhoneOchre
import com.msmobile.usagesync.ui.theme.TabletBlue
import com.msmobile.usagesync.widget.WidgetTarget
import com.msmobile.usagesync.widget.WidgetWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

fun main(args: Array<String>) {
    val directories = AppDirectories.current()
    val lockFile = directories.data.resolve("lock")
    // Two running copies would record everything twice. An unreferenced channel is closed, so keep it for the whole run.
    FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
        if (channel.tryLock() != null) runApp(directories, isWindowOpen = AutoStart.BACKGROUND !in args)
    }
}

private fun runApp(directories: AppDirectories, isWindowOpen: Boolean) {
    val component = DaggerDesktopComponent.factory().create(directories)
    val placement = component.widgetPlacement()
    val model = component.widgetModel()
    application {
        LaunchedEffect(Unit) { withContext(Dispatchers.Default) { component.recordingService().run() } }
        LaunchedEffect(Unit) { withContext(Dispatchers.Default) { component.refreshLoop().run() } }
        LaunchedEffect(Unit) {
            snapshotFlow { placement.window.position to placement.window.size }.drop(1).collectLatest {
                delay(500) // Dragging changes it many times.
                placement.save()
            }
        }
        val content by remember { model.content }.collectAsState(null)
        var isOpen by remember { mutableStateOf(isWindowOpen) }
        var openApps by remember { mutableStateOf(false) }
        var timesOpened by remember { mutableIntStateOf(0) }
        val open: () -> Unit = {
            isOpen = true
            timesOpened++
        }

        if (isOpen) {
            val windowState = rememberWindowState()
            Window(onCloseRequest = { isOpen = false }, state = windowState, title = "UsageSync", icon = TrayIcon) {
                // The window may already be open, but minimized or behind others.
                LaunchedEffect(timesOpened) {
                    windowState.isMinimized = false
                    window.toFront()
                }
                Main(component, component.platform(), openApps, onAppsOpened = { openApps = false })
            }
        }
        content?.takeIf { placement.isShown }?.let {
            WidgetWindow(it.state, it.opacity, placement.window, onOpen = { target ->
                openApps = target == WidgetTarget.APPS
                open()
            })
        }
        AppTray(component, total = content?.state?.combined, onOpen = open)
    }
}

@Composable
private fun ApplicationScope.AppTray(component: DesktopComponent, total: String?, onOpen: () -> Unit) {
    val autoStart = remember { component.autoStart() }
    val placement = component.widgetPlacement()
    var opensAtLogin by remember { mutableStateOf(autoStart.isEnabled()) }
    val open = stringResource(Res.string.tray_open)
    val refresh = stringResource(Res.string.tray_refresh)
    val widget = stringResource(Res.string.tray_widget)
    val atSignIn = stringResource(Res.string.tray_autostart)
    val quit = stringResource(Res.string.tray_quit)
    Tray(
        icon = TrayIcon,
        state = component.trayState(),
        tooltip = "${stringResource(Res.string.widget_today)}: ${total ?: "…"}",
        onAction = onOpen,
        menu = {
            Item(open, onClick = onOpen)
            Item(refresh, onClick = component.refreshLoop()::refreshNow)
            CheckboxItem(widget, checked = placement.isShown, onCheckedChange = placement::show)
            if (autoStart.isAvailable) {
                CheckboxItem(atSignIn, checked = opensAtLogin, onCheckedChange = {
                    autoStart.setEnabled(it)
                    opensAtLogin = autoStart.isEnabled()
                })
            }
            Item(quit, onClick = ::exitApplication)
        },
    )
}

/** The overlapping phone and tablet from the logo. */
private object TrayIcon : Painter() {
    override val intrinsicSize = Size(32f, 32f)

    override fun DrawScope.onDraw() {
        val shape = CornerRadius(size.width * 0.12f)
        drawRoundRect(TabletBlue, Offset(size.width * 0.3f, 0f), Size(size.width * 0.7f, size.height * 0.8f), shape)
        drawRoundRect(PhoneOchre, Offset(0f, size.height * 0.3f), Size(size.width * 0.45f, size.height * 0.7f), shape)
    }
}
```

- [ ] **Step 8: Run `./gradlew :shared:jvmTest :desktop:run`.** Expected: the tests PASS, the onboarding goes from welcome to Drive to the widget, the widget appears after "Add widget", and the total in the tray grows after **Refresh**. Go through each screen at about 400, 700 and 1400 px wide, in light and dark. Anything that looks wrong is fixed in the shared screen.

- [ ] **Step 9: Check what tests can't**, with the total read before and after each one:

| Do | Expected |
|---|---|
| Lock for 3 minutes, unlock | Those minutes are not counted |
| Let the display turn off for 3 minutes | Not counted |
| Sleep for 10 minutes, wake up | Not counted |
| Leave the PC for 10 minutes with the display on | 5 minutes are counted |
| Watch a video in the browser for 10 minutes without touching anything | All 10 minutes are counted |
| Do the same with music and no video | Note the result: it counts only if the player keeps the display on |
| End the process in Task Manager, wait 5 minutes, start it again | At most 10 seconds are lost, and the 5 minutes are not counted |
| Use Calculator, Settings, a game in full screen and an app running as administrator | `usage_events.db` has each one's own name, not `applicationframehost.exe` |
| Start it twice | The second copy closes |
| Drag the widget, resize it small and large, restart the app | It moves, switches between both layouts and comes back where it was |
| Click the widget | The window opens on the list of apps |

- [ ] **Step 10: Add `:desktop:compileKotlin` to the CI command**, so that a change in `:shared` can't break Windows unnoticed.
- [ ] **Step 11: Commit** `Add a Windows app that records usage` and open the PR.

---

### Task 7: Google sign-in and sync on Windows

Needs Task 1 to have passed and Task 2 to be on every Android device. The sign-in itself is plain Kotlin and goes to `SHARED_PC`; Windows only encrypts the token.

- [x] **Step 1: Give the build the OAuth client.** In `desktop/build.gradle.kts`, reading the environment first and then `local.properties`, which git ignores:

```kotlin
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
```

`desktop/src/main/resources/oauth.properties`:

```properties
clientId=${clientId}
clientSecret=${clientSecret}
```

Google doesn't treat this secret as confidential, but it stays out of git so that nobody else's build uses this project's quota.

- [x] **Step 2: Write the sign-in's test, then the sign-in (prototyped).** `./gradlew :shared:jvmTest`: first a compilation failure, then 9 more tests PASS.

`shared/src/jvmTest/kotlin/PKG/drive/DesktopAuthorizationTest.kt`:

```kotlin
package com.msmobile.usagesync.drive

import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

class DesktopAuthorizationTest {
    private val google = MockWebServer()
    private val http = OkHttpClient()
    private val vault = FakeVault()

    @Before
    fun start() = google.start()

    @After
    fun stop() = google.close()

    @Test
    fun `connecting stores the refresh token and gives an access token`() = runBlocking {
        google.enqueue(reply("""{"access_token":"access","expires_in":3600,"refresh_token":"refresh"}"""))
        val authorization = createAuthorization { "code=abc&state=$it" }

        assertNull(authorization.connect())
        assertEquals("refresh", vault.token)
        assertEquals("access", authorization.token())
        val sent = google.takeRequest().body!!.utf8()
        assertTrue(sent, "code=abc" in sent && "code_verifier=" in sent && "grant_type=authorization_code" in sent)
    }

    @Test
    fun `refusing consent stores nothing`() {
        val authorization = createAuthorization { "error=access_denied&state=$it" }
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
        assertNull(vault.token)
    }

    @Test
    fun `a code that Google rejects fails and keeps the old token`() {
        vault.token = "old"
        google.enqueue(MockResponse(code = 400, body = """{"error":"invalid_grant"}"""))
        val authorization = createAuthorization { "code=abc&state=$it" }
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
        assertEquals("old", vault.token)
    }

    @Test
    fun `an answer to another sign-in is ignored`() {
        val authorization = createAuthorization { "code=abc&state=other" }
        assertNull(runBlocking { withTimeoutOrNull(1.seconds) { authorization.connect() ?: "connected" } })
        assertEquals(0, google.requestCount)
    }

    @Test
    fun `cancelling stops waiting for the browser`() = runBlocking {
        val opened = CompletableDeferred<Unit>()
        val authorization = createAuthorizationWith(openBrowser = { opened.complete(Unit) })
        val connecting = launch { authorization.connect() }
        opened.await()
        withTimeout(5.seconds) { connecting.cancelAndJoin() }
    }

    @Test
    fun `a build without a client never opens the browser`() {
        val authorization = createAuthorizationWith(clientId = "", openBrowser = { error("opened $it") })
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
    }

    @Test
    fun `an invalidated token is refreshed`() = runBlocking {
        vault.token = "refresh"
        google.enqueue(reply("""{"access_token":"one","expires_in":3600}"""))
        google.enqueue(reply("""{"access_token":"two","expires_in":3600}"""))
        val authorization = createAuthorization()

        assertEquals("one", authorization.token())
        assertEquals("one", authorization.token())
        authorization.invalidate("one")
        assertEquals("two", authorization.token())
    }

    @Test
    fun `revoked access asks the user to sign in again`() {
        vault.token = "refresh"
        google.enqueue(MockResponse(code = 400, body = """{"error":"invalid_grant"}"""))
        assertThrows(DriveAuthException::class.java) { runBlocking { createAuthorization().token() } }
        assertNull(vault.token)
    }

    @Test
    fun `never connected asks the user to sign in`() {
        assertThrows(DriveAuthException::class.java) { runBlocking { createAuthorization().token() } }
    }

    private fun reply(body: String) = MockResponse(body = body)

    /** The fake browser returns to the app at once with the query [answer] gives for the state. */
    private fun createAuthorization(answer: (state: String) -> String = { "" }) = createAuthorizationWith(
        openBrowser = { address ->
            val url = address.toHttpUrl()
            val redirect = "${url.queryParameter("redirect_uri")}/?${answer(url.queryParameter("state")!!)}"
            thread { http.newCall(Request.Builder().url(redirect).build()).execute().close() }
        },
    )

    private fun createAuthorizationWith(clientId: String = "id", openBrowser: (String) -> Unit) = DesktopAuthorization(
        http = http,
        client = OAuthClient(clientId, "secret", google.url("/auth"), google.url("/token")),
        vault = vault,
        dateTimeProvider = DateTimeProvider(),
        dispatcher = Dispatchers.IO,
        openBrowser = openBrowser,
    )

    private class FakeVault : TokenVault {
        var token: String? = null
        override fun read() = token
        override fun write(refreshToken: String) {
            token = refreshToken
        }
        override fun clear() {
            token = null
        }
    }
}
```

`SHARED_PC/drive/OAuthClient.kt`:

```kotlin
package com.msmobile.usagesync.drive

import okhttp3.HttpUrl

/** The OAuth client of type "Desktop app". Google doesn't treat [secret] as confidential for this type. */
data class OAuthClient(val id: String, val secret: String, val authUrl: HttpUrl, val tokenUrl: HttpUrl)
```

`SHARED_PC/drive/TokenVault.kt`:

```kotlin
package com.msmobile.usagesync.drive

/** Keeps the refresh token between runs. */
interface TokenVault {
    fun read(): String?
    fun write(refreshToken: String)
    fun clear()
}
```

`SHARED_PC/drive/LoopbackReceiver.kt`:

```kotlin
package com.msmobile.usagesync.drive

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.channels.ClosedByInterruptException
import java.nio.channels.ServerSocketChannel

/** Waits on this computer for the browser to come back from Google's consent page. */
class LoopbackReceiver : Closeable {
    // The socket of a channel, because interrupting the thread ends its wait. A plain ServerSocket would go on waiting.
    private val server = ServerSocketChannel.open().bind(InetSocketAddress(HOST, 0)).socket().apply { soTimeout = TIMEOUT_MS }
    val redirectUri = "http://$HOST:${server.localPort}"

    /** The code Google sent for [state], or null when the user refused. Throws IOException after five minutes. */
    fun awaitCode(state: String): String? {
        while (true) {
            // Anything else, such as the browser asking for an icon, is answered and skipped.
            val url = answerNext() ?: continue
            if (url.queryParameter("state") == state) return url.queryParameter("code")
        }
    }

    private fun answerNext(): HttpUrl? = accept().use { socket ->
        socket.soTimeout = READ_TIMEOUT_MS
        try {
            val request = socket.getInputStream().bufferedReader().readLine().orEmpty()
            val body = "You can close this tab and go back to UsageSync."
            socket.getOutputStream().write(
                "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                    .encodeToByteArray(),
            )
            "$redirectUri${request.split(' ').getOrNull(1).orEmpty()}".toHttpUrlOrNull()
        } catch (_: IOException) {
            null
        }
    }

    private fun accept(): Socket = try {
        server.accept()
    } catch (_: ClosedByInterruptException) {
        throw InterruptedException()
    }

    override fun close() = server.close()

    private companion object {
        const val HOST = "127.0.0.1"
        const val TIMEOUT_MS = 5 * 60 * 1000
        const val READ_TIMEOUT_MS = 5_000
    }
}
```

`SHARED_PC/drive/DesktopAuthorization.kt`:

```kotlin
package com.msmobile.usagesync.drive

import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Signs in through the browser, as Google requires for desktop apps, and keeps the access token fresh. */
class DesktopAuthorization(
    private val http: OkHttpClient,
    private val client: OAuthClient,
    private val vault: TokenVault,
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcher: CoroutineDispatcher,
    private val openBrowser: (String) -> Unit,
) : AccessTokenProvider, DriveSignIn {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var current: AccessToken? = null

    override suspend fun token(): String {
        current?.takeIf { it.expiresAt > now() }?.let { return it.value }
        val refreshToken = withContext(dispatcher) { vault.read() } ?: throw DriveAuthException()
        return try {
            request("grant_type" to "refresh_token", "refresh_token" to refreshToken).accessToken
        } catch (e: DriveAuthException) {
            withContext(dispatcher) { vault.clear() }
            throw e
        }
    }

    override suspend fun invalidate(token: String) {
        if (current?.value == token) current = null
    }

    /** The whole sign-in happens in the browser, so there is never a consent screen left to show. */
    override suspend fun connect(): Consent? {
        if (client.id.isEmpty()) throw IOException("This build has no OAuth client")
        val verifier = randomText()
        val state = randomText()
        LoopbackReceiver().use { receiver ->
            openBrowser(consentUrl(receiver.redirectUri, verifier, state))
            val code = runInterruptible(dispatcher) { receiver.awaitCode(state) } ?: throw IOException("The user refused")
            val reply = try {
                request(
                    "grant_type" to "authorization_code",
                    "code" to code,
                    "code_verifier" to verifier,
                    "redirect_uri" to receiver.redirectUri,
                )
            } catch (e: DriveAuthException) {
                throw IOException("Google didn't accept the code", e)
            }
            val refreshToken = reply.refreshToken ?: throw IOException("Google sent no refresh token")
            withContext(dispatcher) { vault.write(refreshToken) }
        }
        return null
    }

    private fun consentUrl(redirectUri: String, verifier: String, state: String): String = client.authUrl.newBuilder()
        .addQueryParameter("client_id", client.id)
        .addQueryParameter("redirect_uri", redirectUri)
        .addQueryParameter("response_type", "code")
        .addQueryParameter("scope", "https://www.googleapis.com/auth/drive.appdata")
        .addQueryParameter("code_challenge", encode(MessageDigest.getInstance("SHA-256").digest(verifier.encodeToByteArray())))
        .addQueryParameter("code_challenge_method", "S256")
        .addQueryParameter("state", state)
        // Without it, Google may leave out the refresh token when access was granted before.
        .addQueryParameter("prompt", "consent")
        .build()
        .toString()

    private suspend fun request(vararg fields: Pair<String, String>): Reply = withContext(dispatcher) {
        val form = FormBody.Builder().add("client_id", client.id).add("client_secret", client.secret)
        fields.forEach { (name, value) -> form.add(name, value) }
        val request = Request.Builder().url(client.tokenUrl).post(form.build()).build()
        http.newCall(request).execute().use { response ->
            val body = response.body.string()
            // The user removed access, or the token or code expired.
            if (response.code == 400 && "invalid_grant" in body) throw DriveAuthException()
            if (!response.isSuccessful) throw IOException("Google returned HTTP ${response.code}")
            try {
                json.decodeFromString<Reply>(body)
            } catch (e: SerializationException) {
                throw IOException(e)
            }
        }
    }.also { current = AccessToken(it.accessToken, now() + (it.expiresIn - EXPIRY_MARGIN_S) * 1000) }

    private fun randomText(): String = encode(ByteArray(32).also(SecureRandom()::nextBytes))

    private fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun now(): Long = dateTimeProvider.nowDate().time

    private class AccessToken(val value: String, val expiresAt: Long)

    @Serializable
    private data class Reply(
        @SerialName("access_token") val accessToken: String,
        @SerialName("expires_in") val expiresIn: Long,
        @SerialName("refresh_token") val refreshToken: String? = null,
    )

    private companion object {
        const val EXPIRY_MARGIN_S = 60
    }
}
```

`DESK/drive/EncryptedTokenVault.kt`:

```kotlin
package com.msmobile.usagesync.drive

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.Win32Exception
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

/** Encrypted by Windows, so that only this Windows user can read it. */
class EncryptedTokenVault(private val file: Path) : TokenVault {
    override fun read(): String? = try {
        if (file.exists()) Crypt32Util.cryptUnprotectData(file.readBytes()).decodeToString() else null
    } catch (_: Win32Exception) {
        // Written by another Windows user or on another computer.
        null
    }

    override fun write(refreshToken: String) {
        Files.createDirectories(file.parent)
        file.writeBytes(Crypt32Util.cryptProtectData(refreshToken.encodeToByteArray()))
    }

    override fun clear() {
        file.deleteIfExists()
    }
}
```

- [x] **Step 3: Provide it.** In `DesktopModule`, replace the temporary `accessTokenProvider` and `driveSignIn` with the code below. The screens need no change: they already connect through `DriveSignIn`.

```kotlin
@Provides
@Singleton
fun desktopAuthorization(
    directories: AppDirectories,
    dateTimeProvider: DateTimeProvider,
    dispatcherProvider: DispatcherProvider,
): DesktopAuthorization {
    val values = Properties().apply {
        DesktopModule::class.java.getResourceAsStream("/oauth.properties")!!.use(::load)
    }
    return DesktopAuthorization(
        http = OkHttpClient(),
        client = OAuthClient(
            id = values.getProperty("clientId"),
            secret = values.getProperty("clientSecret"),
            authUrl = "https://accounts.google.com/o/oauth2/v2/auth".toHttpUrl(),
            tokenUrl = "https://oauth2.googleapis.com/token".toHttpUrl(),
        ),
        vault = EncryptedTokenVault(directories.data.resolve("drive.token")),
        dateTimeProvider = dateTimeProvider,
        dispatcher = dispatcherProvider.io,
        openBrowser = { Desktop.getDesktop().browse(URI(it)) },
    )
}

@Provides
fun accessTokenProvider(authorization: DesktopAuthorization): AccessTokenProvider = authorization

@Provides
fun driveSignIn(authorization: DesktopAuthorization): DriveSignIn = authorization
```

`DriveConnectViewModel` also cancels the earlier attempt when the user clicks Connect again, because they may have closed Google's page. One more test in `DriveConnectViewModelTest` covers it.

- [ ] **Step 4: Check it with a real account.** Expected: after connecting in the onboarding or the settings, the phone lists the PC under its own name within 15 minutes, both show the same combined total after refreshing, and time on both at once counts once. Then remove the app's access at `myaccount.google.com/connections`: the home screen offers to connect again after a refresh. That may also sign out the Android devices, so connect them again.

- [ ] **Step 5: Remove the development PC** on the phone (Settings, Other devices), or its time stays in the total.
- [ ] **Step 6: Commit** `Sync the Windows app through Google Drive` and open the PR.

---

### Task 8: Installer, CI and docs

- [ ] **Step 1: Describe the installer** in `compose.desktop.application`:

```kotlin
nativeDistributions {
    targetFormats(TargetFormat.Msi)
    packageName = "UsageSync"
    packageVersion = versionName // from version.properties, read as in :app
    vendor = "MSMOBILE"
    includeAllModules = true
    windows {
        iconFile.set(project.file("icon.ico"))
        menu = true
        perUserInstall = true
        // Never change it: Windows uses it to recognize an update.
        upgradeUuid = "ce4aecd2-abe7-4202-b899-9f3d29a7aa60"
    }
}
```

Create `desktop/icon.ico` (16 to 256 px) from the launcher icon. `jpackage` is not in Android Studio's JDK, so point `JAVA_HOME` at a full JDK 21 to package.

- [ ] **Step 2: Build and install it.** `./gradlew :desktop:packageMsi`, then install the file from `desktop/build/compose/binaries/main/msi/`. Expected: it starts from the Start menu, "Open at sign-in" survives a restart of Windows, and an MSI with a higher version updates it and keeps the history.

- [ ] **Step 3: Build it on CI.** Add to `pull-request-build.yml`, with the same checkout, JDK and cache steps as the existing job:

```yaml
  windows:
    name: Build Windows App
    runs-on: windows-latest
    steps:
      # checkout, JDK and cache as in the job above
      - name: Test and package
        shell: bash
        run: ./gradlew :shared:jvmTest :desktop:packageMsi
```

In `release-build.yml`, add a `windows` job with `needs: build` that runs `packageMsi` with the `GOOGLE_DESKTOP_CLIENT_ID` and `GOOGLE_DESKTOP_CLIENT_SECRET` repository secrets, and uploads the file to the release. The `build` job must expose its tag as an output:

```yaml
      - name: Add the installer to the release
        shell: bash
        env:
          GH_TOKEN: ${{ github.token }}
        run: gh release upload "${{ needs.build.outputs.tag }}" desktop/build/compose/binaries/main/msi/*.msi
```

- [ ] **Step 4: Update the docs.** `README.md`: how to install the Windows app. `docs/privacy.html`: on Windows the app stores program names and when they were in use, never window titles or content. It reads when the mouse or keyboard was last used, never what was typed, and doesn't store it.

- [ ] **Step 5: Commit** `Package the Windows app` and open the PR.

The installer is not signed, so Windows SmartScreen warns about it on first run. Avoiding that needs a paid certificate.
