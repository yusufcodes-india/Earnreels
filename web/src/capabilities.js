export function canEnable3D(env) {
  if (!env || typeof env !== "object") {
    return { allowed: false, reason: "missing-env" };
  }
  if (env.reducedMotion) {
    return { allowed: false, reason: "reduced-motion" };
  }
  if (env.saveData) {
    return { allowed: false, reason: "save-data" };
  }
  if (!env.hasWebGL2) {
    return { allowed: false, reason: "no-webgl2" };
  }
  if (typeof env.cores === "number" && env.cores > 0 && env.cores < 4) {
    return { allowed: false, reason: "low-cpu" };
  }
  if (typeof env.memory === "number" && env.memory > 0 && env.memory < 4) {
    return { allowed: false, reason: "low-memory" };
  }
  return { allowed: true, reason: "ok" };
}

export function computeMaxPixelRatio(isPhone, devicePixelRatio = 1) {
  const cap = isPhone ? 1.5 : 2;
  const safeDpr = typeof devicePixelRatio === "number" && devicePixelRatio > 0 ? devicePixelRatio : 1;
  return Math.min(safeDpr, cap);
}

export function detectWebGL2Support() {
  if (typeof document === "undefined") return false;
  try {
    const probeCanvas = document.createElement("canvas");
    const gl = probeCanvas.getContext("webgl2", {
      alpha: true,
      antialias: true,
      failIfMajorPerformanceCaveat: true
    });
    if (!gl) return false;
    const loseCtx = gl.getExtension("WEBGL_lose_context");
    if (loseCtx) {
      loseCtx.loseContext();
    }
    return true;
  } catch {
    return false;
  }
}

export function isPhoneViewport() {
  if (typeof window === "undefined" || typeof window.matchMedia !== "function") {
    return false;
  }
  return (
    window.matchMedia("(max-width: 767px)").matches ||
    window.matchMedia("(pointer: coarse)").matches
  );
}

export function collectEnvironmentCapabilities() {
  const reducedMotion =
    typeof window !== "undefined" &&
    typeof window.matchMedia === "function" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  const saveData =
    typeof navigator !== "undefined" &&
    Boolean(navigator.connection && navigator.connection.saveData);

  const cores = typeof navigator !== "undefined" ? navigator.hardwareConcurrency : undefined;
  const memory = typeof navigator !== "undefined" ? navigator.deviceMemory : undefined;

  return {
    reducedMotion,
    saveData,
    cores,
    memory,
    hasWebGL2: !reducedMotion && !saveData ? detectWebGL2Support() : false
  };
}
