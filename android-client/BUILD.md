# Android APK build

The Android client lives in `android-client/` and uses Kotlin DSL Gradle files.

## Appcircle (free Starter plan)

The repository does not store a Gradle Wrapper. Appcircle's standard Android Build step requires it, so run the included preparation script first.

1. Sign in to Appcircle and create a Build profile: **Android → Java/Kotlin**.
2. Connect the GitHub repository `bgmidaddy9-stack/AKATSUKI`, branch `main`.
3. In the workflow, add a **Custom Script** step before **Android Build**. Choose **Bash** and run:

   ```bash
   bash "$AC_REPOSITORY_DIR/.appcircle/prepare-gradle-wrapper.sh"
   ```

4. In the **Android Build** step, set the project path to `android-client`.
5. Keep the debug build variant selected. Appcircle's default Android debug signing can sign the APK.
6. Start the build. Download the generated APK from the build's Artifacts section.

The preparation script downloads Gradle 8.9 and generates `gradlew` plus `gradle/wrapper/` on the Appcircle runner before the Android Build step.

## GitHub Actions

The GitHub Actions workflow at `.github/workflows/android-apk.yml` installs Gradle 8.9 directly and builds the debug APK without requiring a committed wrapper.

Expected output: `android-client/app/build/outputs/apk/debug/app-debug.apk`.
