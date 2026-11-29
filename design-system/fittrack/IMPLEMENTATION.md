# How FitTrack applies the design system

`MASTER.md` is the output of the UI UX Pro Max skill for a "Fitness/Gym App". It is written for a marketing site in dark mode. This file records how the app uses it, and where it deliberately differs. The tokens live at the top of `src/styles.css`.

## Taken from MASTER.md

- **Palette (dark theme):** background `#1F2937`, card `#313742`, muted `#37414F`, text `#F8FAFC`, muted text `#CBD5E1`, primary `#F97316` with `#0F172A` on top, destructive `#EF4444` with `#000000` on top.
- **Type:** Barlow for text, Barlow Condensed for headings, figures and primary buttons. The fonts are bundled from `@fontsource`, not loaded from Google Fonts, because the app has to work offline.
- **Shape and depth:** 12px cards, 8px controls, 16px sheet corners, the shadow scale, the 4/8 spacing scale.
- **Style ("Vibrant & Block-based"):** large condensed uppercase titles, solid colour blocks (lead stat tile, active tab, selected segment, record icons), 200–300ms transitions.

## Added for this app

- **Light theme.** MASTER.md only defines dark colours. Light uses background `#F1F5F9`, card `#FFFFFF`, text `#0F172A`, muted text `#475569`.
- **Colours for text on surfaces.** The brand colours are too light or too dark to be text in one of the themes, so text uses its own steps: orange `#C2410C` (light) / `#FB923C` (dark), green `#166534` / `#4ADE80`, red `#B91C1C` / `#FCA5A5`. Every text/background pair in the app measures at least 4.5:1 (3:1 for large text) in both themes.
- **Motion tokens:** 120ms press, 200ms state change, 280ms enter, 180ms exit.

## Deliberate differences

| MASTER.md says | The app does | Why |
|---|---|---|
| Primary button is green `#22C55E` with white text | Primary button is orange `#F97316` with `#0F172A` text | White on that green is 2.3:1, below the 4.5:1 the same file requires. Green is also what "improved" and "done" mean in this app, so it is kept for that. |
| Border `#374151` | `rgb(203 213 225 / 0.16)` in dark | The given border is almost the card colour and disappears on cards. |
| Page pattern "Feature-Rich Showcase", hero, CTA repetition, 48px+ section gaps, scroll-snap, animated background patterns | Not used | These describe a landing page. FitTrack is a tool with dense, repeated-use screens. |
| Modal: white, 32px padding, centred | Bottom sheet on the card colour | Follows the theme and stays within thumb reach on a phone. |
| "No gamification" is an anti-pattern | Streak, record counts and a segmented week meter on the lead tile | Enough to reward consistency without adding features. |
| Chart colours from the palette | Charts keep blue `#257DE0` / `#338CED` | Chosen and validated for colour-blind safety earlier; re-checked against the new surfaces. Blue also keeps data visually separate from actions (orange) and status (green, red). |
