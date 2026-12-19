"""3D figure with two scenes: the globe, and the earth orbiting the sun."""

from functools import lru_cache
from importlib.resources import files
from math import radians

import numpy as np
import plotly.graph_objects as go

from . import scene
from .astronomy import solar_longitude
from .charts import FONT, TEXT_COLOR
from .state import SimulationInput

ORBIT_RADIUS = 3.0
SMALL_EARTH_RADIUS = 0.38
LINE_RADIUS = 1.012  # Draw lines slightly above the surface

DAY_COLOR = "#8ec9f0"
NIGHT_COLOR = "#1c2a4a"
SUN_COLOR = "#f2a600"
DAY_ARC_COLOR = "#f47230"
NIGHT_ARC_COLOR = "#b9a7ff"
AXIS_COLOR = "#dc3c3d"
COAST_COLOR = "#4f6b5c"

# Trace order in the figure; the animation updates traces by index
TRACES = (
    "globe", "terminator", "coast", "equator", "axis", "sun_arrow", "day_arc",
    "night_arc", "place", "orbit", "sun", "season_earths", "season_axes",
    "season_labels", "small_earth", "small_axis",
)
INDEX = {name: i for i, name in enumerate(TRACES)}

_GLOBE_GRID = scene.sphere()
_SMALL_GRID = scene.sphere(19, 37)
_SEASONS = (("春分", 0), ("夏至", 90), ("秋分", 180), ("冬至", 270))


@lru_cache(maxsize=1)
def coastline() -> np.ndarray:
    """Coastline in the earth frame; NaN rows separate independent lines."""
    with files(__package__).joinpath("data/coastline.npz").open("rb") as stream:
        data = np.load(stream)
        return scene.earth_points(data["lat"], data["lon"]) * LINE_RADIUS


def _xyz(points: np.ndarray) -> dict:
    points = np.asarray(points, dtype=np.float32)
    return {axis: points[..., i] for i, axis in enumerate("xyz")}


def earth_position(longitude: float) -> np.ndarray:
    """Earth in the orbit scene, with the sun at the origin."""
    return -ORBIT_RADIUS * scene.sun_direction(longitude)


def _axis_line(tilt_deg: float, length: float, center=(0, 0, 0)) -> np.ndarray:
    axis = scene.axis_direction(tilt_deg) * length
    return np.array([np.asarray(center) - axis, np.asarray(center) + axis])


def moving_parts(
    state: SimulationInput, longitude: float, hour_angle: float = 0.0
) -> dict[str, dict]:
    """Traces that depend on time, keyed by trace name.

    The static figure and the animation both use this, so they always agree.
    """
    tilt = state.tilt_deg
    rotation = scene.rotation_for_hour_angle(state.lon_deg, tilt, longitude, hour_angle)
    place = scene.earth_points(state.lat_deg, state.lon_deg) * (LINE_RADIUS + 0.01)
    day, night = scene.latitude_arcs(state.lat_deg, tilt, longitude)
    sun = scene.sun_direction(longitude)
    center = earth_position(longitude)
    return {
        "globe": {"surfacecolor": scene.daylight_mask(_GLOBE_GRID, longitude)},
        "terminator": _xyz(scene.terminator(longitude) * LINE_RADIUS),
        "coast": _xyz(scene.to_space(coastline(), tilt, rotation)),
        "sun_arrow": _xyz(np.array([sun * 1.05, sun * 1.55])),
        "day_arc": _xyz(day * LINE_RADIUS),
        "night_arc": _xyz(night * LINE_RADIUS),
        "place": _xyz(scene.to_space(place, tilt, rotation)),
        "small_earth": {
            **_xyz(_SMALL_GRID * SMALL_EARTH_RADIUS + center),
            "surfacecolor": scene.daylight_mask(_SMALL_GRID, longitude),
        },
        "small_axis": _xyz(_axis_line(tilt, SMALL_EARTH_RADIUS * 2, center)),
    }


def _surface(**kwargs) -> go.Surface:
    return go.Surface(
        cmin=0, cmax=1, colorscale=[[0, NIGHT_COLOR], [1, DAY_COLOR]], showscale=False,
        lighting=dict(ambient=0.85, diffuse=0.25, specular=0.0), hoverinfo="skip",
        contours={a: dict(highlight=False) for a in "xyz"}, **kwargs,
    )


def _line(
    color: str, width: float, name: str = "", target: str = "scene", mode: str = "lines", **kwargs
) -> go.Scatter3d:
    return go.Scatter3d(
        mode=mode, line=dict(color=color, width=width), name=name, showlegend=bool(name),
        hoverinfo="skip", scene=target, **kwargs,
    )


def build_3d(state: SimulationInput) -> go.Figure:
    tilt = state.tilt_deg
    parts = moving_parts(state, solar_longitude(state.day_index))
    angles = np.linspace(0, 2 * np.pi, 181)
    equator = scene.to_space(scene.earth_points(0, np.degrees(angles)), tilt, 0.0)

    season_centers = np.array([earth_position(radians(a)) for _, a in _SEASONS])
    season_axes = np.vstack(
        [[*_axis_line(tilt, SMALL_EARTH_RADIUS * 1.6, c), [np.nan] * 3] for c in season_centers]
    )
    orbit = ORBIT_RADIUS * np.stack([np.cos(angles), np.sin(angles), 0 * angles], axis=-1)

    traces = {
        "globe": _surface(**_xyz(_GLOBE_GRID), **parts["globe"], scene="scene"),
        "terminator": _line("#ffffff", 4, **parts["terminator"]),
        "coast": _line(COAST_COLOR, 2, **parts["coast"]),
        "equator": _line("#8c8c8c", 2, "赤道", **_xyz(equator * LINE_RADIUS)),
        "axis": _line(
            AXIS_COLOR, 6, "地軸", mode="lines+text", text=["", "北"],
            textposition="top center", **_xyz(_axis_line(tilt, 1.35)),
        ),
        "sun_arrow": _line(
            SUN_COLOR, 6, "太陽の方向", mode="lines+markers+text", text=["", "太陽へ"],
            textposition="top center", marker=dict(size=[0, 7], color=SUN_COLOR),
            **parts["sun_arrow"],
        ),
        "day_arc": _line(DAY_ARC_COLOR, 10, "緯線の昼の部分", **parts["day_arc"]),
        "night_arc": _line(NIGHT_ARC_COLOR, 5, "緯線の夜の部分", **parts["night_arc"]),
        "place": go.Scatter3d(
            mode="markers", name="指定地点", scene="scene", hoverinfo="skip",
            marker=dict(size=7, color="#ec4647", line=dict(color="#ffffff", width=2)),
            **parts["place"],
        ),
        "orbit": _line("#b0b0b0", 3, target="scene2", **_xyz(orbit)),
        "sun": go.Scatter3d(
            x=[0], y=[0], z=[0], mode="markers+text", text=["太陽"], textposition="top center",
            marker=dict(size=24, color=SUN_COLOR), showlegend=False, hoverinfo="skip",
            scene="scene2",
        ),
        "season_earths": go.Scatter3d(
            mode="markers", marker=dict(size=9, color="#9aa7b5"), showlegend=False,
            hoverinfo="skip", scene="scene2", **_xyz(season_centers),
        ),
        "season_axes": _line("#e59a9b", 3, target="scene2", **_xyz(season_axes)),
        # Below the orbit, so that the current earth does not hide the names
        "season_labels": go.Scatter3d(
            mode="text", text=[name for name, _ in _SEASONS], showlegend=False,
            hoverinfo="skip", scene="scene2", **_xyz(season_centers - [0, 0, 1.2]),
        ),
        "small_earth": _surface(**parts["small_earth"], scene="scene2"),
        "small_axis": _line(AXIS_COLOR, 6, target="scene2", **parts["small_axis"]),
    }
    fig = go.Figure([traces[name] for name in TRACES])

    hidden = dict(visible=False)
    # The cameras look along -x, so the sun is to the side at the solstices
    fig.update_layout(
        font=dict(family=FONT, color=TEXT_COLOR, size=13),
        paper_bgcolor="#ffffff",
        margin=dict(l=0, r=0, t=30, b=0),
        legend=dict(
            orientation="h", x=0, y=0, yanchor="top", itemclick=False, itemdoubleclick=False
        ),
        scene=dict(
            domain=dict(x=[0, 0.5], y=[0, 1]), aspectmode="cube",
            camera=dict(eye=dict(x=1.35, y=0, z=0.4)),
            **{f"{a}axis": dict(range=[-1.6, 1.6], **hidden) for a in "xyz"},
        ),
        scene2=dict(
            domain=dict(x=[0.5, 1], y=[0, 1]), aspectmode="manual",
            aspectratio=dict(x=1, y=1, z=0.4),
            camera=dict(eye=dict(x=1.0, y=0, z=0.65)),
            xaxis=dict(range=[-4, 4], **hidden), yaxis=dict(range=[-4, 4], **hidden),
            zaxis=dict(range=[-1.6, 1.6], **hidden),
        ),
        annotations=[
            dict(text=text, x=x, y=1, xref="paper", yref="paper", xanchor="center",
                 yanchor="bottom", showarrow=False, font=dict(size=15))
            for text, x in (("地球の昼夜", 0.25), ("太陽と公転軌道", 0.75))
        ],
    )
    return fig
