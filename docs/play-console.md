# Google Play Console: what to enter

FitTrack was first distributed on the **internal testing** track. The developer account is now an organization account, which can release to **production** directly (the 12-testers/14-days closed test only applies to personal accounts created after November 2023). These are the answers for the forms the Play Console may ask for. Internal testing does not need a public store listing, but Play can still ask for some of the "App content" declarations before the first rollout.

## Create the app

| Field | Answer |
|---|---|
| App name | FitTrack |
| Default language | English |
| App or game | App |
| Free or paid | Free |

The package name, `io.github.ultimaitech2.fittrack`, is taken from the first uploaded bundle.

## Upload a release

1. Test and release → Testing → **Internal testing**.
2. Testers tab: create an email list with your own Google account and save.
3. Releases tab → **Create new release**.
4. App signing: accept **Play App Signing** (Google generates and keeps the key that signs installs). The key the GitHub build signs `FitTrack.aab` with becomes the *upload key*: RSA 4096, SHA-256 fingerprint `3D:5C:12:B2:1F:7A:A6:3F:BA:76:25:AD:53:35:9F:D8:4D:00:F2:3C:AA:5B:A2:3E:18:1C:E6:DE:E0:1F:1D:3C`. (Play only accepts RSA upload keys; the first bundles, signed with the EC key the APK uses, were rejected with "Die Signatur deines Android App Bundle ist ungültig".)
5. Upload `FitTrack.aab` from the newest GitHub release (`android-v1.0.N`).
6. Release name: leave the default. Release notes: optional.
7. Save → Review release → **Start rollout to Internal testing**.
8. Testers tab → copy the **opt-in link**, open it on the phone, accept, then install from the Play Store.

For later versions only steps 3, 5 and 7 are needed. Play rejects a bundle whose version code was already uploaded; every GitHub build has a higher one.

## Release to production

The same `FitTrack.aab` serves every track; nothing in the build changes.

1. Test and release → **Production** → Releases tab → **Create new release**.
2. Upload `FitTrack.aab` from the newest GitHub release, or **Add from library** to promote the bundle already on internal testing.
3. Release notes: `docs/play-store/` has them. Save → Review release.
4. Before the first production rollout Play needs the full store listing (`docs/play-store-listing.md`, graphics in `docs/play-store/`), every App content declaration below, and Countries/regions under Production. Fix whatever the review page lists.
5. **Start rollout to Production**. Google reviews the first production release, usually within a few days.

## Automatic upload

With the GitHub secret `PLAY_SERVICE_ACCOUNT_JSON` set, every build of the default branch uploads `FitTrack.aab` to the **production** track as a **draft** with the notes from `docs/play-store/release-notes.txt` (update them before merging). Nothing reaches users until you press **Start rollout to Production** in the Play Console. The GitHub release with the `.aab` and the `.apk` is still created.

One-time setup:

1. [Google Cloud Console](https://console.cloud.google.com/): create a project (or pick one) and enable the **Google Play Android Developer API** (APIs & Services → Library).
2. IAM & Admin → Service accounts → **Create service account** (name e.g. `fittrack-play-upload`, no roles needed). Open it → Keys → Add key → **JSON**. A `.json` file downloads.
3. Play Console → **Users and permissions** → Invite new users → the service account's email (`…@….iam.gserviceaccount.com`). App permissions → add FitTrack with **Release to production, exclude devices, and use Play App Signing** and **Release apps to testing tracks**. Invite. It can take up to a day before the account can upload.
4. GitHub → repository Settings → Secrets and variables → Actions → **New repository secret**: name `PLAY_SERVICE_ACCOUNT_JSON`, value the whole content of the JSON file. Then delete the downloaded file.

Without the secret, the upload steps are skipped and the bundle has to be uploaded by hand as above.

## App content declarations

| Section | Answer |
|---|---|
| Privacy policy | `https://ultimaitech2.github.io/FitTrack/privacy.html` |
| App access | All functionality is available without special access |
| Ads | No, the app does not contain ads |
| Content rating | Category: All other app types. Answer **No** to every question (no violence, user interaction, sharing of location, purchases, etc.) |
| Target audience | 18 and over |
| News app | No |
| Data safety | Does the app collect or share user data? **No**. (All data stays on the device; the app makes no network requests.) |
| Government app | No |
| Financial features | None |
| Health apps | Tick **Activity and fitness** only. The app does not connect to Health Connect, sensors or medical services. |

## App category (only if a store listing is requested)

Health & Fitness. The store listing text (English and German, within Play's length limits) is in `docs/play-store-listing.md`. Contact email: your own choice.
