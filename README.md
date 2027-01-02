# UsageSync

One screen-time total across your Android devices and Windows computers.

UsageSync reads each device's own usage record, syncs it through a private folder in your Google Drive, and
merges the times. When more than one is in use at once, that time counts once. Digital Wellbeing keeps doing
timers and app limits; UsageSync only measures.

## Screenshots

| One total for all your devices | Your total on the home screen |
|:---:|:---:|
| <img src="docs/screenshots/total.png" width="240" alt="One total for all your devices" /> | <img src="docs/screenshots/widget.png" width="240" alt="Your total on the home screen" /> |

| As many devices as you have | Syncs through your own Google Drive |
|:---:|:---:|
| <img src="docs/screenshots/many-devices.png" width="240" alt="As many devices as you have" /> | <img src="docs/screenshots/drive-sync.png" width="240" alt="Syncs through your own Google Drive" /> |

| Time per app, all devices together | Time per app on each device |
|:---:|:---:|
| <img src="docs/screenshots/apps-all-devices.png" width="240" alt="Time per app, all devices together" /> | <img src="docs/screenshots/apps-one-device.png" width="240" alt="Time per app on each device" /> |

## Install on Windows

Download the `.msi` from the [latest release](https://github.com/MS-Mobile/UsageSync/releases/latest) and open it. It needs
no administrator rights. The installer isn't signed, so Windows may warn about an unknown publisher: choose **More info**,
then **Run anyway**. To keep counting after a restart, turn on **Autostart** in the app's settings.

A newer `.msi` updates the app and keeps its history. Uninstalling keeps the history too; to delete it, delete the folder
`%LOCALAPPDATA%\UsageSync`.

## Google Drive setup

Without this, the app works on one device but cannot connect to Drive. Once per app:

1. In [Google Cloud Console](https://console.cloud.google.com/), create a project and enable the **Google Drive API**.
2. Set up the consent screen (audience: External), add the scope `drive.appdata`, and publish it to
   **In production**. In *Testing*, sign-ins expire after 7 days. Publishing needs a public home page and
   privacy policy; ours are in `docs/`, served by GitHub Pages.
3. Create an OAuth client of type **Android** with the package name (`com.msmobile.usagesync.debug` for debug builds,
   `com.msmobile.usagesync` for release) and the SHA-1 of the key that signs it.

4. For the Windows app, create an OAuth client of type **Desktop app** in the same project, so that it sees the same
   files. Put its ID and secret in `local.properties`, which git ignores, or in environment variables of the same names:

   ```properties
   GOOGLE_DESKTOP_CLIENT_ID=…
   GOOGLE_DESKTOP_CLIENT_SECRET=…
   ```

No client ID or secret goes into the Android app. Install builds signed with the same key on every device.

## Tech Stack

- **Kotlin Multiplatform** + **Compose Multiplatform** (Material 3)
- **MVVM + unidirectional data flow** (`StateFlow<UiState>` / `UiEvent`)
- **Hilt** for dependency injection
- **Navigation 3** with `@Serializable` destination keys
- **Room**, **WorkManager**, **Glance** widget, **OkHttp** (Drive REST API)
- **Coroutines / Flow**
- **JUnit 4 + Mockito-Kotlin** unit tests, **Compose Preview Screenshot Testing**

## Requirements

- Android Studio (latest stable)
- JDK 21
- Android SDK — levels are defined in `gradle/libs.versions.toml` (min 29)

## Getting Started

```bash
git clone <repo-url>
cd UsageSync
./gradlew assembleDebug
```

## Project Structure

```
shared/src/
├── commonMain/composeResources/   # Strings
├── jvmShared/                     # Logic, ViewModels, screens and widget, for Android and the JVM
├── jvmMain/                       # Logic only a computer needs: recording usage
└── jvmTest/                       # Their unit tests
app/src/
├── main/java/com/msmobile/usagesync/   # What Android provides: activity, Hilt, Glance, system APIs
├── test/                          # Unit tests of the Android code
├── screenshotTest/                # Compose preview screenshot tests
└── androidTest/                   # Instrumented tests (Hilt)
desktop/src/main/                  # What Windows provides: window, tray, system APIs
```

See [`AGENTS.md`](AGENTS.md) for architecture and conventions.

## Development

```bash
./gradlew test :shared:jvmTest         # unit tests
./gradlew :desktop:run                 # run the Windows app
./gradlew :desktop:packageMsi          # build its installer; needs a JDK with jpackage, which Android Studio's lacks
./gradlew validateDebugScreenshotTest  # screenshot tests
./gradlew updateDebugScreenshotTest    # regenerate screenshot references
```

The gallery above comes from the screenshot-test references, except the widget, which is captured by hand on an
emulator. After regenerating them, refresh it with
`sh scripts/sync-readme-screenshots.sh`, or enable the pre-commit hook once per clone to do it automatically:

```bash
git config core.hooksPath .githooks
```

Contribution flow, branching and releasing: [`.github/GUIDELINES.md`](.github/GUIDELINES.md).

## License

<!-- Choose a license -->
