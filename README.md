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
        R["Android TV<br/>Remote Service"] -- "keys, text,<br/>app links" --> A["Android"]
        A -- "vnd.youtube:ID" --> P["Default YouTube app<br/>YouTube / SmartTube"]
    end

    Y -. "video ID" .-> YT[("YouTube")]
    P -- "streams video" --> YT
```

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

Other commands follow the same path without the search: `pause` sends one media key, `open spotify`
sends an app link, `text` types into the focused search box.

### Pairing (once)

```mermaid
sequenceDiagram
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

- It speaks the **Android TV Remote protocol v2**, the one the Google TV phone app uses, through
  [androidtvremote2](https://github.com/tronikos/androidtvremote2). The TV listens on ports 6466 (commands)
  and 6467 (pairing).
- **Pairing is mutual TLS.** On first run the computer makes a client certificate; the TV shows a
  6-character code derived from both sides' keys, so typing it proves nobody is in the middle. Afterwards the
  TV accepts commands only from that certificate.
- **No ADB, no Developer options.** The remote can press buttons and open links; it can't run commands
  on the TV or read its screen.
- `play` sends the link `vnd.youtube:<id>`; the TV opens it in its default app for YouTube links (YouTube,
  or SmartTube if you chose it with "Always").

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
