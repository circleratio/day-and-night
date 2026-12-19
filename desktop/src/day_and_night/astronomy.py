"""Solar position and day length. All internal angles are in radians."""

from dataclasses import dataclass
from enum import Enum
from functools import lru_cache
from math import acos, asin, atan2, cos, floor, pi, radians, sin, sqrt

from .calendar365 import DAYS_PER_YEAR, days_since_equinox

REAL_TILT_DEG = 23.44
MINUTES_PER_DAY = 24 * 60

_ECCENTRICITY = 0.0167
_PERIHELION = radians(283.0)  # Solar longitude at perihelion
_TOLERANCE = 1e-12


class DayKind(Enum):
    NORMAL = "normal"
    POLAR_DAY = "polar_day"
    POLAR_NIGHT = "polar_night"


@dataclass(frozen=True)
class DayLength:
    hours: float
    kind: DayKind

    @property
    def day_minutes(self) -> int:
        """Day length rounded half up to whole minutes."""
        return floor(self.hours * 60 + 0.5)

    @property
    def night_minutes(self) -> int:
        """Derived from the rounded day so that both always add up to 24 hours."""
        return MINUTES_PER_DAY - self.day_minutes

    @property
    def sunset_hour_angle(self) -> float:
        return self.hours * pi / 24


def _mean_anomaly_at_equinox() -> float:
    true_anomaly = -_PERIHELION
    e = _ECCENTRICITY
    eccentric = 2 * atan2(
        sqrt(1 - e) * sin(true_anomaly / 2), sqrt(1 + e) * cos(true_anomaly / 2)
    )
    return eccentric - e * sin(eccentric)


_M0 = _mean_anomaly_at_equinox()


@lru_cache(maxsize=DAYS_PER_YEAR)
def solar_longitude(day_index: int) -> float:
    """Ecliptic longitude of the sun in [0, 2*pi); 0 at the March equinox."""
    if not 0 <= day_index < DAYS_PER_YEAR:
        raise ValueError(f"invalid day index: {day_index}")
    days = days_since_equinox(day_index)
    if days == 0:
        return 0.0  # Avoid a rounding error wrapping around to 2*pi
    e = _ECCENTRICITY
    mean = _M0 + 2 * pi * days / DAYS_PER_YEAR
    # Fixed-point iteration converges quickly because e is small
    eccentric = mean
    for _ in range(20):
        eccentric = mean + e * sin(eccentric)
    true_anomaly = 2 * atan2(
        sqrt(1 + e) * sin(eccentric / 2), sqrt(1 - e) * cos(eccentric / 2)
    )
    return (true_anomaly + _PERIHELION) % (2 * pi)


def declination(tilt_deg: float, longitude: float) -> float:
    """Declination of the sun."""
    if not 0 <= tilt_deg <= 90:
        raise ValueError(f"tilt out of range: {tilt_deg}")
    return asin(sin(radians(tilt_deg)) * sin(longitude))


def day_length(lat_deg: float, tilt_deg: float, longitude: float) -> DayLength:
    """Time the center of the sun spends above the horizon in one day."""
    if not -90 <= lat_deg <= 90:
        raise ValueError(f"latitude out of range: {lat_deg}")
    lat = radians(lat_deg)
    dec = declination(tilt_deg, longitude)
    # sin(solar altitude) = a + b * cos(hour angle)
    a = sin(lat) * sin(dec)
    b = cos(lat) * cos(dec)
    if abs(a) <= _TOLERANCE and b <= _TOLERANCE:
        # The sun stays on the horizon all day
        return DayLength(12.0, DayKind.NORMAL)
    if a >= b:
        return DayLength(24.0, DayKind.POLAR_DAY)
    if a <= -b:
        return DayLength(0.0, DayKind.POLAR_NIGHT)
    return DayLength(24 * acos(-a / b) / pi, DayKind.NORMAL)
