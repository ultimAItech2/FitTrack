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

The same app is wrapped as an Android app with [Capacitor](https://capacitorjs.com). The Android project is in `android/`; the web files are copied into it at build time, so the app works offline and makes no network requests.

- **Distribution:** Google Play, internal testing track. Play installs and updates the app. Earlier versions were sideloaded APKs with an in-app updater; that was dropped because Play Protect flags self-updating apps from outside the store.
- **Releasing:** every push to the default branch builds a signed Android App Bundle and publishes it as `FitTrack.aab` in a GitHub release (`android-v1.0.N`). Upload that file in the Play Console. Step-by-step answers for the console are in `docs/play-console.md`.
- **Signing:** the GitHub build signs with the key in the repository secret `ANDROID_KEYSTORE_BASE64` (a base64-encoded PKCS12 keystore, alias `fittrack`). On Play this is the *upload key*; Google signs what it installs with its own app signing key.
- **Data:** the app keeps its own data, separate from the browser version. Move data with **Settings → Export backup** and **Import backup**. In the app, Export backup opens the share sheet.
- **Privacy policy:** `public/privacy.html`, served at `https://ultimaitech2.github.io/FitTrack/privacy.html`.

To build locally you need the Android SDK and JDK 21:

```sh
npm run build:android          # build the web files and copy them into android/
cd android && ./gradlew bundleDebug
```

App icons and splash screens are generated from `assets/` with `npx @capacitor/assets generate --android`.

## Deployment

`.github/workflows/deploy.yml` runs the tests and the build on every push, publishes the default branch to GitHub Pages and builds the Android app bundle for Google Play. In the repository settings, Pages must be set to **Source: GitHub Actions**.
