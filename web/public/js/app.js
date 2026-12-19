// Screen state, inputs, results and animation.
import {
  COMPARE_STYLES, REAL_COLOR, REAL_DASH, SELECTED_COLOR, annualChart, dayAt, tiltChart,
} from "./charts.js";
import { CITIES, DEFAULT_CITY } from "./cities.js";
import {
  formatDate, formatDay, formatDifference, formatDuration, formatPlace, formatTilt, kindLabel,
} from "./format.js";
import {
  DAYS_IN_MONTH, DAYS_PER_YEAR, REAL_TILT_DEG, SEASON_DATES, dayLength, fromDayIndex, parseNumber,
  solarLongitude, toDayIndex,
} from "./model.js";
import { View3d } from "./view3d.js";

const PLAY_MS = 6000; // One day of rotation, or one year of orbit
const MAX_FRAME_MS = 100; // Do not jump after the page was in the background
const VIEW_HINT = "ドラッグで回転、ピンチで拡大、2回タップで戻す";

const $ = (id) => document.getElementById(id);

const state = { tilt: REAL_TILT_DEG, lat: 0, lon: 0, day: 0 };
let compare = [0, 45];
let chartCursor = null; // Day index pointed at in the annual chart
let animation = null; // { kind: "rotation" | "orbit", progress: 0..1, playing }
let lastFrame = 0;
let frameRequest = 0;
let resultsChanged = true;

const view = new View3d($("view"), requestDraw);

// ---- Drawing ----

function requestDraw() {
  if (!frameRequest) frameRequest = requestAnimationFrame(drawFrame);
}

function requestUpdate() {
  resultsChanged = true;
  requestDraw();
}

function drawFrame(now) {
  frameRequest = 0;
  if (animation?.playing) {
    const elapsed = lastFrame ? Math.min(now - lastFrame, MAX_FRAME_MS) : 0;
    animation.progress = (animation.progress + elapsed / PLAY_MS) % 1;
    lastFrame = now;
    requestDraw();
  }
  if (resultsChanged) {
    resultsChanged = false;
    drawResult();
    drawCharts();
  }
  drawView();
}

function drawView() {
  let { day } = state;
  let hourAngle = 0;
  let label = VIEW_HINT;
  if (animation?.kind === "orbit") {
    day = (state.day + animation.progress * DAYS_PER_YEAR) % DAYS_PER_YEAR;
    const date = Math.floor(day);
    const length = dayLength(state.lat, state.tilt, solarLongitude(date));
    label = `${formatDate(date)}　昼 ${formatDay(length)}　夜 ${formatDuration(length.nightMinutes)}`;
  } else if (animation?.kind === "rotation") {
    hourAngle = animation.progress * 2 * Math.PI;
    const { sunsetHourAngle } = dayLength(state.lat, state.tilt, solarLongitude(day));
    const isDay = Math.min(hourAngle, 2 * Math.PI - hourAngle) < sunsetHourAngle;
    // Steps of 10 minutes; a faster clock cannot be read
    const minutes = (Math.floor(animation.progress * 144) * 10 + 12 * 60) % (24 * 60);
    const time = [minutes / 60, minutes % 60]
      .map((value) => String(Math.floor(value)).padStart(2, "0")).join(":");
    label = `${formatDate(day)}　太陽時 ${time}　指定地点は${isDay ? "昼" : "夜"}`;
  }
  if ($("view-label").textContent !== label) $("view-label").textContent = label;
  view.draw({ ...state, longitude: solarLongitude(day), hourAngle });
}

function drawResult() {
  const longitude = solarLongitude(state.day);
  const chosen = dayLength(state.lat, state.tilt, longitude);
  const real = dayLength(state.lat, REAL_TILT_DEG, longitude);
  const difference = chosen.dayMinutes - real.dayMinutes;
  for (const [id, text] of Object.entries({
    condition: `${formatDate(state.day)}　${formatPlace(state.lat, state.lon)}`,
    "chosen-tilt": formatTilt(state.tilt),
    "chosen-kind": kindLabel(chosen),
    "real-kind": kindLabel(real),
    "chosen-day": formatDuration(chosen.dayMinutes),
    "chosen-night": formatDuration(chosen.nightMinutes),
    "real-day": formatDuration(real.dayMinutes),
    "real-night": formatDuration(real.nightMinutes),
    "difference-day": formatDifference(difference),
    "difference-night": formatDifference(-difference),
  })) $(id).textContent = text;
}

const legendItem = (name, color, dash) => '<span><svg width="26" height="8" aria-hidden="true">'
  + `<line x1="0" x2="26" y1="4" y2="4" stroke="${color}" stroke-width="3"`
  + `${dash ? ` stroke-dasharray="${dash}"` : ""}/></svg>${name}</span>`;

function drawCharts() {
  const annual = $("annual");
  annual.innerHTML = annualChart(state, compare, annual.clientWidth, chartCursor);
  $("annual-legend").innerHTML = [
    legendItem(`指定 ${formatTilt(state.tilt)}`, SELECTED_COLOR),
    legendItem(`現実 ${formatTilt(REAL_TILT_DEG)}`, REAL_COLOR, REAL_DASH),
    ...compare.map((t) => legendItem(
      formatTilt(t), COMPARE_STYLES.get(t).color, COMPARE_STYLES.get(t).dash,
    )),
  ].join("");
  const day = chartCursor ?? state.day;
  const at = (tilt) => formatDay(dayLength(state.lat, tilt, solarLongitude(day)));
  $("annual-value").textContent =
    `${formatDate(day)}の昼: 指定 ${at(state.tilt)}、現実 ${at(REAL_TILT_DEG)}`;

  const byTilt = $("by-tilt");
  byTilt.innerHTML = tiltChart(state, byTilt.clientWidth);
  $("by-tilt-title").textContent = `地軸の傾きと昼の長さ（${formatDate(state.day)}）`;
}

// ---- Inputs ----

const options = (count, unit) => Array.from(
  { length: count }, (_, i) => new Option(`${i + 1}${unit}`, i + 1),
);

/** Signed latitude or longitude, or null. Adding 0 turns -0 into 0. */
function readPosition(id, limit) {
  const value = parseNumber($(id).value, 0, limit);
  return value === null ? null : value * Number($(`${id}-sign`).value) + 0;
}

function showError(id, limit, hasError) {
  $(`${id}-error`).textContent = hasError ? `0～${limit}の数値を入力` : "";
  $(id).setAttribute("aria-invalid", String(hasError));
}

/** Read every field; keep the previous state while any of them is invalid. */
function readInputs() {
  stopAnimation();
  const tilt = parseNumber($("tilt").value, 0, 90);
  const lat = readPosition("lat", 90);
  const lon = readPosition("lon", 180);
  showError("tilt", 90, tilt === null);
  showError("lat", 90, lat === null);
  showError("lon", 180, lon === null);
  markPanel("tilt-panel", tilt === null);
  markPanel("place-panel", lat === null || lon === null);
  if (tilt === null || lat === null || lon === null) return;
  // The tilt is handled in steps of 0.01 degrees
  Object.assign(state, {
    tilt: Number(tilt.toFixed(2)), lat, lon, day: $("date-slider").valueAsNumber,
  });
  requestUpdate();
}

function setTilt(tilt) {
  $("tilt").value = tilt;
  $("tilt-slider").value = tilt;
  readInputs();
}

function setPlace([lat, lon]) {
  for (const [id, value] of [["lat", lat], ["lon", lon]]) {
    $(id).value = Math.abs(value);
    $(`${id}-sign`).value = value < 0 ? "-1" : "1";
  }
  readInputs();
}

function setDay(day) {
  const [month, date] = fromDayIndex(day);
  $("month").value = month;
  $("day").replaceChildren(...options(DAYS_IN_MONTH[month - 1], "日"));
  $("day").value = date;
  $("date-slider").value = day;
  readInputs();
}

/** Show the city at the position typed by the user, if there is one. */
function matchCity() {
  const lat = readPosition("lat", 90);
  const lon = readPosition("lon", 180);
  const match = Object.keys(CITIES)
    .find((name) => CITIES[name][0] === lat && CITIES[name][1] === lon);
  $("city").value = match ?? "";
}

function setUpInputs() {
  $("tilt").addEventListener("input", () => {
    const value = parseNumber($("tilt").value, 0, 90);
    if (value !== null) $("tilt-slider").value = value;
    readInputs();
  });
  $("tilt-slider").addEventListener("input", () => setTilt($("tilt-slider").valueAsNumber));
  $("real-tilt").addEventListener("click", () => setTilt(REAL_TILT_DEG));

  $("city").append(...Object.keys(CITIES).map((name) => new Option(name, name)));
  $("city").addEventListener("change", () => setPlace(CITIES[$("city").value]));
  for (const id of ["lat", "lat-sign", "lon", "lon-sign"]) {
    $(id).addEventListener("input", () => {
      matchCity();
      readInputs();
    });
  }

  $("month").append(...options(12, "月"));
  const readDate = () => {
    const month = Number($("month").value);
    setDay(toDayIndex(month, Math.min(Number($("day").value), DAYS_IN_MONTH[month - 1])));
  };
  $("month").addEventListener("change", readDate);
  $("day").addEventListener("change", readDate);
  $("date-slider").addEventListener("input", () => setDay($("date-slider").valueAsNumber));
  for (const [name, date] of Object.entries(SEASON_DATES)) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = name;
    button.addEventListener("click", () => setDay(toDayIndex(...date)));
    $("seasons").append(button);
  }

  for (const tilt of COMPARE_STYLES.keys()) {
    const label = document.createElement("label");
    const box = document.createElement("input");
    box.type = "checkbox";
    box.value = tilt;
    box.checked = compare.includes(tilt);
    label.append(box, formatTilt(tilt));
    $("compare").append(label);
  }
  $("compare").addEventListener("change", () => {
    compare = [...$("compare").querySelectorAll("input:checked")].map((box) => Number(box.value));
    requestUpdate();
  });
}

// ---- Switching ----

const viewButtons = [...document.querySelectorAll("[data-view]")];
const panelButtons = [...document.querySelectorAll("[data-panel]")];

function showView(mode) {
  view.mode = mode;
  for (const button of viewButtons) {
    button.setAttribute("aria-pressed", String(button.dataset.view === mode));
  }
  for (const legend of document.querySelectorAll("[data-legend]")) {
    legend.hidden = legend.dataset.legend !== mode;
  }
  $("view").setAttribute("aria-label", mode === "globe" ? "地球の昼夜" : "太陽と公転軌道");
  requestDraw();
}

function showPanel(id) {
  for (const button of panelButtons) {
    const selected = button.dataset.panel === id;
    button.setAttribute("aria-pressed", String(selected));
    $(button.dataset.panel).classList.toggle("inactive", !selected);
  }
}

/** Mark the button of a panel, which may be hidden while it has an error. */
function markPanel(id, hasError) {
  const button = panelButtons.find((item) => item.dataset.panel === id);
  button.classList.toggle("has-error", hasError);
  button.title = hasError ? "入力に誤りがあります" : "";
}

// ---- Animation ----

function updatePlayButtons() {
  $("pause").disabled = !animation;
  $("reset").disabled = !animation;
  $("pause").textContent = animation && !animation.playing ? "再開" : "一時停止";
}

function play(kind) {
  animation = { kind, progress: 0, playing: true };
  lastFrame = 0;
  // Rotation is visible only on the globe
  if (kind === "rotation") showView("globe");
  updatePlayButtons();
  requestDraw();
}

function togglePause() {
  animation.playing = !animation.playing;
  lastFrame = 0;
  updatePlayButtons();
  requestDraw();
}

function stopAnimation() {
  animation = null;
  updatePlayButtons();
  requestDraw();
}

// ---- Start ----

function setUpAnnualCursor() {
  const annual = $("annual");
  const move = (event) => {
    chartCursor = dayAt(event.clientX - annual.getBoundingClientRect().left, annual.clientWidth);
    requestUpdate();
  };
  annual.addEventListener("pointerdown", move);
  annual.addEventListener("pointermove", move);
  // A finger leaves its last value on screen, so that it can be read
  annual.addEventListener("pointerleave", (event) => {
    if (event.pointerType !== "mouse") return;
    chartCursor = null;
    requestUpdate();
  });
}

setUpInputs();
setUpAnnualCursor();
for (const button of viewButtons) {
  button.addEventListener("click", () => showView(button.dataset.view));
}
for (const button of panelButtons) {
  button.addEventListener("click", () => showPanel(button.dataset.panel));
}
$("play-rotation").addEventListener("click", () => play("rotation"));
$("play-orbit").addEventListener("click", () => play("orbit"));
$("pause").addEventListener("click", togglePause);
$("reset").addEventListener("click", stopAnimation);

// Set every field: browsers may restore old values on reload
$("city").value = DEFAULT_CITY;
setPlace(CITIES[DEFAULT_CITY]);
setDay(toDayIndex(...SEASON_DATES.夏至));
setTilt(REAL_TILT_DEG);
showView("globe");
showPanel("tilt-panel");
new ResizeObserver(requestUpdate).observe($("annual"));
new ResizeObserver(requestDraw).observe($("view"));

fetch("./data/coastline.json")
  .then((response) => (response.ok ? response.json() : Promise.reject(response.status)))
  .then((lines) => {
    view.setCoastline(lines);
    requestDraw();
  })
  .catch((error) => console.warn("Coastline is not available:", error));

navigator.serviceWorker?.register("./sw.js")
  .catch((error) => console.warn("Offline use is not available:", error));
