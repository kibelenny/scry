# scry for Android: plan

A phone app that does what `scry.py` does today, with no computer in between: pair with the TV once, then
use it as a remote, play YouTube by link or search, and later ask for things in plain words.

Status: plan, nothing built yet. The Python version (`scry.py`) stays the reference implementation.

## Goals

- **Remote:** D-pad, OK, Back, Home, media keys, volume, power, and a keyboard for search boxes.
- **Apps:** a grid of the TV's apps; tap to open.
- **Play YouTube:** share a YouTube link from any app to scry and it plays on the TV; search YouTube by name
  inside scry.
- **Ask in words (later):** "play Omoka by Bien", typed or spoken, turned into the same actions.
- **Secure by default:** the same mutual-TLS pairing as `scry.py`; no ADB, nothing exposed to the internet.

Not in scope: seeing the TV's screen, reading what's playing, controlling non-Android TVs.

## How it fits together

```mermaid
flowchart TB
    subgraph Phone["scry app (phone)"]
        UI["Remote / Apps / Play / Ask screens"] --> VM["ViewModels"]
        VM --> RC["AtvRemote client<br/>(Kotlin port of the protocol)"]
        VM --> YS["YouTube search<br/>(Data API v3)"]
        VM -. "phase 5" .-> AI["Claude API<br/>(tool use)"]
        KS[("Android Keystore<br/>client key + cert")] --- RC
    end
    RC == "TLS :6466 commands<br/>:6467 pairing" ==> TV["Android TV<br/>Remote Service"]
    YS -- "search.list" --> YT[("YouTube")]
    Share["Share sheet:<br/>YouTube link"] --> VM
```

## Stack

The **mobile-init** template (github.com/kibelenny/mobile-init): Kotlin, Jetpack Compose, Material 3,
ViewModel + StateFlow, type-safe navigation, Room, JDK 21, compile/target SDK 37, min SDK 26, and the
template's signing and release scripts. Nothing in this plan needs another stack.

Extra libraries, each to be checked against the template's toolchain before it's added:

| Need | Library |
|---|---|
| Protocol messages | `protobuf-kotlin-lite` + the protobuf Gradle plugin, compiling `polo.proto` and `remotemessage.proto` (the same message definitions androidtvremote2 uses) |
| Self-signed client certificate | Bouncy Castle (`bcpkix`), or Android Keystore with a generated self-signed certificate |
| HTTP for search and Claude | OkHttp or Ktor client |
| TV discovery | Android NSD (`NsdManager`), built in |

## The protocol port (the risky part, so it's first)

The app has to speak the Android TV Remote protocol v2 itself. What `androidtvremote2` does, which the Kotlin
port copies:

1. **Client identity:** an RSA key pair and a self-signed certificate, created once and kept on the phone
   (Android Keystore, so the private key can't be copied off).
2. **Pairing (port 6467, TLS):** pairing request, then options, then configuration messages (`polo.proto`);
   the TV shows a 6-character hex code. The app computes
   `SHA-256(client modulus, client exponent, server modulus, server exponent, code bytes)` from the two
   certificates and the code, and sends it as the secret. The TV answers with an ack, and from then on
   trusts this certificate.
3. **Commands (port 6466, TLS with the same certificate):** a configure handshake, then messages
   (`remotemessage.proto`) for key presses (`remote_key_inject`), text (IME), and app links
   (`remote_app_link_launch_request`). The TV pings; the client must answer, or the TV drops the connection.
4. **Discovery:** find TVs on the network with mDNS instead of typing an IP. The service type to confirm
   against the TV is `_androidtvremote2._tcp`.

Reference: `androidtvremote2/pairing.py` (secret computation), `remote.py` (handshake, pings, commands),
and the two `.proto` files.

## Playing YouTube

Three ways, built in this order:

1. **Share a link (no API, no quota).** scry registers for shared text; a YouTube link shared to it is
   parsed for the video ID (the rules already tested in `scry.py`) and sent as `vnd.youtube:<id>`. This is
   the main path: find the video in the YouTube phone app, tap Share, pick scry.
2. **Search in scry (YouTube Data API v3).** `search.list` with `type=video`, showing results with titles
   and thumbnails; tap one to play.
3. **"Play X" in words** (phase 5) uses the same search and plays the top result.

### Is the YouTube Data API enough?

Yes, for a personal app. The limits, as of December 2026:

- `search.list` has its own quota of **100 calls a day per Google Cloud project**. Other calls share
  10,000 units a day.
- The quota belongs to the **API key's project, not to each user**. If the app shipped publicly with one
  built-in key, everyone would share the 100 searches a day, and anyone could pull the key out of the APK.

So:

- **For this household:** one key, locked down and shared by the family's phones (see [Keys](#keys)).
  100 searches a day is plenty, and sharing links costs nothing.
- **Anyone else building scry** from the public code pastes their own free key in settings.
- **Cut search calls:** remember recent searches and their results (Room), so asking for the same song
  again uses no quota.

## Keys

The repo and the release APKs are public, so **no key is ever in the source or in the APK**. Family phones
get their keys in person.

| Key | Purpose | How it's handled |
|---|---|---|
| **TV pairing key** (one per phone) | Proves to the TV that this phone may control it | Created on each phone in the Android Keystore; it can't be exported, even with the phone in hand. Each family member pairs their own phone once with the code on the TV. Never copied between phones. |
| **YouTube Data API key** (one, the owner's) | Search | Restricted in Google Cloud to the YouTube Data API only, and to Android apps with package `com.kibelenny.scry` signed with the scry release key (the app sends the package and certificate headers with each request). Stored encrypted on each phone. The family shares the 100 searches a day; shared links and cached searches use none. |
| **Claude API key** (phase 5) | Asking in words | Created in a separate Anthropic workspace used only by scry, with a monthly spend limit (set in the Claude Console under Spend limits, Workspace limits). Stored encrypted on each phone. |
| **App signing key** | Lets updates install over the previous version | Created by the template's `scripts/new-signing-key.sh` on the owner's Mac, backed up, never in the repo. |

**Storage on the phone:** an AES-GCM key in the Android Keystore encrypts the API keys, which are saved in
DataStore. The TV pairing key is a Keystore RSA key, used directly for the TLS client certificate.

**Setting up a family phone:**

1. The owner's phone shows a **"Set up a family phone" QR code** in settings, holding the YouTube key (and,
   from phase 5, the Claude key). It is only ever shown in person.
2. The family member installs the release APK, scans the QR code, then pairs with the TV.

Anyone building scry from the public code gets no keys and pastes their own in settings.

**Revoking access:**

| To revoke | Do this |
|---|---|
| A phone's control of the TV | On the TV: Settings, Apps, Android TV Remote Service, Clear data. This unpairs **every** phone (Android TV can't unpair one); the others pair again. |
| The YouTube key | Rotate it in Google Cloud, then show the new QR code to each family phone. |
| The Claude key | Revoke it in the Claude Console, create a new one in the same workspace, share it by QR code. The spend limit caps any misuse before that. |

**Known limits:** the Android-app restriction on the YouTube key relies on request headers, which someone
determined could fake; the daily quota is the real cap. There is no backend in version 1: a home server
holding the Claude key would be stronger, but the spend limit covers the risk for a family.

## Asking in words (phase 5)

- The phone sends the request to the **Claude API** with a few tools: `play(query)`, `key(name)`,
  `open(app)`, `type(text)`. Claude decides which to call; the app runs them over the TV connection.
- Voice input uses Android's built-in speech recognition (`RecognizerIntent`), so no audio leaves the phone
  except through the system recogniser.
- **The API key:** a key from a scry-only workspace with a monthly spend limit (see [Keys](#keys)).

## Same Wi-Fi

The TV only accepts remote connections from its own network, so the app works at home. Away from home
isn't a goal. If it becomes one, the safe route is Tailscale on both the phone and an always-on machine at
home, never opening the TV's ports to the internet.

## Phases

Each phase ends with a check on the real Mi TV Stick and a phone.

| # | Phase | Done when |
|---|---|---|
| 0 | **Protocol spike:** a bare Kotlin module that pairs with the TV and sends HOME, plus a unit test of the secret computation against values from `androidtvremote2` | The TV shows the code, accepts it, and HOME works from the phone |
| 1 | **App skeleton:** project from mobile-init (`com.kibelenny.scry`), pairing screen, client identity in Keystore, saved TV | The app pairs, survives restarts without re-pairing, and reports "connected" |
| 2 | **Remote screen:** D-pad, OK, Back, Home, media keys, volume, keyboard; reconnect and ping handling | Navigate SmartTube and pause/resume from the phone; the connection survives the TV sleeping and waking |
| 3 | **Share to play + apps grid:** share-sheet target with link parsing; app shortcuts | Share a link from the YouTube app and it plays on the TV; tapping Spotify opens it |
| 4 | **Search:** YouTube Data API search screen, API key in settings, cache of recent searches | Search "omoka bien", tap the result, it plays; searching again uses no quota |
| 5 | **Ask in words:** Claude tool use, voice input | "Play Kaumbete by Bien" plays it, "pause" pauses |
| 6 | **Release:** permanent signing key, `release.sh`, GitHub release with SHA-256 | The release APK installs over the debug build's data path cleanly; signing key backed up |

## How the work is split

Phases 0 and 1 are done in one session, one after the other: the protocol client and the app skeleton are what
everything else depends on. Phase 1 also defines the seams the rest plugs into: a `TvController` interface,
a `YouTubeSearch` interface, the navigation routes, and the settings and key storage.

After that, up to **two subagents at a time**, each in its own git worktree, build against those interfaces
and unit-test their part:

| Wave | Agent A | Agent B |
|---|---|---|
| 1 | Remote screen (phase 2) | Share-to-play and the apps grid (phase 3) |
| 2 | YouTube search and its cache (phase 4) | Settings, encrypted key storage, QR family setup |

The main session merges each branch and tests it on the Mi TV Stick and a phone, one feature at a time.

Why only two at a time: the build Mac has 8 GB of RAM and each Gradle build needs 1–2 GB, and there is
one TV and one test phone. Expect roughly 1.5–2× faster than one session, not 4×.

## Where it lives

In this repo, under `android/`, so the Python and Kotlin versions share the README, the diagrams and the
link-parsing test cases. A separate repo (`scry-android`) is the alternative if the app grows large.

## Decisions

1. **Users:** mainly the owner, plus direct family. The public GitHub release carries no keys; family phones
   are set up in person (see Keys).
2. **Asking in words** (phase 5) comes after the remote works well.
3. **Location:** `android/` in this repo.

## Risks

- **The protocol is undocumented.** It's reverse-engineered; androidtvremote2 and Home Assistant depend on
  it, so it's stable in practice, but a TV update could change it. Phase 0 exists to find problems early.
- **Older TVs:** the Mi TV Stick runs Android TV Remote Service 7.x and works with androidtvremote2 today,
  so it's a good test target; very old services only speak protocol v1, which this plan doesn't cover.
- **The YouTube Data API quota** can change; Google moved search into its own bucket in June 2026.
