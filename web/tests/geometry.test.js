import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import {
  dot, earthPoint, earthToSpace, latitudeArcs, projection, rotationForHourAngle, sunDirection,
} from "../public/js/geometry.js";
import { solarLongitude } from "../public/js/model.js";

const fixtures = JSON.parse(readFileSync(new URL("../../testdata/fixtures.json", import.meta.url), "utf8"));

function assertVector(actual, expected, tolerance = 1e-7) {
  actual.forEach((value, i) => assert.ok(
    Math.abs(value - expected[i]) < tolerance, `${actual} != ${expected}`,
  ));
}

test("place position matches the desktop version", () => {
  for (const c of fixtures.place) {
    const rotation = rotationForHourAngle(c.lon, c.tilt, solarLongitude(c.day), c.hourAngle);
    assertVector(earthToSpace(c.tilt, rotation)(earthPoint(c.lat, c.lon)), c.point);
  }
});

test("latitude arcs meet on the boundary of day and night", () => {
  const longitude = solarLongitude(171);
  const sun = sunDirection(longitude);
  const { day, night } = latitudeArcs(35.68, 45, longitude);
  for (const end of [day[0], day.at(-1), night[0], night.at(-1)]) {
    assert.ok(Math.abs(dot(end, sun)) < 1e-9);
  }
  assert.ok(day.slice(1, -1).every((p) => dot(p, sun) > 0));
  assert.ok(night.slice(1, -1).every((p) => dot(p, sun) < 0));
});

test("polar day and polar night have a single arc", () => {
  assert.equal(latitudeArcs(35.68, 60, solarLongitude(171)).night.length, 0);
  assert.equal(latitudeArcs(35.68, 60, solarLongitude(354)).day.length, 0);
});

test("projection axes", () => {
  const front = projection({ yaw: 0, pitch: 0 });
  assertVector(front([1, 0, 0]), [0, 0, 1]); // Toward the viewer
  assertVector(front([0, 1, 0]), [1, 0, 0]); // Right
  assertVector(front([0, 0, 1]), [0, 1, 0]); // Up
  assertVector(projection({ yaw: 1, pitch: Math.PI / 2 })([0, 0, 1]), [0, 0, 1]); // From above
});
