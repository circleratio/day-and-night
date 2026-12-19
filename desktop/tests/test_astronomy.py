from math import degrees, pi, radians

import pytest

from day_and_night.astronomy import DayKind, day_length, declination, solar_longitude
from day_and_night.calendar365 import SEASON_DATES, to_day_index

EQUINOX, SUMMER, AUTUMN, WINTER = 0.0, pi / 2, pi, 3 * pi / 2
TOKYO = 35.68


def hm(hours, minutes):
    return hours * 60 + minutes


@pytest.mark.parametrize(
    "tilt, summer, winter",
    [
        (0, hm(12, 0), hm(12, 0)),
        (10, hm(12, 58), hm(11, 2)),
        (23.44, hm(14, 25), hm(9, 35)),
        (45, hm(18, 7), hm(5, 53)),
        (60, hm(24, 0), hm(0, 0)),
    ],
)
def test_acceptance_table(tilt, summer, winter):
    for longitude, expected in (
        (EQUINOX, 720), (AUTUMN, 720), (SUMMER, summer), (WINTER, winter),
    ):
        assert abs(day_length(TOKYO, tilt, longitude).day_minutes - expected) <= 1


def test_solar_longitude_at_season_dates():
    expected = {"春分": 0.0, "夏至": 90.29, "秋分": 179.72, "冬至": 269.93}
    for name, date in SEASON_DATES.items():
        value = degrees(solar_longitude(to_day_index(*date)))
        assert value == pytest.approx(expected[name], abs=0.01)


def test_solar_longitude_increases_through_the_year():
    start = to_day_index(3, 20)
    values = [solar_longitude((start + i) % 365) for i in range(365)]
    assert all(a < b for a, b in zip(values, values[1:]))
    assert values[-1] < 2 * pi


LONGITUDES = [solar_longitude(i) for i in range(0, 365, 13)]


@pytest.mark.parametrize("tilt", [0, 23.44, 60, 90])
def test_equator_is_always_12_hours(tilt):
    for longitude in [*LONGITUDES, EQUINOX]:
        assert day_length(0, tilt, longitude).day_minutes == 720


@pytest.mark.parametrize("lat", [-90, -60, 0, 35.68, 90])
def test_no_tilt_is_always_12_hours(lat):
    for longitude in LONGITUDES:
        result = day_length(lat, 0, longitude)
        assert (result.day_minutes, result.kind) == (720, DayKind.NORMAL)


@pytest.mark.parametrize("tilt", [0, 10, 23.44, 60, 90])
@pytest.mark.parametrize("lat", [0, 10, 35.68, 66.56, 80, 90])
def test_hemispheres_are_complementary(lat, tilt):
    for longitude in LONGITUDES:
        total = day_length(lat, tilt, longitude).hours + day_length(-lat, tilt, longitude).hours
        assert total == pytest.approx(24)


def test_polar_threshold():
    threshold = 90 - TOKYO
    before = day_length(TOKYO, threshold - 0.01, SUMMER)
    assert before.kind is DayKind.NORMAL and before.hours > 23.5
    assert day_length(TOKYO, threshold + 0.01, SUMMER).kind is DayKind.POLAR_DAY
    assert day_length(TOKYO, threshold - 0.01, WINTER).kind is DayKind.NORMAL
    assert day_length(TOKYO, threshold + 0.01, WINTER).kind is DayKind.POLAR_NIGHT


def test_poles():
    assert day_length(90, 23.44, SUMMER).kind is DayKind.POLAR_DAY
    assert day_length(-90, 23.44, SUMMER).kind is DayKind.POLAR_NIGHT
    assert day_length(90, 23.44, EQUINOX).hours == 12


def test_tilt_90():
    assert degrees(declination(90, SUMMER)) == pytest.approx(90)
    assert day_length(1, 90, SUMMER).kind is DayKind.POLAR_DAY
    assert day_length(0, 90, SUMMER).hours == 12  # Sun on the horizon all day


@pytest.mark.parametrize("lat, tilt", [(90.1, 0), (-90.1, 0), (0, -1), (0, 91)])
def test_out_of_range(lat, tilt):
    with pytest.raises(ValueError):
        day_length(lat, tilt, radians(10))


def test_day_and_night_add_up():
    for longitude in LONGITUDES:
        result = day_length(TOKYO, 33.3, longitude)
        assert result.day_minutes + result.night_minutes == 1440
