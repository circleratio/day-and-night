import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { CITIES, DEFAULT_CITY } from "../public/js/cities.js";
import {
  formatDate, formatDay, formatDifference, formatDuration, formatPlace,
} from "../public/js/format.js";
import {
  DAYS_PER_YEAR, SEASON_DATES, dayLength, fromDayIndex, parseNumber, polarThreshold, radians,
  solarLongitude, toDayIndex,
} from "../public/js/model.js";

// Values calculated by the desktop version
const fixtures = JSON.parse(readFileSync(new URL("../../testdata/fixtures.json", import.meta.url), "utf8"));

const near = (actual, expected, message) => assert.ok(
  Math.abs(actual - expected) < 1e-7, `${message}: ${actual} != ${expected}`,
);

test("solar longitude matches the desktop version", () => {
  assert.equal(fixtures.solarLongitude.length, DAYS_PER_YEAR);
  fixtures.solarLongitude.forEach((value, day) => near(solarLongitude(day), value, `day ${day}`));
});

test("day length and its text match the desktop version", () => {
  for (const c of fixtures.dayLength) {
    const name = `tilt ${c.tilt}, lat ${c.lat}, day ${c.day}`;
    const length = dayLength(c.lat, c.tilt, solarLongitude(c.day));
    near(length.hours, c.hours, name);
    assert.equal(length.kind, c.kind, name);
    assert.equal(formatDay(length), c.dayText, name);
    assert.equal(formatDuration(length.nightMinutes), c.nightText, name);
  }
});

test("acceptance table for Tokyo", () => {
  const minutes = (hours, rest) => hours * 60 + rest;
  for (const [tilt, equinox, summer, winter] of [
    [0, minutes(12, 0), minutes(12, 0), minutes(12, 0)],
    [10, minutes(12, 0), minutes(12, 58), minutes(11, 2)],
    [23.44, minutes(12, 0), minutes(14, 25), minutes(9, 35)],
    [45, minutes(12, 0), minutes(18, 7), minutes(5, 53)],
    [60, minutes(12, 0), minutes(24, 0), minutes(0, 0)],
  ]) {
    [[0, equinox], [90, summer], [180, equinox], [270, winter]].forEach(([angle, expected]) => {
      const { dayMinutes } = dayLength(35.68, tilt, radians(angle));
      assert.ok(Math.abs(dayMinutes - expected) <= 1, `tilt ${tilt}, longitude ${angle}`);
    });
  }
});

test("calendar round trip and seasons", () => {
  for (let i = 0; i < DAYS_PER_YEAR; i++) assert.equal(toDayIndex(...fromDayIndex(i)), i);
  assert.deepEqual(SEASON_DATES, fixtures.seasons);
  assert.equal(formatDate(364), "12月31日");
  for (const date of [[2, 29], [4, 31], [0, 1], [13, 1], [1, 0]]) {
    assert.throws(() => toDayIndex(...date), RangeError);
  }
});

test("cities match the desktop version", () => {
  assert.deepEqual(CITIES, fixtures.cities);
  assert.deepEqual(Object.keys(CITIES), Object.keys(fixtures.cities));
  assert.ok(DEFAULT_CITY in CITIES);
});

test("other texts and the polar threshold match the desktop version", () => {
  for (const [value, text] of fixtures.difference) assert.equal(formatDifference(value), text);
  assert.equal(formatPlace(-33.87, -68.3), "南緯33.87度、西経68.3度");
  for (const [lat, expected] of fixtures.polarThreshold) {
    const actual = polarThreshold(lat, solarLongitude(toDayIndex(6, 21)));
    if (expected === null) assert.equal(actual, null);
    else near(actual, expected, `lat ${lat}`);
  }
});

test("number input", () => {
  for (const [text, expected] of [
    ["0", 0], ["90", 90], [" 23.44 ", 23.44], ["４５．５", 45.5], [".5", 0.5], ["5.", 5],
  ]) assert.equal(parseNumber(text, 0, 90), expected, text);
  for (const text of ["", " ", "abc", "-1", "90.01", "1e1", "Infinity", "NaN", "1,5", "0x10"]) {
    assert.equal(parseNumber(text, 0, 90), null, text);
  }
});
