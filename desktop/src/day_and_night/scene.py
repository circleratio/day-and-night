"""3D geometry shared by every view.

Space frame: the xy plane is the orbital plane and +z is its north normal.
Earth frame: +z is the north pole and +x is the prime meridian on the equator.
"""

from math import atan2, cos, pi, radians, sin

import numpy as np

from .astronomy import day_length

ARC_POINTS = 91


def sun_direction(longitude: float) -> np.ndarray:
    """Unit vector from the earth to the sun."""
    return np.array([cos(longitude), sin(longitude), 0.0])


def axis_direction(tilt_deg: float) -> np.ndarray:
    """Unit vector to the north pole; fixed in space all year round."""
    tilt = radians(tilt_deg)
    return np.array([0.0, sin(tilt), cos(tilt)])


def earth_points(lat_deg, lon_deg) -> np.ndarray:
    """Unit vectors in the earth frame, shape (n, 3)."""
    lat = np.radians(np.atleast_1d(lat_deg))
    lon = np.radians(np.atleast_1d(lon_deg))
    lat, lon = np.broadcast_arrays(lat, lon)
    return np.stack(
        [np.cos(lat) * np.cos(lon), np.cos(lat) * np.sin(lon), np.sin(lat)], axis=-1
    )


def to_space(points: np.ndarray, tilt_deg: float, rotation: float) -> np.ndarray:
    """Spin earth-frame points eastward by rotation, then tilt the axis."""
    c, s = cos(rotation), sin(rotation)
    ct, st = cos(radians(tilt_deg)), sin(radians(tilt_deg))
    spin = np.array([[c, -s, 0.0], [s, c, 0.0], [0.0, 0.0, 1.0]])
    tilt = np.array([[1.0, 0.0, 0.0], [0.0, ct, st], [0.0, -st, ct]])
    return points @ (tilt @ spin).T


def _solar_azimuth(tilt_deg: float, longitude: float) -> float:
    """Angle of the sun around the earth's axis, measured from +x eastward."""
    return atan2(sin(longitude) * cos(radians(tilt_deg)), cos(longitude))


def rotation_for_hour_angle(
    lon_deg: float, tilt_deg: float, longitude: float, hour_angle: float
) -> float:
    """Spin that puts a meridian at the hour angle (0 = noon, positive = afternoon)."""
    return _solar_azimuth(tilt_deg, longitude) + hour_angle - radians(lon_deg)


def terminator(longitude: float, points: int = 121) -> np.ndarray:
    """Great circle separating day and night."""
    t = np.linspace(0, 2 * pi, points)
    across = np.array([-sin(longitude), cos(longitude), 0.0])
    up = np.array([0.0, 0.0, 1.0])
    return np.outer(np.cos(t), across) + np.outer(np.sin(t), up)


def latitude_arcs(
    lat_deg: float, tilt_deg: float, longitude: float
) -> tuple[np.ndarray, np.ndarray]:
    """Day and night parts of a parallel; a part is empty if it does not exist."""
    sunset = day_length(lat_deg, tilt_deg, longitude).sunset_hour_angle

    def arc(start: float, end: float) -> np.ndarray:
        if end - start <= 0:
            return np.empty((0, 3))
        hour_angles = np.linspace(start, end, ARC_POINTS)
        points = earth_points(lat_deg, np.degrees(hour_angles))
        rotation = rotation_for_hour_angle(0.0, tilt_deg, longitude, 0.0)
        return to_space(points, tilt_deg, rotation)

    return arc(-sunset, sunset), arc(sunset, 2 * pi - sunset)


def sphere(lat_steps: int = 61, lon_steps: int = 121) -> np.ndarray:
    """Unit sphere grid in the space frame, shape (lat_steps, lon_steps, 3)."""
    theta, phi = np.meshgrid(
        np.linspace(0, pi, lat_steps), np.linspace(0, 2 * pi, lon_steps), indexing="ij"
    )
    return np.stack(
        [np.sin(theta) * np.cos(phi), np.sin(theta) * np.sin(phi), np.cos(theta)],
        axis=-1,
    )


def daylight_mask(grid: np.ndarray, longitude: float) -> np.ndarray:
    """1 where the grid point is sunlit, otherwise 0."""
    return (grid @ sun_direction(longitude) > 0).astype(np.uint8)
