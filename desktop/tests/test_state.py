import pytest

from day_and_night.astronomy import DayKind, DayLength
from day_and_night.cities import CITIES, DEFAULT_CITY
from day_and_night.formatting import format_day, format_difference, format_duration
from day_and_night.state import validate

GOOD = dict(tilt="23.44", lat="35.68", lon="139.77", month=6, day=21)


def test_valid_input():
    value, errors = validate(**GOOD)
    assert errors == {}
    assert value.to_dict() == {
        "tilt_deg": 23.44, "lat_deg": 35.68, "lon_deg": 139.77, "day_index": 171,
    }


@pytest.mark.parametrize("field, limit", [("tilt", (0, 90)), ("lat", (-90, 90)), ("lon", (-180, 180))])
def test_limits(field, limit):
    low, high = limit
    for ok in (low, high):
        assert validate(**{**GOOD, field: ok})[0] is not None
    for bad in (low - 0.1, high + 0.1, "", None, "abc", "nan", "inf"):
        value, errors = validate(**{**GOOD, field: bad})
        assert value is None and list(errors) == [field]


@pytest.mark.parametrize("month, day", [(2, 29), (None, 1), (1, None), (4, 31)])
def test_bad_dates(month, day):
    value, errors = validate(**{**GOOD, "month": month, "day": day})
    assert value is None and list(errors) == ["date"]


def test_cities_are_valid():
    assert DEFAULT_CITY in CITIES
    for lat, lon in CITIES.values():
        assert validate(**{**GOOD, "lat": lat, "lon": lon})[0] is not None


def test_formatting():
    assert format_duration(865) == "14時間25分"
    assert format_duration(727) == "12時間07分"
    assert format_difference(222) == "+3時間42分"
    assert format_difference(-222) == "-3時間42分"
    assert format_difference(0) == "±0時間00分"
    assert format_day(DayLength(24.0, DayKind.POLAR_DAY)) == "24時間00分（白夜）"
    assert DayLength(12 + 0.5 / 60, DayKind.NORMAL).day_minutes == 721
