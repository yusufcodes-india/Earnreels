#!/usr/bin/env bash
set -euo pipefail

# EarnReels signed APK release script.
# Order:
#   1. Load signing secrets from env vars or gitignored keystore.properties (never print/commit)
#   2. Verify release keystore certificate (reject debug keys)
#   3. Build & sign release APK
#   4. Verify APK signature with apksigner & match release cert
#   5. Compute APK SHA-256, cert fingerprint, and file size
#   6. Create GitHub Release & upload APK asset
#   7. Verify release asset URL returns HTTP 200 and downloaded SHA-256 matches
#   8. Only then update web/site.config.json (preserving previousRelease for rollback)

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

REPO_SLUG="yusufcodes-india/Earnreels"
SITE_CONFIG_PATH="$ROOT_DIR/web/public/site.config.json"
BUILD_GRADLE_PATH="$ROOT_DIR/app/build.gradle.kts"
KEYSTORE_PROPS_PATH="$ROOT_DIR/keystore.properties"
RELEASE_OUT_DIR="$ROOT_DIR/release-out"

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

# 0. Verify .gitignore safety and ensure keystore files are untracked
for pattern in '*.jks' '*.keystore' 'keystore.properties'; do
  if ! grep -Fxq "$pattern" "$ROOT_DIR/.gitignore"; then
    fail ".gitignore is missing required ignore rule: $pattern"
  fi
done

if git ls-files --error-unmatch keystore.properties >/dev/null 2>&1; then
  fail "keystore.properties is tracked in Git! Untrack and rotate your key immediately."
fi

# 1. Read signing values from env vars or gitignored keystore.properties
read_prop() {
  local key="$1"
  if [[ -f "$KEYSTORE_PROPS_PATH" ]]; then
    awk -F= -v k="$key" '$1 == k {sub(/^[^=]*=/, ""); print; exit}' "$KEYSTORE_PROPS_PATH" | tr -d '\r'
  fi
}

export EARNREELS_KEYSTORE_PATH="${EARNREELS_KEYSTORE_PATH:-$(read_prop storeFile)}"
export EARNREELS_KEYSTORE_PASSWORD="${EARNREELS_KEYSTORE_PASSWORD:-$(read_prop storePassword)}"
export EARNREELS_KEY_ALIAS="${EARNREELS_KEY_ALIAS:-$(read_prop keyAlias)}"
export EARNREELS_KEY_PASSWORD="${EARNREELS_KEY_PASSWORD:-$(read_prop keyPassword)}"

missing=()
[[ -n "${EARNREELS_KEYSTORE_PATH:-}" ]] || missing+=("EARNREELS_KEYSTORE_PATH / storeFile")
[[ -n "${EARNREELS_KEYSTORE_PASSWORD:-}" ]] || missing+=("EARNREELS_KEYSTORE_PASSWORD / storePassword")
[[ -n "${EARNREELS_KEY_ALIAS:-}" ]] || missing+=("EARNREELS_KEY_ALIAS / keyAlias")
[[ -n "${EARNREELS_KEY_PASSWORD:-}" ]] || missing+=("EARNREELS_KEY_PASSWORD / keyPassword")

if (( ${#missing[@]} > 0 )); then
  fail "Missing signing configuration: ${missing[*]}. Set EARNREELS_* environment variables or create a gitignored keystore.properties file."
fi

[[ -f "$EARNREELS_KEYSTORE_PATH" ]] || fail "Keystore file not found at configured path."

# 2. Extract versionName and versionCode from app/build.gradle.kts
VERSION_NAME="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' "$BUILD_GRADLE_PATH" | head -n1)"
VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$BUILD_GRADLE_PATH" | head -n1)"

[[ -n "$VERSION_NAME" && -n "$VERSION_CODE" ]] || fail "Could not parse versionName / versionCode from app/build.gradle.kts"

TAG="${1:-v${VERSION_NAME}}"
APK_FILE_NAME="EarnReels-${TAG}.apk"
RELEASE_DATE="$(date -u +%Y-%m-%d)"

# Locate Android SDK build-tools (apksigner)
SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK_DIR" && -f "$ROOT_DIR/local.properties" ]]; then
  SDK_DIR="$(awk -F= '$1 == "sdk.dir" {sub(/^[^=]*=/, ""); print; exit}' "$ROOT_DIR/local.properties" | tr -d '\r')"
fi

APKSIGNER="$(command -v apksigner || true)"
if [[ -z "$APKSIGNER" && -n "$SDK_DIR" && -d "$SDK_DIR/build-tools" ]]; then
  APKSIGNER="$(find "$SDK_DIR/build-tools" -maxdepth 2 -name apksigner -type f | sort -V | tail -n1 || true)"
fi
[[ -n "$APKSIGNER" && -x "$APKSIGNER" ]] || fail "apksigner not found. Set ANDROID_HOME / ANDROID_SDK_ROOT or add Android build-tools to PATH."

command -v keytool >/dev/null 2>&1 || fail "keytool not found in PATH."

# Verify keystore certificate via keytool (without printing secrets) and reject debug certificates
KEYTOOL_OUT="$(keytool -list -v -keystore "$EARNREELS_KEYSTORE_PATH" -alias "$EARNREELS_KEY_ALIAS" -storepass:env EARNREELS_KEYSTORE_PASSWORD 2>/dev/null)" \
  || fail "Failed to read alias '$EARNREELS_KEY_ALIAS' from keystore. Verify alias and password."

if echo "$KEYTOOL_OUT" | grep -qi "CN=Android Debug"; then
  fail "Keystore certificate uses 'CN=Android Debug'. Debug keys are forbidden for releases."
fi

EXPECTED_CERT_SHA256="$(echo "$KEYTOOL_OUT" | sed -nE 's/^[[:space:]]*SHA256:[[:space:]]*([0-9A-Fa-f:]+).*/\1/p' | head -n1 | tr '[:lower:]' '[:upper:]')"
[[ -n "$EXPECTED_CERT_SHA256" ]] || fail "Could not extract SHA256 certificate fingerprint from release keystore."

# 3. Build & sign release APK
echo "Building and signing release APK for ${TAG} (versionCode ${VERSION_CODE})..."
./gradlew --no-daemon testDebugUnitTest lintDebug assembleRelease

RAW_APK="$ROOT_DIR/app/build/outputs/apk/release/app-release.apk"
[[ -f "$RAW_APK" ]] || fail "Expected signed release APK not found at $RAW_APK"

mkdir -p "$RELEASE_OUT_DIR"
BUILT_APK="$RELEASE_OUT_DIR/$APK_FILE_NAME"
cp "$RAW_APK" "$BUILT_APK"

# 4. Verify signature with apksigner and ensure release cert (never debug)
APKSIGNER_OUT="$("$APKSIGNER" verify --print-certs "$BUILT_APK" 2>&1)" || fail "apksigner verification failed: $APKSIGNER_OUT"

if echo "$APKSIGNER_OUT" | grep -qi "CN=Android Debug"; then
  fail "APK is signed with Android Debug key. Aborting."
fi

APK_CERT_HEX="$(echo "$APKSIGNER_OUT" | sed -nE 's/.*SHA-256 digest:[[:space:]]*([0-9A-Fa-f]+).*/\1/p' | head -n1 | tr '[:lower:]' '[:upper:]')"
EXPECTED_CERT_HEX="$(echo "$EXPECTED_CERT_SHA256" | tr -d ':')"
[[ -n "$APK_CERT_HEX" && "$APK_CERT_HEX" == "$EXPECTED_CERT_HEX" ]] \
  || fail "APK signing certificate does not match the configured release keystore."

# 5. Compute APK SHA-256 and human-readable file size
compute_sha256() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$1" | awk '{print $1}'
  else
    shasum -a 256 "$1" | awk '{print $1}'
  fi
}

APK_SHA256="$(compute_sha256 "$BUILT_APK")"
APK_BYTES="$(wc -c < "$BUILT_APK" | tr -d ' ')"
APK_SIZE_MB="$(awk -v b="$APK_BYTES" 'BEGIN { printf "%.1f MB", b / 1048576 }')"
ASSET_URL="https://github.com/${REPO_SLUG}/releases/download/${TAG}/${APK_FILE_NAME}"

echo "Verified release APK signature."
echo "APK SHA-256: $APK_SHA256"
echo "Cert SHA-256: $EXPECTED_CERT_SHA256"
echo "Size: $APK_SIZE_MB ($APK_BYTES bytes)"

# 6. Create GitHub Release and upload APK asset
TOKEN="${GH_TOKEN:-${GITHUB_TOKEN:-}}"

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  if gh release view "$TAG" --repo "$REPO_SLUG" >/dev/null 2>&1; then
    gh release upload "$TAG" "$BUILT_APK" --repo "$REPO_SLUG" --clobber
  else
    gh release create "$TAG" "$BUILT_APK" \
      --repo "$REPO_SLUG" \
      --title "EarnReels ${TAG}" \
      --notes "Signed release APK for EarnReels ${VERSION_NAME} (versionCode ${VERSION_CODE})."
  fi
elif [[ -n "$TOKEN" ]]; then
  AUTH_HEADER="Authorization: Bearer ${TOKEN}"
  RELEASE_JSON="$TMP_DIR/release.json"
  HTTP_CODE="$(curl -sS -o "$RELEASE_JSON" -w "%{http_code}" \
    -H "$AUTH_HEADER" \
    -H "Accept: application/vnd.github+json" \
    "https://api.github.com/repos/${REPO_SLUG}/releases/tags/${TAG}")"

  if [[ "$HTTP_CODE" == "404" ]]; then
    CREATE_PAYLOAD="$TMP_DIR/create.json"
    node -e '
      const fs = require("fs");
      fs.writeFileSync(process.argv[1], JSON.stringify({
        tag_name: process.argv[2],
        name: "EarnReels " + process.argv[2],
        body: "Signed release APK for EarnReels " + process.argv[3] + " (versionCode " + process.argv[4] + ").",
        draft: false,
        prerelease: false
      }));
    ' "$CREATE_PAYLOAD" "$TAG" "$VERSION_NAME" "$VERSION_CODE"

    HTTP_CODE="$(curl -sS -o "$RELEASE_JSON" -w "%{http_code}" \
      -X POST \
      -H "$AUTH_HEADER" \
      -H "Accept: application/vnd.github+json" \
      -H "Content-Type: application/json" \
      --data-binary "@$CREATE_PAYLOAD" \
      "https://api.github.com/repos/${REPO_SLUG}/releases")"
    [[ "$HTTP_CODE" == "201" ]] || fail "Failed to create GitHub release (HTTP $HTTP_CODE)."
  elif [[ "$HTTP_CODE" != "200" ]]; then
    fail "Failed querying GitHub release (HTTP $HTTP_CODE)."
  fi

  UPLOAD_URL_BASE="$(node -e '
    const data = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
    console.log((data.upload_url || "").replace(/\{.*\}/, ""));
  ' "$RELEASE_JSON")"
  [[ -n "$UPLOAD_URL_BASE" ]] || fail "GitHub release response missing upload_url."

  EXISTING_ASSET_ID="$(node -e '
    const data = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
    const match = (data.assets || []).find(a => a.name === process.argv[2]);
    if (match) console.log(match.id);
  ' "$RELEASE_JSON" "$APK_FILE_NAME")"

  if [[ -n "$EXISTING_ASSET_ID" ]]; then
    curl -fsS -X DELETE -H "$AUTH_HEADER" -H "Accept: application/vnd.github+json" \
      "https://api.github.com/repos/${REPO_SLUG}/releases/assets/${EXISTING_ASSET_ID}" >/dev/null
  fi

  UPLOAD_HTTP="$(curl -sS -o "$TMP_DIR/upload.json" -w "%{http_code}" \
    -X POST \
    -H "$AUTH_HEADER" \
    -H "Content-Type: application/vnd.android.package-archive" \
    --data-binary "@$BUILT_APK" \
    "${UPLOAD_URL_BASE}?name=${APK_FILE_NAME}")"
  [[ "$UPLOAD_HTTP" == "201" ]] || fail "Failed uploading APK asset to GitHub release (HTTP $UPLOAD_HTTP)."
else
  fail "Neither authenticated 'gh' CLI nor GH_TOKEN/GITHUB_TOKEN is available to create the GitHub Release. site.config.json was not modified."
fi

# 7. Verify uploaded asset URL responds with HTTP 200 and downloaded SHA-256 matches
DOWNLOADED_APK="$TMP_DIR/downloaded.apk"
VERIFY_HTTP="$(curl -fsSL -o "$DOWNLOADED_APK" -w "%{http_code}" "$ASSET_URL" || true)"
[[ "$VERIFY_HTTP" == "200" ]] || fail "Uploaded APK URL check failed (expected HTTP 200, got ${VERIFY_HTTP:-error}) for $ASSET_URL. site.config.json was not modified."

DOWNLOADED_SHA256="$(compute_sha256 "$DOWNLOADED_APK")"
[[ "$DOWNLOADED_SHA256" == "$APK_SHA256" ]] \
  || fail "Downloaded APK SHA-256 ($DOWNLOADED_SHA256) does not match local APK ($APK_SHA256). site.config.json was not modified."

echo "Verified GitHub Release asset download (HTTP 200) and SHA-256 match."

# 8. Update web/site.config.json atomically only after all prior steps pass
UPDATED_CONFIG="$TMP_DIR/site.config.json"
node -e '
  const fs = require("fs");
  const path = process.argv[1];
  const current = JSON.parse(fs.readFileSync(path, "utf8"));
  const nextVersion = process.argv[2];
  const nextVersionCode = Number(process.argv[3]);
  const nextTag = process.argv[4];
  const nextFile = process.argv[5];
  const nextUrl = process.argv[6];
  const nextSha = process.argv[7];
  const nextCert = process.argv[8];
  const nextSize = process.argv[9];
  const nextDate = process.argv[10];

  let previousRelease = current.previousRelease || {
    version: "", versionCode: null, tag: "", apkFileName: "",
    apkUrl: "", sha256: "", certificateSha256: "", fileSize: "", releaseDate: ""
  };

  if (current.apkUrl && current.sha256 && current.tag && current.tag !== nextTag) {
    previousRelease = {
      version: current.version || "",
      versionCode: current.versionCode ?? null,
      tag: current.tag || "",
      apkFileName: current.apkFileName || "",
      apkUrl: current.apkUrl || "",
      sha256: current.sha256 || "",
      certificateSha256: current.certificateSha256 || "",
      fileSize: current.fileSize || "",
      releaseDate: current.releaseDate || ""
    };
  }

  const updated = {
    appName: current.appName || "EarnReels",
    version: nextVersion,
    versionCode: nextVersionCode,
    tag: nextTag,
    apkFileName: nextFile,
    apkUrl: nextUrl,
    sha256: nextSha,
    certificateSha256: nextCert,
    fileSize: nextSize,
    releaseDate: nextDate,
    minAndroid: current.minAndroid || "Android 10 (API 29)",
    repositoryUrl: current.repositoryUrl || "https://github.com/yusufcodes-india/Earnreels",
    previousRelease
  };

  fs.writeFileSync(process.argv[11], JSON.stringify(updated, null, 2) + "\n");
' "$SITE_CONFIG_PATH" "$VERSION_NAME" "$VERSION_CODE" "$TAG" "$APK_FILE_NAME" "$ASSET_URL" "$APK_SHA256" "$EXPECTED_CERT_SHA256" "$APK_SIZE_MB" "$RELEASE_DATE" "$UPDATED_CONFIG"

mv "$UPDATED_CONFIG" "$SITE_CONFIG_PATH"
echo "Updated web/site.config.json for ${TAG}. Commit and push web/site.config.json to deploy to Vercel."
