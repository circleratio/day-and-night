"""2D charts of day length."""

from datetime import date, timedelta
from math import asin, cos, degrees, radians, sin

import numpy as np
import plotly.graph_objects as go

from .astronomy import REAL_TILT_DEG, day_length, solar_longitude
from .calendar365 import DAYS_PER_YEAR, from_day_index
from .formatting import format_day, format_tilt
from .state import SimulationInput

SELECTED_COLOR = "#f47230"
REAL_COLOR = "#191919"
TEXT_COLOR = "#191919"
MUTED_COLOR = "#666666"
GRID_COLOR = "#e6e6e6"
FONT = "'Yu Gothic UI', 'Hiragino Sans', 'Noto Sans JP', sans-serif"

# Fixed style per comparison tilt: one hue from light to dark, plus a dash pattern
COMPARE_STYLES = {
    0: ("#84b9f3", "dot"),
    10: ("#519ced", "dashdot"),
    45: ("#2370cd", "longdash"),
    60: ("#1757ac", "longdashdot"),
    90: ("#0e3d7e", "solid"),
}

# Any non-leap year works; the year itself is never displayed
_DATES = [date(2001, 1, 1) + timedelta(days=i) for i in range(DAYS_PER_YEAR)]


def format_date(day_index: int) -> str:
    month, day = from_day_index(day_index)
    return f"{month}月{day}日"


def _apply_layout(fig: go.Figure, title: str) -> None:
    fig.update_layout(
        title=dict(text=title, font=dict(size=15), x=0, xref="paper"),
        font=dict(family=FONT, color=TEXT_COLOR, size=12),
        paper_bgcolor="#ffffff",
        plot_bgcolor="#ffffff",
        margin=dict(l=55, r=20, t=45, b=85),
        hovermode="x unified",
        legend=dict(orientation="h", x=0, y=-0.2, yanchor="top"),
    )
    fig.update_yaxes(
        title="昼の長さ（時間）", range=[-0.5, 24.5], tickvals=[0, 6, 12, 18, 24],
        gridcolor=GRID_COLOR, zeroline=False,
    )
    fig.update_xaxes(
        showgrid=False, zeroline=False, linecolor=GRID_COLOR, ticks="outside",
        tickcolor=GRID_COLOR,
    )


def annual_chart(state: SimulationInput, compare_tilts: list[float] = ()) -> go.Figure:
    """Day length through the year, one curve per tilt."""
    fig = go.Figure()

    def add(tilt, name, color, dash, width):
        lengths = [
            day_length(state.lat_deg, tilt, solar_longitude(i)) for i in range(DAYS_PER_YEAR)
        ]
        fig.add_scatter(
            x=_DATES, y=[v.hours for v in lengths], name=name, mode="lines",
            line=dict(color=color, dash=dash, width=width, simplify=False),
            customdata=[format_day(v) for v in lengths],
            hovertemplate="%{customdata}",
        )

    for tilt in sorted(compare_tilts or ()):
        color, dash = COMPARE_STYLES[tilt]
        add(tilt, format_tilt(tilt), color, dash, 2)
    add(REAL_TILT_DEG, f"現実 {format_tilt(REAL_TILT_DEG)}", REAL_COLOR, "dash", 2)
    add(state.tilt_deg, f"指定 {format_tilt(state.tilt_deg)}", SELECTED_COLOR, "solid", 3)

    selected = day_length(state.lat_deg, state.tilt_deg, solar_longitude(state.day_index))
    selected_date = _DATES[state.day_index]
    fig.add_vline(x=selected_date, line=dict(color=MUTED_COLOR, width=1))
    fig.add_scatter(
        x=[selected_date], y=[selected.hours], mode="markers",
        name=f"選択中 {format_date(state.day_index)}", hoverinfo="skip",
        marker=dict(color=SELECTED_COLOR, size=11, line=dict(color="#ffffff", width=2)),
    )
    _apply_layout(fig, "1年間の昼の長さ")
    fig.update_xaxes(
        tickvals=[date(2001, m, 1) for m in range(1, 13)],
        ticktext=[f"{m}月" for m in range(1, 13)],
        range=[_DATES[0], _DATES[-1]], hoverformat="%-m月%-d日",
    )
    return fig


def polar_threshold(lat_deg: float, longitude: float) -> float | None:
    """Tilt in degrees at which polar day/night begins, if it exists."""
    season = abs(sin(longitude))
    limit = cos(radians(lat_deg))
    return degrees(asin(limit / season)) if 0 < limit <= season else None


def tilt_chart(state: SimulationInput) -> go.Figure:
    """Day length against tilt for the selected place and date."""
    longitude = solar_longitude(state.day_index)
    tilts = np.arange(0, 90.5, 0.5).tolist()
    threshold = polar_threshold(state.lat_deg, longitude)
    if threshold is not None:
        tilts = sorted({*tilts, threshold})
    lengths = [day_length(state.lat_deg, t, longitude) for t in tilts]

    fig = go.Figure()
    fig.add_scatter(
        x=tilts, y=[v.hours for v in lengths], mode="lines", name="昼の長さ",
        line=dict(color="#257de0", width=2, simplify=False),
        customdata=[format_day(v) for v in lengths], hovertemplate="%{customdata}",
    )
    for tilt, name, color, symbol in (
        (REAL_TILT_DEG, "現実", REAL_COLOR, "diamond"),
        (state.tilt_deg, "指定", SELECTED_COLOR, "circle"),
    ):
        fig.add_scatter(
            x=[tilt], y=[day_length(state.lat_deg, tilt, longitude).hours], mode="markers",
            name=f"{name} {format_tilt(tilt)}", hoverinfo="skip",
            marker=dict(
                color=color, size=11, symbol=symbol, line=dict(color="#ffffff", width=2)
            ),
        )
    _apply_layout(fig, f"地軸の傾きと昼の長さ（{format_date(state.day_index)}）")
    fig.update_xaxes(
        title="地軸の傾き（度）", range=[-1, 91], tickvals=list(range(0, 91, 15)),
        hoverformat=".1f", tickformat="d",
    )
    return fig
