"""Export the data shared with the other versions: the coastline served by the web
version and the reference values every version is tested against.

Usage: python tools/export_shared_data.py
"""

import json
from importlib.resources import files
from math import pi
from pathlib import Path

import numpy as np

from day_and_night import scene
from day_and_night.astronomy import day_length, solar_longitude
from day_and_night.calendar365 import DAYS_PER_YEAR, SEASON_DATES, to_day_index
from day_and_night.charts import polar_threshold
from day_and_night.cities import CITIES
from day_and_night.formatting import format_day, format_difference, format_duration

ROOT = Path(__file__).resolve().parents[2]
COASTLINE = ROOT / "web/public/data/coastline.json"
FIXTURES = ROOT / "testdata/fixtures.json"

TILTS = (0, 10, 23.44, 45, 60, 90)
LATITUDES = (-90, -66.56, -33.87, 0, 35.68, 69.65, 90)
DAYS = (0, 78, 79, 171, 264, 354, 364)


def build_coastline() -> list[list[float]]:
    """One flat [lon, lat, lon, lat, ...] list per line."""
    with files("day_and_night").joinpath("data/coastline.npz").open("rb") as stream:
        data = np.load(stream)
        points = np.stack([data["lon"], data["lat"]], axis=1)
    breaks = np.flatnonzero(np.isnan(points[:, 0]))
    lines = [part[~np.isnan(part[:, 0])] for part in np.split(points, breaks)]
    return [[round(float(v), 2) for v in line.ravel()] for line in lines if len(line) > 1]


def _rounded(values) -> list:
    return np.round(np.asarray(values, dtype=float), 9).tolist()


def _day_length_cases() -> list[dict]:
    cases = []
    for tilt in TILTS:
        for lat in LATITUDES:
            for day in DAYS:
                length = day_length(lat, tilt, solar_longitude(day))
                cases.append({
                    "tilt": tilt, "lat": lat, "day": day,
                    "hours": round(length.hours, 9), "kind": length.kind.value,
                    "dayText": format_day(length),
                    "nightText": format_duration(length.night_minutes),
                })
    return cases


def _place_cases() -> list[dict]:
    cases = []
    for tilt, lat, lon, day, hour_angle in (
        (23.44, 35.68, 139.77, 171, 0.0),
        (45, -33.87, 151.21, 354, pi / 3),
        (90, 64.15, -21.94, 78, -pi / 2),
        (0, 0, -180, 0, pi),
    ):
        rotation = scene.rotation_for_hour_angle(lon, tilt, solar_longitude(day), hour_angle)
        point = scene.to_space(scene.earth_points(lat, lon), tilt, rotation)[0]
        cases.append({
            "tilt": tilt, "lat": lat, "lon": lon, "day": day, "hourAngle": hour_angle,
            "point": _rounded(point),
        })
    return cases


def build_fixtures() -> dict:
    solstice = solar_longitude(to_day_index(6, 21))
    return {
        "solarLongitude": _rounded([solar_longitude(i) for i in range(DAYS_PER_YEAR)]),
        "dayLength": _day_length_cases(),
        "place": _place_cases(),
        "difference": [[m, format_difference(m)] for m in (222, -222, 0, 5, -60)],
        "polarThreshold": [
            [lat, None if (t := polar_threshold(lat, solstice)) is None else round(t, 9)]
            for lat in (35.68, 69.65, -54.8, 0)
        ],
        "cities": {name: list(position) for name, position in CITIES.items()},
        "seasons": {name: list(date) for name, date in SEASON_DATES.items()},
    }


def main() -> None:
    for path, data in ((COASTLINE, build_coastline()), (FIXTURES, build_fixtures())):
        path.parent.mkdir(parents=True, exist_ok=True)
        text = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
        path.write_text(text + "\n", encoding="utf-8", newline="\n")
        print(f"{path} ({path.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
