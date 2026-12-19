from base64 import b64decode

import numpy as np
import pytest

from day_and_night.animation import orbit_frames, rotation_frames
from day_and_night.astronomy import day_length, solar_longitude
from day_and_night.calendar365 import to_day_index
from day_and_night.charts import COMPARE_STYLES, annual_chart, polar_threshold, tilt_chart
from day_and_night.figure3d import INDEX, TRACES, build_3d, coastline
from day_and_night.formatting import format_day
from day_and_night.state import SimulationInput


def make(tilt=45.0, lat=35.68, date=(6, 21)):
    return SimulationInput(tilt, lat, 139.77, to_day_index(*date))


def test_annual_chart():
    state = make()
    fig = annual_chart(state, list(COMPARE_STYLES))
    curves = [t for t in fig.data if t.mode == "lines"]
    assert len(curves) == len(COMPARE_STYLES) + 2
    assert all(len(t.x) == 365 for t in curves)
    expected = day_length(35.68, 45, solar_longitude(state.day_index)).hours
    assert curves[-1].y[state.day_index] == expected
    assert fig.data[-1].y[0] == expected


def test_tilt_chart():
    curve, real, chosen = tilt_chart(make()).data
    assert (real.x[0], chosen.x[0]) == (23.44, 45)
    first_polar = next(x for x, y in zip(curve.x, curve.y) if y > 23.999)
    assert first_polar == pytest.approx(54.32, abs=0.02)


def test_polar_threshold_missing():
    assert polar_threshold(35.68, 0.0) is None
    assert polar_threshold(0, 1.0) is None


@pytest.mark.parametrize("tilt", [0, 23.44, 60, 90])
@pytest.mark.parametrize("lat", [-90, 0, 35.68, 90])
@pytest.mark.parametrize("date", [(3, 20), (6, 21), (12, 21)])
def test_every_view_builds(tilt, lat, date):
    state = make(tilt, lat, date)
    assert len(build_3d(state).data) == len(TRACES)
    annual_chart(state)
    tilt_chart(state)


def test_polar_day_has_no_night_arc():
    fig = build_3d(make(60))
    assert len(fig.data[INDEX["night_arc"]].x) == 0
    assert len(fig.data[INDEX["day_arc"]].x) > 0


def test_coastline():
    radius = np.linalg.norm(coastline(), axis=1)
    assert len(radius) <= 1500
    assert np.allclose(radius[~np.isnan(radius)], 1.012)


def test_rotation_frames():
    frames = rotation_frames(make())
    assert len(frames) == 72
    assert "12:00" in frames[0]["label"] and frames[0]["label"].endswith("昼")
    assert "00:00" in frames[36]["label"] and frames[36]["label"].endswith("夜")


def test_orbit_frames_match_day_length():
    state = make()
    frames = orbit_frames(state)
    assert len(frames) == 73
    for i, frame in enumerate(frames):
        longitude = solar_longitude((state.day_index + 5 * i) % 365)
        assert format_day(day_length(35.68, 45, longitude)) in frame["label"]


def test_first_frame_matches_the_static_figure():
    state = make()
    fig = build_3d(state)
    for frame in (orbit_frames(state)[0], rotation_frames(state)[0]):
        for key, values in frame["data"].items():
            for trace, value in zip(frame["traces"], values, strict=True):
                if value is None:
                    continue
                array = np.frombuffer(b64decode(value["bdata"]), value["dtype"])
                static = np.asarray(fig.data[trace][key], value["dtype"]).ravel()
                assert np.array_equal(array, static, equal_nan=True)
