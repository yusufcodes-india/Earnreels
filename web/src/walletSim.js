const STORAGE_KEY = "earnreels_web_theme";

export function initTheme() {
  const root = document.documentElement;
  const btn = document.getElementById("theme-toggle");

  const applyTheme = (mode) => {
    if (mode === "light") {
      root.classList.add("light");
    } else {
      root.classList.remove("light");
    }
    if (btn) {
      btn.setAttribute(
        "aria-label",
        mode === "light" ? "Switch to dark theme" : "Switch to light theme"
      );
      btn.textContent = mode === "light" ? "Dark" : "Light";
    }
  };

  let saved = null;
  try {
    saved = window.localStorage.getItem(STORAGE_KEY);
  } catch {
    saved = null;
  }
  applyTheme(saved === "light" ? "light" : "dark");

  if (btn) {
    btn.addEventListener("click", () => {
      const next = root.classList.contains("light") ? "dark" : "light";
      applyTheme(next);
      try {
        window.localStorage.setItem(STORAGE_KEY, next);
      } catch {
        // ignore storage restrictions
      }
    });
  }

  const header = document.getElementById("site-header");
  if (header) {
    const onScroll = () => {
      header.classList.toggle("is-scrolled", window.scrollY > 18);
    };
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
  }
}

export function initWalletSimulator() {
  const MAX_CAP = 30;
  const CIRCUMFERENCE = 2 * Math.PI * 74;

  const progressEl = document.getElementById("sim-ring-progress");
  const balanceEl = document.getElementById("sim-balance");
  const statusEl = document.getElementById("sim-status");

  if (!progressEl || !balanceEl || !statusEl) return;

  progressEl.setAttribute("stroke-dasharray", String(CIRCUMFERENCE));

  let balance = 12;

  const render = (note) => {
    const clamped = Math.max(0, Math.min(MAX_CAP, balance));
    balance = clamped;
    const ratio = clamped / MAX_CAP;
    const offset = CIRCUMFERENCE * (1 - ratio);

    progressEl.setAttribute("stroke-dashoffset", offset.toFixed(2));
    progressEl.classList.toggle("is-empty", clamped === 0);
    balanceEl.textContent = String(clamped);

    if (clamped === 0) {
      statusEl.textContent = "0 min left — Blocker active";
      statusEl.classList.add("is-blocked");
    } else {
      statusEl.classList.remove("is-blocked");
      statusEl.textContent = note || `${clamped} / ${MAX_CAP} min daily cap`;
    }
  };

  document.querySelectorAll("[data-sim-add]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const add = Number(btn.getAttribute("data-sim-add") || "0");
      const label = btn.getAttribute("data-sim-label") || "Habit";
      const before = balance;
      balance = Math.min(MAX_CAP, balance + add);
      const actual = balance - before;
      render(actual > 0 ? `+${actual}m from ${label}` : `Daily cap (${MAX_CAP}m) reached`);
    });
  });

  const watchBtn = document.getElementById("sim-watch-btn");
  if (watchBtn) {
    watchBtn.addEventListener("click", () => {
      if (balance > 0) {
        balance -= 1;
        render(balance > 0 ? "-1m watched on Reels" : null);
      } else {
        render(null);
      }
    });
  }

  const resetBtn = document.getElementById("sim-reset-btn");
  if (resetBtn) {
    resetBtn.addEventListener("click", () => {
      balance = 0;
      render(null);
    });
  }

  render("12 / 30 min daily cap");
}
