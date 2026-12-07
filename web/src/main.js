import { initEntryGate } from "./gate.js";
import { initConfig } from "./config.js";
import { canEnable3D, collectEnvironmentCapabilities, isPhoneViewport } from "./capabilities.js";

let hero3DController = null;
let hero3DRequested = false;

function scheduleIdle(fn) {
  if (typeof window.requestIdleCallback === "function") {
    window.requestIdleCallback(fn, { timeout: 1200 });
  } else {
    window.setTimeout(fn, 250);
  }
}

function loadHero3DIfSupported() {
  if (hero3DRequested || hero3DController) return;
  const caps = collectEnvironmentCapabilities();
  const verdict = canEnable3D(caps);
  if (!verdict.allowed) return;

  hero3DRequested = true;
  import("./hero3d.js")
    .then(({ mountHero3D }) => {
      const stageEl = document.getElementById("hero-3d-stage");
      const canvasEl = document.getElementById("hero-canvas");
      const fallbackEl = document.getElementById("hero-fallback");
      const captionEl = document.getElementById("hero-visual-caption");
      hero3DController = mountHero3D({ stageEl, canvasEl, fallbackEl, captionEl });
    })
    .catch(() => {
      // Static hero-fallback.svg remains active if module load fails
    });
}

function setupLazyHero3D() {
  const scheduleAfterLoad = () => {
    if (isPhoneViewport()) {
      // On phones, defer 3D dynamic import until first user interaction AND browser idle
      const onFirstInteraction = () => {
        window.removeEventListener("pointerdown", onFirstInteraction);
        window.removeEventListener("keydown", onFirstInteraction);
        window.removeEventListener("touchstart", onFirstInteraction);
        window.removeEventListener("scroll", onFirstInteraction);
        scheduleIdle(loadHero3DIfSupported);
      };
      window.addEventListener("pointerdown", onFirstInteraction, { passive: true });
      window.addEventListener("keydown", onFirstInteraction, { passive: true });
      window.addEventListener("touchstart", onFirstInteraction, { passive: true });
      window.addEventListener("scroll", onFirstInteraction, { passive: true });
    } else {
      scheduleIdle(loadHero3DIfSupported);
    }
  };

  if (document.readyState === "complete") {
    scheduleAfterLoad();
  } else {
    window.addEventListener("load", scheduleAfterLoad, { once: true });
  }
}

function boot() {
  initEntryGate();
  initConfig();
  setupLazyHero3D();
}

window.addEventListener("pagehide", () => {
  if (hero3DController && typeof hero3DController.dispose === "function") {
    hero3DController.dispose();
    hero3DController = null;
  }
});

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", boot);
} else {
  boot();
}
