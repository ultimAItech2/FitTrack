# Google Play Console: what to enter

FitTrack is released to **production** on Google Play from the owner's company (organization) developer account. These are the answers for the forms the Play Console asks for.

## Moving the app to the company account

The app was first published from a personal account, on the internal testing track. To keep the package name `io.github.ultimaitech2.fittrack` (and with it every existing install and its data), **transfer the app** to the company account instead of creating a new one: a package name can only ever belong to one app on Play, so a new app in the company account would need a new package name, and installed copies could not update to it.

1. Set up the company account (organization account, verified with a D-U-N-S number).
2. Start the transfer from the old account, as Google's Play Console Help article "Transfer apps to a different developer account" describes (the place in the console has moved over the years; search the help for "transfer apps"). You need the account ID of the company account; Google may also ask for the transaction ID of the old account's registration fee.
3. The transfer keeps the app's history, users, ratings and its **Play App Signing key**. The upload key stays the same (see below), so the GitHub builds need no change.

Organization accounts do not need the closed test with 12 testers over 14 days that new personal accounts must run before production.

## Create the app (only if starting from scratch)

| Field | Answer |
|---|---|
| App name | FitTrack |
| Default language | English |
| App or game | App |
| Free or paid | Free |

The package name, `io.github.ultimaitech2.fittrack`, is taken from the first uploaded bundle.

## Upload a release

1. Test and release → **Production** → Releases → **Create new release**.
2. App signing: Play App Signing is already set up (it came along with the transfer). The key the GitHub build signs `FitTrack.aab` with is the *upload key*: RSA 4096, SHA-256 fingerprint `3D:5C:12:B2:1F:7A:A6:3F:BA:76:25:AD:53:35:9F:D8:4D:00:F2:3C:AA:5B:A2:3E:18:1C:E6:DE:E0:1F:1D:3C`. (Play only accepts RSA upload keys; the first bundles, signed with the EC key the APK uses, were rejected with "Die Signatur deines Android App Bundle ist ungültig".)
3. Upload `FitTrack.aab` from the newest GitHub release (`android-v2.0.N`).
4. Release name: leave the default. Release notes: paste `docs/play-store/release-notes.txt`.
5. Countries/regions: choose where the app is offered (Production → Countries/regions) before the first production release.
6. Save → Review release → **Start rollout to Production**. A staged rollout (for example 20 %) is offered; full rollout is fine for this app.

The first production release, and every release after a change to the store listing or the declarations, goes through Google's review, which can take a few days. Play rejects a bundle whose version code was already uploaded; every GitHub build has a higher one.

### First release of 2.0

Version 2.0 replaces the web-view app with a native one. On its first start it reads the data of the earlier version on the phone and moves it into its own storage. Before rolling out, check this on a phone (see README, "Checking the move to 2.0").

## Store listing

Production needs a complete store listing: Grow users → Store presence → Main store listing. The text (English and German, within Play's length limits) and the graphics are in `docs/play-store-listing.md` and `docs/play-store/`. Contact email: the company's support address. Category: Health & Fitness.

## App content declarations

| Section | Answer |
|---|---|
| Privacy policy | `https://ultimaitech2.github.io/FitTrack/privacy.html` |
| App access | All functionality is available without special access |
| Ads | No, the app does not contain ads |
| Content rating | Category: All other app types. Answer **No** to every question (no violence, user interaction, sharing of location, purchases, etc.) |
| Target audience | 18 and over |
| News app | No |
| Data safety | Does the app collect or share user data? **No**. (All data stays on the device; the app has no internet permission and makes no network requests.) |
| Government app | No |
| Financial features | None |
| Health apps | Tick **Activity and fitness** only. The app does not connect to Health Connect, sensors or medical services. |
| Exact alarms | If asked about `SCHEDULE_EXACT_ALARM`: the app does not get it automatically; the user turns on "Alarms & reminders" in Settings → Rest timer, for an on-time vibration at the end of a rest. |
