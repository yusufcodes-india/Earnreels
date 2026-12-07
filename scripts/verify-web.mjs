#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import http from "node:http";
import { fileURLToPath } from "node:url";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const ROOT_DIR = path.resolve(__dirname, "..");
const WEB_DIR = path.join(ROOT_DIR, "web");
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

function verifyRequiredFiles() {
  const required = [
    "index.html",
    "privacy.html",
    "styles.css",
    "app.js",
    "site.config.json",
    "vercel.json",
    "assets/icon.svg",
    "fonts/inter-latin-400-normal.woff2",
    "fonts/inter-latin-500-normal.woff2",
    "fonts/inter-latin-600-normal.woff2",
    "fonts/inter-latin-700-normal.woff2"
  ];
  for (const rel of required) {
    check(fs.existsSync(path.join(WEB_DIR, rel)), `Missing required web file: web/${rel}`);
  }
}

function verifyGitignore() {
  const gitignore = readUtf8(GITIGNORE_FILE).split(/\r?\n/).map((l) => l.trim());
  for (const pattern of ["*.jks", "*.keystore", "keystore.properties"]) {
    check(gitignore.includes(pattern), `.gitignore must ignore ${pattern}`);
  }
}

function verifyConfigMatchesGradle() {
  const gradle = readUtf8(GRADLE_FILE);
  const versionNameMatch = gradle.match(/versionName\s*=\s*"([^"]+)"/);
  const versionCodeMatch = gradle.match(/versionCode\s*=\s*(\d+)/);
  check(versionNameMatch && versionCodeMatch, "Could not parse versionName/versionCode from app/build.gradle.kts");

  const config = JSON.parse(readUtf8(path.join(WEB_DIR, "site.config.json")));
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

  // Ensure no APK binaries are bundled in web/
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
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
  check(Array.isArray(vercel.headers) && vercel.headers.length > 0, "web/vercel.json must define headers");

  const allHeaders = new Map();
  for (const rule of vercel.headers || []) {
    for (const h of rule.headers || []) {
      allHeaders.set(h.key.toLowerCase(), h.value);
    }
  }

  const csp = allHeaders.get("content-security-policy") || "";
  check(csp.includes("default-src 'self'"), "CSP must include default-src 'self'");
  check(!csp.includes("'unsafe-inline'"), "CSP must not allow 'unsafe-inline'");
  check(!/https?:\/\//i.test(csp), "CSP must not reference external CDN origins");
  check(allHeaders.get("x-content-type-options") === "nosniff", "Missing X-Content-Type-Options: nosniff");
  check(Boolean(allHeaders.get("referrer-policy")), "Missing Referrer-Policy header");
  check(Boolean(allHeaders.get("permissions-policy")), "Missing Permissions-Policy header");

  return allHeaders;
}

function verifyHtmlAndCss() {
  const htmlFiles = ["index.html", "privacy.html"];
  for (const file of htmlFiles) {
    const filePath = path.join(WEB_DIR, file);
    const content = readUtf8(filePath);

    // Forbid inline scripts, inline styles, and inline event handlers under strict CSP
    check(!/<script(?![^>]*\bsrc=)/i.test(content), `${file} must not contain inline <script> blocks`);
    check(!/\sstyle\s*=/i.test(content), `${file} must not contain inline style= attributes`);
    check(!/\son[a-z]+\s*=/i.test(content), `${file} must not contain inline event handlers`);

    // Forbid external script/stylesheet/font/img resources
    const resourceAttrs = [...content.matchAll(/<(?:script|link|img)\b[^>]*\b(?:src|href)\s*=\s*"([^"]+)"/gi)];
    for (const match of resourceAttrs) {
      const target = match[1];
      check(!/^https?:\/\//i.test(target) && !target.startsWith("//"), `${file} loads external asset URL: ${target}`);
      if (!target.startsWith("#")) {
        const resolved = path.resolve(WEB_DIR, target.split("#")[0]);
        check(fs.existsSync(resolved), `${file} broken local asset reference: ${target}`);
      }
    }

    // Check internal <a href="..."> links and external link safety
    const anchors = [...content.matchAll(/<a\b([^>]*)>/gi)];
    for (const anchorMatch of anchors) {
      const attrs = anchorMatch[1];
      const hrefMatch = attrs.match(/\bhref\s*=\s*"([^"]+)"/i);
      if (!hrefMatch) continue;
      const href = hrefMatch[1];
      if (/^https?:\/\//i.test(href)) {
        check(href.startsWith("https://"), `${file} external link must use HTTPS: ${href}`);
        if (/\btarget\s*=\s*"_blank"/i.test(attrs)) {
          check(/\brel\s*=\s*"[^"]*noopener[^"]*"/i.test(attrs), `${file} external _blank link missing rel="noopener": ${href}`);
        }
      } else if (!href.startsWith("#") && !href.startsWith("mailto:")) {
        const [relPath, hash] = href.split("#");
        const targetPath = path.resolve(WEB_DIR, relPath);
        check(fs.existsSync(targetPath), `${file} broken internal link: ${href}`);
        if (hash && fs.existsSync(targetPath) && targetPath.endsWith(".html")) {
          const targetHtml = readUtf8(targetPath);
          check(targetHtml.includes(`id="${hash}"`), `${file} broken anchor #${hash} in ${relPath}`);
        }
      } else if (href.startsWith("#")) {
        const hash = href.slice(1);
        check(content.includes(`id="${hash}"`), `${file} broken same-page anchor #${hash}`);
      }
    }
  }

  // Required content checks on index.html (strip HTML tags so inline emphasis doesn't split phrases)
  const indexHtml = readUtf8(path.join(WEB_DIR, "index.html"));
  const indexPlainText = indexHtml.replace(/<[^>]+>/g, " ").replace(/\s+/g, " ");
  const requiredPhrases = [
    "Allow restricted settings",
    "three-dot menu",
    "same signing key",
    "best-effort",
    "does not prevent",
    "No health or medical claims",
    "SHA-256",
    "Health Connect",
    "./privacy.html",
    "https://github.com/yusufcodes-india/Earnreels"
  ];
  for (const phrase of requiredPhrases) {
    const haystack = phrase.startsWith("./") || phrase.startsWith("https://") ? indexHtml : indexPlainText;
    check(haystack.toLowerCase().includes(phrase.toLowerCase()), `index.html missing required content: ${phrase}`);
  }

  // Check CSS font references are strictly local
  const css = readUtf8(path.join(WEB_DIR, "styles.css"));
  check(!/https?:\/\//i.test(css), "styles.css must not contain external URLs");
  for (const urlMatch of css.matchAll(/url\(["']?([^"')]+)["']?\)/gi)) {
    const assetPath = path.resolve(WEB_DIR, urlMatch[1]);
    check(fs.existsSync(assetPath), `styles.css broken url() asset: ${urlMatch[1]}`);
  }

  // Check app.js has no external CDN URLs other than the GitHub repo URL prefix
  const appJs = readUtf8(path.join(WEB_DIR, "app.js"));
  check(!/fonts\.googleapis|cdn\.|unpkg\.com|jsdelivr/i.test(appJs), "app.js must not reference external CDNs");
}

function verifyAppJsBehavior() {
  const appLogic = require(path.join(WEB_DIR, "app.js"));
  const emptyConfig = JSON.parse(readUtf8(path.join(WEB_DIR, "site.config.json")));
  check(
    appLogic.isReleaseAvailable(emptyConfig) === false,
    "Default empty site.config.json should report release unavailable"
  );
  check(
    appLogic.isValidReleaseUrl("https://github.com/yusufcodes-india/Earnreels/releases/download/v1.0/EarnReels-v1.0.apk") === true,
    "Valid GitHub Release asset URL rejected"
  );
  check(
    appLogic.isValidReleaseUrl("https://evil.example.com/EarnReels.apk") === false,
    "Untrusted APK download URL must be rejected"
  );
  check(appLogic.isValidSha256("a".repeat(64)) === true, "Valid 64-hex SHA-256 rejected");
  check(appLogic.isValidSha256("not-a-hash") === false, "Invalid SHA-256 accepted");
  check(
    appLogic.isValidCertFingerprint(("AA:".repeat(31) + "BB")) === true,
    "Valid colon-separated SHA-256 cert fingerprint rejected"
  );
}

async function verifyLocalHttpServing(headersMap) {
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
    const filePath = path.resolve(WEB_DIR, rel);
    if (!filePath.startsWith(WEB_DIR) || !fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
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
    const paths = [
      "/",
      "/index.html",
      "/privacy.html",
      "/styles.css",
      "/app.js",
      "/site.config.json",
      "/assets/icon.svg",
      "/fonts/inter-latin-400-normal.woff2"
    ];
    for (const p of paths) {
      const resp = await fetch(baseUrl + p);
      check(resp.status === 200, `Local HTTP check failed for ${p}: status ${resp.status}`);
      check(
        (resp.headers.get("content-security-policy") || "").includes("default-src 'self'"),
        `Missing CSP header on HTTP response for ${p}`
      );
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

async function main() {
  verifyRequiredFiles();
  verifyGitignore();
  verifyConfigMatchesGradle();
  const headersMap = verifyVercelSecurityHeaders();
  verifyHtmlAndCss();
  verifyAppJsBehavior();
  await verifyLocalHttpServing(headersMap);

  if (failures.length > 0) {
    console.error("Web verification FAILED:");
    for (const msg of failures) {
      console.error(` - ${msg}`);
    }
    process.exit(1);
  }

  console.log("Web verification PASSED: assets, links, CSP headers, .gitignore, config sync, and fallback behavior verified.");
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
