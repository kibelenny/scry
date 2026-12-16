# scry

Control an Android TV or Google TV from your computer, securely and without ADB: play a YouTube video by
name or link, pause, skip, open apps, press any remote button, type into search boxes. It ships with a
[Claude Code](https://claude.com/claude-code) skill, so you can just say "play Omoka by Bien on the TV".

## How it works

```mermaid
flowchart TB
    U(["You: 'play Omoka by Bien'"]) --> C

    subgraph PC["Your computer"]
        C["Claude Code<br/>scry skill"] --> S["scry.py"]
        S -. "search by name" .-> Y["yt-dlp"]
        K[("~/.config/scry<br/>cert + key")] --- S
    end

    S == "TLS :6466<br/>paired client cert" ==> R

    subgraph TV["Android TV, same network"]
        direction LR
        R["Android TV<br/>Remote Service"] -- "keys, text,<br/>app links" --> A["Android"]
        A -- "vnd.youtube:ID" --> P["Default YouTube app<br/>YouTube / SmartTube"]
    end

    Y -. "video ID" .-> YT[("YouTube")]
    P -- "streams video" --> YT
```

**In words** (top to bottom):

- **Your computer** runs everything that decides *what* to play:
  - **Claude Code** (with the scry skill) turns what you say into a `scry.py` command. You can also run
    `scry.py` yourself.
  - **yt-dlp** is used only when you give a song name: it searches YouTube and returns the video ID. Links
    and IDs skip it.
  - **`~/.config/scry`** holds the paired certificate and key that prove to the TV this computer may
    control it.
- **The connection** is a TLS link to the TV on port 6466, authenticated with that certificate. Nothing goes
  through the internet.
- **On the TV**, the Android TV Remote Service (built in, the same one the Google TV phone app uses) receives
  the command and passes it to Android: a key press, typed text, or a link to open. A YouTube link opens in
  the TV's default YouTube app.
- **YouTube** streams the video straight to the TV app; your computer is no longer involved.

### What happens when you say "play Omoka by Bien"

```mermaid
sequenceDiagram
    autonumber
    actor You
    participant Claude as Claude Code (scry skill)
    participant Scry as scry.py
    participant YT as YouTube search (yt-dlp)
    participant Remote as TV: Remote Service
    participant App as TV: SmartTube / YouTube

    You->>Claude: "play Omoka by Bien"
    Claude->>Scry: scry.py play "omoka by bien"
    alt a song name
        Scry->>YT: ytsearch1:omoka by bien
        YT-->>Scry: video ID + title
    else a YouTube link or ID
        Scry->>Scry: read the ID from the link (no search)
    end
    Scry->>Remote: TLS connect with the paired certificate
    Remote-->>Scry: accepted (known certificate)
    Scry->>Remote: open link vnd.youtube:ID
    Scry-->>Claude: "Playing: BIEN - Omoka"
    Remote->>App: Android opens the link in the default app
    App->>App: streams from YouTube and plays
```

**Step by step** (numbers match the diagram):

1. You ask Claude Code: "play Omoka by Bien".
2. The scry skill runs `scry.py play "omoka by bien"`.
3. **A song name:** scry.py asks yt-dlp to search YouTube for the top result...
4. ...and gets back its video ID and title.
5. **A link or ID instead** (`play https://youtu.be/...`): scry.py reads the ID straight from it; steps 3–4
   are skipped and yt-dlp isn't needed.
6. scry.py opens a TLS connection to the TV and presents its paired certificate.
7. The TV recognises the certificate and accepts the connection; any other device is refused.
8. scry.py sends one message: open the link `vnd.youtube:<video ID>`. Then it disconnects.
9. scry.py reports the title back ("Playing: BIEN - Omoka"), so you can tell if it picked the wrong video.
10. On the TV, Android opens the link in the default app for YouTube links (SmartTube or YouTube).
11. That app streams the video from YouTube and plays it.

Other commands follow the same path without the search: `pause` sends one media key, `open spotify`
sends an app link, `text` types into the focused search box.

### Pairing (once)

```mermaid
sequenceDiagram
    autonumber
    participant Scry as scry.py
    participant TV as TV (port 6467)
    actor You

    Scry->>Scry: create client certificate (~/.config/scry, 0600)
    Scry->>TV: TLS pairing request
    TV->>You: shows a 6-character code on screen
    Note over Scry,TV: the code is derived from both sides' public keys
    You->>Scry: type the code
    Scry->>TV: proof built from the code
    TV-->>Scry: paired: this certificate may send commands
```

**Step by step** (run `scry.py pair <tv ip>` once; numbers match the diagram):

1. scry.py creates a client certificate and private key in `~/.config/scry` (readable only by you).
2. It connects to the TV's pairing port (6467) over TLS.
3. The TV shows a 6-character code on screen.
4. You type the code into scry.py. The code is computed from both sides' public keys, so if any other device
   were in the middle of the connection, the code would not match.
5. scry.py sends proof that it knows the code.
6. The TV stores this certificate as trusted. From now on, commands are accepted only from it; unpair by
   clearing the Android TV Remote Service's data on the TV.

### Notes

- scry speaks the **Android TV Remote protocol v2** through
  [androidtvremote2](https://github.com/tronikos/androidtvremote2): port 6466 for commands, 6467 for pairing.
- **No ADB, no Developer options.** The remote can press buttons, type and open links; it can't run commands
  on the TV or read its screen.

## Android app

scry also comes as an Android app ([`android/`](android/)): the same protocol, with the phone as the
remote. Pair once, then use the D-pad, media and volume keys, open TV apps, search YouTube, or share a
video from the YouTube app to play it on the TV.

<p align="center">
  <img src="docs/screenshots/remote.png" width="250" alt="The remote: D-pad with an orange OK key, Back/Home/TV settings, media keys and a volume rocker">
  <img src="docs/screenshots/search.png" width="250" alt="YouTube search results with thumbnails and durations">
  <img src="docs/screenshots/apps.png" width="250" alt="Apps: a grid of TV apps to open and the recently played videos">
</p>

## Requirements

- An Android TV / Google TV on the same network, with its **Android TV Remote Service** enabled
  (`com.google.android.tv.remote.service`; it is on by default).
- Python 3.10+.
- Optional: [yt-dlp](https://github.com/yt-dlp/yt-dlp) for `play <song name>`. Links and video IDs work without it.

## Setup

```sh
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/python scry.py pair 192.168.1.50   # your TV's IP; type the code shown on the TV
```

Pairing saves the certificate, its key and the TV's address in `~/.config/scry/` (folder `0700`, files
`0600`; override with `SCRY_DIR`). **Anyone with `cert.pem` + `key.pem` can control your TV from your
network**: don't copy them anywhere public.

## Usage

```sh
R=".venv/bin/python scry.py"
$R play "omoka by bien"                            # search YouTube, play the top result (yt-dlp)
$R play https://www.youtube.com/watch?v=J6Rg8rZ2sAo # or youtu.be / shorts / embed / live / music links, or an ID
$R key pause                                        # also: play next previous stop ff rewind
$R keys down down ok                                # navigate
$R key HOME                                         # any Android key name
$R open spotify                                     # app alias, package name, or deep link
$R text "lofi beats"                                # type into the focused search box
$R status                                           # on/off, app in front
```

`TV_HOST=<ip>` overrides the saved address for one command.

## Claude Code skill

Copy [`claude-skill/SKILL.md`](claude-skill/SKILL.md) to `~/.claude/skills/scry/SKILL.md` and set the
path to this folder in it. Claude Code then runs the remote when you ask for something on the TV.

## Limits

- Same network only: the TV accepts remote connections from its LAN. For control away from home, run this
  on an always-on machine at home and reach that machine over a VPN such as Tailscale; don't expose the
  TV's ports to the internet.
- It's blind: there is no screenshot or "now playing" title, only whether the TV is on and which app is in front.
- Volume works only if the TV (or the stick, over HDMI-CEC) exposes volume control.

## Unpair

On the TV: Settings → Apps → Android TV Remote Service → Clear data (this unpairs every remote). Then delete
`~/.config/scry/`.

## Tests

```sh
.venv/bin/python -m unittest -v
```

## License

[MIT](LICENSE)
