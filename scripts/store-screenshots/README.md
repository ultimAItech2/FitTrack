# Store screenshots

Makes the ten Play Store screenshots in `docs/play-store/` (5 screens, light and dark, 1080×1920) from demo data: a 4-day plan with 12 weeks of history, one week missed, this week 2 of 4 days done. The browser clock is fixed to Wednesday 9 Dec 2026, so the shots don't change with the date.

```bash
npm run build
```

```bash
npx vite preview --port 4173
```

In a second terminal, from the repository root:

```bash
mkdir -p docs/play-store/png && node scripts/store-screenshots/capture.cjs
```

The script writes PNGs to `docs/play-store/png/`. Convert them to JPEG (quality 90) under the same names in `docs/play-store/`, then delete the `png` folder.
