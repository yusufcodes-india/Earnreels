(function () {
  "use strict";

  var RELEASE_PREFIX = "https://github.com/yusufcodes-india/Earnreels/releases/download/";

  function isValidReleaseUrl(url) {
    return (
      typeof url === "string" &&
      url.indexOf(RELEASE_PREFIX) === 0 &&
      url.length > RELEASE_PREFIX.length &&
      !/\s/.test(url)
    );
  }

  function isValidSha256(value) {
    return typeof value === "string" && /^[a-fA-F0-9]{64}$/.test(value.trim());
  }

  function isValidCertFingerprint(value) {
    if (typeof value !== "string") return false;
    var trimmed = value.trim();
    return /^([a-fA-F0-9]{2}:){31}[a-fA-F0-9]{2}$/.test(trimmed) || isValidSha256(trimmed);
  }

  function hasText(value) {
    return typeof value === "string" && value.trim().length > 0;
  }

  function isReleaseAvailable(config) {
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
    var el = document.getElementById(id);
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
    var versionText = config && hasText(config.version)
      ? config.version + (typeof config.versionCode === "number" ? " (" + config.versionCode + ")" : "")
      : "Pending";
    setText("meta-version", versionText);
    setText("meta-size", "Not published yet");
    setText("meta-date", "No release available yet");
    setText("meta-android", (config && hasText(config.minAndroid)) ? config.minAndroid : "Android 10 (API 29)");

    var downloadLink = document.getElementById("download-apk-link");
    var downloadDisabled = document.getElementById("download-apk-disabled");
    var unavailableBanner = document.getElementById("release-unavailable-banner");

    if (downloadLink) {
      downloadLink.hidden = true;
      downloadLink.removeAttribute("href");
    }
    if (downloadDisabled) {
      downloadDisabled.hidden = false;
    }
    if (unavailableBanner) {
      unavailableBanner.hidden = false;
    }

    setText("apk-sha256-value", "No release available yet");
    setText("cert-sha256-value", "No release available yet");
    setText("verify-command-example", "sha256sum EarnReels-v<version>.apk");

    setCopyButtonState(document.getElementById("copy-apk-sha256"), false, "");
    setCopyButtonState(document.getElementById("copy-cert-sha256"), false, "");
  }

  function applyReleaseState(config) {
    var versionLabel = config.version + " (" + config.versionCode + ")";
    setText("meta-version", versionLabel);
    setText("meta-size", config.fileSize);
    setText("meta-date", config.releaseDate);
    setText("meta-android", hasText(config.minAndroid) ? config.minAndroid : "Android 10 (API 29)");

    var downloadLink = document.getElementById("download-apk-link");
    var downloadDisabled = document.getElementById("download-apk-disabled");
    var unavailableBanner = document.getElementById("release-unavailable-banner");

    if (downloadLink) {
      downloadLink.href = config.apkUrl;
      downloadLink.textContent = "Download APK (v" + config.version + ")";
      downloadLink.hidden = false;
    }
    if (downloadDisabled) {
      downloadDisabled.hidden = true;
    }
    if (unavailableBanner) {
      unavailableBanner.hidden = true;
    }

    setText("apk-sha256-value", config.sha256);
    setText("cert-sha256-value", config.certificateSha256);
    setText("verify-command-example", "sha256sum " + config.apkFileName);

    setCopyButtonState(document.getElementById("copy-apk-sha256"), true, config.sha256);
    setCopyButtonState(document.getElementById("copy-cert-sha256"), true, config.certificateSha256);
  }

  function applyRollbackState(config) {
    var rollbackBox = document.getElementById("rollback-box");
    var rollbackLink = document.getElementById("rollback-link");
    var rollbackMeta = document.getElementById("rollback-meta");

    var prev = config && config.previousRelease;
    if (
      prev &&
      hasText(prev.version) &&
      isValidReleaseUrl(prev.apkUrl) &&
      isValidSha256(prev.sha256)
    ) {
      if (rollbackLink) {
        rollbackLink.href = prev.apkUrl;
        rollbackLink.textContent = "Download previous release v" + prev.version;
      }
      if (rollbackMeta) {
        var datePart = hasText(prev.releaseDate) ? " (" + prev.releaseDate + ")" : "";
        rollbackMeta.textContent = "SHA-256: " + prev.sha256 + datePart;
      }
      if (rollbackBox) {
        rollbackBox.hidden = false;
      }
    } else if (rollbackBox) {
      rollbackBox.hidden = true;
    }
  }

  function setupCopyButtons() {
    var statusEl = document.getElementById("copy-status");
    var buttons = document.querySelectorAll("[data-copy-target]");
    buttons.forEach(function (btn) {
      btn.addEventListener("click", function () {
        var value = btn.getAttribute("data-copy-value");
        if (!value) return;
        var label = btn.getAttribute("data-copy-label") || "Value";
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(value).then(
            function () {
              if (statusEl) statusEl.textContent = label + " copied to clipboard.";
            },
            function () {
              if (statusEl) statusEl.textContent = "Copy unavailable. Select the text manually.";
            }
          );
        } else if (statusEl) {
          statusEl.textContent = "Clipboard API unavailable. Select the text manually.";
        }
      });
    });
  }

  function init() {
    setupCopyButtons();

    fetch("./site.config.json", { cache: "no-store" })
      .then(function (response) {
        if (!response.ok) {
          throw new Error("Config request failed");
        }
        return response.json();
      })
      .then(function (config) {
        if (isReleaseAvailable(config)) {
          applyReleaseState(config);
        } else {
          applyUnavailableState(config);
        }
        applyRollbackState(config);
      })
      .catch(function () {
        applyUnavailableState(null);
        applyRollbackState(null);
      });
  }

  if (typeof window !== "undefined" && typeof document !== "undefined") {
    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", init);
    } else {
      init();
    }
  }

  if (typeof module !== "undefined" && module.exports) {
    module.exports = {
      isValidReleaseUrl: isValidReleaseUrl,
      isValidSha256: isValidSha256,
      isValidCertFingerprint: isValidCertFingerprint,
      isReleaseAvailable: isReleaseAvailable
    };
  }
})();
