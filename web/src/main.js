import { initConfig } from "./config.js";
import { initTheme, initWalletSimulator } from "./walletSim.js";

function boot() {
  initTheme();
  initWalletSimulator();
  initConfig();
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", boot);
} else {
  boot();
}
