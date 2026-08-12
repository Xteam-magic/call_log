# Codemagic build fix

This version is prepared for the current GitHub root layout:

- `android/` is directly under repository root.
- Codemagic uses the free-compatible `mac_mini_m2` machine.
- The Android build uses a project-local Gradle 8.11.1 launcher so the build does not silently fall back to a different Gradle version.
- Android compile/target SDK is 35.
- Java bytecode target is 17.
- Dependency versions are pinned to a conservative, stable set for this small native Android app.

## Codemagic

The workflow is in `/codemagic.yaml` and builds:

`android/app/build/outputs/apk/debug/app-debug.apk`

No Android Studio is required on the developer PC.
