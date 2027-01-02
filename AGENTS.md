# AGENTS.md — UsageSync Codebase Guide

Read this before changing code. Everything here is enforced in review.

## Architecture Overview

**MVVM + Unidirectional Data Flow (UDF).** Every screen has a dedicated ViewModel exposing a single
`StateFlow<UiState>`. User actions flow in as `UiEvent`; one-time or transient states are modeled as
`UiEventState` (Idle / Loading / Success / Error …). The three nested types (`UiState`, `UiEvent`,
`UiEventState`) live **at the bottom** of each ViewModel file.

```
Screen composable ──UiEvent──▶ ViewModel.onEvent()
                  ◀──UiState── ViewModel._uiState (StateFlow)
```

Reference implementation: `home/HomeViewModel.kt`, `home/HomeScreen.kt`.

## Modules

| Module | Contents |
|---|---|
| `:shared` | Kotlin Multiplatform for Android and the JVM: all logic, ViewModels, screens, strings and the widget, plus interfaces for what a platform provides |
| `:app` | The Android app: activity, Hilt, Glance, and the Android implementations of those interfaces |
| `:desktop` | The Windows app: window, tray, plain Dagger, and the Windows implementations of those interfaces |

- Shared code goes to `shared/src/jvmShared/kotlin/`. Both targets run on a JVM, so it can use `java.time`, OkHttp and
  Dagger, but no Android API. What only a computer needs, such as recording usage, goes to `shared/src/jvmMain/kotlin/`, also
  without Windows APIs.
- **Logic exists once, as plain Kotlin in `:shared`.** If a platform class decides, calculates, formats, retries or
  keeps state that another platform would need too, that part moves to `:shared`.
- **A screen exists once, as an adaptive component.** It adapts to the space it gets and to its `UiState`. It never asks
  which platform it runs on, and no platform has its own copy.
- **A platform class only delegates.** It turns one system API into one shared interface.
- Use an injected interface for what differs per platform. `expect`/`actual` is only for what that can't do: the back
  gesture and the database constructor that Room generates.
- Hilt is Android only. Bindings that every platform needs go to `SharedModule`, a plain Dagger module that
  `ApplicationModule` includes.

## Package Structure

All modules use the same packages.

```
com.msmobile.usagesync/
├── <feature>/      # One package per feature: Entity, Dao, Repository, ViewModel, Screen, PreviewConfigProvider
├── navigation/     # AppDestination — Navigation 3 keys for every screen
├── di/             # Dagger modules (SharedModule in :shared; ApplicationModule, BindingsModule in :app; DesktopModule in :desktop)
├── util/           # Injected providers (DispatcherProvider, DateTimeProvider, …) and helpers (StringResource)
├── extension/      # Kotlin extension functions
└── ui/
    ├── theme/      # Material 3 theme, colors, typography, preview annotations
    └── views/      # Reusable composables
```

Package by **feature**, not by layer. Shared code moves to `util/`, `extension/` or `ui/views/` only once
a second feature needs it.

## Critical Patterns

### ViewModel
`onEvent` is a flat `when` dispatching to private handlers. Nested types go at the bottom.

```kotlin
class FeatureViewModel @Inject constructor(
    private val repository: FeatureRepository,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.ViewCreated -> onViewCreated()
            is UiEvent.NameChanged -> onNameChanged(event.name)
        }
    }

    // --- bottom of file ---
    sealed class UiEvent {
        data object ViewCreated : UiEvent()
        data class NameChanged(val name: String) : UiEvent()
    }
    sealed class UiEventState { data object Idle : UiEventState() }
    data class UiState(val eventState: UiEventState = UiEventState.Idle)
}
```

- `UiState` is an immutable `data class`; update with `_uiState.update { it.copy(...) }`.
- Derived UI flags (`showDeleteButton`, …) are computed in the ViewModel, never in composables.
- Hilt's `@HiltViewModel` is Android only. Add the ViewModel to the `ViewModels` interface instead; the dependency
  graph of each platform implements it.

### Screen
The public composable takes navigation callbacks and its ViewModel(s) (defaulted to `sharedViewModel { … }`),
and delegates to a **private** stateless `*Content` composable that receives only `uiState` and `onEvent`.

```kotlin
@Composable
fun FeatureScreen(
    onNavigateUp: () -> Unit,
    viewModel: FeatureViewModel = sharedViewModel { feature() },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FeatureScreenContent(uiState = uiState, onEvent = viewModel::onEvent)
}
```

What a screen asks of the system (open a settings page, show a message, add the widget) goes through
`LocalPlatform.current`.

See `.github/COMPOSE_CHECKLIST.md` for side-effect, `LaunchedEffect` and preview rules.

### Navigation (Navigation 3)
Every screen has a `@Serializable` key in `navigation/AppDestination.kt` (a sealed `NavKey`); screen
arguments are key properties. `Main.kt` owns the back stack (`rememberNavBackStack`) and maps each key to its
screen in the `NavDisplay` entry provider. ViewModels are scoped to their back-stack entry by
`rememberViewModelStoreNavEntryDecorator`. Screens receive navigation callbacks, never a navigator.

To add a screen: add its ViewModel to `ViewModels`, a key to `AppDestination`, and then the key's serializer and an
`entry<…>` in `Main.kt`.

### Widget
`TotalsWidgetContent` is built from `WidgetElements.kt` only. `LocalWidgetKit` decides what draws them: Compose by
default (previews, screenshot tests), Glance on Android's home screen. Previews therefore check the widget's layout,
but not how Glance and the launcher draw it.

### StringResource
Composables call `stringResource(Res.string.x)` from `org.jetbrains.compose.resources`; in the widget, `widgetString`.
A ViewModel that needs a text puts the `StringResource` in `UiState`, never resolved text. Strings live in
`shared/src/commonMain/composeResources/values*/strings.xml`, where `'` and `%` are not escaped. Only the strings that
the manifest or the widget's XML read stay in `app/src/main/res/values/strings.xml`.

### Injected providers — never call static platform APIs in a DI class
In any class built by Hilt (ViewModel, repository, use case, …), use the injected wrapper:

| Instead of | Use |
|---|---|
| `LocalDate.now()` / `LocalDateTime.now()` | `dateTimeProvider.nowLocalDate()` / `nowLocalDateTime()` |
| `Date()` / `System.nanoTime()` | `dateTimeProvider.nowDate()` / `nanoTime()` |
| `Locale.getDefault()` | `localeProvider.getLocale()` |
| `UUID.randomUUID()` | `idProvider.generateId()` |
| `Log.w()` | `logger.log()` |
| `Dispatchers.IO` / `Dispatchers.Main` | `dispatcherProvider.io` / `dispatcherProvider.main` |

All are declared in `util/` of `:shared`, provided as `@Singleton`s in `SharedModule` and taken via
`@Inject constructor`. `Logger` is an interface that each platform implements.

### Dependency injection
Constructor injection everywhere. Classes you don't own (Room DAOs, platform services) are `@Provides`
functions in `di/`. Never instantiate a dependency inside the class that uses it.

## Build & Developer Workflows

```bash
./gradlew assembleDebug                 # debug build (.debug applicationId suffix)
./gradlew test :shared:jvmTest          # unit tests; `test` alone skips :shared
./gradlew :desktop:run                  # the Windows app; its data goes to %LOCALAPPDATA%\UsageSync-dev
./gradlew :desktop:packageMsi           # the Windows installer; JAVA_HOME must be a JDK with jpackage, which Android Studio's lacks
./gradlew validateDebugScreenshotTest   # screenshot tests against committed references
./gradlew updateDebugScreenshotTest     # regenerate references after an intended UI change
./gradlew connectedAndroidTest          # instrumented tests (device required)
```

### Dependencies & SDK levels
Everything is declared in `gradle/libs.versions.toml` — dependencies, plugins **and** `android-min-sdk`,
`android-target-sdk`, `android-compile-sdk`. Never hard-code a version or SDK level in `build.gradle.kts`.
`android-compile-sdk` accepts a minor level (e.g. `"37.1"`); when an AndroidX bump fails
`checkDebugAarMetadata`, raise only that value.

### Versioning & release signing
- `versionName` comes from `version.properties`; `versionCode` from the `VERSION_CODE` env var (CI computes it).
- Release signing reads `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEYSTORE_ALIAS` from the environment. Keystores are never committed.
- **Cut Release** workflow creates `release/<version>` and opens a PR bumping `master` to the next minor.
- **Release Build** workflow (run on `release/<version>`) builds the signed APK/AAB, tags `v<name>+<code>`, creates the GitHub Release and adds the Windows installer to it.

### Signing a release locally
- Set all three `KEYSTORE_*` variables for that one Gradle run only. The build stops if any is missing or blank; a
  variable that exists can still hold just a space, so check its value, not only that it is set.
- Ask the owner for the keystore location if you don't have it. Never print, commit or save the password.
- Before installing over an existing release, compare the certificate SHA-256 of the new APK
  (`apksigner verify --print-certs`) with that of the installed one.
- On a mismatch, stop and ask. Never uninstall to get past it: that deletes the app's data.

### No Gradle in sandboxed/remote agent sessions
If `./gradlew` fails downloading the Gradle distribution (403 from a proxy), do not retry or route around it.
Push the branch, let the PR Build workflow compile and test, read the failures off the check run, and say in
the PR that nothing was verified locally.

## Testing Conventions

### Unit tests (`app/src/test/`, `shared/src/jvmTest/`)
- Test a class in the module that contains it. Tests in `:shared` run without Robolectric.
- Always `@get:Rule val mainDispatcherRule = MainDispatcherRule()`.
- Build the subject in a `createViewModel(...)` factory. **All** mocks are created and stubbed inside it;
  tests steer behavior through factory parameters. No `whenever(...)` in `@Test` methods; never pass a
  pre-configured mock into the factory.
- Use `MockReferenceHolder<T>` only when a test must verify or interact with a mock after creation.
- Pass `DispatcherProvider(io = mainDispatcherRule.dispatcher, main = mainDispatcherRule.dispatcher)`.
- Name tests with backticks: `` `onEvent with X does Y` ``.

```kotlin
private fun createViewModel(
    items: List<Item> = emptyList(),
    repositoryRef: MockReferenceHolder<FeatureRepository>? = null,
): FeatureViewModel {
    val repository = mock<FeatureRepository> { on { getAll() } doReturn MutableStateFlow(items) }
    repositoryRef?.value = repository
    return FeatureViewModel(repository, DispatcherProvider(mainDispatcherRule.dispatcher, mainDispatcherRule.dispatcher))
}
```

### Instrumented tests (`app/src/androidTest/`)
`@HiltAndroidTest` + `HiltAndroidRule`; the runner is `HiltTestRunner`.

### Screenshot tests (`app/src/screenshotTest/`)
The tests are in `:app`; what they render is in `:shared`. Each screen has a `*PreviewConfigProvider` (a `PreviewParameterProvider` of named `UiState` variants) next
to it, a public `*Preview` composable rendering the `*Content` with a config, and a
`*ScreenshotTest` with `@PreviewTest @PreviewPhone` calling that preview. References live in
`app/src/screenshotTestDebug/reference/`; the PR build runs `validateDebugScreenshotTest`.

- **To cover a new rendering, append a variant at the end of the provider (`shared.copy(...)`) — never edit
  the shared base state.** Editing it changes every baseline and produces a huge diff.
- After an intended UI change, dispatch the **Regenerate Screenshots** workflow for your branch (or run
  `updateDebugScreenshotTest` locally) and commit the new references.
- Scrolling screens use `@PreviewPhoneTall` so the whole content is captured.

## Tech Debt
Tracked as GitHub issues labeled `tech-debt` (template: `.github/ISSUE_TEMPLATE/tech_debt.yml`), not in a
markdown file. Query the live label; fix one issue per PR and close it with `Fixes #N`.

## Language
Code, comments, commit messages, issues and PRs are in English.
