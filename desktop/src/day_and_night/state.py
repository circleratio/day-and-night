"""Validated simulation input."""

from dataclasses import asdict, dataclass
from math import isfinite

from .calendar365 import to_day_index


@dataclass(frozen=True)
class SimulationInput:
    tilt_deg: float
    lat_deg: float
    lon_deg: float
    day_index: int

    def to_dict(self) -> dict:
        return asdict(self)


def _number(value, low: float, high: float) -> float | None:
    """Parse a number within [low, high]; return None if it is not valid."""
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return number if isfinite(number) and low <= number <= high else None


def validate(tilt, lat, lon, month, day) -> tuple[SimulationInput | None, dict[str, str]]:
    """Return the input and no errors, or None and messages keyed by field."""
    errors = {}
    values = {}
    for key, raw, low, high in (
        ("tilt", tilt, 0, 90),
        ("lat", lat, -90, 90),
        ("lon", lon, -180, 180),
    ):
        values[key] = _number(raw, low, high)
        if values[key] is None:
            errors[key] = f"{low}～{high}の数値を入力してください"
    try:
        day_index = to_day_index(int(month), int(day))
    except (TypeError, ValueError):
        errors["date"] = "1月1日～12月31日の日付を選んでください（2月29日は扱いません）"
    if errors:
        return None, errors
    # The tilt is handled in steps of 0.01 degrees
    tilt_deg = round(values["tilt"], 2)
    return SimulationInput(tilt_deg, values["lat"], values["lon"], day_index), {}
