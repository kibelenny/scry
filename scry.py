#!/usr/bin/env python3
"""scry: control an Android TV / Google TV from your computer over the Android TV Remote protocol v2.

Encrypted (TLS with a paired client certificate), no ADB and no Developer options needed: it talks to the
same "Android TV Remote Service" the Google TV phone app uses (ports 6466/6467 on the TV).

Usage:
  scry.py pair <tv ip>             pair once: the TV shows a 6-character code; type it (or write it to
                                       <config dir>/.paircode when not in a terminal)
  scry.py status                   on/off, app in front, volume
  scry.py play "omoka by bien"     search YouTube (needs yt-dlp) and play the top result
  scry.py play <youtube link|ID>   play a link (watch, youtu.be, shorts, embed, live, music) or bare ID; no yt-dlp
  scry.py key HOME [long]          any Android key: HOME BACK DPAD_UP DPAD_CENTER MEDIA_PLAY_PAUSE POWER ...
                                       aliases: up down left right ok pause play next previous stop ff rewind
  scry.py keys down down ok        several keys in a row
  scry.py open youtube             app alias (see APPS), package name, or any deep link / URL
  scry.py text "search words"      type into the focused text field
  scry.py volume up|down|mute      (only if the TV/stick controls volume, e.g. over HDMI-CEC)

Config: certificate, key and the TV's address live in ~/.config/scry/ (override with SCRY_DIR).
TV_HOST overrides the saved address for one run.
"""
import asyncio
import json
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path
from urllib.parse import parse_qs, urlparse

from androidtvremote2 import AndroidTVRemote, CannotConnect, ConnectionClosed, InvalidAuth

CONFIG_DIR = Path(os.environ.get("SCRY_DIR", Path.home() / ".config" / "scry")).expanduser()
CERT, KEY = CONFIG_DIR / "cert.pem", CONFIG_DIR / "key.pem"
CONFIG_FILE = CONFIG_DIR / "config.json"
CODE_FILE = CONFIG_DIR / ".paircode"
CLIENT_NAME = "scry"

APPS = {
    "youtube": "com.google.android.youtube.tv",
    "smarttube": "org.smarttube.stable",
    "youtube music": "com.google.android.youtube.tvmusic",
    "spotify": "com.spotify.tv.android",
    "netflix": "com.netflix.ninja",
    "prime video": "com.amazon.amazonvideo.livingroom",
    "plex": "com.plexapp.android",
    "dstv": "com.dstvmobile.android",
    "play store": "com.android.vending",
    "settings": "com.android.tv.settings",
}
KEY_ALIASES = {
    "up": "DPAD_UP", "down": "DPAD_DOWN", "left": "DPAD_LEFT", "right": "DPAD_RIGHT",
    "ok": "DPAD_CENTER", "select": "DPAD_CENTER", "enter": "DPAD_CENTER",
    "pause": "MEDIA_PLAY_PAUSE", "play": "MEDIA_PLAY_PAUSE", "playpause": "MEDIA_PLAY_PAUSE",
    "next": "MEDIA_NEXT", "previous": "MEDIA_PREVIOUS", "stop": "MEDIA_STOP",
    "ff": "MEDIA_FAST_FORWARD", "rewind": "MEDIA_REWIND",
}
VIDEO_ID = re.compile(r"[A-Za-z0-9_-]{11}")
YT_HOSTS = {"youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com",
            "youtube-nocookie.com", "www.youtube-nocookie.com"}


# ---------- config ----------

def load_host() -> str:
    host = os.environ.get("TV_HOST")
    if not host and CONFIG_FILE.exists():
        host = json.loads(CONFIG_FILE.read_text()).get("host")
    if not host:
        sys.exit("No TV set up yet: run `scry.py pair <tv ip>` first.")
    return host


def save_host(host: str) -> None:
    CONFIG_FILE.write_text(json.dumps({"host": host}, indent=2) + "\n")
    os.chmod(CONFIG_FILE, 0o600)


def make_remote(host: str) -> AndroidTVRemote:
    return AndroidTVRemote(CLIENT_NAME, str(CERT), str(KEY), host)


# ---------- YouTube ----------

def video_id_from_link(text: str) -> str | None:
    """The video ID from a YouTube link or a bare 11-character ID; None if it is neither (a search query)."""
    text = text.strip()
    if VIDEO_ID.fullmatch(text) and not (text.isalpha() and text.islower()):
        return text  # a bare ID; an all-lowercase 11-letter word is a search, not an ID
    url = urlparse(text if "://" in text else f"https://{text}")
    host = (url.hostname or "").lower()
    if host in ("youtu.be", "www.youtu.be"):
        candidate = url.path.lstrip("/").split("/")[0]
    elif host in YT_HOSTS:
        candidate = parse_qs(url.query).get("v", [""])[0]
        if not candidate:  # /shorts/ID, /embed/ID, /live/ID, /v/ID
            parts = [p for p in url.path.split("/") if p]
            if len(parts) >= 2 and parts[0] in ("shorts", "embed", "live", "v"):
                candidate = parts[1]
    else:
        return None
    return candidate if VIDEO_ID.fullmatch(candidate or "") else None


def find_video(query: str) -> tuple[str, str]:
    """(video ID, title) for a link, an ID, or a search query (the search needs yt-dlp)."""
    vid = video_id_from_link(query)
    if vid:
        return vid, f"video {vid}"
    ytdlp = shutil.which("yt-dlp")
    if not ytdlp:
        sys.exit("Searching by name needs yt-dlp (e.g. `brew install yt-dlp` or `pipx install yt-dlp`). "
                 "A YouTube link or video ID works without it.")
    out = subprocess.run(
        [ytdlp, "--no-warnings", "--skip-download", "--print", "%(id)s|%(title)s", f"ytsearch1:{query}"],
        capture_output=True, text=True, timeout=60,
    ).stdout.strip().splitlines()
    if not out or "|" not in out[-1]:
        sys.exit(f"No YouTube result for: {query}")
    vid, title = out[-1].split("|", 1)
    return vid, title


# ---------- TV ----------

def key_name(k: str) -> str:
    return KEY_ALIASES.get(k.lower(), k.upper())


async def connect() -> AndroidTVRemote:
    if not CERT.exists():
        sys.exit("Not paired yet: run `scry.py pair <tv ip>` first.")
    host = load_host()
    r = make_remote(host)
    try:
        await r.async_connect()
    except InvalidAuth:
        sys.exit("The TV no longer trusts this computer (pairing was reset): run `scry.py pair <tv ip>` again.")
    except (CannotConnect, ConnectionClosed) as e:
        sys.exit(f"Cannot reach the TV at {host}: {e}. Is it on, and on the same network?")
    return r


async def done(r: AndroidTVRemote) -> None:
    await asyncio.sleep(0.6)  # let the last command flush before closing
    r.disconnect()


async def cmd_pair(host: str) -> None:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    os.chmod(CONFIG_DIR, 0o700)
    r = make_remote(host)
    await r.async_generate_cert_if_missing()
    for p in (CERT, KEY):
        os.chmod(p, 0o600)
    CODE_FILE.unlink(missing_ok=True)
    try:
        await r.async_start_pairing()
    except (CannotConnect, ConnectionClosed) as e:
        sys.exit(f"Cannot reach the TV's pairing port at {host}:6467: {e}")
    print("A pairing code is now on the TV.", flush=True)
    if sys.stdin.isatty():
        code = input("Code: ").strip()
    else:
        print(f"Waiting up to 5 minutes for the code in {CODE_FILE} ...", flush=True)
        deadline = time.time() + 300
        while not CODE_FILE.exists():
            if time.time() > deadline:
                sys.exit("No code received; run pair again.")
            await asyncio.sleep(1)
        code = CODE_FILE.read_text().strip()
        CODE_FILE.unlink(missing_ok=True)
    try:
        await r.async_finish_pairing(code)
    except InvalidAuth:
        sys.exit("Wrong code; run pair again.")
    save_host(host)
    r2 = await connect()
    print(f"Paired with {r2.device_info}. Settings saved in {CONFIG_DIR}")
    r2.disconnect()


async def main(argv: list[str]) -> None:
    if not argv or argv[0] in ("-h", "--help", "help"):
        print(__doc__)
        return
    cmd, args = argv[0].lower(), argv[1:]
    if cmd == "pair":
        if not args:
            sys.exit("usage: scry.py pair <tv ip>")
        return await cmd_pair(args[0])
    async def wake(r):
        # An asleep TV still says it's on and accepts a launch, then ignores it. WAKEUP, unlike POWER,
        # never turns an awake TV off.
        r.send_key_command("KEYCODE_WAKEUP")
        await asyncio.sleep(0.8)

    if cmd == "status":
        r = await connect()
        await asyncio.sleep(1.5)  # state arrives shortly after connecting
        print(f"on={r.is_on} app={r.current_app} volume={r.volume_info}")
        r.disconnect()
        return
    if cmd == "play":
        if not args:
            sys.exit("usage: scry.py play <search words | youtube link | video id>")
        vid, title = find_video(" ".join(args))
        r = await connect()
        await wake(r)
        r.send_launch_app_command(f"vnd.youtube:{vid}")  # opens in the TV's default app for YouTube links
        print(f"Playing: {title} (https://youtu.be/{vid})")
        return await done(r)
    if not args and cmd in ("key", "keys", "open", "text", "volume"):
        sys.exit(f"usage: see `scry.py --help` ({cmd} needs an argument)")
    r = await connect()
    if cmd == "key":
        r.send_key_command(key_name(args[0]), "LONG" if len(args) > 1 and args[1] == "long" else "SHORT")
    elif cmd == "keys":
        for k in args:
            r.send_key_command(key_name(k))
            await asyncio.sleep(0.35)
    elif cmd == "open":
        target = " ".join(args)
        await wake(r)
        r.send_launch_app_command(APPS.get(target.lower(), target))
    elif cmd == "text":
        r.send_text(" ".join(args))
    elif cmd == "volume":
        keys = {"up": "VOLUME_UP", "down": "VOLUME_DOWN", "mute": "VOLUME_MUTE"}
        if args[0].lower() not in keys:
            sys.exit("usage: scry.py volume up|down|mute")
        r.send_key_command(keys[args[0].lower()])
    else:
        r.disconnect()
        sys.exit(f"Unknown command: {cmd}\n{__doc__}")
    await done(r)


if __name__ == "__main__":
    asyncio.run(main(sys.argv[1:]))
