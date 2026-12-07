const CIRCUMFERENCE = 276.46;
const HOLD_DURATION_MS = 650;
const AUTO_UNLOCK_MS = 3000;

export function initEntryGate() {
  const gate = document.getElementById("entry-gate");
  const holdBtn = document.getElementById("gate-hold-btn");
  const tapBtn = document.getElementById("gate-tap-btn");
  const skipBtn = document.getElementById("gate-skip-btn");
  const ring = document.getElementById("gate-ring-progress");
  const countdownEl = document.getElementById("gate-countdown");

  if (!gate || !holdBtn || !ring) return;

  const prefersReducedMotion =
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  let unlocked = false;
  let holding = false;
  let holdStartedAt = 0;
  let holdRaf = 0;
  let autoInterval = 0;
  let autoTimeout = 0;

  // Reveal the gate cleanly on JS-enabled visits
  gate.hidden = false;

  function setProgress(ratio) {
    const clamped = Math.max(0, Math.min(1, ratio));
    const offset = CIRCUMFERENCE * (1 - clamped);
    ring.setAttribute("stroke-dashoffset", offset.toFixed(2));
  }

  function cleanupTimers() {
    if (holdRaf) cancelAnimationFrame(holdRaf);
    if (autoInterval) clearInterval(autoInterval);
    if (autoTimeout) clearTimeout(autoTimeout);
  }

  function unlock() {
    if (unlocked) return;
    unlocked = true;
    holding = false;
    cleanupTimers();
    setProgress(1);
    gate.classList.add("is-leaving");
    const hideDelay = prefersReducedMotion ? 0 : 240;
    window.setTimeout(() => {
      gate.hidden = true;
    }, hideDelay);
  }

  function tickHold(now) {
    if (!holding || unlocked) return;
    const elapsed = now - holdStartedAt;
    const ratio = elapsed / HOLD_DURATION_MS;
    setProgress(ratio);
    if (ratio >= 1) {
      unlock();
      return;
    }
    holdRaf = requestAnimationFrame(tickHold);
  }

  function startHold() {
    if (unlocked || holding) return;
    if (prefersReducedMotion) {
      unlock();
      return;
    }
    holding = true;
    holdStartedAt = performance.now();
    holdRaf = requestAnimationFrame(tickHold);
  }

  function stopHold() {
    if (!holding || unlocked) return;
    holding = false;
    if (holdRaf) cancelAnimationFrame(holdRaf);
    setProgress(0);
  }

  holdBtn.addEventListener("pointerdown", startHold);
  window.addEventListener("pointerup", stopHold);
  window.addEventListener("pointercancel", stopHold);

  holdBtn.addEventListener("keydown", (event) => {
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      if (prefersReducedMotion || event.repeat) {
        if (!holding) startHold();
      } else {
        // Allow keyboard Enter/Space press to unlock without needing sustained hold
        unlock();
      }
    }
  });

  if (tapBtn) {
    tapBtn.addEventListener("click", unlock);
  }
  if (skipBtn) {
    skipBtn.addEventListener("click", unlock);
  }

  let remainingSeconds = 3;
  if (countdownEl) {
    countdownEl.textContent = `Auto-continuing in ${remainingSeconds}s`;
    autoInterval = window.setInterval(() => {
      remainingSeconds -= 1;
      if (remainingSeconds > 0 && countdownEl) {
        countdownEl.textContent = `Auto-continuing in ${remainingSeconds}s`;
      }
    }, 1000);
  }

  autoTimeout = window.setTimeout(unlock, AUTO_UNLOCK_MS);
}
