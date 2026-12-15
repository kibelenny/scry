---
name: scry
description: scry - the TV remote. Use whenever the user mentions scry ("use scry", "scry play ...", "scry pause") or asks to do anything on the TV - play a song or video (by name or YouTube link), pause/resume, skip, open an app, go home/back, press remote buttons, type a search.
---

# scry: TV remote

"Use scry to X", "scry X" or just "X on the TV" all mean: do X on the TV with the commands below.

Encrypted control over the Android TV Remote protocol v2 (this computer is paired with a client certificate).
No ADB: the TV's Developer options stay off.

Run from the scry folder (set this path once): `cd /path/to/scry`

```sh
R=".venv/bin/python scry.py"
$R play "omoka by bien"        # search YouTube (yt-dlp) and play the top result
$R play https://youtu.be/ID    # a YouTube link or bare video ID: no search needed
$R key pause                   # play/pause toggle; also: next, previous, stop, ff, rewind
$R key home | back | up | down | left | right | ok
$R keys down down ok           # several presses in a row
$R open youtube                # alias, package name, or deep link
$R text "bien omoka"           # type into the focused search box
$R status                      # on/off and the app in front
```

- "Play X" means `play` with the user's words as the query. Say the title that came back so the user can
  spot a wrong pick; if it's wrong, retry with a more specific query (add "official", the artist, "lyrics").
- You can't see the screen. Say what you sent, and ask the user if it isn't obvious that it worked.
- Volume may do nothing (it depends on HDMI-CEC); say so rather than retrying.
- `Not paired` / `no longer trusts this computer`: run `$R pair <tv ip>` in the background, ask the user for the
  6-character code on the TV, and write it to `~/.config/scry/.paircode`.
- `Cannot reach the TV`: it's off, or this computer is on another network. Ask the user.
- Never commit or share `~/.config/scry/cert.pem` / `key.pem`: they are the key to the TV.
