# CLAUDE.md

Lyricz：Qobuz などで再生中の曲の歌詞を LRCLIB から取り、曲に合わせて表示して端末内で日本語訳を付ける Android アプリ（Kotlin＋Jetpack Compose、`:app` の 1 モジュール）。使い方・機能は README.md、仕様は SPEC.md、実装計画は `docs/plans/`。

## 作業ルール
- 作業の進め方・確かめ方・Issue・コミットの規則は app-dev-workflow スキルに従う。ここにはこのリポジトリ固有のことだけを書く。
- 確かめ方：`.\gradlew.bat test`（歌詞の解析・行の選び方・LRCLIB との通信・ViewModel）、`.\gradlew.bat :app:minifyReleaseWithR8`、エミュレーターでの操作とスクリーンショット。再生中の曲は debug 版にだけ入っている「テスト用の再生」で流す。実機の Qobuz での動作はユーザーが確かめる。
- README は使う人向け、開発の手順は `docs/development.md`。
- 配色は Qobuz に合わせた 5 色（SPEC.md）。Qobuz のロゴ・専用書体・名前はアプリに使わない（非公式アプリ）。
- LRCLIB には 1 つずつ順に送り、`Retry-After` を守る（SPEC.md の「外部への送信」）。歌詞サイトの読み取り（スクレイピング）はしない。
- README・スクリーンショット・テストの歌詞は架空のもの（`design/data.js`）を使う。実在の曲の歌詞は著作物なので載せない。

## コミット
- 作者・コミッタは `kotaooka <115392256+kotaooka@users.noreply.github.com>`。コミット前に次を実行する。
  ```
  git config user.name "kotaooka"
  git config user.email "115392256+kotaooka@users.noreply.github.com"
  ```

## この PC（Windows 11）の環境
- JDK・SDK の場所、エミュレーター、実機のつなぎ方は `CLAUDE.local.md`（`.gitignore` 済み）を読む。無ければユーザーに聞き、分かったことは `CLAUDE.local.md` に書く。
- PowerShell では gradlew の `-P` の引数を引用符で囲む。

## リリース
- 版番号（`version.properties`）を上げた PR を main にマージすると自動リリース（`.github/workflows/release.yml`）。Claude はタグを作らない。
- Secrets：`ANDROID_KEYSTORE_BASE64`・`ANDROID_KEYSTORE_PASSWORD`・`ANDROID_KEY_ALIAS`・`ANDROID_KEY_PASSWORD`。リポジトリ変数 `SIGNING_CERT_SHA256`。
- 署名証明書の SHA-256：`94:D8:05:14:6E:69:25:DF:DA:1C:E8:F0:54:A4:19:C8:E1:D2:AA:9E:7B:C0:64:23:6A:85:3D:10:97:4D:C7:2E`（鍵を作り直すと上書きインストールできなくなる）

## 実機
- Xperia 1 VI（Android 16 / API 36）：接続方法は `CLAUDE.local.md`。
