// SVG charts of day length. The returned strings contain only numbers and fixed text.
import { formatDate, formatTilt } from "./format.js";
import {
  DAYS_PER_YEAR, REAL_TILT_DEG, dayLength, polarThreshold, solarLongitude, toDayIndex,
} from "./model.js";

export const SELECTED_COLOR = "#f47230";
export const REAL_COLOR = "#191919";
const CURVE_COLOR = "#257de0";

// Fixed style per comparison tilt: one hue from light to dark, plus a dash pattern
export const COMPARE_STYLES = new Map([
  [0, { color: "#84b9f3", dash: "2 3" }],
  [10, { color: "#519ced", dash: "7 3 2 3" }],
  [45, { color: "#2370cd", dash: "10 4" }],
  [60, { color: "#1757ac", dash: "10 3 2 3" }],
  [90, { color: "#0e3d7e", dash: "" }],
]);
export const REAL_DASH = "6 4";

const HEIGHT = 220;
const MARGIN = { left: 30, right: 12, top: 10, bottom: 26 };

const LONGITUDES = Array.from({ length: DAYS_PER_YEAR }, (_, day) => solarLongitude(day));

const toY = (hours) => MARGIN.top + (1 - hours / 24) * (HEIGHT - MARGIN.top - MARGIN.bottom);
const toX = (fraction, width) => MARGIN.left + fraction * (width - MARGIN.left - MARGIN.right);

const text = (x, y, value, anchor) =>
  `<text x="${x.toFixed(1)}" y="${y.toFixed(1)}" text-anchor="${anchor}">${value}</text>`;

function curve(points, color, dash, width) {
  const list = points.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(" ");
  return `<polyline points="${list}" fill="none" stroke="${color}" stroke-width="${width}"`
    + `${dash ? ` stroke-dasharray="${dash}"` : ""}/>`;
}

const selectedMark = (x, y) =>
  `<circle cx="${x}" cy="${y}" r="6" fill="${SELECTED_COLOR}" stroke="#fff" stroke-width="2"/>`;

function frame(width, ticks, label, body) {
  const grid = [0, 6, 12, 18, 24].map((hours) => {
    const y = toY(hours);
    return `<line x1="${MARGIN.left}" x2="${width - MARGIN.right}" y1="${y}" y2="${y}"`
      + ` stroke="#e6e6e6"/>${text(MARGIN.left - 6, y + 4, hours, "end")}`;
  }).join("");
  const axis = ticks.map(([x, value]) => text(x, HEIGHT - 8, value, "middle")).join("");
  return `<svg width="${width}" height="${HEIGHT}" viewBox="0 0 ${width} ${HEIGHT}" role="img"`
    + ` aria-label="${label}">${grid}${axis}${body}</svg>`;
}

/** Day nearest to a horizontal position in the annual chart. */
export function dayAt(x, width) {
  const fraction = (x - MARGIN.left) / (width - MARGIN.left - MARGIN.right);
  return Math.round(Math.min(1, Math.max(0, fraction)) * (DAYS_PER_YEAR - 1));
}

/** Day length through the year, one curve per tilt; cursor is a day index or null. */
export function annualChart({ lat, tilt, day }, compare, width, cursor = null) {
  const x = (index) => toX(index / (DAYS_PER_YEAR - 1), width);
  const line = (tiltDeg, color, dash, strokeWidth) => curve(
    LONGITUDES.map((longitude, i) => [x(i), toY(dayLength(lat, tiltDeg, longitude).hours)]),
    color, dash, strokeWidth,
  );
  const vertical = (index, dash) => `<line x1="${x(index)}" x2="${x(index)}" y1="${toY(24)}"`
    + ` y2="${toY(0)}" stroke="#666" stroke-dasharray="${dash}"/>`;
  const body = [
    ...compare.map((t) => line(t, COMPARE_STYLES.get(t).color, COMPARE_STYLES.get(t).dash, 1.8)),
    line(REAL_TILT_DEG, REAL_COLOR, REAL_DASH, 1.8),
    line(tilt, SELECTED_COLOR, "", 3),
    vertical(day, "none"),
    cursor === null ? "" : vertical(cursor, "3 3"),
    selectedMark(x(day), toY(dayLength(lat, tilt, LONGITUDES[day]).hours)),
  ].join("");
  const ticks = [1, 3, 5, 7, 9, 11].map((month) => [x(toDayIndex(month, 1)), `${month}月`]);
  return frame(width, ticks, `1年間の昼の長さ。選択中は${formatDate(day)}`, body);
}

/** Day length against tilt for the selected place and date. */
export function tiltChart({ lat, tilt, day }, width) {
  const longitude = LONGITUDES[day];
  const at = (t) => [toX(t / 90, width), toY(dayLength(lat, t, longitude).hours)];
  const tilts = Array.from({ length: 181 }, (_, i) => i / 2);
  const threshold = polarThreshold(lat, longitude);
  if (threshold !== null) tilts.push(threshold);
  tilts.sort((a, b) => a - b);

  const [realX, realY] = at(REAL_TILT_DEG);
  const body = curve(tilts.map(at), CURVE_COLOR, "", 2)
    + `<path d="M${realX} ${realY - 7}l7 7l-7 7l-7 -7z" fill="${REAL_COLOR}" stroke="#fff"/>`
    + selectedMark(...at(tilt));
  const ticks = [0, 15, 30, 45, 60, 75, 90].map((t) => [toX(t / 90, width), t]);
  return frame(width, ticks, `地軸の傾きと昼の長さ。指定は${formatTilt(tilt)}`, body);
}
