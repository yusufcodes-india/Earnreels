#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SCREENSHOTS_DIR = path.resolve(__dirname, "..", "web", "public", "screenshots");
const REQUIRED_NAMES = ["focus", "steps", "sleep", "wallet"];
const ALLOWED_EXTS = [".png", ".webp"];
const MIN_BYTES = 1024;

function findValidScreenshot(baseName) {
  for (const ext of ALLOWED_EXTS) {
    const candidate = path.join(SCREENSHOTS_DIR, `${baseName}${ext}`);
    if (fs.existsSync(candidate)) {
      const stat = fs.statSync(candidate);
      if (stat.isFile() && stat.size >= MIN_BYTES) {
        return `${baseName}${ext}`;
      }
    }
  }
  return null;
}

const missing = [];
for (const name of REQUIRED_NAMES) {
  if (!findValidScreenshot(name)) {
    missing.push(`${name}.png (or .webp)`);
  }
}

if (missing.length > 0) {
  const isStrictProduction =
    process.env.VERCEL_ENV === "production" || process.env.REQUIRE_SCREENSHOTS === "1";

  const message =
    `Screenshot placeholder check: missing real EarnReels screenshots in web/public/screenshots/: ` +
    `${missing.join(", ")}.`;

  if (isStrictProduction) {
    console.error(`ERROR: ${message} Production builds fail while placeholders remain.`);
    process.exit(1);
  } else {
    console.warn(`WARNING: ${message} Placeholder frame will remain visible in local builds.`);
  }
} else {
  console.log("Screenshot check PASSED: all required real screenshots present.");
}
