from math import pi

import numpy as np
import pytest

from day_and_night import scene
from day_and_night.astronomy import day_length, declination, solar_longitude

CASES = [
    (lat, tilt, solar_longitude(day))
    for lat in (-70, -35.68, 0, 35.68, 80)
    for tilt in (0, 23.44, 60, 90)
    for day in (10, 78, 171, 300)
]


def arc_length(points):
    return np.linalg.norm(np.diff(points, axis=0), axis=1).sum() if len(points) else 0.0


@pytest.mark.parametrize("lat, tilt, longitude", CASES)
def test_latitude_arcs_match_day_length(lat, tilt, longitude):
    day, night = scene.latitude_arcs(lat, tilt, longitude)
    fraction = arc_length(day) / (arc_length(day) + arc_length(night))
    assert fraction == pytest.approx(day_length(lat, tilt, longitude).hours / 24, abs=1e-3)
    # Each arc must really lie on the sunlit / dark side
    sun = scene.sun_direction(longitude)
    assert (day @ sun >= -1e-9).all()
    assert (night @ sun <= 1e-9).all()


def test_terminator_is_perpendicular_to_the_sun():
    for day in range(0, 365, 30):
        longitude = solar_longitude(day)
        points = scene.terminator(longitude)
        assert np.allclose(points @ scene.sun_direction(longitude), 0)
        assert np.allclose(np.linalg.norm(points, axis=1), 1)


@pytest.mark.parametrize("tilt", [0, 23.44, 90])
def test_axis_matches_pole_and_declination(tilt):
    axis = scene.axis_direction(tilt)
    assert np.allclose(scene.to_space(scene.earth_points(90, 0), tilt, 1.2)[0], axis)
    for day in (0, 100, 200):
        longitude = solar_longitude(day)
        assert axis @ scene.sun_direction(longitude) == pytest.approx(
            np.sin(declination(tilt, longitude))
        )


def test_hour_angle():
    tilt, longitude = 23.44, solar_longitude(200)

    def altitude(hour_angle):
        rotation = scene.rotation_for_hour_angle(139.77, tilt, longitude, hour_angle)
        point = scene.to_space(scene.earth_points(35.68, 139.77), tilt, rotation)[0]
        return point @ scene.sun_direction(longitude)

    assert altitude(0) == max(altitude(h) for h in np.linspace(-pi, pi, 73))
    sunset = day_length(35.68, tilt, longitude).sunset_hour_angle
    assert altitude(sunset) == pytest.approx(0, abs=1e-9)
    assert altitude(-sunset) == pytest.approx(0, abs=1e-9)


def test_rotation_is_eastward():
    # Seen from the north pole the earth spins counterclockwise
    before = scene.to_space(scene.earth_points(0, 0), 0, 0.0)[0]
    after = scene.to_space(scene.earth_points(0, 0), 0, 0.1)[0]
    assert np.cross(before, after)[2] > 0


def test_daylight_mask():
    grid = scene.sphere()
    mask = scene.daylight_mask(grid, 0.0)
    assert mask.dtype == np.uint8
    assert mask[30, 0] == 1 and mask[30, 60] == 0  # +x is sunlit, -x is dark
