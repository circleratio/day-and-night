// Write the list of served files and a version made from their contents to sw.js.
import { createHash } from "node:crypto";
import { readFileSync, readdirSync, writeFileSync } from "node:fs";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";

const PUBLIC = fileURLToPath(new URL("../public/", import.meta.url));
const SERVICE_WORKER = join(PUBLIC, "sw.js");

/** The contents sw.js should have for the current files. */
export function expectedServiceWorker() {
  const files = readdirSync(PUBLIC, { recursive: true, withFileTypes: true })
    .filter((entry) => entry.isFile())
    .map((entry) => relative(PUBLIC, join(entry.parentPath, entry.name)).replaceAll("\\", "/"))
    .filter((file) => file !== "sw.js")
    .sort();
  const hash = createHash("sha256");
  for (const file of files) {
    const data = readFileSync(join(PUBLIC, file));
    // Line endings of text files may differ between checkouts
    const content = file.endsWith(".png") ? data : data.toString().replaceAll("\r\n", "\n");
    hash.update(file).update(content);
  }
  const paths = ["./", ...files.filter((file) => file !== "index.html").map((file) => `./${file}`)];
  const list = paths.map((path) => `  "${path}",\n`).join("");
  return readFileSync(SERVICE_WORKER, "utf8")
    .replaceAll("\r\n", "\n")
    .replace(/^const VERSION = .*;$/m, `const VERSION = "${hash.digest("hex").slice(0, 12)}";`)
    .replace(/^const FILES = \[[^\]]*\];$/m, `const FILES = [\n${list}];`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  writeFileSync(SERVICE_WORKER, expectedServiceWorker());
  console.log("sw.js を更新しました。");
}
