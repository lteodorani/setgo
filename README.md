# SetGo

A native Android clock for EMOM (Every Minute On the Minute) workouts and for rest between sets: saved timers, voice and beep cues that keep working with the screen off, custom colours, and optional casting to a TV.

## Build

Requirements: JDK 17 and an Android SDK with platform 37.2. Tell Gradle where the SDK is in `local.properties` (not committed):

```
sdk.dir=/path/to/android-sdk
```

```sh
export JAVA_HOME=/path/to/jdk-17
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk, to share
./gradlew installDebug         # install on a connected device
./gradlew testDebugUnitTest    # unit tests
./gradlew lintDebug
```

The app runs on Android 8.0 (API 26) and later.

The release build is signed with this computer's debug key (`~/.android/debug.keystore`), so it can update an installed debug build and the reverse. Keep a copy of that file: without it, new versions cannot update installed ones. Google Play does not accept this key.

The app was first called EMOM. Its application ID is still `com.emom.timer`, because changing it would make Android treat it as a different app.

## How a workout runs

- Each round is one interval. Rest, if set, comes between rounds, never after the last: `total = rounds × interval + (rounds − 1) × rest`.
- Tap the clock to start, pause and resume. Reset goes back to the beginning.
- A countdown to get ready runs at the start, after a pause and after a call. Each timer sets its length (10 seconds by default) and which of the three it applies to. It does not count towards the total.
- Each timer has its own progress style: ring, segmented ring (one segment per round), linear or segmented. Changing it, the name or the notes also updates a workout in progress; changes to type, interval, rounds or rest wait for the next start.
- Deleting a saved timer also stops a workout in progress that was started from it.
- Answering a call pauses the workout and hanging up resumes it. Ringing alone does not pause it, and a pause you chose stays paused.

| When | Cue |
|---|---|
| Round starts | Long high note, then voice: "Round N" |
| Midpoint of the interval (30 s left for 1 min) | Beep, then voice: "Halfway there" (each can be turned off per timer) |
| 10 s left | Voice: "10 seconds left" |
| 3, 2 and 1 s left | One low note each, like starting lights |
| End of the last round | Long high note, then voice: "Finished!" |

Rest plays the 10 s and 3-2-1 cues only, and the countdown to get ready just the 3-2-1 notes, plus the high note when it leads back into a round. Cues follow the media volume, briefly lower other audio, and are skipped when Android refuses audio focus, for example during a call. Without an English text-to-speech voice, a beep replaces "10 seconds left" and the other cues keep only their notes.

### Rest timers

A timer can instead be of type "Rest timer": a single countdown of 15 seconds to 10 minutes. Start it after a set, by tapping the clock or from a headset. It begins at once, without the countdown to get ready, and also resumes at once after a pause or a call. It plays the 10 s and 3-2-1 cues, then the long note and "Rest over. Set N". The next tap or press starts it again, so there is no need to reset.

It also counts sets: each start of a rest marks one as done. Reset during a rest cuts it short and keeps the count; reset again, or once the rest is over, to clear it. Opening another timer, or 30 minutes without a rest, starts a new count. The count is not saved: it is lost if Android closes the app.

Switching a timer's type keeps the settings of the other type. In code, `TimerConfig.forWorkout()` leaves out the ones that do not apply.

While the clock is running, the app also streams silence. Without it, a Bluetooth link falls asleep between cues and the first note after a pause comes late.

## Default timers

A new installation starts with an EMOM circuit and a rest timer (`TimerRepository.DEFAULT_TIMERS`). They can be edited and deleted like any other, and do not come back.

## Headset buttons

Each timer has a "Headset buttons: timer priority" setting, on by default. While such a timer is open, media buttons control it instead of the music, also with the screen off:

- One press starts, pauses and resumes. Two presses (sent as "next track") reset. Three do nothing.
- A short note confirms each command.
- This works with any headset that sends standard media commands; there is no code for specific models. If a gesture does something else, see what the headset sends with `adb logcat -s EmomHeadset`.
- Priority starts when the timer is opened. It ends on returning to the list without a workout in progress, on Close in the notification, or after about 30 minutes without a workout.

Android gives media buttons to the app that last started playing audio, and still counts as playing, so `HeadsetControls` has `SilentOutput` start some silence to claim them, and again whenever other audio starts.

## Architecture

One Gradle module, Kotlin and Jetpack Compose, under `app/src/main/java/com/emom/timer/`:

| Package | Role |
|---|---|
| `domain` | Pure Kotlin. `WorkoutTimeline` maps time to rounds and phases, `CueSchedule` lists every cue, `WorkoutEngine` is the state machine |
| `data` | Timers and settings as JSON files in DataStore |
| `audio` | `CuePlayer`: generated beeps, text-to-speech, audio focus |
| `service` | `WorkoutController` owns the current workout; `WorkoutService` is the foreground service that plays cues |
| `cast` | Sends the workout to the TV |
| `ui` | Compose screens and theme |

- **Time is computed, not counted.** Position always comes from `SystemClock.elapsedRealtime()`, so a slow frame or late wake-up cannot make the clock drift. Cues more than 0.7 s late are dropped rather than played in a burst.
- **One owner.** The engine's `StateFlow` is the only workout state. The screen, notification, service and TV all read it, so rotation or leaving the app changes nothing.
- **Background audio.** A `mediaPlayback` foreground service, started while the app is visible, plus a partial wake lock while running.
- **`targetSdk` is 36.** From 37 on, Android blocks Cast discovery unless the app holds a local network permission. Handle that before raising it.

## Showing the clock on a TV

The phone stays the controller and plays all sounds. The TV must support Google Cast; any other TV with HDMI needs a Chromecast or Google TV dongle. The Cast button is hidden until this one-time setup is done:

1. Host the `receiver/` folder on any public HTTPS site.
2. Register in the [Google Cast SDK Developer Console](https://cast.google.com/publish) (one-time fee) and add a **Custom Receiver** with the URL of the hosted `index.html`.
3. Until the receiver is published, also register your Cast device's serial number there, then restart the device.
4. Put the receiver's app ID in `gradle.properties` as `castAppId=XXXXXXXX` and rebuild.

To preview the TV page, open `receiver/index.html?demo` in a desktop browser. The options are listed above `demo()` in `receiver/receiver.js`.
