"""Convert the Natural Earth 1:110m coastline (GeoJSON) to the bundled NPZ.

Usage: python tools/build_coastline.py ne_110m_coastline.geojson
"""

import json
import sys
from pathlib import Path

import numpy as np

TARGET_POINTS = 1500
MAX_SEGMENT_DEG = 6.0  # Longer chords would sink below the globe surface
OUTPUT = Path(__file__).parents[1] / "src/day_and_night/data/coastline.npz"


def simplify(line: np.ndarray, tolerance: float) -> np.ndarray:
    """Douglas-Peucker simplification in longitude/latitude space."""
    if len(line) < 3:
        return line
    start, end = line[0], line[-1]
    chord = end - start
    t = np.clip((line - start) @ chord / max(chord @ chord, 1e-12), 0, 1)
    distance = np.linalg.norm(line - (start + t[:, None] * chord), axis=1)
    i = int(distance.argmax())
    if distance[i] <= tolerance:
        return np.stack([start, end])
    return np.vstack([simplify(line[: i + 1], tolerance)[:-1], simplify(line[i:], tolerance)])


def subdivide(line: np.ndarray) -> np.ndarray:
    parts = [line[:1]]
    for a, b in zip(line, line[1:]):
        n = max(1, int(np.ceil(np.abs(b - a).max() / MAX_SEGMENT_DEG)))
        parts.append(a + (b - a) * np.arange(1, n + 1)[:, None] / n)
    return np.vstack(parts)


def build(lines: list[np.ndarray], tolerance: float) -> np.ndarray:
    gap = np.full((1, 2), np.nan)  # NaN separates independent lines
    return np.vstack([p for line in lines for p in (subdivide(simplify(line, tolerance)), gap)])


def main(source: str) -> None:
    features = json.loads(Path(source).read_text(encoding="utf-8"))["features"]
    lines = []
    for geometry in (f["geometry"] for f in features):
        coordinates = geometry["coordinates"]
        for part in [coordinates] if geometry["type"] == "LineString" else coordinates:
            lines.append(np.array(part, dtype=float)[:, :2])
    tolerance = 0.05
    while len(points := build(lines, tolerance)) > TARGET_POINTS:
        tolerance *= 1.1
    np.savez_compressed(OUTPUT, lon=points[:, 0].astype("f4"), lat=points[:, 1].astype("f4"))
    print(f"{len(points)} points, tolerance {tolerance:.2f} deg -> {OUTPUT}")


if __name__ == "__main__":
    main(sys.argv[1])
