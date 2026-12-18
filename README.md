# Repstead

A mobile-first web app for planning workouts, logging sets every week and watching progress.

- **Plan** – 1 to 7 training days, folded by default: tap a day to open it, Save folds it again. Add, rename, reorder and delete days and exercises. "Use the 5-day split" loads a ready plan (chest & triceps, back & biceps, legs & shoulders, upper body, lower body; 6 exercises each, 3 sets of 8–12) from `src/lib/templates.ts`. It replaces only the plan: logged exercises are archived and stay on the Progress page.
- **Log** – each week, tap a day to fold it open and enter weight and reps for every set; Save folds it again. Last week's numbers are shown and can be filled in with one tap. Earlier weeks can be opened and corrected.
  - A **suggestion** per exercise says whether to add weight or reps today.
  - A **rest timer** starts when a set gets its reps.
  - An exercise can be **swapped** for another one, or an extra one **added**, for a single workout without touching the plan.
- **Progress** – a dashboard computed from the log: days trained, the volume of the last workout against the same day last time, weekly volume with a per-day breakdown of this week, streak, new records, plain-language findings, and a trend per exercise. Each exercise has a detail page with the heaviest set week over week, estimated one-rep max, volume, records and full history. **Body weight** has its own page with a trend chart.
- **Settings** – kilograms or pounds, light or dark, rest timer, backup export and import.

## Where the data lives

Everything is stored in the browser on the device (`localStorage`). There is no account and no server. Use **Settings → Export backup** to keep a copy or to move to another phone.

On iPhone, add the app to the Home Screen: Safari may clear the storage of ordinary websites that are not visited for a while, but not of installed apps.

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
- **Rest timer.** Starts when a set in the current week gets its reps, not when an earlier week is corrected. The default time is in Settings (90 seconds, or off) and each exercise can have its own. When the rest is over the bar turns blue and counts up, with a short tone (optional) and a vibration where the device supports them. While a rest counts down the app asks the phone to keep the screen on. In the **Android app** the rest also shows on the lock screen: an ongoing notification whose countdown Android draws itself, so it keeps running when the app is closed or the screen is off (on Android 16 it can appear as a Live Update). At the end an alarm replaces it with "Rest over" and vibrates, without sound. This needs the notification permission (asked at the first rest) and, for an on-time vibration while locked, "Alarms & reminders"; Settings → Rest timer shows both. Native code: `android/app/src/main/java/io/github/ultimaitech2/fittrack/RestTimer*.java`. On the website the timer only works while the page is open.
- **Swapped and added exercises.** They are stored with the logged day, not in the plan. A stand-in counts as its planned exercise for "day done". A planned exercise can only be swapped while it has no sets logged that week, so nothing that was entered is ever hidden.
- **Body weight.** One entry per calendar day. A set without a weight counts body weight × reps towards volume. For an exercise marked as a body weight exercise in the plan, the entered weight is added on top (a pull-up with 10 kg counts body weight + 10). Each week uses the latest entry up to the end of that week; weeks before the first entry use the first entry. Estimated one-rep max and records keep using the entered weight only.

## Design

The look follows a generated design system: blue on slate, Barlow and Barlow Condensed type, bold colour blocks. Green appears only on "improved" and "done" markers. `design-system/fittrack/MASTER.md` holds the generated system and `IMPLEMENTATION.md` next to it records how the app applies it and where it differs. Light and dark themes are both supported, text sizes follow the device's text size setting, and motion is reduced when the device asks for it.

## Development

```sh
npm install
npm run dev      # local dev server
npm test         # unit tests (Vitest)
npm run build    # type-check and build to dist/
npm run preview  # serve the production build
```

Built with Vite, React and TypeScript. Charts are hand-written SVG. Fonts are bundled so the app works offline. `vite-plugin-pwa` generates the manifest and service worker for offline use.

## Android app

The same app is wrapped as an Android app with [Capacitor](https://capacitorjs.com). The Android project is in `android/`; the web files are copied into it at build time, so the app works offline and makes no network requests.

- **Distribution:** Google Play, internal testing track. Play installs and updates the app. Earlier versions were sideloaded APKs with an in-app updater; that was dropped because Play Protect flags self-updating apps from outside the store.
- **Sideloaded APK:** every release also carries `FitTrack.apk` on purpose, next to the Play bundle. It is signed with the original key, so it installs over the sideloaded version and keeps the data. A phone on 1.0.7 or older is offered it by its built-in updater once; from then on the app no longer updates itself, and a newer `FitTrack.apk` has to be downloaded from the release page and opened by hand. The Play version is signed by Google and cannot replace a sideloaded one in place: export a backup, uninstall, install from Play, import.
- **Releasing:** every push to the default branch builds a signed Android App Bundle and publishes it as `Repstead.aab` (next to `FitTrack.apk`) in a GitHub release (`android-v1.0.N`). Upload that file in the Play Console. Step-by-step answers for the console are in `docs/play-console.md`.
- **Signing:** two keys, both base64-encoded PKCS12 keystores in repository secrets.
  - `ANDROID_KEYSTORE_BASE64` (EC key, alias `fittrack`) signs `FitTrack.apk`. Phones that installed the app from a file only accept updates signed with this exact key, so it must never change.
  - `ANDROID_UPLOAD_KEYSTORE_BASE64` (RSA 4096, alias `upload`) signs `Repstead.aab`. It is the Play *upload key*; Play requires RSA and rejects EC keys. Google signs what it installs from Play with its own app signing key.
  - If a secret is missing, the workflow skips that file. It checks both signatures before publishing.
- **Permissions:** `INTERNET` (required by the Capacitor WebView; the app makes no requests), and for the rest timer `VIBRATE`, `POST_NOTIFICATIONS` (asked at the first rest), `SCHEDULE_EXACT_ALARM` ("Alarms & reminders", off until the user allows it) and `POST_PROMOTED_NOTIFICATIONS` (Android 16 Live Updates).
- **Data:** the app keeps its own data, separate from the browser version. Move data with **Settings → Export backup** and **Import backup**. In the app, Export backup opens the share sheet.
- **Old name:** the app was called FitTrack until December 2026; Play rejected that name. A few identifiers keep the old name on purpose, because changing them would break existing installs or data: the package id `io.github.ultimaitech2.fittrack` (Play and installed copies identify the app by it), the storage key `fittrack:v1`, the release file `FitTrack.apk` (the in-app updater in 1.0.7 and older looks for that exact name), the signing key alias `fittrack`, and the repository name and GitHub Pages path.
- **Privacy policy:** `public/privacy.html`, served at `https://ultimaitech2.github.io/FitTrack/privacy.html`.

To build locally you need the Android SDK and JDK 21:

```sh
npm run build:android          # build the web files and copy them into android/
cd android && ./gradlew bundleDebug
```

App icons and splash screens are generated from `assets/` with `npx @capacitor/assets generate --android`.

## Deployment

`.github/workflows/deploy.yml` runs the tests and the build on every push, publishes the default branch to GitHub Pages and builds the Android app bundle for Google Play. In the repository settings, Pages must be set to **Source: GitHub Actions**.
