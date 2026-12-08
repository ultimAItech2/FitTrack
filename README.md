# FitTrack

An Android app for planning workouts, logging sets every week and watching progress. Written in Kotlin with Jetpack Compose; distributed on Google Play.

- **Plan** – 1 to 7 training days. Add, rename, reorder and delete days and exercises. "Use the 5-day split" loads a ready plan (chest & triceps, back & biceps, legs & shoulders, upper body, lower body; 6 exercises each, 3 sets of 8–12) from `domain/Templates.kt`. It replaces only the plan: logged exercises are archived and stay on the Progress page.
- **Log** – each week, enter weight and reps for every set. Last week's numbers are shown and can be filled in with one tap. Earlier weeks can be opened and corrected.
  - A **suggestion** per exercise says whether to add weight or reps today.
  - A **rest timer** starts when a set gets its reps.
  - An exercise can be **swapped** for another one, or an extra one **added**, for a single workout without touching the plan.
- **Progress** – a dashboard computed from the log: days trained, the volume of the last workout against the same day last time, weekly volume with a per-day breakdown of this week, streak, new records, plain-language findings, and a trend per exercise. Each exercise has a detail page with the heaviest set week over week, estimated one-rep max, volume, records and full history. **Body weight** has its own page with a trend chart.
- **Settings** – kilograms or pounds, light or dark, rest timer, backup export and import.

## Where the data lives

Everything is stored on the phone, in one JSON file in the app's private storage (`files/fittrack-v1.json`, the same format as a backup). There is no account and no server, and the app has no internet permission. Use **Settings → Export backup** (share sheet) to keep a copy or to move to another phone; **Import backup** reads a file from Android's file picker. Backups made by the earlier web and Capacitor versions import unchanged, and those versions can import backups made by this one.

Android's own backup (`allowBackup`) also covers the data file.

## How progress is calculated

- A set counts once it has reps. An empty weight is read as bodyweight.
- Volume is weight × reps, summed over sets.
- Strength is the best set of the week converted to an estimated one-rep max with the Epley formula, `weight × (1 + reps / 30)`. Bodyweight exercises use the most reps in a set instead.
- **Week over week** (exercise page): the heaviest weight of each logged week (the most reps in a set for bodyweight exercises) and its change in kg and % from the previous week the exercise was logged; a gap of more than one week is shown as "· 2 wks".
- **Workout volume** (dashboard): the "Last workout" tile is the most recent workout day (latest week, then the day changed last; correcting an older week doesn't count) compared with the same day the last time it was trained. Under the weekly chart, each day trained this week is listed with its volume and the same comparison.
- The trend compares the latest week with the most recent result at least four weeks older (or the first result when the history is shorter). Changes within ±1% count as steady.
- A record is a week that beats every earlier week of the same exercise.
- Exercises with the same name share one history, whichever day they are on. That includes exercises swapped in or added for a single workout.
- Weeks are ISO weeks, Monday to Sunday.

## Suggestions, rest timer and body weight

- **Suggestion.** Needs target reps that read as a number or a range ("8", "8–12"). It looks at the sets of the last time the exercise was logged: when every planned set reached the top of the range, it suggests more weight (2.5 kg or 5 lb; 1 kg or 2.5 lb up to 10 kg / 20 lb); when a set was below the bottom of the range, it says to stay until every set reaches it; otherwise it says to add a rep.
- **Rest timer.** Starts when a set in the current week gets its reps, not when an earlier week is corrected. The default time is in Settings (90 seconds, or off) and each exercise can have its own. When the rest is over the bar turns blue and counts up, with a short tone (optional) and a vibration where the device supports them. While a rest counts down the app keeps the screen on. The rest also shows on the lock screen: an ongoing notification whose countdown Android draws itself, so it keeps running when the app is closed or the screen is off (on Android 16 it can appear as a Live Update). At the end an alarm replaces it with "Rest over" and vibrates, without sound. This needs the notification permission (asked at the first rest) and, for an on-time vibration while locked, "Alarms & reminders"; Settings → Rest timer shows both. Code: `rest/` and `RestTimerReceiver.kt`.
- **Swapped and added exercises.** They are stored with the logged day, not in the plan. A stand-in counts as its planned exercise for "day done". A planned exercise can only be swapped while it has no sets logged that week, so nothing that was entered is ever hidden.
- **Body weight.** One entry per calendar day. A set without a weight counts body weight × reps towards volume. For an exercise marked as a body weight exercise in the plan, the entered weight is added on top (a pull-up with 10 kg counts body weight + 10). Each week uses the latest entry up to the end of that week; weeks before the first entry use the first entry. Estimated one-rep max and records keep using the entered weight only.

## Design

The look follows a generated design system: blue on slate, Barlow and Barlow Condensed type, bold colour blocks. Green appears only on "improved" and "done" markers. `design-system/fittrack/MASTER.md` holds the generated system and `IMPLEMENTATION.md` next to it records how the app applies it and where it differs. The tokens are in `ui/theme/Theme.kt`. Light and dark themes are both supported, text sizes follow the phone's font size setting, and animations follow the phone's animation setting.

## Code

All sources are under `app/src/main/java/io/github/ultimaitech2/fittrack/`:

- `model/` – the data types (plan, sessions, settings, body weight).
- `domain/` – everything that is computed: the state reducer, analysis, suggestions, weeks and dates, units and number formatting, backup parsing and writing. Plain Kotlin without Android, fully unit-tested.
- `data/` – `Store` (state in memory, written to disk in the background) and `LegacyImport` (see below).
- `rest/` – the in-app rest timer, the lock-screen notification and alarm, the end tone.
- `ui/` – Compose: theme, components (charts, fields, sheets), one file per screen, and `FitTrackApp.kt` with navigation and the tab bar.

The domain code is a port of the earlier TypeScript version. `app/src/test/resources/parity/` holds outputs recorded from the TypeScript code; `ParityTest` checks that the Kotlin code gives the same results, and the unit tests are ports of the old Vitest suites.

## Development

You need JDK 21 and the Android SDK (platform 37.2, build tools 37).

```sh
./gradlew testDebugUnitTest      # unit, parity and Robolectric tests
./gradlew assembleDebug          # debug APK in app/build/outputs/apk/debug/
./gradlew installDebug           # install on a connected phone
./gradlew recordRoborazziDebug   # screenshots of every screen into app/build/outputs/roborazzi/
```

`ScreenshotTest` renders every screen with sample data in both themes, at 320 dp and at 200 % font size, plus the Google Play phone screenshots (1080 × 1920, in `play/`). Look at them after any layout change. The workflow's test job keeps the same images as the `screenshots` artifact of each run.

## Android app

- **Distribution:** Google Play, production track, from the owner's company developer account. Step-by-step answers for the console, including moving the app to the company account, are in `docs/play-console.md`; the store listing is in `docs/play-store-listing.md`.
- **Sideloaded APK:** every release also carries `FitTrack.apk` on purpose, next to the Play bundle. It is signed with the original key, so it installs over a sideloaded version and keeps the data. The app does not update itself; a newer `FitTrack.apk` has to be downloaded from the release page and opened by hand. The Play version is signed by Google and cannot replace a sideloaded one in place: export a backup, uninstall, install from Play, import.
- **Releasing:** every push to the default branch builds a signed Android App Bundle and publishes it as `FitTrack.aab` (next to `FitTrack.apk`) in a GitHub release (`android-v2.0.N`). Upload that file in the Play Console. The version code is the workflow run number, so it always grows.
- **Signing:** two keys, both base64-encoded PKCS12 keystores in repository secrets.
  - `ANDROID_KEYSTORE_BASE64` (EC key, alias `fittrack`) signs `FitTrack.apk`. Phones that installed the app from a file only accept updates signed with this exact key, so it must never change.
  - `ANDROID_UPLOAD_KEYSTORE_BASE64` (RSA 4096, alias `upload`) signs `FitTrack.aab`. It is the Play *upload key*; Play requires RSA and rejects EC keys. Google signs what it installs from Play with its own app signing key.
  - If a secret is missing, the workflow skips that file. It checks both signatures before publishing.
- **Permissions:** for the rest timer only: `VIBRATE`, `POST_NOTIFICATIONS` (asked at the first rest), `SCHEDULE_EXACT_ALARM` ("Alarms & reminders", off until the user allows it) and `POST_PROMOTED_NOTIFICATIONS` (Android 16 Live Updates). No `INTERNET`.
- **Privacy policy:** `site/privacy.html`, served at `https://ultimaitech2.github.io/FitTrack/privacy.html`.

### Moving from 1.x to 2.0

Versions 1.x were the web app inside a Capacitor web view, with the data in the web view's `localStorage` (key `fittrack:v1`, origin `https://localhost`). On its first start, 2.0 opens an invisible web view on that same origin (no network request is made), reads the stored data, and saves it in its own file (`data/LegacyImport.kt`). A flag records that this was done. If the web view cannot be read within 5 seconds, the app starts empty and tries again at the next start. Data that cannot be parsed is kept aside in `files/legacy-localstorage.json`. The rest-timer receiver keeps its class name, so an alarm set by 1.x still arrives. Keep the import until no phone runs 1.x any more.

### Checking the move to 2.0

This can only be checked on a real phone:

1. Install the last 1.x `FitTrack.apk` (from the GitHub releases), log a workout and a body weight.
2. Install the new `FitTrack.apk` over it. The app should open with everything there.
3. Start a rest, lock the phone: the countdown shows and the phone vibrates at the end.
4. Export a backup through the share sheet and import it again.

## Website

The web version is retired. GitHub Pages now serves only `site/`: the privacy policy that Google Play links to, a notice page at the old address, and a `sw.js` that removes the old offline copy from browsers that installed it. The notice page reads the data the web version left in that browser and offers it as a backup file, which the Android app can import.

## Deployment

`.github/workflows/deploy.yml` runs the tests, lint and a debug build on every push. On the default branch it publishes `site/` to GitHub Pages and builds the signed Android files. In the repository settings, Pages must be set to **Source: GitHub Actions**.
