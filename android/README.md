# TrackIt for Android

Native Android wrapper around the TrackIt web app in the repo root. The web
files (`index.html`, `app.js`, `data.js`, `styles.css`) are bundled into the
APK at build time, so the app works fully offline with no INTERNET permission.
Data is stored on-device (WebView local storage) and survives updates as long
as the APK is signed with the same key.

Backup export writes the JSON file to Downloads via the system file picker;
import uses the system file picker too.

## Build

Requires JDK 17+ and the Android SDK (platform 36, build-tools 36.1.0).

```
cd android
./gradlew assembleRelease
```

Release signing is optional and read from a properties file outside the repo:

```
export TRACKIT_KEYSTORE_PROPERTIES=/path/to/keystore.properties
# storeFile=/path/to/trackit-release.keystore
# storePassword=...
# keyAlias=trackit
# keyPassword=...
```

Without it, `assembleRelease` produces an unsigned APK and
`assembleDebug` produces a debug-signed one.
