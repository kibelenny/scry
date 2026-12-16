# scry for Android

The phone version of scry: pair with an Android TV once, then use the phone as a remote. It talks to
the TV directly over Wi-Fi with the Android TV Remote protocol v2 (the same as `scry.py`), so no
computer and no ADB; only YouTube search goes to the internet. The plan and its phases are in
[`docs/android-app-plan.md`](../docs/android-app-plan.md).

Status: **phase 4**: pairing, the full remote (reconnecting on its own while scry is on screen), sharing a
YouTube link to play, the apps screen, and YouTube search with a YouTube Data API key added in Settings
(stored encrypted with a Keystore key; searches are cached for 3 days, so repeats use no quota). Asking
in words comes next.

<p align="center">
  <img src="../docs/screenshots/remote.png" width="250" alt="The remote: D-pad with an orange OK key, Back/Home/TV settings, media keys and a volume rocker">
  <img src="../docs/screenshots/search.png" width="250" alt="YouTube search results with thumbnails and durations">
  <img src="../docs/screenshots/apps.png" width="250" alt="Apps: a grid of TV apps to open and the recently played videos">
</p>

## How it's built

| Module | What it is |
|---|---|
| `protocol/` | The Android TV Remote protocol v2 in plain Kotlin, with no Android dependencies: pairing (port 6467), the command connection (6466), key codes, YouTube link parsing. Its tests check every message byte for byte against androidtvremote2, the library `scry.py` uses. |
| `app/` | The Android app (Kotlin, Jetpack Compose, Material 3), from the [mobile-init](https://github.com/kibelenny/mobile-init) template. |

Security:

- The phone's key is created in the **Android Keystore** on first use and can't be exported; TLS signs
  with it in place. Each phone pairs on its own.
- When pairing, scry remembers the SHA-256 of the **TV's certificate** and refuses to connect if a
  different device answers at that address.
- Backups are off (`allowBackup="false"`): the Keystore key can't be backed up, so a restored pairing
  would only fail.
- Android 17+ asks for the **local network** permission the first time you pair.

## Protocol CLI (development)

The `protocol` module has a small command-line tool to drive a TV from a computer, with a throwaway
identity in a PKCS#12 file (password `scry`; keep it outside the repo):

```sh
openssl req -x509 -newkey rsa:2048 -nodes -keyout k.pem -out c.pem -days 3650 -subj "/CN=scry-dev"
openssl pkcs12 -export -inkey k.pem -in c.pem -out ~/.config/scry/dev/identity.p12 -passout pass:scry -name scry
rm k.pem c.pem

./gradlew :protocol:cli --args="pair <tv ip> $HOME/.config/scry/dev/identity.p12 /tmp/code"  # write the TV's code to /tmp/code
./gradlew :protocol:cli --args="key <tv ip> $HOME/.config/scry/dev/identity.p12 home"
./gradlew :protocol:test                                                                     # offline tests
```

## Requirements

- JDK 21. The scripts use Homebrew's `openjdk@21`, `/usr/libexec/java_home -v 21`, or
  `RELEASE_JAVA_HOME`.
- Android SDK with platform 37 and build-tools 37.0.0. Set `sdk.dir` in `local.properties`
  (not committed), e.g. `sdk.dir=/opt/homebrew/share/android-commandlinetools`.

## Build

```sh
./gradlew assembleDebug                    # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Releases

Android only installs an update if it is signed with the same key as the installed version.
Signing every release with one permanent key lets users update without uninstalling and losing
their data.

**Once per app**, create the key:

```sh
./scripts/new-signing-key.sh
```

It goes in `~/.config/<applicationId>-signing/` (outside the repo), with a random password in
`signing.properties`. **Back that folder up**, for example in a password manager or on an
encrypted drive. If you lose it, no future build can update installed copies.

**For each release:**

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run the release script:

   ```sh
   ./scripts/release.sh
   ```

   It writes `release/<app>-v<version>.apk` and a `.sha256` checksum to publish alongside it.
3. Test the update over the previous release on a device before publishing.

## Project layout

```
protocol/src/main/kotlin/com/kibelenny/scry/atv/
  AtvPairing, AtvRemote   pairing and the command connection
  Messages, Proto         the protobuf messages, hand-encoded
  Commands, KeyCodes      key names, app shortcuts, YouTube links
protocol/src/cli/         the development CLI
app/src/main/java/com/kibelenny/scry/
  ScryApp.kt              app-wide singletons: database, TV connection, discovery
  MainActivity.kt         single activity; connects while on screen
  tv/                     TvController (what screens use), Keystore identity, saved TV, mDNS discovery
  data/                   Room: recently played videos
  ui/Navigation.kt        routes and NavHost
  Playback.kt             plays a video and records it in "Recently played"
  share/                  the share-sheet target: a shared YouTube link plays on the TV
  ui/pair/, ui/remote/, ui/apps/   one folder per screen: Screen + ViewModel
scripts/                  signing and release tooling
```

## Screenshots

`docs/screenshots/` holds the README images, taken on a real phone (`adb exec-out screencap -p`), with
the status bar cropped off and scaled to 540 px wide. Leave out screens that show an IP address
(pairing, Settings), and anything from the phone's notifications.
