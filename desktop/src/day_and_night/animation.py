"""Precomputed animation frames, played in the browser by assets/player.js."""

from base64 import b64encode
from math import pi

import numpy as np

from .astronomy import day_length, solar_longitude
from .calendar365 import DAYS_PER_YEAR
from .charts import format_date
from .figure3d import INDEX, moving_parts
from .formatting import format_day, format_duration
from .state import SimulationInput

ROTATION_STEP_MINUTES = 20
ORBIT_STEP_DAYS = 5
_ROTATING = ("coast", "place")


def _encode(array: np.ndarray) -> dict:
    """Plotly's compact typed-array format."""
    dtype = {"float32": "f4", "uint8": "u1"}[array.dtype.name]
    return {
        "dtype": dtype,
        "bdata": b64encode(np.ascontiguousarray(array).tobytes()).decode("ascii"),
        "shape": ", ".join(map(str, array.shape)),
    }


def _frame(parts: dict[str, dict], label: str) -> dict:
    """Trace changes for one Plotly.update call; None means "leave unchanged"."""
    keys = dict.fromkeys(key for attributes in parts.values() for key in attributes)
    return {
        "label": label,
        "traces": [INDEX[name] for name in parts],
        "data": {
            key: [_encode(a[key]) if key in a else None for a in parts.values()] for key in keys
        },
    }


def rotation_frames(state: SimulationInput) -> list[dict]:
    """One day at a fixed date, starting at noon."""
    longitude = solar_longitude(state.day_index)
    sunset = day_length(state.lat_deg, state.tilt_deg, longitude).sunset_hour_angle
    frames = []
    for elapsed in range(0, 24 * 60, ROTATION_STEP_MINUTES):
        hour_angle = 2 * pi * elapsed / (24 * 60)
        parts = moving_parts(state, longitude, hour_angle)
        is_day = min(hour_angle, 2 * pi - hour_angle) < sunset
        hours, minutes = divmod((elapsed + 12 * 60) % (24 * 60), 60)
        label = (
            f"自転: {format_date(state.day_index)}　太陽時 {hours:02d}:{minutes:02d}"
            f"　指定地点は{'昼' if is_day else '夜'}"
        )
        frames.append(_frame({name: parts[name] for name in _ROTATING}, label))
    return frames


def orbit_frames(state: SimulationInput) -> list[dict]:
    """One year from the selected date, keeping the place at local noon."""
    frames = []
    for elapsed in range(0, DAYS_PER_YEAR, ORBIT_STEP_DAYS):
        day_index = (state.day_index + elapsed) % DAYS_PER_YEAR
        longitude = solar_longitude(day_index)
        length = day_length(state.lat_deg, state.tilt_deg, longitude)
        label = (
            f"公転: {format_date(day_index)}　昼 {format_day(length)}"
            f"　夜 {format_duration(length.night_minutes)}"
        )
        frames.append(_frame(moving_parts(state, longitude), label))
    return frames
