// 3D geometry and projection. Vectors are [x, y, z] arrays.
//
// Space frame: the xy plane is the orbital plane and +z is its north normal.
// Earth frame: +z is the north pole and +x is the prime meridian on the equator.
import { dayLength, radians } from "./model.js";

const { PI, atan2, cos, sin } = Math;
const ARC_STEPS = 90;

export const scale = (v, k) => [v[0] * k, v[1] * k, v[2] * k];
export const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
export const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];

/** Unit vector from the earth to the sun. */
export const sunDirection = (longitude) => [cos(longitude), sin(longitude), 0];

/** Unit vector to the north pole; fixed in space all year round. */
export function axisDirection(tiltDeg) {
  const tilt = radians(tiltDeg);
  return [0, sin(tilt), cos(tilt)];
}

/** Unit vector in the earth frame. */
export function earthPoint(latDeg, lonDeg) {
  const lat = radians(latDeg);
  const lon = radians(lonDeg);
  return [cos(lat) * cos(lon), cos(lat) * sin(lon), sin(lat)];
}

/** Returns a function that spins earth-frame points eastward, then tilts the axis. */
export function earthToSpace(tiltDeg, rotation) {
  const c = cos(rotation);
  const s = sin(rotation);
  const ct = cos(radians(tiltDeg));
  const st = sin(radians(tiltDeg));
  return ([x, y, z]) => {
    const spun = s * x + c * y;
    return [c * x - s * y, ct * spun + st * z, ct * z - st * spun];
  };
}

/** Spin that puts a meridian at the hour angle (0 = noon, positive = afternoon). */
export function rotationForHourAngle(lonDeg, tiltDeg, longitude, hourAngle) {
  const solarAzimuth = atan2(sin(longitude) * cos(radians(tiltDeg)), cos(longitude));
  return solarAzimuth + hourAngle - radians(lonDeg);
}

/** Day and night parts of a parallel; a part is empty if it does not exist. */
export function latitudeArcs(latDeg, tiltDeg, longitude) {
  const sunset = dayLength(latDeg, tiltDeg, longitude).sunsetHourAngle;
  const toSpace = earthToSpace(tiltDeg, rotationForHourAngle(0, tiltDeg, longitude, 0));
  const arc = (start, end) => {
    if (end <= start) return [];
    return Array.from({ length: ARC_STEPS + 1 }, (_, i) => {
      const hourAngle = start + ((end - start) * i) / ARC_STEPS;
      return toSpace(earthPoint(latDeg, (hourAngle * 180) / PI));
    });
  };
  return { day: arc(-sunset, sunset), night: arc(sunset, 2 * PI - sunset) };
}

/**
 * Parallel projection seen from a direction given by yaw (around +z, 0 = from
 * +x) and pitch (above the orbital plane). Returns a function that maps a point
 * to [right, up, depth]; depth is positive on the viewer's side.
 */
export function projection({ yaw, pitch }) {
  const cy = cos(yaw);
  const sy = sin(yaw);
  const cp = cos(pitch);
  const sp = sin(pitch);
  return ([x, y, z]) => {
    const toward = cy * x + sy * y;
    return [cy * y - sy * x, cp * z - sp * toward, cp * toward + sp * z];
  };
}
