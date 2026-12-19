// Calendar, solar position, day length and input validation.
// Mirrors the desktop version (desktop/src/day_and_night); angles are in radians.

export const DAYS_IN_MONTH = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
export const DAYS_PER_YEAR = 365;
export const REAL_TILT_DEG = 23.44;
export const MINUTES_PER_DAY = 24 * 60;

// Dates closest to each solar longitude in this model (see doc/spec.md)
export const SEASON_DATES = {
  春分: [3, 20],
  夏至: [6, 21],
  秋分: [9, 22],
  冬至: [12, 21],
};

const { PI, acos, asin, atan2, cos, floor, sin, sqrt } = Math;
export const radians = (degrees) => (degrees * PI) / 180;
export const modulo = (value, size) => ((value % size) + size) % size;

/** Convert a date to a day index (Jan 1 = 0, Dec 31 = 364). */
export function toDayIndex(month, day) {
  if (!(day >= 1 && day <= DAYS_IN_MONTH[month - 1])) {
    throw new RangeError(`invalid date: ${month}/${day}`);
  }
  return DAYS_IN_MONTH.slice(0, month - 1).reduce((a, b) => a + b, 0) + day - 1;
}

/** Convert a day index back to [month, day]. */
export function fromDayIndex(index) {
  if (!(index >= 0 && index < DAYS_PER_YEAR)) throw new RangeError(`invalid day index: ${index}`);
  let month = 0;
  let rest = index;
  while (rest >= DAYS_IN_MONTH[month]) rest -= DAYS_IN_MONTH[month++];
  return [month + 1, rest + 1];
}

const ECCENTRICITY = 0.0167;
const PERIHELION = radians(283); // Solar longitude at perihelion
const EQUINOX_INDEX = toDayIndex(3, 20);
const TOLERANCE = 1e-12;

const MEAN_ANOMALY_AT_EQUINOX = (() => {
  const e = ECCENTRICITY;
  const eccentric = 2 * atan2(
    sqrt(1 - e) * sin(-PERIHELION / 2), sqrt(1 + e) * cos(-PERIHELION / 2),
  );
  return eccentric - e * sin(eccentric);
})();

/** Ecliptic longitude of the sun in [0, 2*PI); the day may be fractional. */
export function solarLongitude(day) {
  const days = modulo(day - EQUINOX_INDEX, DAYS_PER_YEAR);
  if (days === 0) return 0; // Avoid a rounding error wrapping around to 2*PI
  const e = ECCENTRICITY;
  const mean = MEAN_ANOMALY_AT_EQUINOX + (2 * PI * days) / DAYS_PER_YEAR;
  // Fixed-point iteration converges quickly because e is small
  let eccentric = mean;
  for (let i = 0; i < 20; i++) eccentric = mean + e * sin(eccentric);
  const trueAnomaly = 2 * atan2(
    sqrt(1 + e) * sin(eccentric / 2), sqrt(1 - e) * cos(eccentric / 2),
  );
  return modulo(trueAnomaly + PERIHELION, 2 * PI);
}

function dayLengthOf(hours, kind = "normal") {
  // Night is derived from the rounded day so that both always add up to 24 hours
  const dayMinutes = floor(hours * 60 + 0.5);
  return {
    hours, kind, dayMinutes,
    nightMinutes: MINUTES_PER_DAY - dayMinutes,
    sunsetHourAngle: (hours * PI) / 24,
  };
}

/** Time the center of the sun spends above the horizon in one day. */
export function dayLength(latDeg, tiltDeg, longitude) {
  if (!(latDeg >= -90 && latDeg <= 90)) throw new RangeError(`latitude out of range: ${latDeg}`);
  if (!(tiltDeg >= 0 && tiltDeg <= 90)) throw new RangeError(`tilt out of range: ${tiltDeg}`);
  const lat = radians(latDeg);
  const declination = asin(sin(radians(tiltDeg)) * sin(longitude));
  // sin(solar altitude) = a + b * cos(hour angle)
  const a = sin(lat) * sin(declination);
  const b = cos(lat) * cos(declination);
  // The sun stays on the horizon all day
  if (Math.abs(a) <= TOLERANCE && b <= TOLERANCE) return dayLengthOf(12);
  if (a >= b) return dayLengthOf(24, "polar_day");
  if (a <= -b) return dayLengthOf(0, "polar_night");
  return dayLengthOf((24 * acos(-a / b)) / PI);
}

/** Tilt in degrees at which polar day/night begins, or null. */
export function polarThreshold(latDeg, longitude) {
  const season = Math.abs(sin(longitude));
  const limit = cos(radians(latDeg));
  return limit > 0 && limit <= season ? (asin(limit / season) * 180) / PI : null;
}

/** Parse a number within [low, high]; return null if it is not valid. */
export function parseNumber(text, low, high) {
  // Full-width digits are common with Japanese keyboards
  const normalized = String(text).normalize("NFKC").trim();
  if (!/^[+-]?(\d+\.?\d*|\.\d+)$/.test(normalized)) return null;
  const value = Number(normalized);
  return value >= low && value <= high ? value : null;
}
