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

## Development

```sh
npm install
npm run dev      # local dev server
npm test         # unit tests (Vitest)
npm run build    # type-check and build to dist/
npm run preview  # serve the production build
```

Built with Vite, React and TypeScript. Charts are hand-written SVG. `vite-plugin-pwa` generates the manifest and service worker for offline use.

## Deployment

`.github/workflows/deploy.yml` runs the tests and the build on every push and publishes the default branch to GitHub Pages. In the repository settings, Pages must be set to **Source: GitHub Actions**.
