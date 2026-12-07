#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import http from "node:http";
import { execSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT_DIR = path.resolve(__dirname, "..");
const WEB_DIR = path.join(ROOT_DIR, "web");
const PUBLIC_DIR = path.join(WEB_DIR, "public");
const DIST_DIR = path.join(WEB_DIR, "dist");
const GRADLE_FILE = path.join(ROOT_DIR, "app", "build.gradle.kts");
const GITIGNORE_FILE = path.join(ROOT_DIR, ".gitignore");

const failures = [];

function check(condition, message) {
  if (!condition) {
    failures.push(message);
  }
}

function readUtf8(filePath) {
  return fs.readFileSync(filePath, "utf8");
}

function runViteBuild() {
  execSync("npm --prefix web run build", { cwd: ROOT_DIR, stdio: "inherit" });
}

function verifyRequiredFiles() {
  const requiredPublic = [
    "site.config.json",
    "assets/icon.svg",
    "assets/hero-fallback.svg",
    "fonts/inter-latin-400-normal.woff2",
    "fonts/inter-latin-500-normal.woff2",
    "fonts/inter-latin-600-normal.woff2",
    "fonts/inter-latin-700-normal.woff2"
  ];
  for (const rel of requiredPublic) {
    check(fs.existsSync(path.join(PUBLIC_DIR, rel)), `Missing public asset: web/public/${rel}`);
    check(fs.existsSync(path.join(DIST_DIR, rel)), `Missing built public asset: web/dist/${rel}`);
  }

  for (const html of ["index.html", "privacy.html"]) {
    check(fs.existsSync(path.join(DIST_DIR, html)), `Missing built HTML: web/dist/${html}`);
  }
  check(fs.existsSync(path.join(WEB_DIR, "vercel.json")), "Missing web/vercel.json");
}

function verifyGitignore() {
  const gitignore = readUtf8(GITIGNORE_FILE).split(/\r?\n/).map((l) => l.trim());
  for (const pattern of ["*.jks", "*.keystore", "keystore.properties", "web/node_modules/", "web/dist/"]) {
    check(gitignore.includes(pattern), `.gitignore must ignore ${pattern}`);
  }
}

function verifyConfigMatchesGradle() {
  const gradle = readUtf8(GRADLE_FILE);
  const versionNameMatch = gradle.match(/versionName\s*=\s*"([^"]+)"/);
  const versionCodeMatch = gradle.match(/versionCode\s*=\s*(\d+)/);
  check(versionNameMatch && versionCodeMatch, "Could not parse versionName/versionCode from app/build.gradle.kts");

  const config = JSON.parse(readUtf8(path.join(PUBLIC_DIR, "site.config.json")));
  if (versionNameMatch && versionCodeMatch) {
    check(
      config.version === versionNameMatch[1],
      `site.config.json version (${config.version}) does not match build.gradle.kts versionName (${versionNameMatch[1]})`
    );
    check(
      config.versionCode === Number(versionCodeMatch[1]),
      `site.config.json versionCode (${config.versionCode}) does not match build.gradle.kts versionCode (${versionCodeMatch[1]})`
    );
  }

  check(
    typeof config.previousRelease === "object" && config.previousRelease !== null,
    "site.config.json must contain previousRelease object for rollback"
  );

  // Ensure no APK/AAB binaries exist in web/
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      if (entry.name === "node_modules") continue;
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        walk(full);
      } else {
        check(!entry.name.endsWith(".apk") && !entry.name.endsWith(".aab"), `APK/AAB must not be bundled in web/: ${entry.name}`);
      }
    }
  };
  walk(WEB_DIR);
}

function verifyVercelSecurityHeaders() {
  const vercel = JSON.parse(readUtf8(path.join(WEB_DIR, "vercel.json")));
  check(vercel.buildCommand === "npm run build", "web/vercel.json buildCommand must be 'npm run build'");
  check(vercel.outputDirectory === "dist", "web/vercel.json outputDirectory must be 'dist'");
  check(Array.isArray(vercel.headers) && vercel.headers.length > 0, "web/vercel.json must define headers");

  const allHeaders = new Map();
  for (const rule of vercel.headers || []) {
    for (const h of rule.headers || []) {
      allHeaders.set(h.key.toLowerCase(), h.value);
    }
  }

  const csp = allHeaders.get("content-security-policy") || "";
  check(csp.includes("default-src 'self'"), "CSP must include default-src 'self'");
  check(csp.includes("img-src 'self' data:"), "CSP must include img-src 'self' data:");
  check(!csp.includes("'unsafe-inline'"), "CSP must not allow 'unsafe-inline'");
  check(!/https?:\/\//i.test(csp), "CSP must not reference external CDN origins");
  check(allHeaders.get("x-content-type-options") === "nosniff", "Missing X-Content-Type-Options: nosniff");
  check(Boolean(allHeaders.get("referrer-policy")), "Missing Referrer-Policy header");
  check(Boolean(allHeaders.get("permissions-policy")), "Missing Permissions-Policy header");

  return allHeaders;
}

function resolveDistAsset(refPath) {
  const clean = refPath.split("?")[0].split("#")[0];
  if (clean.startsWith("/")) {
    return path.join(DIST_DIR, clean.slice(1));
  }
  return path.resolve(DIST_DIR, clean);
}

function verifyDistAssetsAndHtml() {
  const discoveredAssetPaths = new Set();

  for (const file of ["index.html", "privacy.html"]) {
    const content = readUtf8(path.join(DIST_DIR, file));

    // Strict CSP checks on production HTML output
    check(!/<script(?![^>]*\bsrc=)/i.test(content), `dist/${file} must not contain inline <script> blocks`);
    check(!/\sstyle\s*=/i.test(content), `dist/${file} must not contain inline style= attributes`);
    check(!/\son[a-z]+\s*=/i.test(content), `dist/${file} must not contain inline event handlers`);

    // Ensure no data: URI inlined assets and no external CDNs
    const resourceAttrs = [...content.matchAll(/<(?:script|link|img)\b[^>]*\b(?:src|href)\s*=\s*"([^"]+)"/gi)];
    for (const match of resourceAttrs) {
      const target = match[1];
      check(!/^https?:\/\//i.test(target) && !target.startsWith("//"), `dist/${file} loads external asset URL: ${target}`);
      check(!target.startsWith("data:"), `dist/${file} contains inlined data URI (assetsInlineLimit must be 0): ${target}`);
      if (!target.startsWith("#")) {
        const resolved = resolveDistAsset(target);
        check(fs.existsSync(resolved), `dist/${file} broken local asset reference: ${target}`);
        if (target.startsWith("/")) {
          discoveredAssetPaths.add(target);
        } else {
          discoveredAssetPaths.add("/" + target.replace(/^\.\//, ""));
        }
      }
    }

    // Internal links & anchors + safe external HTTPS links
    const anchors = [...content.matchAll(/<a\b([^>]*)>/gi)];
    for (const anchorMatch of anchors) {
      const attrs = anchorMatch[1];
      const hrefMatch = attrs.match(/\bhref\s*=\s*"([^"]+)"/i);
      if (!hrefMatch) continue;
      const href = hrefMatch[1];
      if (/^https?:\/\//i.test(href)) {
        check(href.startsWith("https://"), `dist/${file} external link must use HTTPS: ${href}`);
        if (/\btarget\s*=\s*"_blank"/i.test(attrs)) {
          check(/\brel\s*=\s*"[^"]*noopener[^"]*"/i.test(attrs), `dist/${file} external _blank link missing rel="noopener": ${href}`);
        }
      } else if (!href.startsWith("#") && !href.startsWith("mailto:")) {
        const [relPath, hash] = href.split("#");
        const targetPath = resolveDistAsset(relPath);
        check(fs.existsSync(targetPath), `dist/${file} broken internal link: ${href}`);
        if (hash && fs.existsSync(targetPath) && targetPath.endsWith(".html")) {
          const targetHtml = readUtf8(targetPath);
          check(targetHtml.includes(`id="${hash}"`), `dist/${file} broken anchor #${hash} in ${relPath}`);
        }
      } else if (href.startsWith("#")) {
        const hash = href.slice(1);
        check(content.includes(`id="${hash}"`), `dist/${file} broken same-page anchor #${hash}`);
      }
    }
  }

  // Required Stage 1 copy & disclosures on built index.html
  const indexHtml = readUtf8(path.join(DIST_DIR, "index.html"));
  const indexPlain = indexHtml.replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").toLowerCase();
  for (const phrase of [
    "hold to unlock",
    "skip",
    "earn your scroll.",
    "allow restricted settings",
    "three-dot menu",
    "same signing key",
    "best-effort",
    "does not prevent",
    "no health or medical claims",
    "sha-256",
    "health connect",
    "./privacy.html",
    "https://github.com/yusufcodes-india/earnreels"
  ]) {
    const haystack = phrase.startsWith("./") || phrase.startsWith("https://") ? indexHtml.toLowerCase() : indexPlain;
    check(haystack.includes(phrase), `dist/index.html missing required content: ${phrase}`);
  }

  // Check built CSS and JS files in dist/assets/
  const distAssetsDir = path.join(DIST_DIR, "assets");
  if (fs.existsSync(distAssetsDir)) {
    for (const file of fs.readdirSync(distAssetsDir)) {
      const full = path.join(distAssetsDir, file);
      if (file.endsWith(".css") || file.endsWith(".js")) {
        discoveredAssetPaths.add(`/assets/${file}`);
      }
      if (file.endsWith(".css")) {
        const css = readUtf8(full);
        check(!/https?:\/\//i.test(css), `Built CSS ${file} must not reference external URLs`);
        check(!/url\(["']?data:/i.test(css), `Built CSS ${file} must not inline data: URIs`);
        for (const urlMatch of css.matchAll(/url\(["']?([^"')]+)["']?\)/gi)) {
          const resolved = resolveDistAsset(urlMatch[1]);
          check(fs.existsSync(resolved), `Built CSS ${file} broken url() asset: ${urlMatch[1]}`);
        }
      } else if (file.endsWith(".js")) {
        const js = readUtf8(full);
        check(!/fonts\.googleapis|cdn\.|unpkg\.com|jsdelivr/i.test(js), `Built JS ${file} must not reference external CDNs`);
      }
    }
  }

  return discoveredAssetPaths;
}

async function verifyStoryScenes() {
  const storyJs = readUtf8(path.join(WEB_DIR, "src", "story.js"));
  for (const sceneId of ["focus", "steps", "sleep", "wallet"]) {
    check(storyJs.includes(`id: "${sceneId}"`), `story.js missing scene '${sceneId}'`);
  }
  check(storyJs.includes("gsap.matchMedia()"), "story.js must use gsap.matchMedia()");
  check(storyJs.includes("prefers-reduced-motion: reduce"), "story.js must include reduced-motion matchMedia branch");
  check(storyJs.includes("gsap.ticker.add"), "story.js must drive updates through GSAP ticker");
}

async function verifyConfigValidationLogic() {
  const configMod = await import(path.join(WEB_DIR, "src", "config.js"));
  const appConfig = configMod;
  const emptyConfig = JSON.parse(readUtf8(path.join(PUBLIC_DIR, "site.config.json")));
  check(
    configMod.isReleaseAvailable(emptyConfig) === false,
    "Default empty site.config.json should report release unavailable"
  );
  check(
    configMod.isValidReleaseUrl("https://github.com/yusufcodes-india/Earnreels/releases/download/v1.0/EarnReels-v1.0.apk") === true,
    "Valid GitHub Release asset URL rejected"
  );
  check(
    configMod.isValidReleaseUrl("https://evil.example.com/EarnReels.apk") === false,
    "Untrusted APK download URL must be rejected"
  );
  check(configMod.isValidSha256("a".repeat(64)) === true, "Valid 64-hex SHA-256 rejected");
  check(configMod.isValidSha256("not-a-hash") === false, "Invalid SHA-256 accepted");
  check(appConfig.isValidCertFingerprint("AA:".repeat(31) + "BB") === true, "Valid colon-separated SHA-256 cert fingerprint rejected");
}

async function verifyCapabilityGateLogic() {
  const caps = await import(path.join(WEB_DIR, "src", "capabilities.js"));
  check(caps.canEnable3D({ reducedMotion: true, hasWebGL2: true, cores: 8, memory: 8 }).allowed === false, "3D must disable on reduced motion");
  check(caps.canEnable3D({ reducedMotion: false, hasWebGL2: false, cores: 8, memory: 8 }).allowed === false, "3D must disable without WebGL2");
  check(caps.canEnable3D({ reducedMotion: false, hasWebGL2: true, cores: 2, memory: 8 }).allowed === false, "3D must disable on < 4 CPU cores");
  check(caps.canEnable3D({ reducedMotion: false, hasWebGL2: true, cores: 8, memory: 2 }).allowed === false, "3D must disable on < 4 GB memory");
  check(caps.canEnable3D({ reducedMotion: false, hasWebGL2: true, cores: 8, memory: 8 }).allowed === true, "3D should enable on capable desktop");
  check(caps.computeMaxPixelRatio(false, 3) === 2, "Desktop DPR must cap at 2");
  check(caps.computeMaxPixelRatio(true, 3) === 1.5, "Phone DPR must cap at 1.5");
}

async function verifyDistHttpWithCsp(headersMap, extraPaths) {
  const mimeTypes = {
    ".html": "text/html; charset=utf-8",
    ".css": "text/css; charset=utf-8",
    ".js": "application/javascript; charset=utf-8",
    ".json": "application/json; charset=utf-8",
    ".svg": "image/svg+xml",
    ".woff2": "font/woff2"
  };

  const server = http.createServer((req, res) => {
    const reqUrl = (req.url || "/").split("?")[0];
    const rel = reqUrl === "/" ? "index.html" : reqUrl.replace(/^\/+/, "");
    const filePath = path.resolve(DIST_DIR, rel);
    if (!filePath.startsWith(DIST_DIR) || !fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
      res.writeHead(404);
      res.end("Not Found");
      return;
    }
    const ext = path.extname(filePath);
    for (const [k, v] of headersMap.entries()) {
      res.setHeader(k, v);
    }
    res.writeHead(200, { "Content-Type": mimeTypes[ext] || "application/octet-stream" });
    fs.createReadStream(filePath).pipe(res);
  });

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    const paths = new Set([
      "/",
      "/index.html",
      "/privacy.html",
      "/site.config.json",
      "/assets/icon.svg",
      "/assets/hero-fallback.svg",
      "/fonts/inter-latin-400-normal.woff2",
      ...extraPaths
    ]);
    for (const p of paths) {
      const resp = await fetch(baseUrl + p);
      check(resp.status === 200, `Production dist HTTP check failed for ${p}: status ${resp.status}`);
      const csp = resp.headers.get("content-security-policy") || "";
      check(csp.includes("default-src 'self'"), `Missing CSP header on HTTP response for ${p}`);
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

async function main() {
  runViteBuild();
  verifyRequiredFiles();
  verifyGitignore();
  verifyConfigMatchesGradle();
  const headersMap = verifyVercelSecurityHeaders();
  const extraPaths = verifyDistAssetsAndHtml();
  await verifyConfigValidationLogic();
  await verifyCapabilityGateLogic();
  await verifyStoryScenes();
  await verifyDistHttpWithCsp(headersMap, extraPaths);

  if (failures.length > 0) {
    console.error("Web verification FAILED:");
    for (const msg of failures) {
      console.error(` - ${msg}`);
    }
    process.exit(1);
  }

  console.log("Web verification PASSED: Vite dist build, assetsInlineLimit=0, links, strict CSP headers, .gitignore, config sync, and fallback logic verified.");
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
