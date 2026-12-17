# gemini-yo

[ntfy.sh](https://ntfy.sh) をバックエンドに利用した、昔の「Yo」のような超シンプルな1タップ通知送信 Android アプリです。  
サーバー設定などの難しい入力を一切不要にし、APK を配布してすぐに使えるミニマル設計にしています。

## 主な機能

- **初回起動（オンボーディングなし・即利用）**
  - 初回起動時に自分の表示名（ニックネーム）のみ入力すればすぐ利用可能（いつでも変更可能）。
  - 受信用のユニークなトピックID（`gyo_` + ランダム英数字16文字）を自動生成し、DataStore に永続保存。
  - `https://ntfy.sh` は内部定数として保持し、通常画面には露出しません。
- **1タップで「Yo!」送信**
  - メイン画面には登録済みの相手が大きなボタンとして縦に並ぶだけのクリーンな構成。
  - 1タップで `https://ntfy.sh/{targetTopicId}` へ HTTP POST（本文 `Yo!`、ヘッダー `Title` に送信元の表示名）を送信。
  - 送信完了時に軽いハプティクス（振動）とアニメーションでフィードバックし、連続誤送信防止のクールダウン（2.5秒）を設けています。
- **友達追加（QRコード & 招待テキスト共有）**
  - 自分の招待QRコードの表示・招待テキストの共有・招待コードコピーに対応。
  - 相手のQRコードをカメラで読み取るか、招待コード（`表示名|トピックID` または共有テキストそのまま）を貼り付けるだけで追加可能。
- **バックグラウンド受信通知**
  - 軽量フォアグラウンドサービスによるリアルタイム JSON ストリーム購読 + WorkManager 定期ポーリングの二重構成で、自分宛の `Yo!` をローカル通知として表示。
  - Android 13 以降の `POST_NOTIFICATIONS` 権限リクエストに対応。

## 技術スタック

- Kotlin / Jetpack Compose + Material 3
- OkHttp（ntfy HTTP POST / JSON ストリーム購読）
- ZXing（QRコード生成） + CameraX / ML Kit Barcode Scanning（QRコード読み取り）
- Jetpack DataStore（設定・友達リスト・重複通知防止の永続化）
- WorkManager + Foreground Service（バックグラウンド受信）

## ビルド方法

```bash
gradle assembleDebug
```

ビルドされたデバッグ APK は `app/build/outputs/apk/debug/app-debug.apk` に出力されます。
