# Twofold

One screen-time total across your Android devices.

## Screenshots

<!-- Add images from docs/screenshots/ -->

## Tech Stack

- **Kotlin** + **Jetpack Compose** (Material 3, dynamic color)
- **MVVM + unidirectional data flow** (`StateFlow<UiState>` / `UiEvent`)
- **Hilt** for dependency injection
- **Navigation 3** with `@Serializable` destination keys
- **Coroutines / Flow**
- **JUnit 4 + Mockito-Kotlin** unit tests, **Compose Preview Screenshot Testing**

## Requirements

- Android Studio (latest stable)
- JDK 21
- Android SDK — levels are defined in `gradle/libs.versions.toml` (min 26)

## Getting Started

```bash
git clone <repo-url>
cd Twofold
./gradlew assembleDebug
```

## Project Structure

```
app/src/
├── main/java/com/msmobile/twofold/   # Feature packages, navigation, di, util, ui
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
