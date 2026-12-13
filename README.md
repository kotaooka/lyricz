<div align="center">

<img src="docs/icon.png" width="112" alt="">

<h1>Lyricz</h1>

<p><b>Qobuz で再生中の曲の歌詞を、曲に合わせて表示する Android アプリです。</b><br>
洋楽や K-POP の歌詞には、端末の中で作った日本語訳を並べて出せます。Qobuz の公式アプリではありません。</p>

<p><a href="README.en.md">English</a></p>

<p>
<a href="https://github.com/kotaooka/lyricz/releases/latest"><b>APK をダウンロード</b></a> ·
<a href="#できること"><b>できること</b></a> ·
<a href="#インストール"><b>インストール</b></a> ·
<a href="#外部への送信"><b>外部への送信</b></a>
</p>

<p>
<a href="https://github.com/kotaooka/lyricz/releases/latest"><img src="https://img.shields.io/github/v/release/kotaooka/lyricz?style=flat&color=FFB12F" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-9%2B%20APK-FFB12F?style=flat" alt="Android 9+ APK">
<a href="LICENSE"><img src="https://img.shields.io/github/license/kotaooka/lyricz?style=flat&color=FFB12F" alt="License"></a>
</p>

<p>
<img src="docs/screenshots/dark-translation.png" width="200" alt="ダークテーマで、今の行を大きく表示し、各行に日本語訳を付けた画面">
<img src="docs/screenshots/light-synced.png" width="200" alt="ライトテーマで、曲に合わせて今の行を金色の線で示した画面">
<img src="docs/screenshots/light-sheet.png" width="200" alt="クイック設定のタイルから開いた、画面の下半分の歌詞シート">
</p>

</div>

スクリーンショットの曲（Paper Moons Over Lisbon / The Harbor Lights）は、説明のために作った架空の曲です。

紹介ページ：https://kotaooka.github.io/lyricz/

## できること

- Qobuz で再生中の曲を読み取り、[LRCLIB](https://lrclib.net) から歌詞を探して表示します。Qobuz が鳴っていないときは、ほかの音楽アプリの再生中の曲を使います
- 時刻つきの歌詞があれば、今歌っている行を大きくし、画面の上から 3 分の 1 ほどの位置に合わせて流します。「同期」を切ると自分でスクロールできます
- 「訳」を押すと、各行の下に日本語訳を付けます。言語は行ごとに見分けるので、韓国語と英語が混ざった K-POP の歌詞も、それぞれの行を訳します。訳は Google ML Kit で端末の中で作り、歌詞の本文は外へ送りません。日本語の行は訳しません
- 下のバーから、再生・一時停止、前の曲・次の曲、シーク（バーを押すか引く）を操作できます。時刻つきの歌詞では、行を押すとその行へ移ります
- 歌詞がずれているときは、右下の「︙」から「タイミングを合わせる」で 0.5 秒ずつ早く・遅くできます。曲ごとに覚えます
- 違う歌詞が出たときや見つからないときは、「︙」の「別の歌詞を探す」で曲名やアーティストを変えて LRCLIB を探し、候補から選べます。選んだ歌詞はその曲に覚えます
- 一度出た歌詞は端末に保存し、次からは通信せずにすぐ出します（通信できないときも出ます）
- クイック設定のタイル「歌詞」を押すと、今の画面の上に歌詞のシートが開きます。シートのどこでも少し上に引くと全画面になり、下に引くと閉じます
- 歌詞が見つからないときは、「別の歌詞を探す」か「ブラウザで探す」（曲名とアーティストを入れた検索を開く）を使えます
- 設定：画面を消さない（既定はオン）、訳を最初から出す、翻訳のデータを削除する、更新を確かめる・自動で確かめる（既定はオン）、バージョンとソースコードへのリンク
- 新しい版が出ると、歌詞の画面の上にお知らせを出します（アプリを開いたときに 1 日 1 回 GitHub に確かめます）
- 画面の言葉は日本語と英語です。端末（またはアプリごと）の言語が日本語なら日本語で表示して日本語に訳し、それ以外なら英語で表示して英語に訳します

## 対応アプリ

| アプリ | 歌詞・訳 | 再生・一時停止・前後の曲 | シーク |
|---|---|---|---|
| Qobuz | できる | できる | できない（Qobuz が受け付けないため） |
| Poweramp | できる | できる | できる |
| YouTube Music | できる | できる | できる |
| そのほかの音楽アプリ | 未確認 | 未確認 | 未確認 |

動作を確かめたのは Qobuz・Poweramp・YouTube Music（Xperia 1 VI・Android 16）です。通知やロック画面に再生中の曲名と操作ボタンを出す音楽アプリ（メディアセッションを使うアプリ）なら、同じように歌詞が出るはずです。Qobuz が鳴っているときは Qobuz を優先します。ほかのアプリで動いた・動かなかったときは、[Issues](https://github.com/kotaooka/lyricz/issues) で教えてください。

## インストール

[Releases](https://github.com/kotaooka/lyricz/releases/latest) から `lyricz-vX.Y.Z.apk` をダウンロードして入れます。Android 9 以上で動きます。

PC から adb で入れる場合（端末の USB デバッグをオンにしておく）：

```powershell
adb install -r lyricz-v1.2.0.apk
```

## 使い方

1. Lyricz を開き、「通知へのアクセスを開く」から Lyricz をオンにして戻ります。再生中の曲名・アーティスト・再生位置を読むためだけに使い、通知の中身は読みません
2. Qobuz で曲を再生すると、歌詞が出ます
3. タイルを使うときは、クイック設定を開いて編集（鉛筆のアイコン）から「歌詞」を並べます

## 制限

- 歌詞は LRCLIB にある曲だけです。無い曲や、時刻の無い歌詞もあります
- 曲名やアーティスト名の書き方が LRCLIB と違うと、見つからないことがあります。注記（括弧・「- Remaster」・feat.）を外して自動で探し直しますが、それでも無いときは「別の歌詞を探す」を使ってください
- 訳は機械翻訳です。比喩や言葉遊びは意味がずれることがあります
- 初めて訳すときは、言語ごとに約 30 MB の翻訳モデルをダウンロードします（韓国語と英語が混ざった歌詞では、両方のモデルを使います）
- 再生・一時停止・前後の曲はメディアボタンとして送ります。Qobuz は他のアプリからのシークを受け付けないため、Qobuz ではバーと行を押してもシークできません（押すとその旨を知らせ、以後バーは位置を示すだけになります）
- 再生位置は、Qobuz が知らせる位置と時刻から計算します。アプリによっては少しずれます
- Android 9〜11 では、背景のジャケットのぼかしの代わりに、ジャケットの色を薄く敷きます

## 外部への送信

| 何を | どこに | なぜ |
|---|---|---|
| 曲名・アーティスト・アルバム・曲の長さ | LRCLIB（lrclib.net） | 歌詞を探すため。同じ曲はアプリを閉じるまで覚えておき、送り直しません |
| 翻訳モデルの要求 | Google（ML Kit） | 初めて訳す言語のモデルをダウンロードするため。ML Kit は Google の規約に従って利用状況の統計を送ることがあります。歌詞の本文は送りません |
| 検索の語（曲名・アーティスト） | 利用者のブラウザ（Google 検索） | 「ブラウザで探す」を押したときだけ |
| アプリ名と版（User-Agent） | GitHub（api.github.com） | 最新の版を確かめるため。アプリを開いたときに 1 日 1 回と、設定の「更新を確かめる」を押したとき。設定で自動の確認を切れます |

解析やクラッシュの情報は送りません。保存するのは設定だけで、歌詞や再生の履歴は保存しません。

## ライセンス

[MIT](LICENSE)。書体の Sora と M PLUS 2 は SIL Open Font License 1.1 で、使っているライブラリと合わせて [docs/licenses.md](docs/licenses.md) に載せています。

Qobuz は権利者の商標です。このアプリは Qobuz と関係がなく、Qobuz の認可も受けていません。

## 開発者向け

ビルド・テスト・リリースの手順は [docs/development.md](docs/development.md) にあります。
