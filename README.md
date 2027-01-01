# yeetCalculator

A lightweight, offline-first Android calculator with scientific functions, graphing, unit conversion and date/time tools.

## Features

- **Scientific calculator:** basic arithmetic, live results, variables, fractions where supported, configurable precision, angle modes and calculation history.
- **Nine scientific function groups:** powers, inverse and hyperbolic functions, calculus, discrete mathematics, statistics and special functions, alongside the basic group.
- **Graphing:** Cartesian, implicit, parametric and polar curves. Add multiple curves, pan and pinch to zoom, inspect coordinates, and find roots and intersections on Cartesian curves.
- **Unit conversion:** measurement groups, ingredient volume/weight conversion, custom units and pinned units.
- **Date and time:** date differences, date arithmetic and an offline world time-zone view.
- **Floating calculator:** optional overlay with its own Quick Settings tile and launcher shortcuts.
- **Backup and restore:** save settings, pinned units and calculation history to a local backup file.
- **History and input quality-of-life:** delete confirmation with undo where available, and long-press a result to copy its full-precision value.

## App details

- Current version: **1.0.2** (build code **28**).
- Minimum Android version: **Android 9 (API 28)**. Android 11 is supported.
- Fixed **pure-black** interface with high-contrast red accents, designed for dim environments and low screen brightness.
- English app resources.
- Works offline and does not request the Android Internet permission.
- Application ID: `com.malwinj.yeetcalculator`.

## Build from source

Install JDK 21 and Android SDK Platform 37. Let Android Studio create `local.properties` for your SDK location, or set `sdk.dir` manually. Then run:

```sh
./gradlew lintDebug testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

The release build uses R8 code shrinking and Android resource shrinking. GitHub Actions runs Android Lint, JVM unit tests and both APK builds.

**Signing note:** the CI release APK is signed with the debug key for personal testing and sideloading. It is not suitable for Play Store publication or as a public production build. Sign with your own private release key before distributing the app.

## Releases

Published source tags and release notes are available on the [GitHub Releases page](https://github.com/Malwinj/yeetCalculator/releases). Each release includes its matching changelog. The attached CI APK is for testing and is debug-key signed.

## Source and licensing

This is the standalone yeetCalculator source repository. Third-party copyright notices, license conditions and disclaimers are preserved in [LICENSE](LICENSE) and the offline license texts under `app/src/main/assets/licenses/`.
