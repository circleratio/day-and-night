// Offline cache. VERSION and FILES are written by tools/update-sw.mjs.
const VERSION = "d49d047d1d60";
const FILES = [
  "./",
  "./data/coastline.json",
  "./icons/icon-180.png",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./icons/icon.svg",
  "./js/app.js",
  "./js/charts.js",
  "./js/cities.js",
  "./js/format.js",
  "./js/geometry.js",
  "./js/model.js",
  "./js/view3d.js",
  "./manifest.webmanifest",
  "./style.css",
];

const PREFIX = "day-and-night-";
const CACHE = PREFIX + VERSION;

self.addEventListener("install", (event) => {
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(
    // Bypass the HTTP cache so that files of different versions are never mixed
    FILES.map((file) => new Request(file, { cache: "reload" })),
  )));
});

// A new version takes over only after every open page of the old one is closed
self.addEventListener("activate", (event) => {
  event.waitUntil(caches.keys().then((keys) => Promise.all(
    keys.filter((key) => key.startsWith(PREFIX) && key !== CACHE).map((key) => caches.delete(key)),
  )));
});

self.addEventListener("fetch", (event) => {
  const { request } = event;
  if (request.method !== "GET" || new URL(request.url).origin !== location.origin) return;
  event.respondWith(caches.open(CACHE)
    .then((cache) => cache.match(request, { ignoreSearch: true }))
    .then((cached) => cached ?? fetch(request)));
});
