# 昼夜の長さシミュレータ PC版 設計

[要求仕様](../requirement.md) のうちPC版の部分を実現するための設計を定める。座標系と計算方法は [共通の設計](../spec.md) に従う。

## 1. 構成

- 画面はDash、グラフと3D表示はPlotly、数値計算はNumPyで実装する。
- 計算、3D座標、アニメーションの各コマは、すべてPythonで作る。
- JavaScriptは、Pythonが作ったコマを順に表示する再生処理だけに使う。天文計算は書かない。

```
入力 → state（検証） → astronomy（昼夜の長さ）→ 数値・グラフ
                       → scene（3D座標）      → 3D表示
                       → animation（コマ列）  → player.js が順に表示
```

```
desktop/
├── pyproject.toml
├── src/day_and_night/
│   ├── __init__.py          # __version__
│   ├── __main__.py          # python -m day_and_night
│   ├── cli.py               # 引数解析、ポート確認、起動
│   ├── calendar365.py       # 365日暦
│   ├── astronomy.py         # 太陽の位置、昼夜の長さ
│   ├── state.py             # 入力値の検証と保持
│   ├── cities.py            # 主要都市の一覧
│   ├── formatting.py        # 時間の表示形式
│   ├── scene.py             # 3D座標の計算
│   ├── charts.py            # 年間グラフ、傾きのグラフ
│   ├── figure3d.py          # 3D表示の組み立て
│   ├── animation.py         # アニメーションのコマ列
│   ├── app.py               # 画面の配置とコールバック
│   ├── data/coastline.npz   # 海岸線の座標
│   └── assets/
│       ├── style.css
│       └── player.js        # コマの再生
├── tools/                   # 開発時のみ使用
│   ├── build_coastline.py   # 海岸線データの変換
│   └── export_shared_data.py # 他の版と共有するデータの書き出し
└── tests/
```

`calendar365`、`astronomy`、`state`、`formatting`、`scene` はDashとPlotlyに依存させず、単体でテストできるようにする。

## 2. モジュールと主要な関数

```python
# calendar365.py
def to_day_index(month: int, day: int) -> int            # Jan 1 = 0, Dec 31 = 364
def from_day_index(index: int) -> tuple[int, int]
def days_since_equinox(index: int) -> int                # Mar 20 = 0

# astronomy.py
REAL_TILT_DEG = 23.44
class DayKind(Enum): NORMAL, POLAR_DAY, POLAR_NIGHT
@dataclass(frozen=True)
class DayLength:
    hours: float
    kind: DayKind
    # Rounded minutes; night is always 1440 - day
    day_minutes: int
    night_minutes: int
def solar_longitude(day_index: int) -> float             # radians
def declination(tilt_deg: float, longitude: float) -> float
def day_length(lat_deg: float, tilt_deg: float, longitude: float) -> DayLength

# state.py
@dataclass(frozen=True)
class SimulationInput: tilt_deg, lat_deg, lon_deg, day_index
def validate(tilt, lat, lon, month, day) -> tuple[SimulationInput | None, dict[str, str]]

# formatting.py
def format_duration(minutes: int) -> str                 # "14時間25分"
def format_difference(minutes: int) -> str               # "+3時間42分"

# scene.py
def sun_direction(longitude: float) -> np.ndarray
def axis_direction(tilt_deg: float) -> np.ndarray
def to_space(points, tilt_deg, rotation) -> np.ndarray   # earth-fixed -> space
def rotation_for_hour_angle(lon_deg, tilt_deg, longitude, hour_angle) -> float
def terminator(longitude: float) -> np.ndarray
def latitude_arcs(lat_deg, tilt_deg, longitude) -> tuple[np.ndarray, np.ndarray]
def daylight_mask(longitude: float) -> np.ndarray        # 0 = night, 1 = day

# charts.py / figure3d.py / animation.py
def annual_chart(state, compare_tilts: list[float]) -> go.Figure
def tilt_chart(state) -> go.Figure
def build_3d(state) -> go.Figure
def rotation_frames(state) -> list[dict]
def orbit_frames(state) -> list[dict]

# app.py / cli.py
def create_app() -> Dash
def main(argv: list[str] | None = None) -> int
```

## 3. 画面

```
┌───────────────┬──────────────────────────────────────┐
│ 地軸の傾き     │ 昼夜の長さ（指定・現実・差）            │
│ 地点          ├──────────────────┬───────────────────┤
│ 日付          │ 地球の昼夜（3D）   │ 太陽と公転軌道（3D） │
│ 比較する傾き   ├──────────────────┴───────────────────┤
│               │ 再生ボタン、アニメーション中の状態       │
│               ├──────────────────┬───────────────────┤
│               │ 年間グラフ        │ 傾きのグラフ        │
└───────────────┴──────────────────┴───────────────────┘
```

### 入力

| 項目 | 部品 |
|---|---|
| 地軸の傾き | スライダー（0.1度刻み）、数値入力（0.01度まで）、「現実の値に戻す」ボタン |
| 地点 | 都市の選択、緯度・経度の数値入力。数値を直接変えた場合、都市の選択は空にする |
| 日付 | 月・日の選択、1年分のスライダー、春分・夏至・秋分・冬至のボタン |
| 比較する傾き | 複数選択。候補は0、10、45、60、90度（線の色と線種を見分けられる数に絞る） |

- 傾きは数値入力を正とする。スライダーで扱えない23.44度なども、丸めずに計算する。
- 入力は検証してから `dcc.Store` に保存し、数値・グラフ・3D表示はその値だけを参照する。検証に失敗した場合は保存せず、直前の結果を残す。
- 都市は、極夜・白夜や赤道付近も試せるように選ぶ（東京、札幌、那覇、シンガポール、ロンドン、レイキャビク、トロムソ、キト、シドニー、ウシュアイアなど）。

### グラフ

- **年間グラフ**: 365日分を計算する。縦軸は0～24時間に固定し、傾きを変えたときに比べやすくする。
- **傾きのグラフ**: 0～90度を0.5度刻みで計算する。白夜・極夜に変わる境目の傾き（`sin ε = cos φ / abs(sin λ)` の解）が範囲内にあれば、その点も加える。縦軸は0～24時間とする。
- 指定した傾きはオレンジの実線、現実の傾きは黒の破線とし、比較する傾きは青の濃淡と線種で区別する。

### 3D表示

1つの図に2つの3D領域（`scene`、`scene2`）を置き、同じコマで同時に更新する。

| 領域 | 表示するもの |
|---|---|
| 地球の昼夜 | 昼夜で塗り分けた球面、昼夜の境界線、海岸線、赤道、地軸、太陽の方向の矢印、指定地点、指定地点の緯線（昼と夜で色と太さを変える） |
| 太陽と公転軌道 | 太陽、公転軌道、現在の地球と地軸、春分・夏至・秋分・冬至の地球と地軸 |

- 公転軌道は円で描く。楕円の影響は、日付と位置の対応にだけ反映する。
- 緯線の昼の部分は、昼の長さと同じ時角 `H` から作り、昼夜の比率を数値と一致させる。白夜・極夜では片方を空にする。
- 太陽・地球の大きさと距離、軌道の形が実際と異なることを画面に記載する。
- 初期視点は、夏至と冬至に昼夜の境界が正面に見えるよう、+x側のやや上からとする。
- 静止状態では、指定地点を太陽が南中する位置（時角0）に置く。

### 海岸線データ

Natural Earthの1:110mの海岸線（パブリックドメイン）を使い、約1,500点に間引いて同梱する。取得と変換は開発時に一度だけ行い、実行時には通信しない。

## 4. アニメーション

| 種類 | コマ数 | 変化するもの |
|---|---|---|
| 自転 | 72（20分刻み） | 海岸線、指定地点 |
| 公転 | 73（5日刻み） | 球面の塗り分け、昼夜の境界、緯線の昼夜、太陽の方向、海岸線、指定地点、軌道上の地球 |

- 公転の各コマでは、指定地点を時角0に保つ。公転中の自転は省略し、その旨を画面に記載する。
- コマ列は、再生ボタンが押されたときに現在の入力から作り、変化する部分だけを送る。
- 1コマは80ミリ秒を目安とし、最後まで進んだら先頭に戻る。
- 各コマに表示用の文字列を含める。自転では地点の太陽時（南中を12時とする）と昼・夜の別、公転では日付と昼夜の長さを示す。
- 入力が変わったら再生を止め、入力した状態の表示に戻す。「選択した日付に戻す」ボタンでも戻せる。

### 再生処理（player.js）

- コマの表示には `Plotly.update` を使い、1コマを1回の呼び出しで描く。
- マウスのボタンを押している間は、コマ送りを止める。視点を操作できるようにするためである。
- 視点を保つため、描き直すたびに現在の視点を読み取って図に渡す。サーバーが作った図も、`dcc.Store` から `player.js` を経由して表示する。Plotlyの `uirevision` は、ドラッグ直後の視点を保存しないことがあるため使わない。
- 視点の変更をDashが図に書き戻す処理は、ドラッグを取り消すことがあるため、3D表示では止める。

Plotly標準のアニメーション機能（`frames` と再生ボタン）は使わない。Dash 4.5.2、Plotly 7.2.0、ヘッドレスのEdgeでの検証で、一時停止が効かず、`Plotly.animate` で表示したコマは視点を操作すると初期状態に戻ったためである。上記の方式では、再生、一時停止、再開、再生中の視点操作がすべて動作する。

## 5. コマンド

| 引数 | 内容 | 既定値 |
|---|---|---|
| `--port PORT` | 使用するポート（1～65535） | 8050 |
| `--no-browser` | ブラウザを自動で開かない | 開く |
| `--help` | 使いかたを表示する | |
| `--version` | バージョンを表示する | |

| 終了コード | 条件 |
|---|---|
| 0 | 正常終了（Ctrl+Cによる終了、`--help`、`--version` を含む） |
| 1 | ポートが使用中、またはサーバーを起動できない |
| 2 | 引数が不正 |

- 接続先は `127.0.0.1` に固定し、変更する引数は設けない。
- Dashのデバッグ機能は無効にし、部品はすべて自分のPCから配信する（`serve_locally=True`）。

## 6. エラーの扱い

| 状況 | 検出する場所 | 動作 |
|---|---|---|
| 入力が空欄、数値でない、範囲外 | `state.validate` | 該当項目の下に、入力できる範囲を表示する。結果は更新しない |
| ポートが使用中 | `cli.main` | 起動前にポートを占有できるか確認し、標準エラー出力に原因と `--port` の案内を表示して終了コード1で終了する |
| 引数が不正 | `argparse` | 標準の動作に従い、終了コード2で終了する |
| 3D表示が動かない（WebGLが無効） | ブラウザ | Plotlyの標準メッセージに任せる。数値とグラフは利用できる |

Windowsでは同じポートを二重に使えてしまう場合があるため、確認時は `SO_EXCLUSIVEADDRUSE` を指定する。

計算用の関数に範囲外の値が渡された場合は、プログラムの誤りとして `ValueError` を送出する。

## 7. パッケージング

- `pyproject.toml` とsrcレイアウトを使い、ビルドにはhatchlingを使う。
- Python 3.12以上とし、`dash>=4.5,<5`、`plotly>=7.2,<8`、`numpy>=2` に依存する。
- 開発用の追加依存は `pytest` とする。
- バージョンは `desktop/src/day_and_night/__init__.py` の `__version__` だけで管理する。
- コマンド `day-and-night` を `day_and_night.cli:main` に割り当てる。
- `assets/` と `data/` をパッケージに含める。

## 8. テスト方針

`pytest` で次を確認する。

| 対象 | 確認内容 |
|---|---|
| 昼の長さ | 受け入れ基準の表の全項目（許容誤差1分） |
| 昼の長さの性質 | 赤道で12時間、北緯と南緯の合計が24時間、傾き0度で常に12時間 |
| 境界値 | 緯度±90度、傾き0度と90度、白夜・極夜になる直前と直後 |
| 太陽の位置 | 春分・夏至・秋分・冬至の日付の太陽黄経、1年を通じて単調に増えること |
| 暦 | 月末・年末、全365日の往復変換、2月29日を受け付けないこと |
| 表示形式 | 四捨五入、昼夜の合計が24時間、差の符号 |
| 入力の検証 | 範囲の両端、範囲外、空欄、数値以外 |
| 3D座標 | 緯線の昼の比率と昼の長さの一致、昼夜の境界と太陽の向きが直交すること、地軸の向きが日付によらず一定であること |
| アニメーション | コマ数、公転の各コマの昼夜の長さが計算値と一致すること |
| 画面 | アプリを生成できること、不正な入力で結果が更新されないこと |
| 他の版と共有するデータ | 書き出し済みのファイル（`web/public/data/coastline.json`、`testdata/fixtures.json`）が、現在の計算結果と一致すること |
| コマンド | `--version`、不正な引数、使用中のポートの終了コード |

再生、一時停止、再生中の視点操作、オフラインでの動作は、ブラウザでの手動確認で担保する。
