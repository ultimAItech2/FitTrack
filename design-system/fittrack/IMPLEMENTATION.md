# How FitTrack applies the design system

`MASTER.md` is the output of the UI UX Pro Max skill for a "Fitness/Gym App", with its orange and green palette replaced on the owner's request by the skill's "Map dark + route blue" palette. It is written for a marketing site in dark mode. This file records how the app uses it, and where it deliberately differs. The tokens live in `app/src/main/java/io/github/ultimaitech2/fittrack/ui/theme/Theme.kt` (`FitColors`, `FitType`, `FitShapes`, `FitSpace`, `FitMotion`). Since 2.0 the app is native (Jetpack Compose); the values are the same as in the earlier web version.

## Taken from MASTER.md

- **Palette (dark theme):** background `#0F172A`, card `#192134`, muted `#10182B`, text `#F8FAFC`, muted text `#94A3B8`, accent `#2563EB` with white on top, destructive `#DC2626` with white on top. The accent is the app's main colour: primary buttons, active tab, selected options, the lead stat tile, record icons.
- **Type:** Barlow for text, Barlow Condensed for headings, figures and primary buttons. The fonts are bundled in `res/font` (SIL Open Font License, `assets/licenses/OFL-Barlow.txt`), not downloaded, because the app makes no network requests.
- **Shape and depth:** 12dp cards, 8dp controls, 16dp sheet corners, the 4/8 spacing scale.
- **Style ("Vibrant & Block-based"):** large condensed uppercase titles, solid colour blocks (lead stat tile, active tab, selected segment, record icons), 200–300ms transitions.

## Added for this app

- **Light theme.** MASTER.md only defines dark colours. Light uses background `#F1F5F9`, card `#FFFFFF`, text `#0F172A`, muted text `#475569`.
- **Colours for text on surfaces.** Blue as text is `#1D4ED8` (light) / `#60A5FA` (dark); red is `#B91C1C` / `#FCA5A5`. Every text/background pair in the app measures at least 4.5:1 (3:1 for large text) in both themes.
- **Green, for one job only.** The palette has no green. By the owner's choice it is kept for "improved" and "done" markers and nothing else: trend badges, the up icon in the findings list, "Beat last time", the volume change line, and the tick on a completed set or day. Solid `#22C55E` with `#0F172A` on top; as text `#166534` (light) / `#4ADE80` (dark).
- **Motion tokens:** 120ms press, 200ms state change, 280ms enter, 180ms exit. Screens slide by 12 % and fade when going deeper or back; switching tabs only fades. Android's own animation setting (including "Remove animations") applies.
- **Compose mapping.** Material 3 is the base for text fields, menus, the date picker and bottom sheets, with its colour scheme mapped from the tokens (`FitTrackTheme`). Everything else (buttons, chips, tiles, cards, charts) is drawn from the tokens directly. Font sizes are `sp`, so they follow the phone's font size. Sheets are `ModalBottomSheet` on the card colour; charts are drawn on a Canvas with a "Show as table" alternative for screen readers.
- **Rest timer bar.** Sits on top of the tab bar on every screen while a rest runs: card colour with a thin blue progress line while counting down, a solid block of the accent blue once the time is up. Blue rather than green, because green stays reserved for "improved" and "done".
- **Suggestion line in the log.** A muted block on the card; when it says to add weight it uses the blue wash with blue text (the same pair as the "saved" notice) and a solid blue chip for the suggested weight.
- **Body weight change.** Shown in the neutral badge, never green or red: whether up or down is good depends on the person's goal.

## Deliberate differences

| MASTER.md says | The app does | Why |
|---|---|---|
| Primary `#1E293B` is the brand colour, accent `#2563EB` the call to action | The accent blue is used for everything interactive or highlighted; `#1E293B` is not used as a fill | In an app without marketing surfaces, a slate brand colour would be indistinguishable from the cards. |
| Border `rgba(255,255,255,0.08)` | `rgb(255 255 255 / 0.12)` in dark | Slightly stronger so dividers stay visible on cards. |
| Muted foreground on the card colour only | Secondary text `#94A3B8` on background, card and muted | Measured on all three; it clears 4.5:1 on each. |
| Page pattern "Feature-Rich Showcase", hero, CTA repetition, 48px+ section gaps, scroll-snap, animated background patterns | Not used | These describe a landing page. FitTrack is a tool with dense, repeated-use screens. |
| Modal: white, 32px padding, centred | Bottom sheet on the card colour | Follows the theme and stays within thumb reach on a phone. |
| Shadow scale | Cards and tiles are flat colour blocks | Compose shadows render differently per device; on the slate background the card colour separates them enough. |
| "No gamification" is an anti-pattern | Streak, record counts and a segmented week meter on the lead tile | Enough to reward consistency without adding features. |
| Chart colours from the palette | Charts keep blue `#257DE0` / `#338CED` | Chosen and validated for colour-blind safety earlier and re-checked against the new card colour. They sit close to the accent blue on purpose: one blue family for data and actions. |
