# UsageSync Contribution Guidelines

Code conventions (architecture, ViewModel/Screen patterns, DI, testing) live in [`AGENTS.md`](../AGENTS.md).
This file covers how work flows through the repository.

## Branches

- `master` — always releasable; protected, changes land only through PRs.
- `feature/<short-name>`, `fix/<short-name>` — one topic per branch, cut from `master`.
- `release/<version>` — created by the **Cut Release** workflow; only fixes go here.
- `bump/version-<next>` — created automatically after a release is cut.

## Pull requests

1. Keep PRs small and single-purpose; fill in the PR template.
2. The **PR Build** check (build + unit tests + screenshot validation) must be green.
3. UI change? Add or update preview variants and regenerate screenshot references
   (**Regenerate Screenshots** workflow, or `./gradlew updateDebugScreenshotTest`).
4. Link the issue: `Fixes #N`.
5. Squash-merge.

## Commits

Imperative mood, ≤ 72-char subject (`Add search to item list`), body explains *why* when it isn't obvious.

## Issues

Use the templates: **Bug Report**, **Feature Request**, **Tech Debt**.

## Dependencies

Dependabot opens daily PRs against `master` (14-day cooldown; Kotlin + KSP grouped) and they
auto-merge when the PR Build passes. Add new dependencies only through `gradle/libs.versions.toml`.

## Releasing

1. Run **Cut Release** (optionally with a version) → `release/<version>` + bump PR on `master`.
2. Merge the bump PR.
3. Run **Release Build** on `release/<version>` → signed APK/AAB, Windows installer, tag `v<version>+<code>`, GitHub Release.

### Required repository settings

| Kind | Name | Used by |
|---|---|---|
| Secret | `WORKFLOW_TOKEN` (PAT, `contents` + `pull_requests` write; also as a Dependabot secret) | Cut Release, Regenerate Screenshots, Auto-merge |
| Secret | `KEYSTORE_BASE64` (`base64 -w0 release.jks`) | Release Build |
| Secret | `KEYSTORE_PASSWORD`, `KEYSTORE_ALIAS` | Release Build |
| Secret | `GOOGLE_DESKTOP_CLIENT_ID`, `GOOGLE_DESKTOP_CLIENT_SECRET` | Release Build (Windows installer) |
| Variable | `VERSION_CODE_OFFSET` (above the last code published on Play) | Release Build |
