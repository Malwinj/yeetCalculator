# Project notes

## Product scope

yeetCalculator is a lightweight, offline-first Android calculator. The current app includes scientific calculation, graphing, measurement and ingredient conversion, date arithmetic, world time zones, calculation history, local backups and an optional floating calculator.

Programmer mode, currency conversion, network-dependent functions and 3D graph surfaces are not part of this build.

## Android and packaging

- Application ID and Kotlin namespace: `com.malwinj.yeetcalculator`.
- Minimum SDK: 28 (Android 9); Android 11 compatibility is maintained.
- Target SDK: 37.
- Current release: 1.0.2 (version code 28).
- English-only app resources.
- Fixed pure-black interface with high-contrast red accents; no theme switcher.
- The manifest does not request Internet or network-state access.
- Release builds enable R8 and resource shrinking.
- CI release artifacts are signed with the debug key for sideload testing only. Use a private release key for public distribution.

## Lightweight build choices

- Keep dependencies limited to the AndroidX and Material components used by the app, coroutines and Gson for local backup serialization.
- Keep the calculator engine and graphing features local; no network service is required.
- Keep bundled help and third-party license information available offline.
- CI runs Android Lint, JVM unit tests and debug/release APK builds.
- The release workflow creates a version tag and GitHub Release only after the matching main-branch build succeeds.

## Licensing

The calculation engine includes adapted third-party code under the BSD 3-Clause license. Preserve all required copyright notices, license conditions and disclaimers in [LICENSE](LICENSE) and the in-app third-party license assets.
