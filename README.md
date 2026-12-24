# UsageSync

One screen-time total across your Android devices.

UsageSync reads each device's own usage record, syncs it through a private folder in your Google Drive, and
merges the times. When more than one is in use at once, that time counts once. Digital Wellbeing keeps doing
timers and app limits; UsageSync only measures.

## Google Drive setup

Without this, the app works on one device but cannot connect to Drive. Once per app:

1. In [Google Cloud Console](https://console.cloud.google.com/), create a project and enable the **Google Drive API**.
2. Set up the consent screen (audience: External), add the scope `drive.appdata`, and publish it to
   **In production**. In *Testing*, sign-ins expire after 7 days. Publishing needs a public home page and
   privacy policy; ours are in `docs/`, served by GitHub Pages.
3. Create an OAuth client of type **Android** with the package name (`com.msmobile.usagesync.debug` for debug builds,
   `com.msmobile.usagesync` for release) and the SHA-1 of the key that signs it.

No client ID or secret goes into the app. Install builds signed with the same key on every device.

## Tech Stack

- **Kotlin** + **Jetpack Compose** (Material 3)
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
app/src/
├── main/java/com/msmobile/usagesync/   # Feature packages, navigation, di, util, ui
├── test/                          # Unit tests (ViewModels, logic)
├── screenshotTest/                # Compose preview screenshot tests
└── androidTest/                   # Instrumented tests (Hilt)
```

See [`AGENTS.md`](AGENTS.md) for architecture and conventions.

## Development

```bash
./gradlew test                         # unit tests
./gradlew validateDebugScreenshotTest  # screenshot tests
./gradlew updateDebugScreenshotTest    # regenerate screenshot references
```

Contribution flow, branching and releasing: [`.github/GUIDELINES.md`](.github/GUIDELINES.md).

## License

<!-- Choose a license -->
