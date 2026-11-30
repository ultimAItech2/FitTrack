# FitTrack

A mobile-first web app for planning workouts, logging sets every week and watching progress.

- **Plan** – 1 to 7 training days. Add, rename, reorder and delete days and exercises.
- **Log** – each week, enter weight and reps for every set. Last week's numbers are shown and can be filled in with one tap. Earlier weeks can be opened and corrected.
- **Progress** – a dashboard computed from the log: days trained, weekly volume, streak, new records, plain-language findings, and a trend per exercise. Each exercise has a detail page with estimated one-rep max, volume, records and full history.
- **Settings** – kilograms or pounds, light or dark, backup export and import.

## Where the data lives

Everything is stored in the browser on the device (`localStorage`). There is no account and no server. Use **Settings → Export backup** to keep a copy or to move to another phone.

On iPhone, add the app to the Home Screen: Safari may clear the storage of ordinary websites that are not visited for a while, but not of installed apps.

## How progress is calculated

- A set counts once it has reps. An empty weight is read as bodyweight.
- Volume is weight × reps, summed over sets.
- Strength is the best set of the week converted to an estimated one-rep max with the Epley formula, `weight × (1 + reps / 30)`. Bodyweight exercises use the most reps in a set instead.
- The trend compares the latest week with the most recent result at least four weeks older (or the first result when the history is shorter). Changes within ±1% count as steady.
- A record is a week that beats every earlier week of the same exercise.
- Exercises with the same name share one history, whichever day they are on.
- Weeks are ISO weeks, Monday to Sunday.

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

The same app is wrapped as an Android app with [Capacitor](https://capacitorjs.com). The Android project is in `android/`; the web files are copied into it at build time, so the installed app needs no connection.

- Download: the latest `FitTrack.apk` is on the repository's Releases page (`/releases/latest/download/FitTrack.apk`).
- The app keeps its own data, separate from the browser version. To move data across, use **Settings → Export backup** in one and **Import backup** in the other.
- In the Android app, "Export backup" opens the share sheet so the file can be saved to Drive or Files.
- **Updates.** The Android app looks for a newer release when it starts (at most every 6 hours) and offers it in a banner; Settings has a manual "Check for updates". Tapping Update downloads the APK into the app's cache and opens Android's installer, which asks for confirmation and only accepts a file signed with the same key. The check is a request to GitHub's public API for this repository's latest release; it sends no data about the user. A browser link cannot start an installation on Android, so the first install is still: download, open, confirm.

Building: the workflow builds the APK on every push to the default branch. It signs and publishes a release only when the repository secret `ANDROID_KEYSTORE_BASE64` holds the signing key (a base64-encoded PKCS12 keystore, alias `fittrack`). Android installs an update only if it is signed with the same key as the installed version, so that secret must stay the same. If it is ever lost, a new key means uninstalling the app (export a backup first) and installing fresh.

To build locally you need the Android SDK and JDK 21:

```sh
npm run build:android          # build the web files and copy them into android/
cd android && ./gradlew assembleDebug
```

App icons and splash screens are generated from `assets/` with `npx @capacitor/assets generate --android`.

## Deployment

`.github/workflows/deploy.yml` runs the tests and the build on every push, publishes the default branch to GitHub Pages and builds the Android app. In the repository settings, Pages must be set to **Source: GitHub Actions**.
