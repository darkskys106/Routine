// Generates www/ (the Capacitor webDir) from the root PWA source.
//
// The root index.html / manifest.json / sw.js / icons are the single source
// of truth for the app and are never edited by this script. This only
// copies them into www/ and, for index.html, injects two <script> tags that
// load the native integration shims (native-restore.js, native-bridge.js).
// Those shims are additive: they run alongside the app via global function
// monkey-patching (see native/README.md) rather than modifying any of the
// app's existing HTML/CSS/JS.
import { readFileSync, writeFileSync, copyFileSync, mkdirSync, existsSync } from "node:fs";
import { fileURLToPath } from "node:url";
import path from "node:path";

const root = path.dirname(path.dirname(fileURLToPath(import.meta.url)));
const wwwDir = path.join(root, "www");

mkdirSync(wwwDir, { recursive: true });

const staticAssets = ["manifest.json", "sw.js", "icon-192.png", "icon-512.png", "icon-512-maskable.png"];
for (const asset of staticAssets) {
  const src = path.join(root, asset);
  if (existsSync(src)) copyFileSync(src, path.join(wwwDir, asset));
}

// Native integration shims live in native/ and are copied verbatim.
const nativeDir = path.join(root, "native");
const shims = ["native-restore.js", "native-bridge.js"];
for (const shim of shims) {
  copyFileSync(path.join(nativeDir, shim), path.join(wwwDir, shim));
}

let html = readFileSync(path.join(root, "index.html"), "utf8");

// native-restore.js must run before the app's own inline <script> so it can
// hydrate localStorage from the durable native backup before the app reads
// it. Inject right after <head>.
html = html.replace(
  /<head>/,
  `<head>\n<script src="native-restore.js"></script>`
);

// native-bridge.js must run after the app's inline <script> because it
// monkey-patches global functions (requestWakeLock, releaseWakeLock, speak)
// that are only defined once that script has executed. Inject right before
// </body>.
html = html.replace(
  /<\/body>/,
  `<script src="native-bridge.js"></script>\n</body>`
);

writeFileSync(path.join(wwwDir, "index.html"), html);

console.log(`Built www/ from root sources (${staticAssets.length} static assets, ${shims.length} native shims).`);
