import { initEntryGate } from "./gate.js";
import { initConfig } from "./config.js";

function boot() {
  initEntryGate();
  initConfig();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", boot);
} else {
  boot();
}
