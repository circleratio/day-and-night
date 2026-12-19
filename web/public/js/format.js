// Text formatting for the user interface.
import { fromDayIndex } from "./model.js";

const KIND_LABELS = { normal: "", polar_day: "白夜", polar_night: "極夜" };

export function formatDuration(minutes) {
  return `${Math.floor(minutes / 60)}時間${String(minutes % 60).padStart(2, "0")}分`;
}

export function formatDifference(minutes) {
  const sign = minutes > 0 ? "+" : minutes < 0 ? "-" : "±";
  return sign + formatDuration(Math.abs(minutes));
}

export const kindLabel = (length) => KIND_LABELS[length.kind];

/** Day length with a polar day/night note when it applies. */
export function formatDay(length) {
  const label = kindLabel(length);
  return formatDuration(length.dayMinutes) + (label ? `（${label}）` : "");
}

export const formatTilt = (tiltDeg) => `${tiltDeg}度`;

export function formatDate(dayIndex) {
  const [month, day] = fromDayIndex(dayIndex);
  return `${month}月${day}日`;
}

export function formatPlace(latDeg, lonDeg) {
  return `${latDeg >= 0 ? "北緯" : "南緯"}${Math.abs(latDeg)}度、`
    + `${lonDeg >= 0 ? "東経" : "西経"}${Math.abs(lonDeg)}度`;
}
