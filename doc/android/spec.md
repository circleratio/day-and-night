# 昼夜の長さシミュレータ Android版 設計

[Android版の要求仕様](requirement.md) を実現するための設計。座標系と計算方法は [共通の設計](../spec.md) に従う。

## 方式

Kotlin と Jetpack Compose で作るネイティブアプリとする。画面の配置、配色、文言、操作はWeb版（[Web版の設計](../web/spec.md)）に合わせ、Web版のJavaScriptを1対1でKotlinに移す。

- 3D表示とグラフは、Composeの `Canvas` に自前で描く。描き方はWeb版の `view3d.js` と `charts.js` と同じとし、3Dライブラリやグラフのライブラリは使わない。
- 海岸線は、Web版の `web/public/data/coastline.json` をビルド時にそのままアプリに入れる（`assets` の置き場所として参照する）。複製を持たない。
- 検証用データは、すべての版で共通の `testdata/fixtures.json` をテストから直接読む。
- `AndroidManifest.xml` に権限を書かない。通信の権限（`INTERNET`）がないため、OSが外部との通信を禁止する。

| 項目 | 値 |
|---|---|
| アプリの名前 | 昼夜の長さ |
| アプリケーションID | `io.github.circleratio.daynight` |
| 最小のAndroidの版 | 8.0（`minSdk` 26） |
| `compileSdk` | 37.2（Composeの要求による） |
| `targetSdk` | 36 |
| 画面の向き | 縦・横とも可。向きを変えても状態を保つ |
| 配色 | Web版と同じ明るい配色だけとする（端末のダークモードには追従しない） |

```
android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/libs.versions.toml     # ライブラリの版を一か所で管理する
├── gradlew, gradlew.bat, gradle/wrapper/
└── app/
    ├── build.gradle.kts          # 版（versionName、versionCode）、署名の設定
    ├── src/main/
    │   ├── AndroidManifest.xml
    │   ├── res/                  # アプリの名前、アイコン、テーマ
    │   └── java/io/github/circleratio/daynight/
    │       ├── model/
    │       │   ├── Model.kt      # 暦、太陽の位置、昼夜の長さ、入力の検証（model.js）
    │       │   ├── Format.kt     # 表示形式（format.js）
    │       │   ├── Cities.kt     # 主要都市の一覧（cities.js）
    │       │   └── Geometry.kt   # 3D座標と投影（geometry.js）
    │       ├── chart/
    │       │   ├── ChartData.kt  # グラフの座標の計算（charts.js の数値部分）
    │       │   └── Charts.kt     # グラフの描画と指の操作
    │       ├── view3d/
    │       │   ├── Camera.kt     # 視点と指の操作の計算
    │       │   ├── Coastline.kt  # 海岸線データの読み込み
    │       │   └── View3d.kt     # 地球と公転軌道の描画（view3d.js）
    │       ├── ui/
    │       │   ├── AppState.kt   # 画面の状態と入力の連動（ViewModel）
    │       │   ├── Animation.kt  # 自転・公転の再生
    │       │   ├── Screen.kt     # 画面の配置
    │       │   └── Theme.kt      # 配色と文字の大きさ
    │       └── MainActivity.kt
    └── src/test/                 # JVMで動くテスト（JUnit 4、Robolectric）
```

`model` と `chart/ChartData.kt` と `view3d/Camera.kt` は、Androidの部品に依存させず、JVMで単体テストする。

## 主要な型と関数

Web版の関数を、名前と引数の順を保ったまま移す。角度の単位もWeb版と同じ（引数名に `Deg` が付くものは度、それ以外はラジアン）とする。

```kotlin
// model/Model.kt
const val REAL_TILT_DEG = 23.44
val SEASON_DATES: Map<String, Pair<Int, Int>>     // 春分 → (3, 20) など。順序を保つ
fun toDayIndex(month: Int, day: Int): Int          // 範囲外は IllegalArgumentException
fun fromDayIndex(index: Int): Pair<Int, Int>
fun solarLongitude(day: Double): Double
enum class Kind { NORMAL, POLAR_DAY, POLAR_NIGHT }
data class DayLength(val hours: Double, val kind: Kind, val dayMinutes: Int,
                     val nightMinutes: Int, val sunsetHourAngle: Double)
fun dayLength(latDeg: Double, tiltDeg: Double, longitude: Double): DayLength
fun polarThreshold(latDeg: Double, longitude: Double): Double?
fun parseNumber(text: String, low: Double, high: Double): Double?   // 不正なら null

// model/Geometry.kt（ベクトルは DoubleArray(3) ではなく data class Vec3）
fun sunDirection(longitude: Double): Vec3
fun axisDirection(tiltDeg: Double): Vec3
fun earthPoint(latDeg: Double, lonDeg: Double): Vec3
fun earthToSpace(tiltDeg: Double, rotation: Double): (Vec3) -> Vec3
fun rotationForHourAngle(lonDeg: Double, tiltDeg: Double, longitude: Double, hourAngle: Double): Double
fun latitudeArcs(latDeg: Double, tiltDeg: Double, longitude: Double): Arcs  // day と night
fun projection(camera: Camera): (Vec3) -> Vec3     // (右, 上, 手前)

// ui/AppState.kt
data class Inputs(tilt, latText, latSign, lonText, lonSign, day, ...)  // 入力欄の文字列そのもの
data class Scene(tilt, lat, lon, day)              // 最後に正しかった入力
```

## 画面

[Web版の設計](../web/spec.md) の「画面」と同じ配置とする。

- 縦向きでは、表示できる高さ（システムバーを除く）を1画面目の高さとし、その中に結果、3D表示、入力欄を置く。3D表示は残りの高さをすべて使う。グラフと注意書きは、その下にスクロールして表示する。
- 横幅が640dp以上のときは、Web版と同じく、左に結果と入力欄、右に3D表示を置き、グラフは2列に並べる。
- 入力欄の数値はキーボードを数字用（`KeyboardType.Decimal`）にする。緯度・経度は「北緯・南緯」「東経・西経」の切り替えと0以上の数値で受け取る。
- 都市、北緯・南緯、東経・西経、月、日は、入力欄と同じ形の枠を押すと開く一覧（`DropdownMenu`）で選ぶ。
- 文字の大きさは `sp` で指定し、端末の文字の大きさの設定に従う。
- 画面の端の切り欠きやシステムバーに表示が重ならないよう、`enableEdgeToEdge` と余白（インセット）を使う。

## 状態の保存

- 入力欄の文字列、選択中の半球、日付、比較する傾き、3D表示の切り替え、入力欄の切り替えを `ViewModel` の `SavedStateHandle` に保存する。画面の向きの変更や、アプリが裏で終了された後の復帰でも、入力した内容が残る。
- 3Dの視点、再生中のアニメーションは `ViewModel` にだけ持つ。画面の向きを変えても保たれるが、アプリが裏で終了された後の復帰では初期状態に戻る。

## 3D表示

- 描き方はWeb版の設計の「3D表示」と同じとする。
- 指の操作は `pointerInput` で受け取る。1本指のドラッグで回転、2本指のピンチで拡大・縮小、ダブルタップで視点を初期状態に戻す。移動量、拡大率の範囲、初期の視点はWeb版の値を使う（px は dp に読み替える）。
- 3D表示の上の指の操作では、画面をスクロールさせない。

## アニメーション

- Web版の設計の「アニメーション」と同じ動きとする。
- `withFrameNanos` でコマごとの経過時間を受け取り、経過時間から位置を計算する。1コマで進める時間は最大100ミリ秒とする（アプリが裏にあった後に飛ばないようにする）。
- アプリが裏に回ったら再生を一時停止する。

## グラフ

- `charts.js` と同じ軸、目盛り、線の色と破線、印で描く。座標の計算は `ChartData.kt` にまとめ、描画は `Charts.kt` で行う。
- 年間グラフに触れると、その日付の昼の長さを表示する。指を離しても最後の値を残す。
- 年間グラフ上の横方向のドラッグは日付の選択に使い、縦方向のドラッグは画面のスクロールに使う。

## 版と署名

- 版は `app/build.gradle.kts` の `versionName`（例: `1.0.0`）と `versionCode` で管理する。
- リリース用の署名鍵は、リポジトリに置かない。ビルド時に環境変数から読む。

| 環境変数 | 内容 |
|---|---|
| `ANDROID_KEYSTORE_FILE` | 署名鍵のファイルのパス |
| `ANDROID_KEYSTORE_PASSWORD` | 署名鍵のファイルのパスワード |
| `ANDROID_KEY_ALIAS` | 鍵の別名 |
| `ANDROID_KEY_PASSWORD` | 鍵のパスワード |

- 環境変数がないときは、リリース版を署名なしで作る（手元でのビルドの確認用）。開発用（debug）は、Androidの開発用の鍵で署名する。

## 自動リリース

`.github/workflows/android.yml` で、次を行う。

| きっかけ | 処理 |
|---|---|
| `android/`、`web/public/data/`、`testdata/fixtures.json`、このワークフローを変えた `main` へのpush・pull request | テスト |
| `v` で始まるタグのpush（例: `v1.0.0`） | テスト、署名付きAPKの作成、GitHub Releasesへの登録 |

- タグの名前と `versionName` が一致しない場合は、失敗させる（例: タグ `v1.0.0` と `versionName` `1.0.0`）。
- 署名鍵は、GitHubのSecretsに次の名前で登録する。ワークフローは `ANDROID_KEYSTORE_BASE64` をファイルに戻し、上の環境変数に渡す。

| Secret | 内容 |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | 署名鍵のファイルをBase64にした文字列 |
| `ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` | 上の表と同じ |

- Secretsが登録されていない場合は、APKを作らずに失敗させる（署名のないAPKを配らない）。
- Releasesへの登録は、GitHub Actionsの実行環境にある `gh` コマンドで行う（外部のアクションを使わない）。
- APKのファイル名は `day-and-night-<版>.apk` とする。

## エラーの扱い

| 状況 | 動作 |
|---|---|
| 入力が不正 | 該当項目の下にエラーを表示し、切り替えボタンに印を付け、直前の結果を残す |
| 海岸線データを読み込めない | 海岸線なしで表示する |

## テスト方針

`./gradlew test` で、JVMの上で次を確認する。画面の部品のテストには Robolectric と Compose のテスト用ライブラリを使う。

| 対象 | 確認内容 |
|---|---|
| 計算、3D座標、表示形式、都市 | `testdata/fixtures.json`（PC版が書き出した値）との一致 |
| 昼の長さ | 受け入れ基準の表の全項目 |
| 入力の検証 | 範囲の両端、範囲外、空欄、数値以外、全角の数字（Web版のテストと同じ例） |
| 描画用の座標 | 昼夜の境界と緯線の昼夜の境目の一致、投影の向き |
| グラフの座標 | 年間グラフの横位置と日付の対応 |
| 画面 | 初期表示が東京・6月21日・23.44度であること、入力を変えると数値が変わること、不正な入力でエラーが出て結果が残ること、向きの変更で入力が残ること |
| 画面の収まり | 360×740dpの縦向きで、結果、3D表示、入力欄がスクロールせずに見えること |
| 権限 | マニフェストに権限がないこと |

指の操作、再生の滑らかさ、実機での見た目は、エミュレーターか実機で確認する。
