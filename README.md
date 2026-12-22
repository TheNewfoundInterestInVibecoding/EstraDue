# EstraDue

EstraDue is an offline Android app for tracking your HRT journey. You can log doses, set reminders, and see an estimate of how your estradiol levels change over time. Your log stays on your device.

Inspired by [diyhrt.coffee](https://diyhrt.coffee/).

## Install

[Download the APK for Android 9+](https://github.com/TheNewfoundInterestInVibecoding/EstraDue/releases/latest).

A fresh install starts with an empty schedule and dose log. Open the log to set up your own schedule or import a backup. The charts show model estimates. Lab results are recorded separately.

If you installed the v3.3.1 test APK, export your data before uninstalling it. Then install the new APK and import your backup. The new APK uses a dedicated signing key, so Android treats it as a different installation.

## Screenshots

The gallery shows an example schedule and themes.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="220" alt="Home screen"/><br/><b>Home</b></td>
    <td align="center"><img src="docs/screenshots/levels.png" width="220" alt="Levels chart"/><br/><b>Levels</b></td>
    <td align="center"><img src="docs/screenshots/checkin.png" width="220" alt="Log injection sheet"/><br/><b>Check-in</b></td>
    <td align="center"><img src="docs/screenshots/log.png" width="220" alt="Injection log"/><br/><b>Injection log</b></td>
  </tr>
</table>

### Themes

Six themes use animated pixel art, and two mix photos with pixel sprites. You can blur the background, turn off animations, or reduce motion.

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
  <sub>Notes with the Forest theme</sub>
</p>

## What you can do

- Track how long you’ve been on HRT and see when your next dose is due.
- Log doses, move a dose date, or change your schedule. You can also log a one-off change in estradiol ester.
- Explore estimated levels for injections, patches, gel, and oral or sublingual estradiol. Zoom in on the chart, switch between pg/mL and pmol/L, or preview a schedule change.
- Set one-time or recurring reminders, keep notes, and use three Android home-screen widgets.
- Track vials and supplies and calculate how much to draw into a syringe.
- Import or export your records as JSON or CSV. JSON backups can be protected with a passphrase.

The app has no internet permission. You can also lock it with biometrics, block screenshots, or use a discreet launcher icon.

## Build from source

```bash
git clone https://github.com/TheNewfoundInterestInVibecoding/EstraDue.git
cd EstraDue
./gradlew assemblePublicReleaseRelease
```

Gradle writes the APK to `app/build/outputs/apk/publicRelease/release/app-publicRelease-release.apk`. Local builds use your Android debug key by default. To sign a distribution build, set `ESTRADUE_RELEASE_KEYSTORE` to the PKCS#12 key store path and `ESTRADUE_RELEASE_PASSWORD_FILE` to the path of its password file. The key alias is `estradue`.

The app is built with Kotlin, Jetpack Compose, and Room.

## License

EstraDue’s original code and assets are licensed under the [Blue Oak Model License 1.0.0](LICENSE). Third-party components have their own licenses.
