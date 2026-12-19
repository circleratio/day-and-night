// Canvas rendering of the globe and the orbit, and camera gestures.
//
// With a parallel projection a sphere is a circle and the boundary of day and
// night is half an ellipse, so no 3D library is needed.
import {
  add, axisDirection, earthPoint, earthToSpace, latitudeArcs, projection, rotationForHourAngle,
  scale, sunDirection,
} from "./geometry.js";
import { radians } from "./model.js";

const COLORS = {
  day: "#8ec9f0", night: "#1c2a4a", sun: "#f2a600", dayArc: "#f47230", nightArc: "#b9a7ff",
  axis: "#dc3c3d", coast: "#4f6b5c", equator: "#8c8c8c", place: "#ec4647", orbit: "#b0b0b0",
  season: "#9aa7b5", seasonAxis: "#e59a9b", text: "#191919",
};
const FONT = '13px "Hiragino Sans", "Noto Sans JP", "Yu Gothic UI", sans-serif';
const ORBIT_RADIUS = 3;
const SMALL_EARTH_RADIUS = 0.38;
const SUN_RADIUS = 0.55;
const SEASONS = [["春分", 0], ["夏至", 90], ["秋分", 180], ["冬至", 270]];

const ZOOM_RANGE = [0.6, 4];
const DRAG_SPEED = 0.008; // Radians per pixel
const TAP_DISTANCE = 10;
const DOUBLE_TAP_MS = 350;
// Seen from +x, so the sun is to the side at the solstices
const INITIAL_CAMERAS = {
  globe: { yaw: 0, pitch: radians(16.5), zoom: 1 },
  orbit: { yaw: 0, pitch: radians(33), zoom: 1 },
};

const EQUATOR = Array.from({ length: 121 }, (_, i) => earthPoint(0, i * 3));
const ORBIT = EQUATOR.map((point) => scale(point, ORBIT_RADIUS));
const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

export class View3d {
  /** onCameraChange is called when a gesture requires a redraw. */
  constructor(canvas, onCameraChange) {
    this.canvas = canvas;
    this.context = canvas.getContext("2d");
    this.onCameraChange = onCameraChange;
    this.mode = "globe";
    this.coastline = [];
    this.cameras = structuredClone(INITIAL_CAMERAS);
    this.pointers = new Map();
    this.gesture = { tap: false };
    this.lastTap = -Infinity;
    this.#listen();
  }

  get camera() {
    return this.cameras[this.mode];
  }

  /** Lines are flat [lon, lat, lon, lat, ...] arrays in degrees. */
  setCoastline(lines) {
    this.coastline = lines.map((line) => Array.from(
      { length: line.length / 2 }, (_, i) => earthPoint(line[2 * i + 1], line[2 * i]),
    ));
  }

  resetCamera() {
    this.cameras[this.mode] = { ...INITIAL_CAMERAS[this.mode] };
    this.onCameraChange();
  }

  /** scene: { tilt, lat, lon, longitude, hourAngle } */
  draw(scene) {
    const { canvas, context } = this;
    const { clientWidth: width, clientHeight: height } = canvas;
    const ratio = Math.min(window.devicePixelRatio || 1, 3);
    const pixelWidth = Math.round(width * ratio);
    const pixelHeight = Math.round(height * ratio);
    // Assigning the size is slow, so do it only when needed
    if (canvas.width !== pixelWidth || canvas.height !== pixelHeight) {
      canvas.width = pixelWidth;
      canvas.height = pixelHeight;
    }
    context.setTransform(ratio, 0, 0, ratio, 0, 0);
    context.clearRect(0, 0, width, height);
    context.translate(width / 2, height / 2);
    context.font = FONT;
    context.textAlign = "center";
    context.textBaseline = "middle";
    context.lineJoin = "round";
    context.lineCap = "round";
    if (this.mode === "globe") this.#drawGlobe(scene, width, height);
    else this.#drawOrbit(scene, width, height);
  }

  #drawGlobe({ tilt, lat, lon, longitude, hourAngle }, width, height) {
    const project = projection(this.camera);
    const radius = Math.min(width / 2 / 1.7, height / 2 / 1.5) * this.camera.zoom;
    const toScreen = (point) => {
      const [x, y, depth] = project(point);
      return [x * radius, -y * radius, depth];
    };
    const north = axisDirection(tilt);
    const sun = sunDirection(longitude);
    // Parts outside the sphere; the hidden ones are painted over by the globe
    const outside = [
      { from: scale(north, 1), to: scale(north, 1.3), color: COLORS.axis, label: "北" },
      { from: scale(north, -1), to: scale(north, -1.3), color: COLORS.axis },
      { from: scale(sun, 1.05), to: scale(sun, 1.45), color: COLORS.sun, label: "太陽へ", dot: 4 },
    ].map((part) => ({ ...part, from: toScreen(part.from), to: toScreen(part.to) }));
    const drawOutside = (front) => {
      for (const part of outside) {
        if ((part.to[2] >= 0) !== front) continue;
        this.#line([part.from, part.to], part.color, 4);
        if (part.dot) this.#dot(part.to, part.dot, part.color);
        if (part.label) this.#labelBeyond(part.label, part.to);
      }
    };

    drawOutside(false);
    this.#ball([0, 0], radius, project(sun));

    const toSpace = earthToSpace(tilt, rotationForHourAngle(lon, tilt, longitude, hourAngle));
    const surface = (points) => points.map((point) => toScreen(toSpace(point)));
    this.#frontLines(this.coastline.map(surface), COLORS.coast, 1);
    this.#frontLines([surface(EQUATOR)], COLORS.equator, 1.2);
    const arcs = latitudeArcs(lat, tilt, longitude);
    this.#frontLines([arcs.night.map(toScreen)], COLORS.nightArc, 3);
    this.#frontLines([arcs.day.map(toScreen)], COLORS.dayArc, 5);
    drawOutside(true);

    const place = toScreen(toSpace(earthPoint(lat, lon)));
    // At noon the place may be just behind the edge, where it is still recognizable
    if (place[2] >= -0.1) {
      this.#dot(place, 8, "#ffffff");
      this.#dot(place, 6, COLORS.place);
    } else {
      // Behind the globe: only a faint ring
      this.context.globalAlpha = 0.6;
      this.#circle(place, 6);
      this.context.strokeStyle = COLORS.place;
      this.context.lineWidth = 2;
      this.context.stroke();
      this.context.globalAlpha = 1;
    }
  }

  #drawOrbit({ tilt, longitude }, width, height) {
    const project = projection(this.camera);
    const unit = Math.min(
      width / 2 / (ORBIT_RADIUS + 0.9),
      height / 2 / (ORBIT_RADIUS * Math.sin(Math.abs(this.camera.pitch)) + 1.2),
    ) * this.camera.zoom;
    const toScreen = (point) => {
      const [x, y, depth] = project(point);
      return [x * unit, -y * unit, depth];
    };
    const axis = axisDirection(tilt);
    const earthRadius = SMALL_EARTH_RADIUS * unit;
    const axisEnds = (center, length) => [1, -1].map(
      (sign) => toScreen(add(center, scale(axis, sign * length * SMALL_EARTH_RADIUS))),
    );

    // The earths at the sides count as in front, despite rounding errors
    const isBehind = (depth) => depth < -SMALL_EARTH_RADIUS;

    const items = SEASONS.map(([name, angle]) => {
      const center = scale(sunDirection(radians(angle)), -ORBIT_RADIUS);
      const at = toScreen(center);
      return {
        depth: at[2],
        draw: () => {
          this.#line(axisEnds(center, 1.6), COLORS.seasonAxis, 2);
          this.#dot(at, earthRadius * 0.55, COLORS.season);
          // Outside the orbit, clear of the sun and of the current earth and its axis
          const side = isBehind(at[2]) ? -1 : 1;
          this.#label(name, at[0], at[1] + side * (earthRadius * 2 + 10));
        },
      };
    });
    const center = scale(sunDirection(longitude), -ORBIT_RADIUS);
    const at = toScreen(center);
    items.push({
      depth: at[2] + SMALL_EARTH_RADIUS, // Over a season mark at almost the same place
      draw: () => {
        const ends = axisEnds(center, 1.9);
        const [behind, front] = ends[0][2] < ends[1][2] ? ends : [ends[1], ends[0]];
        this.#line([at, behind], COLORS.axis, 4);
        this.#ball(at, earthRadius, project(sunDirection(longitude)));
        // The near half of the axis leaves the surface in front of the ball
        const pole = [0, 1].map((i) => at[i] + (front[i] - at[i]) / 1.9);
        this.#line([pole, front], COLORS.axis, 4);
      },
    });
    items.sort((a, b) => a.depth - b.depth);

    const orbit = ORBIT.map(toScreen);
    const farSide = orbit.map(([x, y, depth]) => [x, y, -depth]);
    this.#frontLines([farSide], COLORS.orbit, 2);
    for (const item of items) if (isBehind(item.depth)) item.draw();
    this.#dot([0, 0], SUN_RADIUS * unit, COLORS.sun);
    this.#label("太陽", 0, 0);
    this.#frontLines([orbit], COLORS.orbit, 2);
    for (const item of items) if (!isBehind(item.depth)) item.draw();
  }

  /** Sphere split into day and night; sun is its direction in view coordinates. */
  #ball([x, y], radius, [sunX, sunY, sunDepth]) {
    const { context } = this;
    const { PI } = Math;
    context.fillStyle = COLORS.night;
    this.#circle([x, y], radius);
    context.fill();
    context.save();
    context.translate(x, y);
    context.rotate(Math.atan2(-sunY, sunX));
    // Now the sun is to the right, and toward or away from the viewer
    const towardViewer = sunDepth > 0;
    const boundary = () => context.ellipse(
      0, 0, radius * Math.min(1, Math.abs(sunDepth)), radius, 0,
      PI / 2, towardViewer ? (3 * PI) / 2 : -PI / 2, !towardViewer,
    );
    context.beginPath();
    context.arc(0, 0, radius, -PI / 2, PI / 2);
    boundary();
    context.fillStyle = COLORS.day;
    context.fill();
    context.beginPath();
    boundary();
    context.strokeStyle = "#ffffff";
    context.lineWidth = clamp(radius / 50, 1, 2.5);
    context.stroke();
    context.restore();
  }

  #line(points, color, width) {
    const { context } = this;
    context.beginPath();
    for (const [x, y] of points) context.lineTo(x, y);
    context.strokeStyle = color;
    context.lineWidth = width;
    context.stroke();
  }

  /** Draw only the parts on the viewer's side. */
  #frontLines(lines, color, width) {
    const { context } = this;
    context.beginPath();
    for (const line of lines) {
      let drawing = false;
      for (const [x, y, depth] of line) {
        if (depth < 0) {
          drawing = false;
        } else if (drawing) {
          context.lineTo(x, y);
        } else {
          context.moveTo(x, y);
          drawing = true;
        }
      }
    }
    context.strokeStyle = color;
    context.lineWidth = width;
    context.stroke();
  }

  #circle([x, y], radius) {
    this.context.beginPath();
    this.context.arc(x, y, radius, 0, 2 * Math.PI);
  }

  #dot(center, radius, color) {
    this.#circle(center, radius);
    this.context.fillStyle = color;
    this.context.fill();
  }

  /** Centered label, moved inside the canvas if it would be cut off. */
  #label(text, centerX, centerY) {
    const { canvas, context } = this;
    const limitX = canvas.clientWidth / 2 - context.measureText(text).width / 2 - 2;
    const limitY = canvas.clientHeight / 2 - 9;
    const x = clamp(centerX, -limitX, limitX);
    const y = clamp(centerY, -limitY, limitY);
    context.strokeStyle = "rgba(255, 255, 255, 0.8)";
    context.lineWidth = 3;
    context.strokeText(text, x, y);
    context.fillStyle = COLORS.text;
    context.fillText(text, x, y);
  }

  /** Label placed further out from the center than the given point. */
  #labelBeyond(text, [x, y]) {
    const length = Math.hypot(x, y) || 1;
    this.#label(text, x + (x / length) * 14, y + (y / length) * 14 - 10);
  }

  #listen() {
    const { canvas, pointers } = this;
    const distance = () => {
      const [a, b] = [...pointers.values()];
      return Math.hypot(a.x - b.x, a.y - b.y) || 1;
    };
    canvas.addEventListener("pointerdown", (event) => {
      canvas.setPointerCapture(event.pointerId);
      pointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
      this.gesture = { x: event.clientX, y: event.clientY, tap: pointers.size === 1 };
    });
    canvas.addEventListener("pointermove", (event) => {
      const pointer = pointers.get(event.pointerId);
      if (!pointer) return;
      const before = pointers.size === 2 ? distance() : 0;
      const dx = event.clientX - pointer.x;
      const dy = event.clientY - pointer.y;
      pointer.x = event.clientX;
      pointer.y = event.clientY;
      if (pointers.size === 2) {
        this.#zoom(distance() / before);
      } else if (pointers.size === 1) {
        const { gesture, camera } = this;
        if (Math.hypot(pointer.x - gesture.x, pointer.y - gesture.y) > TAP_DISTANCE) {
          gesture.tap = false;
        }
        camera.yaw -= dx * DRAG_SPEED;
        camera.pitch = clamp(camera.pitch + dy * DRAG_SPEED, -Math.PI / 2, Math.PI / 2);
        this.onCameraChange();
      }
    });
    canvas.addEventListener("pointerup", (event) => {
      if (!pointers.delete(event.pointerId)) return;
      if (!this.gesture.tap) {
        this.lastTap = -Infinity;
      } else if (event.timeStamp - this.lastTap < DOUBLE_TAP_MS) {
        this.lastTap = -Infinity;
        this.resetCamera();
      } else {
        this.lastTap = event.timeStamp;
      }
    });
    canvas.addEventListener("pointercancel", (event) => pointers.delete(event.pointerId));
    canvas.addEventListener("wheel", (event) => {
      event.preventDefault();
      this.#zoom(Math.exp(-event.deltaY * 0.001));
    }, { passive: false });
  }

  #zoom(factor) {
    this.camera.zoom = clamp(this.camera.zoom * factor, ...ZOOM_RANGE);
    this.onCameraChange();
  }
}
