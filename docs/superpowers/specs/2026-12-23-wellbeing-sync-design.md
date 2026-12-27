# Wellbeing Sync: design

> Written before the app was named **UsageSync**. "Wellbeing Sync" and `com.msmobile.wellbeingsync` below mean UsageSync and
> `com.msmobile.usagesync`. The setup checklist became an onboarding flow, a home screen and a settings screen.

Date: 2026-12-23
Status: awaiting review

## 1. Goal

Show one true screen-time total for an Android phone and an Android tablet, in a home screen widget. Time when both devices are in use counts once.

Digital Wellbeing keeps handling app timers, suspension, Focus mode, Bedtime mode and detailed charts. This app only measures, syncs and combines usage.

### In scope (v1)

- Record app sessions (app, start, end) on each device.
- Sync them through the user's own Google Drive, with no computer or server.
- Widget: combined total, each device's total, overlap, sync times, Refresh.
- One setup and status screen.

### Out of scope (v1)

- App limits or blocking.
- Charts, history screens and per-app lists. The data for them is stored and synced, so they can be added later.
- Reading Digital Wellbeing's own numbers: there is no known public API for them.
- iOS, Windows, TV, Play Store release, extra encryption of the Drive files.

## 2. Merge rule

A session is a half-open interval `[start, end)` for one app on one device.

- **Device total:** length of the union of that device's sessions.
- **Combined total:** length of the union of all devices' sessions.
- **Overlap:** sum of the device totals minus the combined total.
- Gaps between sessions are never counted.

Example:

| Session | Start | End | Length |
|---|---|---|---|
| Tablet, YouTube | 20:00 | 21:00 | 60 min |
| Phone, browser | 20:40 | 21:30 | 50 min |
| **Combined** | **20:00** | **21:30** | **90 min** |
| Overlap | 20:40 | 21:00 | 20 min |

Using a union per device also means split screen (two apps at once) is not double-counted.

"Today" runs from local midnight to the next local midnight in the time zone of the device showing the widget. Sessions are clipped to that range before merging. The range is calculated from the calendar date, so 23- and 25-hour days work.

## 3. Architecture

Kotlin, Compose, Hilt and WorkManager, following the `/init-android` house setup. Room for storage, Glance for the widget. Minimum Android 10 (API 29), which provides the activity and shutdown events used below. The same APK, signed with the same key, goes on both devices.

| Unit | Does | Depends on |
|---|---|---|
| `SessionBuilder` | Turns an ordered event list into sessions | Nothing (pure Kotlin) |
| `IntervalMerger` | Unions intervals; returns device totals, combined total and overlap | Nothing (pure Kotlin) |
| `UsageCollector` | Reads `UsageStatsManager.queryEvents`, runs `SessionBuilder`, saves the result | `SessionBuilder`, `SessionStore` |
| `SessionStore` | Room: sessions, devices, collector and sync state | Room |
| `DriveClient` | Lists, downloads, uploads and deletes files in the app folder | Drive REST API, Google authorization |
| `SyncEngine` | Decides which files to upload or download | `SessionStore`, `DriveClient` |
| `RefreshWorker` | Runs collect, sync, then widget update | The units above |
| `TotalsWidget`, setup screen | Display state and start actions | `SessionStore`, `IntervalMerger` |

## 4. Collecting usage

Events used:

- `ACTIVITY_RESUMED` opens an activity.
- `ACTIVITY_PAUSED` and `ACTIVITY_STOPPED` close it.
- `SCREEN_NON_INTERACTIVE`, `KEYGUARD_SHOWN` and `DEVICE_SHUTDOWN` close everything open.
- `KEYGUARD_SHOWN` and `KEYGUARD_HIDDEN` also tell whether the device is locked.
- `DEVICE_STARTUP` closes anything still open at the last event before it, covering a crash or empty battery.

Rules:

- An app's session lasts while at least one of its activities is resumed.
- The launcher, system UI, built-in apps without a launcher icon and Xiaomi's Security are ignored.
- Clock apps only count while the device is unlocked, because a ringing alarm fills the lock screen by itself. If the alarm is still showing at the unlock, counting starts there. Each run also reads events from before its start, up to a week back, to know whether the device was locked.
- A session still open during a run is saved up to the current time and marked open. The next run extends it.
- Each run starts from the oldest open session, or from the last processed event if none is open. It replaces the sessions from that point in one transaction, so repeating a run gives the same result.
- If Android returns no data because the device has not been unlocked since boot, the run changes nothing and does not move its position.
- The first run imports whatever events Android still has, usually a few days.

Known limitation: picture-in-picture video and background audio are not counted, because their activity is paused.

## 5. Drive storage

Files live in Drive's hidden `appDataFolder`, using only the `drive.appdata` scope. The app cannot see any other Drive files.

- `device_<deviceId>.json`: device name, type and last successful sync time.
- `usage_<deviceId>_<yyyy-MM-dd>.json`: one UTC day of sessions.

```json
{
  "schema": 1,
  "deviceId": "a1b2c3",
  "utcDate": "2026-12-23",
  "sessions": [
    { "app": "com.google.android.youtube", "start": 1798066800000, "end": 1798070400000, "open": false }
  ]
}
```

- Timestamps are UTC epoch milliseconds.
- Sessions crossing UTC midnight are split between the two files; the union joins them again. Splitting by UTC keeps files valid when the time zone changes. The reader loads every UTC file that touches the local day.
- `deviceId` is a hash of `ANDROID_ID`, which survives a reinstall with the same signing key.
- **A device only writes its own files**, so the devices cannot overwrite each other.

## 6. Sync

`RefreshWorker` runs as one unique job, so two runs never overlap:

1. Collect local usage. This needs no network.
2. If online, list the Drive files.
3. On the first sync after an install, download this device's own files and merge them into the local store **before** any upload. This prevents a reinstall from erasing history.
4. Upload this device's changed days.
5. Download other devices' files whose checksum changed, replacing the stored copy of that day.
6. Update this device's `device_` file.
7. Redraw the widget. This happens even if a sync step failed.

Triggers:

- Every 15 minutes, the shortest period WorkManager allows. Android may delay it.
- Widget Refresh.
- Opening the app.

Refresh sends this device's data and fetches the latest the other device has uploaded. It cannot wake the other device.

If two files with the same name ever exist, the newest is used and the others are deleted by the device that owns them. Files with a newer `schema` are ignored, and the status screen asks the user to update the app.

## 7. Widget

```text
Today                    Refresh
3h 42m
Phone 2h 10m   Tablet 1h 52m
20m overlap
Phone now · Tablet 14:10
```

- Resizable. The smallest size shows only the combined total.
- Tapping anywhere except Refresh opens the app.
- The bottom line shows when each device's data was last updated.
- After midnight, the total resets at the next background run, so it can briefly show the previous day.

| Situation | Widget shows |
|---|---|
| Only one device found | This device's total and "Set up your other device" |
| Other device not synced for over 1 hour | Its last total, with its time highlighted |
| Other device not synced today | "No data today" for that device |
| Offline | Local total is current; the other device keeps its last total and time |
| Usage access missing | "Allow usage access"; tap to fix |
| Drive sign-in needed | "Sign in to Drive"; tap to fix |

## 8. Setup and status screen

A checklist where each item shows done or needs attention:

1. Allow usage access.
2. Sign in to Google Drive. Both devices must use the same account.
3. Name this device.
4. Remove battery restrictions and, on Xiaomi, turn on autostart. Android offers no reliable way to check autostart, so the user confirms it.
5. Turn on automatic date and time, since a wrong clock distorts the overlap.

Below it: every device found with its last sync time, the last sync error if any, **Sync now**, and **Remove device**. Removing asks for confirmation, then deletes that device's Drive files and its local copy. It covers cases such as a factory reset, which creates a new device ID.

## 9. Errors

- **No network or a Drive server error:** keep local data and retry with WorkManager backoff.
- **Authorization needs the user:** stop syncing, keep collecting, show the sign-in state.
- **Unreadable file from the other device:** keep the last good copy, record the error, continue with the other files.
- **Drive full:** keep local data and show the error on the status screen.

## 10. Google Cloud setup (done once by the user)

1. Create a free project and enable the Drive API.
2. Configure the consent screen with only the `drive.appdata` scope.
3. Create an Android OAuth client using the app's package name and signing certificate SHA-1.
4. Set the app to "In production", because sign-ins in "Testing" can expire after 7 days.

Check these steps against Google's current documentation during implementation. No client secret goes in the app.

## 11. Testing

Unit tests:

- `IntervalMerger`: no overlap, partial overlap, one inside another, identical, touching, empty, three devices, and the example in section 2.
- `SessionBuilder`: app switching, several activities in one app, split screen, screen off, lock, shutdown, missing close event, open session extended by a later run.
- Day range: sessions crossing local midnight and UTC midnight, 23- and 25-hour days, time zone change.
- `SyncEngine` with a fake Drive: first sync, no changes, offline then catch-up, reinstall restoring history, duplicate files, unreadable file, newer schema.

Screenshot tests cover each widget state in section 7.

### Acceptance on the real devices

1. Use the tablet for 10 minutes and the phone for 10 minutes with 5 minutes in common. After both sync, the combined total rises by 15 minutes, within 1 minute.
2. Over one full day, each device's total is within 5% or 10 minutes of Digital Wellbeing, whichever is larger. Any bigger gap is explained or fixed.
3. After a day in airplane mode, reconnecting uploads the missing data.
4. With battery settings applied, background sync keeps working overnight on both devices without opening the app.
5. Reinstalling the app on one device loses no synced history.
