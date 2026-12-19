import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import test from "node:test";

import { expectedServiceWorker } from "../tools/update-sw.mjs";

const PUBLIC = new URL("../public/", import.meta.url);

test("service worker lists the current files", () => {
  const actual = readFileSync(new URL("sw.js", PUBLIC), "utf8").replaceAll("\r\n", "\n");
  assert.equal(actual, expectedServiceWorker(), "run: npm run update-sw");
});

test("manifest icons exist", () => {
  const manifest = JSON.parse(readFileSync(new URL("manifest.webmanifest", PUBLIC), "utf8"));
  for (const { src } of manifest.icons) assert.ok(existsSync(new URL(src, PUBLIC)), src);
});
