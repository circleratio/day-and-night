# 昼夜の長さシミュレータ

地軸の傾きを変えると、昼夜の長さがどう変わるかを調べるシミュレータです。地点と日付を選ぶと、昼と夜の長さを時間で表示し、地球と太陽の位置関係を3Dで表示します。

| 版 | フォルダ | 内容 |
|---|---|---|
| PC版 | `desktop/` | PythonでPC内のWebサーバーを起動し、ブラウザで使います |
| Web版 | `web/` | スマートフォンやPCのブラウザだけで動くWebアプリです。ホーム画面に追加でき、オフラインでも使えます |
| Android版 | `android/` | Androidのアプリです。Web版をそのまま同梱しているので、インストールすればインターネットに接続せずに使えます |

どの版も、同じ計算方法で同じ結果を表示します。

## PC版

![PC版の画面例: 東京、6月21日、傾き45度](doc/screenshot.png)

### 必要環境

- Python 3.12以上
- 3D表示（WebGL）に対応したブラウザ
- 動作確認はWindows 11で行っています

### インストール

プロジェクトのフォルダで、PowerShellから実行します。

```powershell
cd desktop
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install .
```

インストール後は、インターネットに接続していなくても使えます。

### 使いかた

```powershell
day-and-night                 # 起動してブラウザで画面を開く
day-and-night --port 8060     # ポートを指定する（既定値は8050）
day-and-night --no-browser    # ブラウザを自動で開かない
day-and-night --help          # 使いかたを表示する
day-and-night --version       # バージョンを表示する
```

終了するには、起動した端末で Ctrl+C を押します。画面は自分のPCからだけ開けます。

画面では、次のことができます。

- **条件を変える**: 地軸の傾き（0～90度）、地点（都市または緯度・経度）、日付を変えると、すべての表示が更新されます。
- **昼夜の長さを比べる**: 指定した傾きと現実の傾き（23.44度）での長さと、その差を表示します。
- **3Dで見る**: ドラッグで視点を回し、ホイールで拡大・縮小します。自転と公転を再生でき、再生中も視点を動かせます。
- **グラフで見る**: 1年間の昼の長さと、傾きを変えたときの昼の長さを表示します。

## Web版

<img src="doc/screenshot-mobile.png" width="300" alt="Web版の画面例（スマートフォン）: 東京、6月21日、傾き45度">

### 配信する

`web/public/` の中身を、httpsで配信できる静的サイトの置き場所（GitHub Pages、Cloudflare Pages、社内のWebサーバーなど）にそのまま置きます。ビルドは不要です。httpsでない場合も画面は動きますが、オフラインでは使えません。

GitHub Pagesで配信する場合は、リポジトリの Settings → Pages で Source を「GitHub Actions」にします。以後は `main` ブランチにpushするたびに、`.github/workflows/pages.yml` がテストを実行し、成功すれば `web/public/` だけを配信します。

### 使いかた

配信先のURLを、iPhoneはSafari、AndroidはChromeで開きます。ブラウザのメニューからホーム画面に追加すると、アプリのように起動できます。

- **条件を変える**: 「傾き」「地点」「日付」を切り替えて入力します。南緯と西経は、数値の左の欄で選びます。
- **3Dで見る**: 「地球の昼夜」と「公転軌道」を切り替えます。ドラッグで回転、ピンチで拡大・縮小し、2回続けてタップすると視点が戻ります。
- **グラフで見る**: 下にスクロールします。年間グラフに触れると、その日の昼の長さを表示します。

## Android版

Web版と同じ画面を、アプリとして使えます。インストールした後は、インターネットに接続していなくても使えます。インターネットへのアクセス権限は使いません。

### 必要環境

- Android 8.0以上

### インストール

APK（`android/app/build/outputs/apk/debug/app-debug.apk`。作りかたは「開発者向け」を参照）を端末にコピーして開き、インストールします。「提供元不明のアプリ」のインストールを許可する必要があります。PCに端末をつないでいる場合は `adb install -r app-debug.apk` でも入れられます。

### 使いかた

アプリ「昼夜の長さ」を起動します。操作はWeb版と同じです。

## 結果の見方

東京、6月21日、傾き45度の場合は次のようになります。

| | 指定（45度） | 現実（23.44度） | 差 |
|---|---|---|---|
| 昼 | 18時間07分 | 14時間25分 | +3時間42分 |
| 夜 | 5時間53分 | 9時間35分 | -3時間42分 |

結果を見るときは、次の点に注意してください。

- 昼の長さは、太陽の中心が地平線より上にある時間です。大気による光の曲がりや太陽の大きさは含めないため、公表されている日の出・日の入りから求めた長さより、東京で10分前後短くなります。
- 1年を365日、春分を3月20日に固定しているため、春分などの日付は実際の暦と1日ずれることがあります。

## 開発者向け

PC版:

```powershell
cd desktop
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
pytest
```

Web版（Node.js 22以上が必要です。追加のパッケージは使いません）:

```powershell
cd web
npm test
npm start               # http://127.0.0.1:8080/ で確認する
npm start -- --lan      # 同じネットワークのスマートフォンからも開けるようにする
npm run update-sw       # public/ のファイルを変えた後に実行する
```

計算方法、都市の一覧、海岸線をPC版で変えたときは、`desktop/` で `python tools/export_shared_data.py` を実行して、検証用データ（`testdata/fixtures.json`）と海岸線（`web/public/data/coastline.json`）を更新し、`web/public/js/` も同じ内容に合わせます。合っていない場合は、テストが失敗します。

Android版（JDK 17以上と、Platform 37.2を含むAndroid SDKが必要です。SDKの場所は環境変数 `ANDROID_HOME` か `android/local.properties` の `sdk.dir` で指定します）:

```powershell
cd android
.\gradlew testDebugUnitTest     # 単体テスト（端末は不要）
.\gradlew assembleDebug         # APKを作る
```

Android版は `web/public/` をビルドのたびにそのまま取り込みます。Web版を変えたら、Android版はビルドし直すだけで同じ内容になります。バージョンも `web/package.json` の `version` に合わせます。


- [要求仕様](doc/requirement.md)
- 設計: [共通](doc/spec.md) / [PC版](doc/desktop/spec.md) / [Web版](doc/web/spec.md)
- [実装計画（PC版・Web版）](doc/plan.md)
- Android版: [要求仕様](doc/android/requirement.md) / [設計](doc/android/spec.md) / [実装計画](doc/android/plan.md)

## データの出典

海岸線は [Natural Earth](https://www.naturalearthdata.com/) の1:110mデータ（パブリックドメイン）を間引いて使っています。変換には `desktop/tools/build_coastline.py` を使います。

## ライセンス

Copyright (C) 2026 circleratio

このソフトウェアは、[GNU General Public License バージョン3](LICENSE)（GPL-3.0-only）のもとで公開しています。無保証です。海岸線の元データはパブリックドメインです。
