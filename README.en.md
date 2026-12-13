<div align="center">

<img src="docs/icon.png" width="112" alt="">

<h1>Lyricz</h1>

<p><b>An Android app that shows the lyrics of the song playing in Qobuz, in time with the music.</b><br>
It can add translations made on your device, line by line. Lyricz is not an official Qobuz app.</p>

<p><a href="README.md">日本語</a></p>

<p>
<img src="docs/screenshots/en-korean.png" width="200" alt="English interface with Korean and English lyrics, each Korean line translated into English">
<img src="docs/screenshots/light-sheet.png" width="200" alt="The lyrics sheet opened from the Quick Settings tile">
</p>

<p>
<a href="https://github.com/kotaooka/lyricz/releases/latest"><img src="https://img.shields.io/github/v/release/kotaooka/lyricz?style=flat&color=FFB12F" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-9%2B%20APK-FFB12F?style=flat" alt="Android 9+ APK">
<a href="LICENSE"><img src="https://img.shields.io/github/license/kotaooka/lyricz?style=flat&color=FFB12F" alt="License"></a>
</p>

</div>

The screenshots in this repository use a made-up song (Paper Moons Over Lisbon / The Harbor Lights).

Project page: https://kotaooka.github.io/lyricz/en/

## Features

- Reads the song playing in Qobuz and finds its lyrics on [LRCLIB](https://lrclib.net). When Qobuz is not playing, it uses the song playing in another music app
- With time-synced lyrics, the current line is shown large about a third of the way down the screen. Turn off "Sync" to scroll freely
- "Translate" adds a translation under each line. The language is detected line by line, so K-pop lyrics that mix Korean and English get both kinds of lines translated. Translations are made on your device with Google ML Kit; lyrics are never sent anywhere
- Play/pause, previous/next song and seeking from the bottom bar. With time-synced lyrics, tap a line to jump to it
- If the lyrics run early or late, use "︙" > "Adjust timing" to shift them 0.5 s at a time. The setting is remembered for each song
- If the wrong lyrics appear or none are found, use "︙" > "Find other lyrics" to search LRCLIB with a different title or artist and pick a result. Your choice is remembered for that song
- Lyrics you have seen are saved on your device and appear instantly next time, even without a connection
- The "Lyrics" Quick Settings tile opens a lyrics sheet over the current app. Pull it up a little anywhere to go full screen, or pull it down to close
- When no lyrics are found, use "Find other lyrics" or "Search in browser" (opens a web search for the song)
- Update check: once a day when you open the app (can be turned off in Settings) and from "Check for updates", with a notice when a new version is out
- The interface is in English and Japanese. If your device (or the app's own language setting) is Japanese, the app shows Japanese and translates into Japanese; otherwise it shows English and translates into English

## Supported apps

| App | Lyrics and translation | Play/pause, previous/next | Seeking |
|---|---|---|---|
| Qobuz | Yes | Yes | No (Qobuz does not accept it) |
| Poweramp | Yes | Yes | Yes |
| YouTube Music | Yes | Yes | Yes |
| Other music apps | Not tested | Not tested | Not tested |

Lyricz has been tested with Qobuz, Poweramp and YouTube Music on an Xperia 1 VI (Android 16). Music apps that show the playing song and playback buttons in notifications or on the lock screen (apps that use a media session) should work the same way. When Qobuz is playing, Lyricz follows Qobuz. If you try another app, please tell us whether it worked in [Issues](https://github.com/kotaooka/lyricz/issues).

## Install

Download `lyricz-vX.Y.Z.apk` from [Releases](https://github.com/kotaooka/lyricz/releases/latest). Android 9 or later.

With adb (turn on USB debugging first):

```powershell
adb install -r lyricz-v1.2.0.apk
```

## How to use

1. Open Lyricz, tap "Open notification access" and turn on Lyricz. It is used only to read the title, artist and position of the song that is playing
2. Play a song in Qobuz and the lyrics appear
3. To use the tile, open Quick Settings, tap edit (the pencil) and add "Lyrics"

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
