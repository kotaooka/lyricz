<div align="center">

<img src="docs/icon.png" width="112" alt="">

<h1>Lyricz</h1>

<p><b>An Android app that shows lyrics for the song playing in Qobuz, YouTube Music and other apps, following the playback position.</b><br>
It can translate lyrics on your device. Lyricz is not an official Qobuz app.</p>

<p>
<a href="https://github.com/kotaooka/lyricz/releases/latest"><b>Download the APK</b></a> ·
<a href="https://kotaooka.github.io/lyricz/en/"><b>Project page</b></a> ·
<a href="#features"><b>Features</b></a> ·
<a href="#supported-apps"><b>Supported apps</b></a> ·
<a href="#install"><b>Install</b></a> ·
<a href="README.md"><b>日本語</b></a>
</p>

<p>
<a href="https://github.com/kotaooka/lyricz/releases/latest"><img src="https://img.shields.io/github/v/release/kotaooka/lyricz?style=flat&color=FFB12F" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-9%2B%20APK-FFB12F?style=flat" alt="Android 9+ APK">
<a href="LICENSE"><img src="https://img.shields.io/github/license/kotaooka/lyricz?style=flat&color=FFB12F" alt="License"></a>
</p>

<p>
<img src="docs/screenshots/en-korean.png" width="200" alt="English interface with Korean and English lyrics, each Korean line translated into English">
<img src="docs/screenshots/light-synced.png" width="200" alt="Light theme lyrics screen with the current line marked in gold">
<img src="docs/screenshots/light-sheet.png" width="200" alt="The lyrics sheet opened from the Quick Settings tile">
<img src="docs/screenshots/floating.png" width="200" alt="The floating window over the home screen, with the current line, its translation and the next line">
</p>

</div>

The screenshots in this repository use made-up songs (such as Second-Day Curry / The Leftovers).


## Features

- Shows lyrics from [LRCLIB](https://lrclib.net) for the song that is playing. If Qobuz is playing, Lyricz uses that song; otherwise it uses the song in another music app
- With time-synced lyrics, the current line moves with the music. Tap a line to jump to it
- "Translate" adds a translation under each line. Google ML Kit translates on your device, and the lyrics are never sent anywhere. The language is detected for each line, so lyrics that mix languages, such as Korean and English or English and Spanish, get both translated
- If the timing is off, use "︙" > "Adjust timing" to shift it in 0.5 s steps. If the wrong lyrics appear or none are found, use "︙" > "Find other lyrics" to search LRCLIB and pick a result. Both are saved for each song
- Lyrics that have been shown once are saved on your device and appear without a connection next time (up to 500 songs without chosen lyrics or timing adjustments, replacing the oldest; songs with chosen lyrics or timing adjustments are never removed)
- Long-press a line to copy it, or use "︙" > "Copy lyrics" to copy all of them. Translations are included when they are shown
- The "Lyrics" Quick Settings tile opens a lyrics sheet over the app you're in. Pull it up a little for full screen, or down to close
- "Float" in the bottom bar (or "︙" > "Show in floating window") floats the current and next lines over other apps and takes you back to the app you were using. Drag the floating window to move it, tap it to open Lyricz, and tap × to close it. It hides while Lyricz is open and returns to the same place when you leave
- Turn on "Float when you leave the app" in settings to open the floating window automatically when you switch from Lyricz to another app or the home screen
- Turn on "Tile opens the floating window" in settings to open and close the floating window from the Quick Settings tile
- When LRCLIB has both a romanized-only version and the original (Hangul or Japanese) lyrics, Lyricz uses the original
- Lines in Hangul get a romanized reading underneath (Revised Romanization of Korean; can be turned off in settings)
- Export saved lyrics, chosen lyrics, timing adjustments and settings to one file, and import it on a new phone

## Supported apps

| App | Lyrics and translation | Play/pause, previous/next | Seeking |
|---|---|---|---|
| Qobuz | Yes | Yes | No (Qobuz does not accept it) |
| Poweramp | Yes | Yes | Yes |
| YouTube Music | Yes | Yes | Yes |
| Other music apps | Not tested | Not tested | Not tested |

Lyricz has been tested with Qobuz, Poweramp and YouTube Music on an Xperia 1 VI (Android 16). Music apps that show the playing song and playback buttons in notifications or on the lock screen (apps that use a media session) should work the same way. If you try another app, please tell us whether it worked in [Issues](https://github.com/kotaooka/lyricz/issues).

## Install

Download `lyricz-vX.Y.Z.apk` from [Releases](https://github.com/kotaooka/lyricz/releases/latest). Android 9 or later.

With adb (turn on USB debugging first):

```powershell
adb install -r lyricz-vX.Y.Z.apk
```

## How to use

1. Open Lyricz, tap "Open notification access" and turn on Lyricz. It is used only to read the title, artist and position of the song that is playing
2. Play a song in your music app and the lyrics appear
3. To use the tile, open Quick Settings, tap edit (the pencil) and add "Lyrics"
4. The first time you open the floating window, a short guide appears. Tap "Open settings", choose Lyricz in the list, turn on "Allow display over other apps" and go back; the floating window opens. On Android 13 and later, Lyricz then asks once for permission to show notifications (with it you can close the floating window from the notification; without it the floating window still works). The floating window mirrors the app and the sheet, so turning on translation or adjusting timing in the app also applies to it

- The bottom bar has play/pause, previous/next and seeking (tap or drag the bar). Turn off "Sync" to scroll the lyrics yourself
- When no lyrics are found, you can also use "Search in browser" (a web search for the title and artist)
- Settings: lyrics text size (Small, Default, Large, Huge), keep the screen on (on by default), translate from the start, show Korean romanization (on by default), float when you leave the app (off by default), tile opens the floating window (off by default), delete translation data, export and import, clear seek records, check for updates (once a day when you open the app; on by default)
- The interface is in English and Japanese. If your device (or the app's own language setting) is Japanese, the app shows Japanese and translates into Japanese; otherwise it shows English and translates into English

## Limitations

- Only songs on LRCLIB have lyrics, and some have no timing
- If the title or artist is written differently from LRCLIB, the song may not be found. Lyricz retries without notes such as brackets, "- Remaster" and "feat.". When the title is in Latin letters but the artist name is not (for example, a music app shows the artist in Japanese), Lyricz also searches by title and length alone. If no version has the right length but one with the same title and artist does (a remaster or live version, for example), its lyrics are shown without timing until the app is closed, and the song is looked up again next time. If that fails, use "Find other lyrics"; results are sorted by how close their length is to the current song
- "No lyrics found" is remembered for 3 days, during which the song is not looked up again. Tap "Search again" on that screen to look it up now
- Translations are machine translations; metaphors and wordplay can be off
- Each line is checked for its own language only if it has three or more words, and a language found this way is used only when it appears on two or more lines. Shorter lines, and a single line in another language, are treated as the language of the whole song, so their translation can be off
- The first translation from each language downloads a model of about 30 MB
- Play/pause and previous/next are sent as media buttons. Qobuz does not accept seeking from other apps, so tapping the bar or a line does not seek in Qobuz (Lyricz tells you once and then shows the bar as position only. Lyricz remembers such apps and turns seeking off from the start next time)
- While the floating window is open (or hidden because Lyricz is on screen), Lyricz appears under Android's "Active apps" (and in notifications on phones where notifications are allowed)
- Export includes songs played at least once since updating to v1.3.0. Songs saved earlier and not played since cannot be exported, because their titles were not recorded (the export tells you how many)
- Korean romanization follows spelling rules. Words whose pronunciation depends on word boundaries or how they are formed (such as compounds) may differ from the actual pronunciation

## What is sent

| What | Where | Why |
|---|---|---|
| Title, artist, album and length | LRCLIB (lrclib.net) | To find lyrics. The same song is not asked again until the app closes |
| Translation model requests | Google (ML Kit) | To download a language model the first time. ML Kit may send usage statistics under Google's terms. Lyrics are not sent |
| Search words (title, artist) | Your browser (Google Search) | Only when you tap "Search in browser" |
| App name and version (User-Agent) | GitHub (api.github.com) | To check for a new version: once a day when you open the app, and when you tap "Check for updates". Automatic checks can be turned off |

No analytics or crash reports are sent. Only settings and the lyrics you have viewed (including chosen lyrics and timing adjustments) are saved on your device; no playback history is kept. Exported files are saved where you choose and are not sent anywhere.

## License

[MIT](LICENSE). The Sora and M PLUS 2 typefaces are under the SIL Open Font License 1.1; see [docs/licenses.md](docs/licenses.md) with the libraries used.

Qobuz is a trademark of its owner. Lyricz is not affiliated with or endorsed by Qobuz.

## For developers

Build, test and release steps are in [docs/development.md](docs/development.md) (Japanese).
