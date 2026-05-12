# RideOS / BikeOs — Implementation Changelog

This document summarizes everything that was implemented, fixed, or refactored
on top of the original commit of the [BikeOs](https://github.com/CodeDaddy14/BikeOs)
repository.

Pushed as commit `8bdd7c0` to `origin/main`.

---

## 1. Local music player (new feature)

Implements the PRD §5.4 requirement for **local music support** with
Play/Pause, Next/Previous, and song & artist name — no scrolling list, glove-safe.

### New files
- **`bikeOs/app/src/main/java/com/rideos/utils/LocalMusicPlayer.kt`**
  - Queries `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` for on-device music
    (`IS_MUSIC != 0` and duration ≥ 20 s to skip ringtones/notifications).
  - Plays via `MediaPlayer` with `AudioAttributes(USAGE_MEDIA, CONTENT_TYPE_MUSIC)`.
  - Exposes `tracks`, `currentIndex`, `isPlaying` as `StateFlow`s.
  - Auto-advances on track completion; Prev/Next wrap around the playlist.
- **`bikeOs/app/src/main/java/com/rideos/viewmodels/MusicViewModel.kt`**
  - Owns a `LocalMusicPlayer` instance.
  - Checks `READ_MEDIA_AUDIO` (Android 13+) or `READ_EXTERNAL_STORAGE` (older).
  - Loads the library after permission is granted; releases the player in
    `onCleared()`.

### Modified files
- **`bikeOs/app/src/main/java/com/rideos/ui/screens/MusicScreen.kt`**
  - Wires up `MusicViewModel`; shows real track title / artist.
  - Play icon toggles between `PlayArrow` and `Pause`.
  - Launches a runtime permission request if missing.
  - Fallback states: *"Audio permission required"* / *"No music found on device"*.
  - Still no scrolling list — keeps the design-doc three-button layout.

### Permissions
- **`AndroidManifest.xml`**: added `<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />`.
- **`MainActivity.kt`** bulk request: adds `READ_MEDIA_AUDIO` on API 33+ /
  `READ_EXTERNAL_STORAGE` on older.

---

## 2. Phone / Contacts feature (new feature)

Implements PRD §5.3 incoming-call handling **and** an outgoing flow:
tap *Phone* on the dashboard → see contacts → tap to call.

### New files
- **`bikeOs/app/src/main/java/com/rideos/utils/ContactsRepository.kt`**
  - Reads `ContactsContract.CommonDataKinds.Phone` (de-duped by contact id,
    sorted by name).
  - `dial(context, number)` uses `Intent.ACTION_CALL` when `CALL_PHONE` is
    granted (instant dial) and falls back to `ACTION_DIAL` (open dialer).
- **`bikeOs/app/src/main/java/com/rideos/ui/screens/ContactsScreen.kt`**
  - Landscape 3-column tile grid (`LazyVerticalGrid`).
  - Each tile shows **name + number** with a large green call button on the
    right; tapping anywhere on the tile dials the contact directly.
  - Runtime `READ_CONTACTS` request, loading spinner, denied / empty states.

### Modified files
- **`utils/CallManager.kt`** — was a stub. Now:
  - Exposes `IncomingCallInfo(number, displayName)` instead of a bare string.
  - On `CALL_STATE_RINGING`: uses `TelephonyCallback` (API 31+) or
    `PhoneStateListener` (API 28–30).
  - Android 12+ strips the number out of the modern callback, so falls back to
    peeking at the most recent `CallLog.INCOMING_TYPE` entry, then resolves it
    to a contact name via `ContactsContract.PhoneLookup`.
  - `acceptCall()` now actually answers via `TelecomManager.acceptRingingCall()`
    (API 26+, gated on `ANSWER_PHONE_CALLS`).
  - `rejectCall()` actually hangs up via `TelecomManager.endCall()`
    (API 28+, same permission).
- **`ui/screens/CallScreen.kt`** — shows caller name (large) **and** number
  (smaller, only when it differs from the name). Only Accept and Reject buttons,
  per the PRD "No accidental taps" rule.
- **`ui/screens/DashboardScreen.kt`** — *Phone* tile now uses an
  `onPhoneClick` callback (no longer a no-op).
- **`MainActivity.kt`** —
  - Added `contacts` nav route.
  - Wrapped the `CallManager` overlay in a `DisposableEffect` so
    `startListening()` is called while the activity is alive and
    `stopListening()` cleans up.
  - Overlay now uses the new `IncomingCallInfo` shape.

### Permissions
- **`AndroidManifest.xml`** — added `CALL_PHONE`, `READ_CONTACTS`, `READ_CALL_LOG`.
- **`MainActivity.kt`** bulk request — added all three.

### Behavior summary
- Tap **Phone** → contacts grid → tap any tile to dial directly (skips the
  system dialer when `CALL_PHONE` was granted).
- Anywhere in the app, when a call rings → full-screen call overlay with only
  **Accept** / **Reject** — they really pick up or hang up the call.

### Known caveats
- `TelecomManager.endCall()` is deprecated on API 31+ in favor of
  `Call.disconnect()` via a full `InCallService` (which would require the app
  to be selected as the default phone app — out of scope here). The
  `@Suppress("DEPRECATION")` is intentional.
- On Android 12+, the CallLog fallback for the incoming number is best-effort.
  There's a small race window where the entry may not exist yet at
  `CALL_STATE_RINGING`; the overlay then shows "Unknown" until the next state
  change resolves it.

---

## 3. Minor fixes

### a. Runtime permissions
- **`MainActivity.kt`** — replaced the single-permission launcher with
  `RequestMultiplePermissions`. The first launch now requests, as a group:
  - `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
  - `READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`, `CALL_PHONE`
  - `READ_CONTACTS`, `READ_CALL_LOG`
  - `SEND_SMS`
  - On API 33+: `POST_NOTIFICATIONS`, `READ_MEDIA_AUDIO`
  - On older: `READ_EXTERNAL_STORAGE`
- **`AndroidManifest.xml`** — added `POST_NOTIFICATIONS` declaration.

### b. Room database
- **`data/RideDatabase.kt`** — added real DAOs:
  - `RideDao` (`getAll: Flow<List<RideLog>>`, `getById`, `insert`, `update`,
    `delete`).
  - `EmergencyContactDao` (`getAll`, `getAllPhones`, `insert`, `delete`).
  - Both wired into the `@Database` class via abstract methods.
- **`RideOSApp.kt`** — Room builder now calls
  `.fallbackToDestructiveMigrationOnDowngrade()` so older debug builds don't
  crash on downgrade, with a comment noting that proper `Migration` objects
  must be added for future schema changes.

### c. Deprecated API cleanup
- **`ui/components/BikeButton.kt`** — replaced the deprecated
  `androidx.compose.material.ripple.rememberRipple()` with the Material 3
  clickable-Surface overload (`Surface(onClick = ...)`), which provides the
  correct ripple indication for free.
- **`Icons.Default.ArrowBack`** is deprecated in favor of
  `Icons.AutoMirrored.Filled.ArrowBack`. Updated in:
  - `ui/screens/MusicScreen.kt`
  - `ui/screens/RideHistoryScreen.kt`
  - `ui/screens/NavigationScreen.kt`

### d. History tile icon
- **`ui/screens/DashboardScreen.kt`** — the History button reused
  `Icons.Default.Settings` (gear); changed to `Icons.Default.History`.
  Removed the now-unused `Settings` import.

---

## 4. Files added in this work

```
bikeOs/app/src/main/java/com/rideos/ui/screens/ContactsScreen.kt
bikeOs/app/src/main/java/com/rideos/utils/ContactsRepository.kt
bikeOs/app/src/main/java/com/rideos/utils/LocalMusicPlayer.kt
bikeOs/app/src/main/java/com/rideos/viewmodels/MusicViewModel.kt
CHANGES.md   (this file)
```

## 5. Files modified

```
bikeOs/app/src/main/AndroidManifest.xml
bikeOs/app/src/main/java/com/rideos/MainActivity.kt
bikeOs/app/src/main/java/com/rideos/RideOSApp.kt
bikeOs/app/src/main/java/com/rideos/data/RideDatabase.kt
bikeOs/app/src/main/java/com/rideos/ui/components/BikeButton.kt
bikeOs/app/src/main/java/com/rideos/ui/screens/CallScreen.kt
bikeOs/app/src/main/java/com/rideos/ui/screens/DashboardScreen.kt
bikeOs/app/src/main/java/com/rideos/ui/screens/MusicScreen.kt
bikeOs/app/src/main/java/com/rideos/ui/screens/NavigationScreen.kt
bikeOs/app/src/main/java/com/rideos/ui/screens/RideHistoryScreen.kt
bikeOs/app/src/main/java/com/rideos/utils/CallManager.kt
```

---

## 6. Still pending (not addressed yet)

These were identified during the code review but **deliberately not touched** in
this round:

1. **SOS doesn't send SMS yet** — `SosScreen` only counts down; the existing
   `EmergencyManager.sendSos()` is never called and there's no UI for saving
   emergency contacts (the Room entity / DAO is now ready though).
2. **`RideRecordingService`** still has an empty location-collected callback —
   ride history is not actually persisted; the History screen still shows mock
   data.
3. **Settings screen** referenced in the PRD/design doc is still unimplemented
   (the doc only lists "Settings" as a dashboard tile without specifying
   contents).
4. **Voice / TTS feedback** required by PRD §4 and §5.5 is not yet wired up.
5. **Security**: Mappls API key, OAuth `client_id`, and `client_secret` are
   still hardcoded in `RideOSApp.kt`, `AndroidManifest.xml`,
   `utils/RoutePlanner.kt`, and `test_mappls.py`. These were committed to the
   public repo and should be revoked + moved to `local.properties` / BuildConfig.
6. **Doc/code mismatch**: the *COMPLETE FREE TECH STACK* doc promises
   OSMDroid + GraphHopper, but the implementation uses Mappls (paid after a
   free tier). Either swap the maps layer or update the documentation.
