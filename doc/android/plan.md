# 昼夜の長さシミュレータ Android版 実装計画

[Android版の設計](spec.md) を実装する手順。コマンドはすべて `android/` で実行する。

## ステップ

### 1. プロジェクトの骨組み

- やること: `settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`、`gradle/libs.versions.toml`、Gradle Wrapper、`app/build.gradle.kts`（`web/public` の取り込みとバージョンの読み込み）、`AndroidManifest.xml`、リソース
- 完了条件: `./gradlew :app:assembleDebug` が成功し、APK に `assets/index.html` と `assets/data/coastline.json` が入っている

### 2. WebView の表示

- やること: `WebContent.kt`、`MainActivity.kt`
- 依存: ステップ 1
- 完了条件: `./gradlew :app:assembleDebug` が成功する

### 3. 単体テスト

- やること: 設計の「テスト方針」の単体テスト
- 依存: ステップ 2
- 完了条件: `./gradlew :app:testDebugUnitTest` が成功する

### 4. 手動動作確認

APK を端末に入れて、[Web版の手動確認](../plan.md)（ステップ20）と同じ操作を行う。

```
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

| 操作 | 期待する結果 |
|---|---|
| 機内モードで起動する | 画面が開き、操作できる |
| 東京、6月21日、傾き45度 | 昼18時間07分、夜5時間53分、差は+3時間42分と-3時間42分 |
| 傾き60度で6月21日と12月21日 | 白夜、極夜の表示 |
| 緯度に「100」を入力、または空欄にする | エラーが表示され、直前の結果が残る |
| 自転・公転を再生し、途中で視点を動かす | 再生が続き、視点が保たれる |
| 3D表示をピンチで拡大・縮小し、2回タップする | 拡大・縮小でき、視点が初期状態に戻る |
| 縦向き | 昼夜の長さ、3D表示、入力欄が1画面に収まり、ステータスバーやナビゲーションバーに隠れない |
| 数値の入力欄をタップしてソフトウェアキーボードを出す | 入力欄が隠れない |
| 横向きに回す | 表示が崩れず、入力した値が保たれる |
| アプリ情報の「権限」 | 権限が何も無い |

### 5. 最終確認

- `./gradlew :app:testDebugUnitTest :app:assembleDebug` が成功する。Web版のテスト（`web/` で `npm test`）とPC版のテストも成功する
- 要求仕様（[共通](../requirement.md)・[Android版](requirement.md)）の各項目を、テストまたはステップ 4 の確認と突き合わせる
- README を実態に合わせる
