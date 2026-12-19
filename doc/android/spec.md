# 昼夜の長さシミュレータ Android版 設計

[Android版の要求仕様](requirement.md) を実現するための設計。画面と計算は [Web版の設計](../web/spec.md) のとおりで、Android版はそれを表示する入れ物だけを受け持つ。

## 方式

- 1つの `Activity` に `WebView` を1つ置き、`web/public/` の `index.html` を表示する。
- `web/public/` は、Gradleの設定でアプリの `assets` として直接取り込む。ファイルをコピーしないので、Web版と内容がずれない。
- `assets` は `androidx.webkit.WebViewAssetLoader` で `https://appassets.androidplatform.net/assets/` に割り当てて読み込む。`file://` で開くと、Web版の `fetch("./data/coastline.json")` と `Content-Security-Policy: default-src 'self'` が期待どおりに動かないためである。この方式では、Web版から見るとhttpsのサイトとして動く。
- 割り当てたURLへの要求はアプリの中で応答するため、ネットワークを使わない。`AndroidManifest.xml` に `INTERNET` 権限を書かない。

## ディレクトリ構成

```
android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml       # 依存ライブラリのバージョン
│   └── wrapper/                 # Gradle Wrapper
├── gradlew / gradlew.bat
└── app/
    ├── build.gradle.kts         # assets に ../../web/public を追加。バージョンを web/package.json から読む
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/             # アイコン、アプリ名、テーマ
        │   └── kotlin/io/github/circleratio/dayandnight/
        │       ├── MainActivity.kt   # WebView の生成、余白の調整
        │       └── WebContent.kt     # URL の割り当て、開いてよいURLの判定、Service Worker の遮断
        └── test/kotlin/...      # Robolectric による単体テスト
```

パッケージ名・アプリケーションIDは `io.github.circleratio.dayandnight` とする。

## モジュールと主要な関数

```kotlin
object WebContent {
    const val HOST = "appassets.androidplatform.net"
    val START_URL: String                                  // "https://appassets.androidplatform.net/assets/index.html"
    fun assetLoader(context: Context): WebViewAssetLoader  // /assets/ → assets/ の割り当て
    fun isAppUrl(uri: Uri): Boolean                         // https://HOST/assets/ の下なら true
    fun blockedResponse(): WebResourceResponse              // 404。Service Worker の要求に返す
}
```

### MainActivity

- `WebView` の設定: JavaScriptを有効にし、DOM Storage を有効にする。ファイルとコンテンツへのアクセス（`allowFileAccess`、`allowContentAccess`）は無効にする。
- `WebViewClient.shouldInterceptRequest` で、`assetLoader` が応答できる要求に応答する。それ以外は404を返し、ネットワークに出さない。
- `WebViewClient.shouldOverrideUrlLoading` で、`isAppUrl` でないURLへの移動を止める（同梱したファイル以外はアプリの中で開かない）。
- Service Worker: Web版の `app.js` は `sw.js` を登録しようとする。アプリでは同梱しているため不要で、登録すると古いファイルが残る原因になる。`ServiceWorkerControllerCompat` のクライアントで、Service Worker のすべての要求に `blockedResponse()` を返して登録を失敗させる。Web版は、Service Worker を使えない場合もそのまま動く（[Web版の設計](../web/spec.md) の「エラーの扱い」）。
- 余白: 画面の端まで描く表示（edge-to-edge）で、システムバー、画面の切り欠き、ソフトウェアキーボードの領域を `WindowInsetsCompat` で求め、`WebView` の外側の余白にする。余白の背景は Web版の背景色（`#f3f4f6`）とし、ステータスバーの文字は暗い色にする。
- 画面の回転では `Activity` を作り直さず（`configChanges`）、表示中の状態を保つ。
- 戻るボタンは、通常どおりアプリを閉じる。

### バージョン

`app/build.gradle.kts` で `web/package.json` の `version`（`MAJOR.MINOR.PATCH`）を読み、`versionName` にする。`versionCode` は `MAJOR × 10000 + MINOR × 100 + PATCH` とする。

### アイコン

Web版の `icons/icon.svg` と同じ図柄を、アダプティブアイコン（背景色と前景のベクター画像）にする。前景は、図柄が安全領域（直径66dp）に収まるように縮小する。

## ビルド

- Gradle Wrapper を使う。依存のバージョンは `gradle/libs.versions.toml` にまとめる。
- Android Gradle Plugin（Kotlin を内蔵）を使う。Compose は使わない。依存は `androidx.core`、`androidx.activity`、`androidx.webkit` だけとする。
- `minSdk = 26`。`targetSdk`・`compileSdk` はその時点の最新の安定版とする。

## テスト方針

計算と画面はWeb版のテスト（`web/tests/`）で確認済みのものを同梱するため、Android版では入れ物の部分を確かめる。

- JVM上の単体テスト（Robolectric）
  - `assetLoader` が、`index.html`、`js/app.js`、`style.css`、`data/coastline.json`、`manifest.webmanifest` に、正しいMIMEタイプで応答する（`web/public/` が同梱されていること）
  - 同梱していないファイルと他のホストの要求には応答しない
  - `isAppUrl` が、割り当てたURLの下だけを許す（他のホスト、http、`/assets/` 以外のパスを許さない）
  - `blockedResponse` が404である
  - `versionName` が `web/package.json` の `version` と一致する
  - `AndroidManifest.xml` に `INTERNET` 権限が無い
- 端末での手動確認: WebView で実際に描画・操作できること（実装計画の「手動動作確認」）
