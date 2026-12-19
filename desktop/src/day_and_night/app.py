"""Dash application: layout and callbacks."""

from dash import ClientsideFunction, Dash, Input, Output, State, ctx, dcc, html, no_update

from .animation import orbit_frames, rotation_frames
from .astronomy import REAL_TILT_DEG, day_length, solar_longitude
from .calendar365 import (
    DAYS_IN_MONTH, DAYS_PER_YEAR, SEASON_DATES, from_day_index, to_day_index,
)
from .charts import COMPARE_STYLES, annual_chart, format_date, tilt_chart
from .cities import CITIES, DEFAULT_CITY
from .figure3d import build_3d
from .formatting import format_day, format_difference, format_duration, format_tilt
from .state import SimulationInput, validate

TITLE = "昼夜の長さシミュレータ"
DEFAULT_DATE = SEASON_DATES["夏至"]
SEASON_IDS = {
    "equinox-mar": "春分",
    "solstice-jun": "夏至",
    "equinox-sep": "秋分",
    "solstice-dec": "冬至",
}
ERROR_FIELDS = ("tilt", "lat", "lon", "date")
GRAPH_CONFIG = {"displaylogo": False, "responsive": True}


def day_options(month: int) -> list[dict]:
    return [{"label": f"{d}日", "value": d} for d in range(1, DAYS_IN_MONTH[month - 1] + 1)]


def result_table(state: SimulationInput) -> html.Div:
    longitude = solar_longitude(state.day_index)
    chosen = day_length(state.lat_deg, state.tilt_deg, longitude)
    real = day_length(state.lat_deg, REAL_TILT_DEG, longitude)
    difference = chosen.day_minutes - real.day_minutes
    place = (
        f"{'北緯' if state.lat_deg >= 0 else '南緯'}{abs(state.lat_deg):g}度、"
        f"{'東経' if state.lon_deg >= 0 else '西経'}{abs(state.lon_deg):g}度"
    )
    headers = (
        "", f"指定（{format_tilt(state.tilt_deg)}）", f"現実（{format_tilt(REAL_TILT_DEG)}）", "差",
    )
    rows = (
        ("昼", format_day(chosen), format_day(real), format_difference(difference)),
        (
            "夜", format_duration(chosen.night_minutes), format_duration(real.night_minutes),
            format_difference(-difference),
        ),
    )
    return html.Div([
        html.P(f"{format_date(state.day_index)}　{place}", className="condition"),
        html.Table([
            html.Thead(html.Tr([html.Th(h) for h in headers])),
            html.Tbody([html.Tr([html.Th(r[0]), *map(html.Td, r[1:])]) for r in rows]),
        ]),
    ])


def _text_input(id_: str, label: str, value) -> html.Div:
    return html.Div([
        html.Label(label, htmlFor=id_),
        # Plain text keeps invalid values visible so that they can be reported
        dcc.Input(id=id_, type="text", inputMode="decimal", value=str(value), debounce=0.4),
        html.Div(id=f"{id_}-error", className="error", role="alert"),
    ], className="field")


def _controls() -> html.Div:
    lat, lon = CITIES[DEFAULT_CITY]
    month, day = DEFAULT_DATE
    return html.Div([
        html.H2("地軸の傾き"),
        _text_input("tilt", "公転面に垂直な方向からの角度（0～90度）", REAL_TILT_DEG),
        dcc.Slider(
            id="tilt-slider", min=0, max=90, step=0.1, value=REAL_TILT_DEG,
            marks={v: f"{v}" for v in range(0, 91, 15)}, allow_direct_input=False,
        ),
        html.Button(f"現実の値（{format_tilt(REAL_TILT_DEG)}）に戻す", id="real-tilt"),
        html.H2("地点"),
        html.Label("都市", htmlFor="city"),
        dcc.Dropdown(
            id="city", options=list(CITIES), value=DEFAULT_CITY, clearable=False,
            placeholder="緯度・経度で指定中",
        ),
        _text_input("lat", "緯度（北緯が正、南緯が負）", lat),
        _text_input("lon", "経度（東経が正、西経が負）", lon),
        html.H2("日付"),
        html.Div([
            html.Div(dcc.Dropdown(
                id="month", options=[{"label": f"{m}月", "value": m} for m in range(1, 13)],
                value=month, clearable=False, searchable=False,
            ), className="grow"),
            html.Div(dcc.Dropdown(
                id="day", options=day_options(month), value=day, clearable=False,
                searchable=False,
            ), className="grow"),
        ], className="row"),
        html.Div(id="date-error", className="error", role="alert"),
        dcc.Slider(
            id="date-slider", min=0, max=DAYS_PER_YEAR - 1, step=1,
            value=to_day_index(month, day), allow_direct_input=False,
            marks={to_day_index(m, 1): f"{m}月" for m in (1, 4, 7, 10)},
        ),
        html.Div(
            [html.Button(name, id=id_) for id_, name in SEASON_IDS.items()], className="row"
        ),
        html.H2("年間グラフで比較する傾き"),
        dcc.Checklist(
            id="compare", value=[0, 45], inline=True,
            options=[{"label": format_tilt(t), "value": t} for t in COMPARE_STYLES],
        ),
    ], className="controls")


def _graph(id_: str, height: int) -> dcc.Graph:
    # An inline height is required; Dash's own styles override a class
    return dcc.Graph(id=id_, config=GRAPH_CONFIG, style={"height": f"{height}px"})


def _view3d() -> html.Div:
    return html.Div([
        _graph("view3d", 500),
        html.Div([
            html.Button("自転を再生", id="play-rotation"),
            html.Button("公転を再生", id="play-orbit"),
            html.Button("一時停止", id="pause", disabled=True),
            html.Button("選択した日付に戻す", id="reset"),
            # Written only by player.js
            html.Span(id="animation-label", className="animation-label"),
        ], className="row"),
        html.P(
            "太陽・地球の大きさと距離、軌道の形は、見やすさを優先して実際と変えています。"
            "公転の再生では自転を省略し、指定地点を常に正午の位置に置いています。",
            className="note",
        ),
    ], className="card")


def _layout() -> html.Div:
    return html.Div([
        html.H1(TITLE),
        dcc.Store(id="state"),
        dcc.Store(id="figure3d"),
        dcc.Store(id="frames"),
        html.Div([
            _controls(),
            html.Div([
                html.Div(id="result", className="card"),
                _view3d(),
                html.Div([
                    html.Div(_graph("annual", 380), className="card"),
                    html.Div(_graph("by-tilt", 380), className="card"),
                ], className="charts"),
            ], className="results"),
        ], className="main"),
    ])


def _to_float(value) -> float | None:
    try:
        return float(value)
    except (TypeError, ValueError):
        return None


def _register_input_callbacks(app: Dash) -> None:
    @app.callback(
        Output("tilt", "value"), Output("tilt-slider", "value"),
        Input("tilt", "value"), Input("tilt-slider", "value"), Input("real-tilt", "n_clicks"),
        prevent_initial_call=True,
    )
    def sync_tilt(text, slider, _clicks):
        if ctx.triggered_id == "real-tilt":
            return str(REAL_TILT_DEG), REAL_TILT_DEG
        if ctx.triggered_id == "tilt-slider":
            return f"{slider:g}", no_update
        value = _to_float(text)
        return no_update, value if value is not None and 0 <= value <= 90 else no_update

    @app.callback(
        Output("city", "value"), Output("lat", "value"), Output("lon", "value"),
        Input("city", "value"), Input("lat", "value"), Input("lon", "value"),
        prevent_initial_call=True,
    )
    def sync_place(city, lat, lon):
        if ctx.triggered_id == "city":
            if city is None:
                return no_update, no_update, no_update
            return no_update, *map(str, CITIES[city])
        position = (_to_float(lat), _to_float(lon))
        match = next((name for name, value in CITIES.items() if value == position), None)
        return match, no_update, no_update

    @app.callback(
        Output("month", "value"), Output("day", "value"), Output("day", "options"),
        Output("date-slider", "value"),
        Input("month", "value"), Input("day", "value"), Input("date-slider", "value"),
        *[Input(id_, "n_clicks") for id_ in SEASON_IDS],
        prevent_initial_call=True,
    )
    def sync_date(month, day, slider, *_clicks):
        if ctx.triggered_id in SEASON_IDS:
            month, day = SEASON_DATES[SEASON_IDS[ctx.triggered_id]]
        elif ctx.triggered_id == "date-slider":
            month, day = from_day_index(slider)
        else:
            day = min(day, DAYS_IN_MONTH[month - 1])
        return month, day, day_options(month), to_day_index(month, day)

    @app.callback(
        Output("state", "data"),
        *[Output(f"{key}-error", "children") for key in ERROR_FIELDS],
        Input("tilt", "value"), Input("lat", "value"), Input("lon", "value"),
        Input("month", "value"), Input("day", "value"),
    )
    def update_state(tilt, lat, lon, month, day):
        value, errors = validate(tilt, lat, lon, month, day)
        messages = [errors.get(key, "") for key in ERROR_FIELDS]
        # Keep the previous result while any field is invalid
        return no_update if value is None else value.to_dict(), *messages


def _register_result_callbacks(app: Dash) -> None:
    @app.callback(Output("result", "children"), Input("state", "data"), prevent_initial_call=True)
    def update_result(data):
        return result_table(SimulationInput(**data))

    @app.callback(
        Output("figure3d", "data"), Input("state", "data"), Input("reset", "n_clicks"),
        prevent_initial_call=True,
    )
    def update_3d(data, _clicks):
        return build_3d(SimulationInput(**data))

    # Goes through the browser, which fills in the current camera
    app.clientside_callback(
        ClientsideFunction("player", "show"),
        Output("view3d", "figure"), Input("figure3d", "data"), prevent_initial_call=True,
    )

    @app.callback(
        Output("annual", "figure"), Input("state", "data"), Input("compare", "value"),
        prevent_initial_call=True,
    )
    def update_annual(data, compare):
        return annual_chart(SimulationInput(**data), compare)

    @app.callback(Output("by-tilt", "figure"), Input("state", "data"), prevent_initial_call=True)
    def update_by_tilt(data):
        return tilt_chart(SimulationInput(**data))


def _register_animation_callbacks(app: Dash) -> None:
    @app.callback(
        Output("frames", "data"),
        Input("play-rotation", "n_clicks"), Input("play-orbit", "n_clicks"),
        State("state", "data"), prevent_initial_call=True,
    )
    def make_frames(_rotation, _orbit, data):
        rotating = ctx.triggered_id == "play-rotation"
        build = rotation_frames if rotating else orbit_frames
        return {"state": data, "frames": build(SimulationInput(**data))}

    app.clientside_callback(
        ClientsideFunction("player", "control"),
        Output("pause", "children"), Output("pause", "disabled"),
        Input("frames", "data"), Input("pause", "n_clicks"), Input("reset", "n_clicks"),
        Input("state", "data"), prevent_initial_call=True,
    )


def create_app() -> Dash:
    app = Dash(__name__, title=TITLE, update_title=None, serve_locally=True)
    app.layout = _layout()
    _register_input_callbacks(app)
    _register_result_callbacks(app)
    _register_animation_callbacks(app)
    return app
