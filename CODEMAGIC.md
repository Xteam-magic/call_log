# Build `salam |` APK online with Codemagic

This project is prepared for a Codemagic Android debug build. No Android Studio is required on your computer.

## 1. Put the project on GitHub

Extract this ZIP, then create a new GitHub repository and upload the **contents of the outer `call-log-excel-3h` folder** to the repository root.

The repository root should contain:

- `codemagic.yaml`
- `android/`
- `backend/`
- `landing/`
- `README.md`

## 2. Connect it to Codemagic

In Codemagic, add an application, connect your GitHub repository, select **Android / Native Android**, and use the `salam-android-debug` workflow.

## 3. Start the build

The workflow builds:

`android/app/build/outputs/apk/debug/app-debug.apk`

When the build succeeds, download `app-debug.apk` from the **Artifacts** section.

### Important

This is a **debug APK**, which is already signed for installation/testing. You do not need to configure a release keystore just to test the app.

The project does not contain a Gradle wrapper, so the Codemagic workflow intentionally uses the Gradle 8.11.1 installation available on Codemagic's Ubuntu 24.04 build machine. This keeps the ZIP lightweight while pinning the Gradle version used by the build.

## After installing the APK

1. Start the app on the Android phone.
2. Enter the backend URL, for example `http://192.168.1.10:8000` for a laptop on the same Wi-Fi.
3. Tap the start button.
4. Manually approve the Android Call Log permission.
5. The app performs an immediate sync, then schedules the periodic 3-hour sync.

For testing over the internet instead of the same Wi-Fi, use an HTTPS URL for your deployed backend.
