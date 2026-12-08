# FitTrack

Mobile-first workout tracker: plan (1–7 days), weekly per-set logging, progress dashboard. Vite + React + TypeScript, no backend; data lives in `localStorage`. Shipped as a website (GitHub Pages) and as an Android app (Capacitor, `android/`). See `README.md` for behaviour and formulas.

## Commands

- `npm test` – unit tests (Vitest) for `src/lib` and chart helpers
- `npm run build` – type-check and build the website into `dist/`
- `npm run build:android` – build without the service worker and copy into `android/`
- `npm run dev` / `npm run preview` – local servers

Pushing to the default branch runs tests, deploys the website and publishes a signed app bundle for Google Play as a GitHub release (`.github/workflows/deploy.yml`).

## Design

- The visual design follows `design-system/fittrack/MASTER.md` as adapted in `design-system/fittrack/IMPLEMENTATION.md`. Read both before changing how something looks.
- All colours, radii, motion and fonts are tokens at the top of `src/styles.css`. Use the tokens; do not hard-code values in components.
- Font sizes and control heights are in `rem`; do not set a font size on `html` or `:root` (the page opts into OS text scaling).
- Chart colours (`--series`, `--series-soft`) are validated separately and are not brand colours. Keep them unless you re-validate.
- Check both themes, 320px width and 200% text size after any layout change. Text contrast must stay at or above 4.5:1 (3:1 for large text).

## Android releases

The Android app is distributed through Google Play (internal testing). The workflow builds a `.aab` signed with the RSA upload key (`ANDROID_UPLOAD_KEYSTORE_BASE64`; Play rejects EC keys) and attaches it to a GitHub release; the owner uploads it in the Play Console by hand (`docs/play-console.md`). Every release also carries `FitTrack.apk`, signed with the original EC key (`ANDROID_KEYSTORE_BASE64`, which must never change, or installed copies can't update), for phones that install the app from a file. The owner wants the APK kept next to the Play version, so do not remove it from the workflow. The version code is the workflow run number and must keep increasing. Do not add self-update code or the `REQUEST_INSTALL_PACKAGES` permission: Play forbids apps updating themselves, and it caused Play Protect warnings when the app was sideloaded. The app makes no network requests; `public/privacy.html` says so, so update it if that ever changes.

## Rest timer on the lock screen

`src/lib/rest.tsx` mirrors the running rest to the native `RestTimer` plugin in the Android app (`RestTimerPlugin.java`, `RestTimerNotifications.java`, `RestTimerReceiver.java`): an ongoing countdown notification and an alarm that vibrates at the end (vibration only, no sound, by the owner's choice). It cancels the native timer only when a rest that was running in the page ends, so a cold start does not clear a countdown still on the lock screen. Notification channel settings are fixed once created on a phone; changing their sound or vibration needs new channel ids. Keep `public/privacy.html` in line with the permissions. The native part cannot run in a browser; test the plugin calls with a simulated bridge.

## Browser support

Targets: current iPhone Safari and the Android System WebView inside the Android app. Newly available web features are fine as progressive enhancement only: the app must stay fully usable where they are missing (see the fallbacks in `src/components/Sheet.tsx` and the transition rules in `src/styles.css`).

## Skills in this repo

- `.claude/skills/ui-ux-pro-max` – design recommendations and a UX checklist (local Python search, no network).
- `.claude/skills/mobile-app-design` – iOS/Android/accessibility design guidance and local check scripts (contrast, touch targets). Written for React Native: translate its `accessibilityLabel`/`FlatList`-style advice to the web equivalents used here, and where it disagrees with `design-system/fittrack/`, the project design system wins.
- `.claude/skills/modern-web-guidance` – current web platform guidance via `npx modern-web-guidance`. Its CLI sends anonymous usage data, including search queries, unless `DISABLE_TELEMETRY=1` is set; `.claude/settings.json` sets it for this project. Keep it set, and keep queries generic (no personal or project details).
