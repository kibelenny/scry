# scry design: "Ember"

**Ember** is a matte, warm-graphite remote with one ember-orange accent. The phone should feel like
the face of a good physical remote lying in your hand: keys that read as gently raised plastic, a
single glowing-coal OK key your thumb finds without looking, and nothing on screen the app can't
actually do. The palette is warm rather than blue-black so it sits quietly in a dim living room, and
the one accent is reserved for the action that matters most on each screen. The logo is "the orb": a
ring with an ember glint, which is both a scrying glass and the remote's OK key.

Made in Google Stitch, project **"scry – TV remote"** (`11183989209824248424`). The PNGs here are
Stitch's renders at 390 dp × 2.

| File | Screen |
|---|---|
| `remote.png` | Remote, connected |
| `remote-reconnecting.png` | Remote, connection lost and retrying |
| `apps.png` | Apps: paste a link, app grid, recently played |
| `search.png` | YouTube search results, one result being sent |
| `search-empty.png` | YouTube search before typing: recent searches |
| `settings.png` | Settings: TV, YouTube key, about |
| `pair-choose.png` | Pairing 1: pick a TV found on Wi-Fi |
| `pair-code.png` | Pairing 2: type the code on the TV |
| `share-card.png` | Share card over another app |
| `logo.png` | Logo sheet: mark, app icons, monochrome, lockups, small sizes |
| `explorations/` | Rejected directions (see the end of this file) |

## Colour tokens

The Material 3 role is on the left; use these as a hand-written `ColorScheme`, not a dynamic or
seed-generated one. Contrast ratios were checked (WCAG AA needs 4.5:1 for text, 3:1 for icons).

| M3 role | Dark (primary theme) | Light | Used for |
|---|---|---|---|
| `primary` | `#FF8A3D` | `#B4500F` | OK key fill (dark); accent text and links (light: 4.6:1 on background) |
| `onPrimary` | `#2A1405` | `#FFFFFF` | Text and glyphs on a solid ember fill (7.5:1 dark) |
| `primaryContainer` | `#3A2416` | `#FCE3D2` | Ember tint: play/pause key, "On now" tile, selected states, check badges |
| `onPrimaryContainer` | `#FF8A3D` | `#9A4408` | Glyph on the ember tint (6.2:1 dark) |
| `background` / `surface` | `#14110E` | `#F6F1EB` | Screen |
| `surfaceContainerLow` | `#1A1612` | `#EFE8E0` | Pressed key |
| `surfaceContainer` | `#201B17` | `#ECE5DD` | Remote panel, cards, list groups, share card |
| `surfaceContainerHigh` | `#2C2620` | `#FFFFFF` | Keys, tiles, fields (raised above the panel) |
| `surfaceContainerHighest` | `#3D352D` | `#E0D6CB` | Key top-edge highlight (dark) / key bottom edge (light) |
| `onSurface` | `#F2ECE6` | `#1E1915` | Main text and icons (16.1:1 dark, 15.5:1 light) |
| `onSurfaceVariant` | `#A89F96` | `#6B6158` | Muted text: status, metadata, labels (7.2:1 dark, 5.4:1 light) |
| `outline` | `#4A4038` | `#B9AEA3` | Outlined buttons, dividers on cards |
| `outlineVariant` | `#2E2822` | `#E0D6CB` | Panel top edge, hairlines |
| `error` | `#FF8A80` | `#B3261E` | "Forget this TV", errors (7.5:1 on cards dark) |
| `errorContainer` | `#3A1A17` | `#F9DEDC` | Error banners |

Status colours (not M3 roles; keep them as a small `StatusColors` object):

| Token | Dark | Light | Meaning |
|---|---|---|---|
| `connected` | `#4ADE80` | `#1E8E4E` | Status dot: connected |
| `connecting` | `#F5B841` | `#9A6A00` | Status dot: connecting, reconnecting |
| `power` | `#E5484D` | `#C62F35` | The power icon only |

Rules: one solid ember fill per screen (OK on the remote, the primary button elsewhere). Everything
else that needs emphasis uses the tint. No gradients, glows, blur, glass, or tinted muted text (muted
text is neutral grey-brown, never orange).

## Typography

Two families, both Google Fonts, bundled as `.ttf` in `res/font`: **Space Grotesk** (500, 600) for
titles, key labels and buttons, and **Inter** (400, 500) for body text and metadata.

| M3 style | Family | Size / line | Weight | Used for |
|---|---|---|---|---|
| `headlineMedium` | Space Grotesk | 28 / 34, −0.02em | 600 | Screen title: "Living room TV", "Pick your TV" |
| `titleLarge` | Space Grotesk | 22 / 28 | 600 | Top-bar titles: "Apps", "Settings" |
| `titleMedium` | Space Grotesk | 16 / 22 | 600 | List titles, share-card title (18 there) |
| `titleSmall` | Space Grotesk | 15 / 20 | 500 | Video titles in results (2 lines max) |
| `labelLarge` | Space Grotesk | 14 / 18 | 500 | Buttons, pill keys, app tile names |
| `labelMedium` | Space Grotesk | 13 / 16 | 500 | Back/Home/TV settings labels, section labels (sentence case) |
| `labelSmall` | Space Grotesk | 11 / 14 | 500 | Volume Down/Mute/Up, "On now", duration badge |
| `bodyLarge` | Inter | 16 / 24 | 400 | Instructions, recent-search queries |
| `bodyMedium` | Inter | 14 / 20 | 400 | Status line, channel names, settings subtitles |
| `bodySmall` | Inter | 12–13 / 16 | 400 | Footnotes |

Nothing smaller than 11 sp. The code boxes on the pairing screen use Space Grotesk 28/600 uppercase.

## Shape

| Shape | Radius | Used for |
|---|---|---|
| Circle | full | D-pad ring, OK, the five media keys, status dots, logo |
| Pill | full (stadium) | Power, Keyboard, primary buttons, search and link fields, outlined buttons |
| Large | 20 dp | Back/Home/TV settings keys, volume rocker, app tiles, list cards, snackbar |
| Medium | 16 dp | Pairing code boxes |
| Small | 12 dp | Thumbnails |
| Panel | 32 dp top corners only | The remote's key panel |
| Sheet | 28 dp | Share card (all corners; it floats 16 dp from the edges) |

## Key components (Remote)

Sizes are for a 412 dp-wide phone; the panel content is centred at 360 dp max on wider screens.

- **Header:** logo mark 24 dp + "scry" wordmark; on the right, 48 dp icon buttons Apps, Search and an
  overflow menu (Settings). Then the TV name (`headlineMedium`) and a status line: a 8 dp dot and
  "Connected · SmartTube" (the friendly app name, mapped from the package name; fall back to the
  package name when it is unknown).
- **Power / Keyboard:** two equal pill keys, 56 dp tall, icon + label, 12 dp apart, above the panel
  (rarely used, so kept out of the thumb zone, and Power can't be hit by accident).
- **Panel:** `surfaceContainer`, 32 dp top corners, 1 dp `outlineVariant` top edge, reaching the
  bottom of the screen. Content is bottom-aligned with a fixed 24 dp gap between groups and 24 dp
  bottom padding (plus the navigation-bar inset); spare height goes above the D-pad, so on a tall
  phone the controls stay low and on a short one the gap shrinks to zero.
- **D-pad:** 264 dp ring (`surfaceContainerHigh`, 1 dp top highlight). Four invisible 64 dp hit
  targets with 28 dp chevrons; the tap area is the whole quadrant, not just the chevron. **OK:**
  104 dp circle, solid `primary`, "OK" in `onPrimary` `titleMedium`.
- **Back / Home / TV settings:** three equal keys, 64 dp tall, 20 dp radius, 24 dp icon above a
  `labelMedium` label, 16 dp gaps.
- **Media row:** previous, rewind, play/pause, fast-forward, next. Side keys 56 dp circles;
  play/pause 72 dp, `primaryContainer` with a combined play-pause glyph in `onPrimaryContainer`
  (the app can't know whether something is playing, so the glyph never toggles).
- **Volume rocker:** one 64 dp-tall 20 dp-radius bar split in three, with hairline dividers: minus +
  "Down", `volume_off` + "Mute", plus + "Up". Holding Down/Up repeats.
- **Raised keys:** fill `surfaceContainerHigh` + 1 dp `surfaceContainerHighest` line on the top edge.
  Pressed: fill `surfaceContainerLow`, the top line disappears, scale 0.97, and a light haptic tick
  (`HapticFeedbackType.TextHandleMove` or `KEYBOARD_TAP`).
- **States:**
  - *Connected:* green dot, "Connected · <app>".
  - *Connecting:* amber dot, "Connecting to Living room TV…", keys enabled (presses queue).
  - *Reconnecting:* amber dot, two lines "Lost the connection" / "Trying again in 4 s", an outlined
    pill "Retry now" on the right; Power/Keyboard and the panel at 40% opacity and not clickable; OK
    switches to the tint.
  - *TV off:* grey dot, "TV is off or asleep"; Power stays at full opacity and enabled (it is the
    one key that can help), everything else at 40%.
  - *Not paired:* the remote isn't shown; the app opens on Pairing.

## Per-screen notes

- **Apps:** pill field "Paste a YouTube link" with an ember "Paste" text button and "Plays on Living
  room TV" under it. A 3-column grid of 96 dp tiles: a monochrome Material Symbol and the app name, no
  brand logos or colours. The tile of the app now on the TV (matched by package) uses the tint and a
  small "On now". "Recently played" rows show where each came from: "Searched", "Shared from YouTube",
  "Pasted link".
- **Search:** the field is focused on open; the empty state lists recent searches (clock icon, query,
  a 48 dp `north_west` button that copies the query into the field) with "Clear", plus the note that
  repeated searches are remembered and don't use quota. Results are plain rows, no cards: a 144×81
  thumbnail with a duration badge (duration needs one `videos.list` call per page, 1 unit), a 2-line
  title and the channel. Tapping a row plays it: the thumbnail dims with an ember spinner and the
  channel line reads "Sending to TV…", then a snackbar "Playing on Living room TV". No per-row buttons.
  Thumbnails in the renders are empty placeholders because Stitch didn't draw images; the app shows
  the real `medium` thumbnail from the API, and the grey box is also the loading state.
- **Settings:** groups in sentence case ("TV", "YouTube search", "About"; the render still shows
  "YOUTUBE SEARCH" in capitals, so use sentence case). "Daily limit" is information only: the quota
  is shared by every phone using the key and YouTube doesn't report what's left, so the app shows no
  counter. "Forget this TV" uses `error`. The version comes from `BuildConfig`.
- **Pairing, pick a TV:** the logo lockup, title, the same-Wi-Fi line, and a "Looking…" spinner while
  NSD runs. Rows show the TV's name and "Android TV · <address>". "Don't see it? Enter the address" is
  the manual fallback.
- **Pairing, code:** six 48×64 boxes on one hidden text field (uppercase, hex only, auto-advance,
  paste fills all six). The focused box has a 2 dp ember border. "Pair" is a full-width 56 dp pill at
  the bottom in the thumb zone, disabled until six characters are in; "Show a new code" restarts
  pairing.
- **Share card:** a translucent activity over whatever app shared the link: 55% black scrim, a card
  anchored 24 dp from the bottom with a tint check badge, "Playing on Living room TV", the video title
  and thumbnail, an outlined "Open remote" and a "Done" text button. It closes by itself after 4 s.
- **Logo:** ring stroke 8% of the size, ember disc 30% of the ring's diameter, offset toward the
  upper right. App icon: the dark version (`#14110E` with the mark) is the default. The ember version
  and the light version (`#F6F1EB`) are alternatives. The monochrome mark is the themed-icon layer.
  Below 24 dp, thicken the ring to 10%.

## Implementation notes for Compose

Stock Material 3:

- `MaterialTheme` with a hand-written `darkColorScheme`/`lightColorScheme` from the table above, a
  `Typography` built from the two bundled families, and `Shapes(small = 12.dp, medium = 16.dp,
  large = 20.dp, extraLarge = 28.dp)`. Turn dynamic colour off: Ember is the identity.
- `TopAppBar`, `IconButton`, `TextButton`, `OutlinedButton`, `Button` (pill via `CircleShape`/
  `RoundedCornerShape(50)`), `Snackbar`, `CircularProgressIndicator`, `LazyColumn`,
  `LazyVerticalGrid`, `ListItem` inside a `Surface` card for Settings, `TextField` with a custom
  container colour for the search and link fields.

Custom, small and self-contained:

- **`RemoteKey`:** a `Box` with `clip(shape)`, `background(surfaceContainerHigh)`, and `drawBehind`
  drawing the 1 dp top-edge line (an arc for circles, a line for rects); `interactionSource` drives the
  pressed fill, scale (`animateFloatAsState`) and haptic. All keys, the volume segments and the
  tiles use it.
- **`DPad`:** one `Box(264.dp)` with a circle background and the OK key centred; hit-testing via
  `pointerInput` that maps the touch angle to Up/Down/Left/Right (four quadrants rotated 45°) so the
  whole ring is pressable. Highlight the pressed quadrant with a 6% `onSurface` arc in `drawBehind`.
  Long-press repeats (send key down/up every 120 ms).
- **Play-pause glyph:** Material Symbols has `play_pause` in the Rounded set; if the icon pack in use
  lacks it, draw a small `ImageVector` (triangle + two bars).
- **Remote panel:** `Column(verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.Bottom))`
  in a `Surface` with `RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)`, `windowInsetsPadding`
  for the navigation bar.
- **Disabled remote:** `Modifier.alpha(0.4f)` plus `enabled = false` on every key, driven by the
  connection state, not per key.
- **Code input:** one `BasicTextField` (keyboard type Ascii, capitalization Characters, an input filter
  for `[0-9A-F]`) with `decorationBox` drawing the six boxes.
- **Logo:** a single `ImageVector` (circle stroke + offset filled circle); the adaptive icon uses the
  same paths as foreground, `#14110E` as background, and the mark as the monochrome layer.
- **Share card:** an activity with `Theme.Translucent.NoTitleBar`-style window and a scrim drawn by
  Compose; the card is a `Surface(shape = RoundedCornerShape(28.dp))` with
  `Modifier.align(Alignment.BottomCenter)`.

## Directions considered

- **Ember first pass** (`explorations/ember-first-pass.png`): right palette, wrong structure.
  Centred status pill with the TV name in small muted text under it, icon-only Power/Keyboard, dead
  space between the status and the D-pad, and two equally loud solid orange discs (OK and play)
  competing.
- **Deck** (`explorations/deck-teal.png`): petrol and teal, with all keys on one raised panel and the
  TV name as the title. The structure was the best of the three and was kept; the teal-on-petrol
  palette was rejected as the generic "fintech dark" look, and it left a dead gap above the D-pad.
- **Chalk** (`explorations/chalk-attempt.png`): meant as a monochrome off-white-keys remote; Stitch
  kept the project's orange, so the render is effectively an Ember variant. The idea itself was
  dropped: large off-white keys glare in a dark room.

## Critique rounds (Remote)

1. Picked the Ember palette and the Deck structure. Moved the TV name to a title with the status under
   it, gave Power/Keyboard labels, put all keys on one panel, and made OK the only solid ember key
   (play/pause became the tint). Added the logo mark to the top bar.
2. Made the panel visible against the background, which it barely was. Replaced the play-only
   triangle with a combined play-pause glyph, because the TV doesn't report whether anything is
   playing. Removed the orange tint from the muted status text.
3. Stitch applied round 2 only partly. Re-ran it with explicit layout: bottom-aligned 24 dp rhythm
   instead of spread-out rows, keys lighter than the panel so they read as raised, a labelled volume
   rocker. Accepted after this round.

Then for the other screens: Search lost its six ember per-row cast buttons (tap the row) and got
2-line titles. Settings lost "Searches left today", which the app can't know. Apps' "On now" badge
was moved off the icon. The share card's background had been scry itself; it became a generic other
app, with the card at the bottom. The reconnecting status was rewritten so it doesn't wrap.
