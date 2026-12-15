# 開発の手順

## 構成

`:app` の 1 モジュール。パッケージは `io.github.kotaooka.lyricz`。debug 版のアプリ ID は `io.github.kotaooka.lyricz.debug` で、Release の版と並べて入れられる（実機の Release の版を消さずに debug 版を試せる）。

| 場所 | 役目 |
|---|---|
| `lyrics/` | LRC の解析（`LrcParser`）、今の行の選び方（`LineLocator`）、LRCLIB との通信（`LrclibClient`）、同じ曲を覚えておく（`LyricsRepository`、50 曲まで）、ブラウザ検索の URL（`SearchLink`） |
| `nowplaying/` | 通知へのアクセス（`MediaListener`）から MediaSession を読み、再生中の曲を `StateFlow` で出す（`NowPlayingSource`）。どのセッションを使うかは `SessionPicker`（Qobuz の再生中 → 他のアプリの再生中 → Qobuz の一時停止中） |
| `translate/` | ML Kit で言語を判定し、訳の先と違う言語の行を訳す（`LyricsTranslator`）。ハングル・かなは文字で、それ以外は歌詞全体でまとめて判定し、3 語以上の行は 1 行ずつも判定する（確信度 0.7 以上で、同じ言語が 2 行以上あるときだけ全体の言語より優先）。ハングルのローマ字の読み（`HangulRomanizer`、国立国語院の表記に沿う） |
| `ui/` | `LyricsViewModel`（画面の状態を 1 つの `StateFlow` に持つ）、歌詞・許可・設定の画面、テーマ。コピーする文章は `LyricsCopy` で組み立てる |
| `tile/`・`SheetActivity` | クイック設定のタイルと、その上に開く半分の高さのシート |
| `settings/` | DataStore に設定を保存する。書き出しと読み込みの JSON（`Backup`、形式の版番号つき）と、ファイルへの読み書き（`BackupFiles`） |
| `overlay/` | 他のアプリの上の小窓。フォアグラウンドサービス（`OverlayService`、種類は `specialUse`）が `TYPE_APPLICATION_OVERLAY` の窓に Compose を置く。何を出すかは `floatingView` で決める。許可の手順（説明→重ねて表示の許可→通知の許可）は `FloatingSetup` で決め、`rememberFloatingStarter` が画面から進める。タイルから開くときは透明な `FloatingActivity` を経由する（タイルの動きは `TileAction`）。画面が見えている間に隠すのと、離れたときに始める決め方は `FloatingSwitch` |
| `src/debug/` | テスト用の再生（`DebugPlayerActivity`）と架空の曲（`DemoSong`）。debug 版では架空の曲名を LRCLIB に送らず、手元の歌詞を返す |

再生位置は MediaSession の「位置・更新時刻・速度」から 100 ms ごとに計算し、時刻の行を二分探索で選ぶ。

## 用意するもの

- Android Studio に入っている JDK 17 以上（`JAVA_HOME` に設定する）
- Android SDK（compileSdk 37）

## ビルドとテスト

```powershell
.\gradlew.bat assembleDebug
```

```powershell
.\gradlew.bat test
```

```powershell
python scripts/test-summary.py
```

```powershell
.\gradlew.bat :app:minifyReleaseWithR8
```

release のビルドには R8（縮小）をかける。注意することは 2 つ。

- ML Kit は部品の登録をクラス名で探すため、R8 が登録を壊すと起動時に落ちる。`app/proguard-rules.pro` で ML Kit を残している。消したり依存を上げたりしたら、縮小した APK をエミュレーターで動かし、起動と「訳」を確かめる
- 配る APK は `arm64-v8a` だけにしている（翻訳の部品が CPU の種類ごとに約 17 MB あるため）。debug 版はエミュレーターで動くよう、すべての種類を入れる

単体テストは、歌詞の解析・行の選び方・LRCLIB との通信（MockWebServer）・覚えておく処理・再生位置の計算・セッションの選び方・ViewModel を確かめる。テストの歌詞は架空のものだけを使う。

## エミュレーターで動かす

```powershell
adb -e install -r app\build\outputs\apk\debug\app-debug.apk
```

通知へのアクセスは、画面の案内からオンにするか、次のコマンドで許可する。

```powershell
adb -e shell cmd notification allow_listener io.github.kotaooka.lyricz.debug/io.github.kotaooka.lyricz.nowplaying.MediaListener
```

debug 版を入れると、ランチャーに「Lyricz テスト再生」が出る。開くと架空の曲が MediaSession で流れ、時刻つき・時刻なし・韓国語と英語が混ざった・見つからない曲を切り替えたり、再生・一時停止・10 秒送りを試せる。歌詞の画面の再生・一時停止・前後の曲・シークの命令も受け付ける（前後の曲は架空の曲を順に切り替える）。「別の歌詞を探す」で harbor・paper・unwritten を含む言葉を探すと、架空の候補が出る（それ以外の言葉は本物の LRCLIB に聞く）。

画面の言葉と訳の先は、アプリの言語で切り替わる（API 33 以上）。

```powershell
adb -e shell cmd locale set-app-locales io.github.kotaooka.lyricz.debug --locales en-US
```

```powershell
adb -e shell cmd locale set-app-locales io.github.kotaooka.lyricz.debug --locales ja-JP
```

文言は `res/values/strings.xml`（英語・既定）と `res/values-ja/strings.xml`（日本語）に置き、項目がそろっていることを `StringsTest` で確かめる。

タイルは次のコマンドで並べて押せる。

```powershell
adb -e shell cmd statusbar add-tile io.github.kotaooka.lyricz.debug/io.github.kotaooka.lyricz.tile.LyricsTileService
```

```powershell
adb -e shell cmd statusbar click-tile io.github.kotaooka.lyricz.debug/io.github.kotaooka.lyricz.tile.LyricsTileService
```

## LRCLIB との約束

- User-Agent は `Lyricz/<版> (https://github.com/kotaooka/lyricz)`
- 1 つずつ順に送る。429・503 が返ったら `Retry-After`（1〜60 秒に丸める）に 30% までのゆらぎを足して待ち、3 回まで試す
- まず `/api/get`（曲名・アーティスト・アルバム・長さ）で探し、無ければ `/api/search` の結果から長さが 2 秒以内のものを選ぶ
- それでも無ければ、曲名の注記（括弧・「- 2011 Remaster」などの版の注記・feat.）を外し、次にアーティストを最初の 1 組にして `/api/search` で探し直す（`QueryCleaner`）
- 「別の歌詞を探す」は `/api/search?q=` で探す。歌詞の取得と同じ順番待ちに入る

## 端末に保存するもの

- 歌詞：`noBackupFilesDir/lyrics/` に曲ごとの JSON（曲名・アーティスト・アルバム・秒に丸めた長さの SHA-256 をファイル名にする）。見つかった歌詞・選んだ歌詞・ずらした時間を残し、見つからなかった結果は 3 日で取り直す。500 曲を超えたら古いものから消す（`FileLyricsStore`）
- バックアップには入れない（`allowBackup="false"`）

## 再生の操作

- 再生・一時停止・前後の曲は、表示しているセッションへメディアボタン（`KEYCODE_MEDIA_PLAY` など）で送る。Qobuz は他のアプリからの `TransportControls` と Media3 の命令を受け付けず、メディアボタンだけ受け付けるため（実機で確認）
- シークは `TransportControls.seekTo` で送る。2 秒後に再生位置が 4 秒より大きくずれていれば、そのアプリはシークを受け付けないとみなし、知らせを出して以後は送らない（アプリが動いている間）。Qobuz はこれに当たる

## リリース

`version.properties` の `versionName` を上げた PR を main にマージすると、`.github/workflows/release.yml` がテスト・署名・Release の作成まで行う。Release には APK と R8 の対応表（`lyricz-vX.Y.Z-mapping.txt`）が付く。versionCode は `major×1000000 + minor×10000 + patch×100`。

署名の鍵は GitHub の Secrets（`ANDROID_KEYSTORE_BASE64`・`ANDROID_KEYSTORE_PASSWORD`・`ANDROID_KEY_ALIAS`・`ANDROID_KEY_PASSWORD`）と、リポジトリ変数 `SIGNING_CERT_SHA256` に置く。鍵が変わると上書きインストールできなくなるので、作り直さない。

## 検査

```powershell
python scripts/check-leaks.py
```

秘密情報や個人の情報（IP アドレス・ユーザー名の入ったパスなど）がコミットに入っていないかを調べる。`--history` で過去のコミットも調べる。

## 紹介ページ（GitHub Pages）

- `site/` が https://kotaooka.github.io/lyricz/ （英語は `site/en/`）。main に `site/` か `version.properties` の変更が入ると `.github/workflows/pages.yml` が公開する。フッターの `{{VERSION}}` はそのときに `version.properties` の版に置き換わる
- 書体は Sora と M PLUS 2 を Google Fonts から読み込む（OFL）。歌詞の見本とスクリーンショットは架空の曲だけを使う
- 共有用の画像は `site/og.png`（日本語）と `site/og-en.png`（英語）、1200×630
- 確かめ方：`site/` で `python -m http.server 8765` を動かし、`node scripts/check-web.mjs http://localhost:8765/index.html --out check-web-out --no-font-budget`（英語は `en/index.html`）
