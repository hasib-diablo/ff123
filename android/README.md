# DIABLO GLORY Android app

This is a native Android WebView wrapper for the DIABLO GLORY Railway dashboard.

- App name: DIABLO GLORY
- Package: com.diabloglory.app
- Start URL is configured in `app/src/main/java/com/diabloglory/app/MainActivity.java`.
- Build a debug APK with `gradle assembleDebug` from this directory.
- GitHub Actions builds the APK and publishes it as the artifact `DIABLO-GLORY-Android-APK`.

The APK is an unsigned debug build intended for direct testing. A signed release APK requires a private signing key and should be configured through GitHub Actions secrets.
