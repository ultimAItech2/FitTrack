# Google Play Console: what to enter

FitTrack is distributed on the **internal testing** track only. These are the answers for the forms the Play Console may ask for. Internal testing does not need a public store listing, but Play can still ask for some of the "App content" declarations before the first rollout.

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
4. App signing: accept **Play App Signing** (Google generates and keeps the key that signs installs). The key used by the GitHub build becomes the *upload key*. Its SHA-256 fingerprint is `C8:1A:B7:DA:03:94:23:59:07:EC:DB:E3:D2:70:B5:30:3C:A1:C0:E3:54:D2:0B:63:67:D0:EC:3B:3C:12:57:8F`.
5. Upload `FitTrack.aab` from the newest GitHub release (`android-v1.0.N`).
6. Release name: leave the default. Release notes: optional.
7. Save → Review release → **Start rollout to Internal testing**.
8. Testers tab → copy the **opt-in link**, open it on the phone, accept, then install from the Play Store.

For later versions only steps 3, 5 and 7 are needed. Play rejects a bundle whose version code was already uploaded; every GitHub build has a higher one.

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

Health & Fitness. Short description: "Plan workouts, log sets each week and track your progress." Contact email: your own choice.
