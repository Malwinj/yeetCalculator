# Project notes

## Product scope

yeetCalculator is an offline-first Android calculator. The current build keeps the scientific calculator, graphing, measurement conversion, ingredients and custom units, date arithmetic, world time zones, calculation history, local backups and the optional floating calculator.

Programmer mode, currency conversion, user-selectable themes, network-dependent functions and 3D graph surfaces are not part of this build.

## Android and packaging

- Application ID: `com.malwinj.yeetcalculator`.
- Android namespace and installed application ID: `com.malwinj.yeetcalculator`.
- Minimum SDK: 28 (Android 9). Android 11 remains supported.
- Target SDK: 37.
- English-only resources and a fixed graphite theme with electric-lime accents.
- The manifest does not request Internet or network-state access.
- Release builds enable R8 and resource shrinking. The CI release artifact is debug-key signed for sideload testing, not public distribution.

## Lightweight build choices

- Removed obsolete programmer and currency features and their dedicated persistence/UI code.
- Removed unused calculation-engine and UI dependencies from the build.
- Keeps Gson for local backup serialization.
- Keeps the bundled offline help and open-source license viewer.
- CI runs Android Lint, JVM unit tests and debug/release APK builds.

## Licensing

The calculation engine includes adapted third-party code under the BSD 3-Clause license. Preserve all required copyright notices, license conditions and disclaimers in [LICENSE](LICENSE) and the in-app third-party license assets.
