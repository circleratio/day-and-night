// Static file server for development.
// Usage: node tools/serve.mjs [--port 8080] [--lan]
import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import { networkInterfaces } from "node:os";
import { extname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { parseArgs } from "node:util";

const PUBLIC = fileURLToPath(new URL("../public/", import.meta.url));
const TYPES = {
  ".css": "text/css; charset=utf-8",
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".json": "application/json",
  ".png": "image/png",
  ".svg": "image/svg+xml",
  ".webmanifest": "application/manifest+json",
};

const { values } = parseArgs({
  options: { port: { type: "string", default: "8080" }, lan: { type: "boolean", default: false } },
});

const server = createServer(async (request, response) => {
  try {
    let path = decodeURIComponent(new URL(request.url, "http://localhost").pathname);
    if (path.endsWith("/")) path += "index.html";
    const file = join(PUBLIC, path);
    if (!file.startsWith(PUBLIC)) throw new Error("outside the public folder");
    const data = await readFile(file);
    response.writeHead(200, {
      "Content-Type": TYPES[extname(file)] ?? "application/octet-stream",
      "Cache-Control": "no-cache",
    });
    response.end(data);
  } catch {
    response.writeHead(404, { "Content-Type": "text/plain" }).end("Not found");
  }
});

server.on("error", (error) => {
  console.error(`エラー: サーバーを起動できません: ${error.message}`);
  process.exitCode = 1;
});
server.listen(Number(values.port), values.lan ? "0.0.0.0" : "127.0.0.1", () => {
  console.log(`http://127.0.0.1:${values.port}/`);
  if (values.lan) {
    for (const { family, internal, address } of Object.values(networkInterfaces()).flat()) {
      if (family === "IPv4" && !internal) console.log(`http://${address}:${values.port}/`);
    }
  }
  console.log("終了するには Ctrl+C を押してください。");
});
