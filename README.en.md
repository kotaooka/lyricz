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
</p>

</div>

The screenshots in this repository use a made-up song (Paper Moons Over Lisbon / The Harbor Lights).


## Features

- Shows lyrics from [LRCLIB](https://lrclib.net) for the song that is playing. If Qobuz is playing, Lyricz uses that song; otherwise it uses the song in another music app
- With time-synced lyrics, the current line moves with the music. Tap a line to jump to it
- "Translate" adds a translation under each line. Google ML Kit translates on your device, and the lyrics are never sent anywhere. The language is detected for each line, so lyrics that mix Korean and English get both translated
- If the timing is off, use "︙" > "Adjust timing" to shift it in 0.5 s steps. If the wrong lyrics appear or none are found, use "︙" > "Find other lyrics" to search LRCLIB and pick a result. Both are saved for each song
- Lyrics that have been shown once are saved on your device and appear without a connection next time
- The "Lyrics" Quick Settings tile opens a lyrics sheet over the app you're in. Pull it up a little for full screen, or down to close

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

- The bottom bar has play/pause, previous/next and seeking (tap or drag the bar). Turn off "Sync" to scroll the lyrics yourself
- When no lyrics are found, you can also use "Search in browser" (a web search for the title and artist)
- Settings: keep the screen on (on by default), translate from the start, delete translation data, check for updates (once a day when you open the app; on by default)
- The interface is in English and Japanese. If your device (or the app's own language setting) is Japanese, the app shows Japanese and translates into Japanese; otherwise it shows English and translates into English

## Limitations

- Only songs on LRCLIB have lyrics, and some have no timing
- If the title or artist is written differently from LRCLIB, the song may not be found. Lyricz retries without notes such as brackets, "- Remaster" and "feat."; if that fails, use "Find other lyrics"
- Translations are machine translations; metaphors and wordplay can be off
- The first translation from each language downloads a model of about 30 MB
- Play/pause and previous/next are sent as media buttons. Qobuz does not accept seeking from other apps, so tapping the bar or a line does not seek in Qobuz (Lyricz tells you once and then shows the bar as position only)

## What is sent

| What | Where | Why |
|---|---|---|
| Title, artist, album and length | LRCLIB (lrclib.net) | To find lyrics. The same song is not asked again until the app closes |
| Translation model requests | Google (ML Kit) | To download a language model the first time. ML Kit may send usage statistics under Google's terms. Lyrics are not sent |
| Search words (title, artist) | Your browser (Google Search) | Only when you tap "Search in browser" |
| App name and version (User-Agent) | GitHub (api.github.com) | To check for a new version: once a day when you open the app, and when you tap "Check for updates". Automatic checks can be turned off |

No analytics or crash reports are sent. Only settings are saved.

## License

[MIT](LICENSE). The Sora and M PLUS 2 typefaces are under the SIL Open Font License 1.1; see [docs/licenses.md](docs/licenses.md) with the libraries used.

Qobuz is a trademark of its owner. Lyricz is not affiliated with or endorsed by Qobuz.

## For developers

Build, test and release steps are in [docs/development.md](docs/development.md) (Japanese).
