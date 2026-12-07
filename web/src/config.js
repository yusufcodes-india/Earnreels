const RELEASE_PREFIX = "https://github.com/yusufcodes-india/Earnreels/releases/download/";

export function isValidReleaseUrl(url) {
  return (
    typeof url === "string" &&
    url.startsWith(RELEASE_PREFIX) &&
    url.length > RELEASE_PREFIX.length &&
    !/\s/.test(url)
  );
}

export function isValidSha256(value) {
  return typeof value === "string" && /^[a-fA-F0-9]{64}$/.test(value.trim());
}

export function isValidCertFingerprint(value) {
  if (typeof value !== "string") return false;
  const trimmed = value.trim();
  return /^([a-fA-F0-9]{2}:){31}[a-fA-F0-9]{2}$/.test(trimmed) || isValidSha256(trimmed);
}

function hasText(value) {
  return typeof value === "string" && value.trim().length > 0;
}

export function isReleaseAvailable(config) {
  if (!config || typeof config !== "object") return false;
  return (
    hasText(config.version) &&
    typeof config.versionCode === "number" &&
    hasText(config.tag) &&
    hasText(config.apkFileName) &&
    hasText(config.fileSize) &&
    hasText(config.releaseDate) &&
    isValidReleaseUrl(config.apkUrl) &&
    isValidSha256(config.sha256) &&
    isValidCertFingerprint(config.certificateSha256)
  );
}

function setText(id, value) {
  const el = document.getElementById(id);
  if (el) {
    el.textContent = value;
  }
}

function setCopyButtonState(button, enabled, valueToCopy) {
  if (!button) return;
  button.disabled = !enabled;
  if (enabled) {
    button.setAttribute("data-copy-value", valueToCopy);
  } else {
    button.removeAttribute("data-copy-value");
  }
}

function applyUnavailableState(config) {
  const versionText = config && hasText(config.version)
    ? `${config.version}${typeof config.versionCode === "number" ? ` (${config.versionCode})` : ""}`
    : "Pending";
  const minAndroid = config && hasText(config.minAndroid) ? config.minAndroid : "Android 10 (API 29)";

  setText("meta-version", versionText);
  setText("meta-size", "Not published yet");
  setText("meta-date", "No release available yet");
  setText("meta-android", minAndroid);

  setText("dl-version", versionText);
  setText("dl-size", "Not published yet");
  setText("dl-date", "No release available yet");

  for (const id of ["download-apk-link", "dl-card-link"]) {
    const link = document.getElementById(id);
    if (link) {
      link.hidden = true;
      link.removeAttribute("href");
    }
  }
  for (const id of ["download-apk-disabled", "dl-card-disabled"]) {
    const btn = document.getElementById(id);
    if (btn) btn.hidden = false;
  }

  const banner = document.getElementById("release-unavailable-banner");
  if (banner) banner.hidden = false;

  setText("apk-sha256-value", "No release available yet");
  setText("cert-sha256-value", "No release available yet");
  setText("verify-command-example", "sha256sum EarnReels-v<version>.apk");

  setCopyButtonState(document.getElementById("copy-apk-sha256"), false, "");
  setCopyButtonState(document.getElementById("copy-cert-sha256"), false, "");
}

function applyReleaseState(config) {
  const versionLabel = `${config.version} (${config.versionCode})`;
  const minAndroid = hasText(config.minAndroid) ? config.minAndroid : "Android 10 (API 29)";

  setText("meta-version", versionLabel);
  setText("meta-size", config.fileSize);
  setText("meta-date", config.releaseDate);
  setText("meta-android", minAndroid);

  setText("dl-version", versionLabel);
  setText("dl-size", config.fileSize);
  setText("dl-date", config.releaseDate);

  for (const id of ["download-apk-link", "dl-card-link"]) {
    const link = document.getElementById(id);
    if (link) {
      link.href = config.apkUrl;
      link.textContent = `Download APK (v${config.version})`;
      link.hidden = false;
    }
  }
  for (const id of ["download-apk-disabled", "dl-card-disabled"]) {
    const btn = document.getElementById(id);
    if (btn) btn.hidden = true;
  }

  const banner = document.getElementById("release-unavailable-banner");
  if (banner) banner.hidden = true;

  setText("apk-sha256-value", config.sha256);
  setText("cert-sha256-value", config.certificateSha256);
  setText("verify-command-example", `sha256sum ${config.apkFileName}`);

  setCopyButtonState(document.getElementById("copy-apk-sha256"), true, config.sha256);
  setCopyButtonState(document.getElementById("copy-cert-sha256"), true, config.certificateSha256);
}

function applyRollbackState(config) {
  const rollbackBox = document.getElementById("rollback-box");
  const rollbackLink = document.getElementById("rollback-link");
  const rollbackMeta = document.getElementById("rollback-meta");

  const prev = config && config.previousRelease;
  if (prev && hasText(prev.version) && isValidReleaseUrl(prev.apkUrl) && isValidSha256(prev.sha256)) {
    if (rollbackLink) {
      rollbackLink.href = prev.apkUrl;
      rollbackLink.textContent = `Download previous release v${prev.version}`;
    }
    if (rollbackMeta) {
      const datePart = hasText(prev.releaseDate) ? ` (${prev.releaseDate})` : "";
      rollbackMeta.textContent = `SHA-256: ${prev.sha256}${datePart}`;
    }
    if (rollbackBox) rollbackBox.hidden = false;
  } else if (rollbackBox) {
    rollbackBox.hidden = true;
  }
}

function setupCopyButtons() {
  const statusEl = document.getElementById("copy-status");
  const buttons = document.querySelectorAll("[data-copy-target]");
  buttons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const value = btn.getAttribute("data-copy-value");
      if (!value) return;
      const label = btn.getAttribute("data-copy-label") || "Value";
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(value).then(
          () => {
            if (statusEl) statusEl.textContent = `${label} copied to clipboard.`;
          },
          () => {
            if (statusEl) statusEl.textContent = "Copy unavailable. Select the text manually.";
          }
        );
      } else if (statusEl) {
        statusEl.textContent = "Clipboard API unavailable. Select the text manually.";
      }
    });
  });
}

export function initConfig() {
  setupCopyButtons();

  return fetch("/site.config.json", { cache: "no-store" })
    .then((response) => {
      if (!response.ok) throw new Error("Config request failed");
      return response.json();
    })
    .then((config) => {
      if (isReleaseAvailable(config)) {
        applyReleaseState(config);
      } else {
        applyUnavailableState(config);
      }
      applyRollbackState(config);
    })
    .catch(() => {
      applyUnavailableState(null);
      applyRollbackState(null);
    });
}
