# Google Play store listing

Text for Play Console → Grow users → Store presence → Main store listing. English is the default language; the German text goes in as a translation (Store listing → Manage translations → German, de-DE). Play's limits: app name 30 characters, short description 80, full description 4,000. The counts below were checked.

Category: **Health & Fitness**. Tags, if asked: Workout tracker, Fitness.

## English (en-US)

**App name** (8/30)

FitTrack

**Short description** (76/80)

Plan your training week, log every set and see your progress week over week.

**Full description**

FitTrack is a simple workout log for people who train with a plan. Set up your training week once, log the weight and reps of every set, and FitTrack turns your log into clear progress, week after week.

YOUR PLAN
• 1 to 7 training days, each with its own exercises, target sets and reps
• Rename, reorder, change or remove days and exercises at any time
• Swap an exercise or add an extra one for a single workout without changing your plan

LOGGING THAT STAYS OUT OF THE WAY
• Enter weight and reps per set with large number fields
• Last time's numbers are shown next to every exercise and can be filled in with one tap
• A suggestion per exercise tells you whether to add weight or reps today
• Bodyweight exercises such as pull-ups and dips are counted by reps
• Correct earlier weeks whenever you need to

REST TIMER
• Starts by itself when you finish a set, or with one tap
• A default rest time plus an own time per exercise
• Shows the countdown on your lock screen and vibrates when the rest is over

PROGRESS AT A GLANCE
• Heaviest set per exercise, week over week, with the change in kg or lb and in percent
• Volume of your last workout compared with the same day last time, and each day of this week
• Weekly volume over the last 12 weeks
• Estimated one-rep max, personal records and full history per exercise
• Plain-language highlights: new records, exercises that are moving up, and ones that have stalled
• Training streak and days trained this week
• Optional body weight log with a trend chart

YOUR DATA STAYS ON YOUR PHONE
• No account, no ads, no tracking
• FitTrack makes no network requests; everything is stored on your device
• Export a backup file whenever you like and import it on a new phone

MADE FOR EVERYDAY USE
• Works offline in the gym
• Kilograms or pounds
• Light and dark theme

FitTrack is a training log, not medical advice. Talk to a professional before starting a new training programme.

## German (de-DE)

**App name** (8/30)

FitTrack

**Kurzbeschreibung** (73/80)

Plane deine Trainingswoche, logge jeden Satz und sieh deinen Fortschritt.

**Vollständige Beschreibung**

FitTrack ist ein einfaches Trainingstagebuch für alle, die nach Plan trainieren. Du legst deine Trainingswoche einmal an, trägst Gewicht und Wiederholungen jedes Satzes ein, und FitTrack macht daraus einen klaren Fortschritt, Woche für Woche.

DEIN PLAN
• 1 bis 7 Trainingstage, jeder mit eigenen Übungen, Zielsätzen und Wiederholungen
• Tage und Übungen jederzeit umbenennen, umsortieren, ändern oder löschen
• Eine Übung für ein einzelnes Training tauschen oder eine zusätzliche einfügen, ohne den Plan zu ändern

LOGGEN OHNE UMWEGE
• Gewicht und Wiederholungen pro Satz in großen Zahlenfeldern eintragen
• Die Werte vom letzten Mal stehen bei jeder Übung und lassen sich mit einem Tipp übernehmen
• Ein Vorschlag pro Übung sagt dir, ob du heute mehr Gewicht oder mehr Wiederholungen machen solltest
• Übungen mit Körpergewicht wie Klimmzüge und Dips zählen nach Wiederholungen
• Frühere Wochen kannst du jederzeit korrigieren

PAUSENTIMER
• Startet von selbst, wenn du einen Satz abschließt, oder mit einem Tipp
• Eine Standard-Pausenzeit und eine eigene Zeit pro Übung
• Zeigt den Countdown auf dem Sperrbildschirm und vibriert, wenn die Pause vorbei ist

FORTSCHRITT AUF EINEN BLICK
• Schwerster Satz pro Übung, Woche für Woche, mit der Veränderung in kg oder lb und in Prozent
• Volumen deines letzten Trainings im Vergleich zum selben Tag beim letzten Mal, dazu jeder Tag dieser Woche
• Wochenvolumen der letzten 12 Wochen
• Geschätztes 1-Wiederholungs-Maximum, persönliche Rekorde und der ganze Verlauf pro Übung
• Hinweise in klaren Worten: neue Rekorde, Übungen, die zulegen, und solche, die stagnieren
• Trainingsserie und Trainingstage dieser Woche
• Optionales Körpergewicht-Tagebuch mit Verlaufsdiagramm

DEINE DATEN BLEIBEN AUF DEINEM HANDY
• Kein Konto, keine Werbung, kein Tracking
• FitTrack stellt keine Internetverbindung her; alles wird auf deinem Gerät gespeichert
• Exportiere jederzeit eine Sicherungsdatei und importiere sie auf einem neuen Handy

FÜR DEN TRAININGSALLTAG
• Funktioniert offline im Studio
• Kilogramm oder Pfund
• Helles und dunkles Design

FitTrack ist ein Trainingstagebuch und keine medizinische Beratung. Sprich vor einem neuen Trainingsprogramm mit einer Fachperson.

## Release notes ("What's new" / Versionshinweise)

Goes into the release, not the store listing: Test and release → Production → Create new release → Release notes. The same text is in `docs/play-store/release-notes.txt`. Limit: 500 characters per language. Paste the whole block, tags included; Play shows each part to people with that language. If the app has only one language set up in Play, keep only that language's part.

```
<en-US>
FitTrack 2.0 is a new, fully native Android app.
• Plan 1 to 7 training days and log weight and reps for every set
• Rest timer on the lock screen that vibrates when the rest is over
• Progress week over week, records and trends; body weight log
• Your data moves over by itself on the first start and stays on your phone
</en-US>
<de-DE>
FitTrack 2.0 ist eine neue, vollständig native Android-App.
• 1 bis 7 Trainingstage planen, Gewicht und Wiederholungen jedes Satzes eintragen
• Pausentimer auf dem Sperrbildschirm, der am Ende der Pause vibriert
• Fortschritt Woche für Woche, Rekorde und Trends; Körpergewicht
• Deine Daten werden beim ersten Start übernommen und bleiben auf deinem Handy
</de-DE>
```

## Graphics

All in `docs/play-store/`, made from the app with sample data. The phone screenshots show the 2.0 (native) screens. `ScreenshotTest` renders them as PNG files in `play/` of the `screenshots` artifact of every workflow run (or of `app/build/outputs/roborazzi/` locally); they are stored here as JPEG at quality 90.

| Play Console field | File | Size |
|---|---|---|
| App icon | `icon-512.png` | 512 × 512 PNG |
| Feature graphic | `feature-graphic.jpg` | 1024 × 500 JPEG |
| Phone screenshots (2 to 8) | `1-progress.jpg`, `2-log.jpg`, `3-week-over-week.jpg`, `4-volume.jpg`, `5-plan.jpg`; dark versions `*-dark.jpg` | 1080 × 1920 JPEG |

Suggested upload order for the 8 phone screenshots: 1-progress, 2-log, 3-week-over-week, 4-volume, 5-plan, 1-progress-dark, 2-log-dark, 3-week-over-week-dark.
