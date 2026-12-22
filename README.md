# EstraDue

A local-first native Android (Kotlin + Jetpack Compose + Room) estradiol HRT tracker and pharmacokinetic curve visualizer. Built to work on **any Android 9+ device** (`minSdk 28`, `targetSdk 36`), with **zero internet permission**, zero telemetry, and full offline control over your data.

Inspired by [diyhrt.coffee](https://diyhrt.coffee/).

> **Disclaimer:** Pharmacokinetic curves are population-average mathematical estimates, not lab results or medical advice. Bloodwork is the only way to confirm real levels.

---

## Showcase

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="220" alt="Home screen"/><br/><b>Home &amp; Day Counter</b></td>
    <td align="center"><img src="docs/screenshots/levels.png" width="220" alt="Levels chart"/><br/><b>Interactive Levels Chart</b></td>
    <td align="center"><img src="docs/screenshots/checkin.png" width="220" alt="Log injection sheet"/><br/><b>Quick Check-In Sheet</b></td>
    <td align="center"><img src="docs/screenshots/log.png" width="220" alt="Injection log"/><br/><b>Injection Log &amp; File I/O</b></td>
  </tr>
</table>

### Themes &amp; Pixel-Art Animations

Six hand-crafted `180x400` pixel-art scenes with 12 fps pixel-grid-snapped sprite animations, plus two moody photo backdrops with pixel foreground sprites. Every theme supports adjustable **Sharp / Soft / Dreamy** background blur, toggleable animations, and a reduce-motion mode.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/theme_forest.png" width="190" alt="Forest theme"/><br/><b>Forest</b><br/><sub>Stone arch &amp; fireflies</sub></td>
    <td align="center"><img src="docs/screenshots/theme_ocean.png" width="190" alt="Ocean theme"/><br/><b>Ocean</b><br/><sub>Lighthouse &amp; moonlit sea</sub></td>
    <td align="center"><img src="docs/screenshots/theme_winter.png" width="190" alt="Winter theme"/><br/><b>Winter</b><br/><sub>Alpine cabin &amp; smoke</sub></td>
    <td align="center"><img src="docs/screenshots/theme_sunset.png" width="190" alt="Sunset theme"/><br/><b>Sunset</b><br/><sub>Dusk clouds &amp; towers</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/theme_midnight.png" width="190" alt="Midnight theme"/><br/><b>Midnight</b><br/><sub>Stepped rain &amp; beacons</sub></td>
    <td align="center"><img src="docs/screenshots/theme_daylight.png" width="190" alt="Daylight theme"/><br/><b>Daylight</b><br/><sub>Light-mode pixel city</sub></td>
    <td align="center"><img src="docs/screenshots/theme_sakura.png" width="190" alt="Sakura theme"/><br/><b>Sakura</b><br/><sub>Bokeh &amp; pixel petals</sub></td>
    <td align="center"><img src="docs/screenshots/theme_crimson.png" width="190" alt="Crimson theme"/><br/><b>Crimson</b><br/><sub>Alley bokeh &amp; embers</sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/screenshots/notes.png" width="210" alt="Plain notes screen"/>
  <br/>
  <sub>Distraction-free plain <b>Notes</b> tab layered over softly blurred Forest artwork.</sub>
</p>

---

## Features

- **Live Elapsed Counter:** Split-flap animated day tiles. Tap to cycle `HH:MM:SS`, `Y/M/D`, `WK+D`, or decimal days. Tap 5 times for a small surprise.
- **3-Compartment Pharmacokinetic Engine:** Models `EB`, `EV`, `EEn`, `EC`, and `EUn` (IM and SubQ), patches, gel, oral, and sublingual estradiol. Includes steady-state overlay, target band, uncertainty scatter cloud, peak/trough markers, rate-of-change chart, depot stack tails, bloodwork fitting, and a what-if preview curve.
- **Large Interactive Charts:** `7D` to `365D` ranges, `pg/mL` and `pmol/L` toggle, pinch-to-zoom, drag-to-pan, tap crosshair scrubbing, and fullscreen view. Curve draw-in plays once smoothly without jitter or bounce.
- **Effortless Shot Editing:** `-1D` / `TODAY` / `+1D` date nudges, quick ester chips (`EV`, `EEn`, `EC`, `EUn`), live plain-English preview of the next dose date, one-off ester switches (for example logging a single `EEn` shot inside a 5-day `EV` schedule), custom next-gap overrides, `CHANGE CYCLE` right from `LOG`, and re-anchor vs fixed calendar modes.
- **Custom Reminders &amp; Notes:** One-time, specific picked dates, daily, every N days, weekly, monthly day, last day of month, Nth weekday, yearly, or shot-relative rules with optional discreet lock-screen wording. Plain `NOTES` tab keeps dates and notes simple with no clutter.
- **Living Events &amp; Celebrations:** Seasonal greetings (winter, spring, summer, autumn), holiday notes (winter solstice, holidays, New Year, Valentine's, March 31 Trans Day of Visibility, April Fools, Halloween, Friday the 13th), milestone banners with pixel confetti (`Day 0`, `7d`, `14d`, `30d`, `69d`, `100d`, `180d`, `200d`, `1 Year`, `2 Years`, `3 Years`), late-night check-in quips, tap-the-vial quips, and a `PREVIEW 1-YEAR CELEBRATION` button in Settings.
- **Vial &amp; Supply Tracking:** Syringe draw calculator (`mL`, `U-100 IU`, dead-space loss), remaining vial volume estimates, and supply counts.
- **Widgets &amp; Notifications:** 3 native Android home-screen widgets plus exact-alarm shot and reminder notifications with `Done`, `Snooze 1h`, and `Skip` actions.
- **Privacy First:** No `INTERNET` permission in `AndroidManifest.xml`, Room local database, `allowBackup="false"`, opt-in biometric/device lock (off by default), optional `FLAG_SECURE` screenshot blocking, discreet launcher icons (`EstraDue`, `Routine`, `CycleLog`), native Android `.json`/`.csv` file picker import/export with optional `AES-256-GCM` passphrase encryption, and a built-in uninstall button in Settings.

---

## Compatibility

- **OS:** Android 9.0 (API 28) through Android 16 (API 36)
- **Devices:** Any Android phone or tablet (no Pixel-only or vendor-specific APIs required)
- **Permissions used:** Notifications, exact alarms, boot reschedule, vibration, optional biometric prompt, and uninstall request. No network permission.

## Build From Source

Two build flavors keep personal data completely separate from public code:

- **`publicRelease`**: clean build with zero personal data.
- **`personal`**: optional local flavor that loads a gitignored `app/src/personal/assets/personal_seed.json` on first run if present.

```bash
git clone https://github.com/TheNewfoundInterestInVibecoding/EstraDue.git
cd EstraDue
./gradlew assemblePublicReleaseRelease
```

The output APK is written to:
`app/build/outputs/apk/publicRelease/release/app-publicRelease-release.apk`

> Note: Release builds default to the local debug keystore for easy sideloading. Configure your own private release keystore before publishing signed public binaries.

## Tech Stack

- Kotlin 2.3 + Jetpack Compose + Material 3
- Room 2.8 + DataStore Preferences 1.2 + Kotlinx Serialization
- Pure Kotlin 3-compartment analytical PK, scheduling, and reminder engines

## License

MIT. See [LICENSE](LICENSE).
