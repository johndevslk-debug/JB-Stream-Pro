# JB Stream Pro — 0.1.0 prototype
Native Java Android app for phones and Android TV; Media3 playback. No bundled channels, accounts, or subscriptions.

## Build
Actions > Build Android prototype > Run workflow, or push to main. Download JB-Stream-Pro-debug artifact, unzip and install app-debug.apk. Alternatively open in Android Studio with Android SDK 35 and Gradle 8.9, or run `gradle assembleDebug`. A debug APK is for initial tests only; permanent release signing is not configured and debug signing across clean CI runners may vary.

## Test
Confirm your provider permits third-party clients and provides an approved HTTPS endpoint and MAC for this player. Open the app, enter those values, and connect. The experimental adapter implements a common legacy handshake, profile, list and link sequence; the actual GPROD interface has not been verified. If denied, stop and contact the provider; do not clone identities, spoof serials, or circumvent device restrictions. A /c/ portal URL is mapped to adjacent /portal.php; if your provider uses a different endpoint, enter its explicit HTTPS PHP URL. Direct HTTPS HLS/DASH/other supported stream URLs can test the player independently. No credentials are persisted or committed to GitHub. Cleartext HTTP is deliberately disabled. A provider that only offers HTTP or requires special headers, device registration, DRM or a different API is not supported by this prototype. TV focus/navigation and decoding depend on the device and need physical testing. No EPG, VOD, permanent signing, automatic updates or guaranteed surround passthrough yet.

## Verification
Source package prepared without an Android SDK or Gradle in the authoring environment; not compiled or runtime-tested. Do not treat it as an installable APK. First verify the GitHub build and use an authorized test stream before trying portal connectivity.
