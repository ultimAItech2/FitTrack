# FitTrack

Native Android workout tracker in Kotlin and Jetpack Compose: plan (1–7 days), weekly per-set logging, progress dashboard. No backend; the data is one JSON file in the app's private storage. Distributed on Google Play (production, company account) and as a sideloaded `FitTrack.apk`. See `README.md` for behaviour, formulas and the code layout.

## Commands

- `./gradlew testDebugUnitTest` – unit tests, parity tests against the old TypeScript results, Robolectric tests
- `./gradlew lintDebug assembleDebug` – lint and a debug APK
- `./gradlew recordRoborazziDebug` – screenshots of every screen into `app/build/outputs/roborazzi/`

Needs JDK 21 and the Android SDK (platform 37.2). Pushing to the default branch runs the tests, publishes `site/` to GitHub Pages and publishes a signed app bundle for Google Play as a GitHub release (`.github/workflows/deploy.yml`).

## Design

- The visual design follows `design-system/fittrack/MASTER.md` as adapted in `design-system/fittrack/IMPLEMENTATION.md`. Read both before changing how something looks.
- All colours, shapes, spacing, motion and type styles are tokens in `ui/theme/Theme.kt`. Use them; do not hard-code values in screens.
- Text sizes are in `sp` so they follow the phone's font size; do not use fixed heights that would clip text.
- Chart colours (`series`, `seriesSoft`) are validated separately and are not brand colours. Keep them unless you re-validate.
- Check both themes, 320dp width and 200 % font size after any layout change (`ScreenshotTest`). Text contrast must stay at or above 4.5:1 (3:1 for large text).

## Data compatibility

- The stored file and backups use the format of the earlier versions (`domain/Backup.kt`): old backups must import, and new backups must stay importable by the old versions. `ParityTest` and `BackupTest` guard this.
- `data/LegacyImport.kt` moves the data of 1.x (Capacitor web view `localStorage`, origin `https://localhost`) on the first start. Keep it until no phone runs 1.x any more; it makes no network request.

## Android releases

The workflow builds a `.aab` signed with the RSA upload key (`ANDROID_UPLOAD_KEYSTORE_BASE64`; Play rejects EC keys) and attaches it to a GitHub release; the owner uploads it in the Play Console by hand (`docs/play-console.md`). Every release also carries `FitTrack.apk`, signed with the original EC key (`ANDROID_KEYSTORE_BASE64`, which must never change, or installed copies can't update), for phones that install the app from a file. The owner wants the APK kept next to the Play version, so do not remove it from the workflow. The package id `io.github.ultimaitech2.fittrack` must not change. The version code is the workflow run number and must keep increasing. Do not add self-update code or the `REQUEST_INSTALL_PACKAGES` permission: Play forbids apps updating themselves, and it caused Play Protect warnings when the app was sideloaded. The app has no `INTERNET` permission and makes no network requests; `site/privacy.html` says so, so update it if that or any permission changes.

## Rest timer on the lock screen

`rest/RestTimer.kt` holds the running rest and mirrors it to `rest/RestTimerNotifications.kt` and `RestTimerReceiver.kt`: an ongoing countdown notification and an alarm that vibrates at the end (vibration only, no sound, by the owner's choice). It cancels the lock-screen timer only for a rest started in the same process, so a cold start does not clear a countdown still on the lock screen. The receiver keeps its class name from 1.x so pending alarms survive the update. Notification channel settings are fixed once created on a phone; changing their sound or vibration needs new channel ids. Keep `site/privacy.html` in line with the permissions.

## Website

Retired. GitHub Pages serves only `site/` (privacy policy for Play, a notice page that offers the web version's leftover browser data as a backup file, and a `sw.js` that removes the old offline copy). Keep `privacy.html` at its address: the Play listing links to it.

## Skills in this repo

- `.claude/skills/ui-ux-pro-max` – design recommendations and a UX checklist (local Python search, no network).
