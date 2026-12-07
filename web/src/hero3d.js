import {
  AmbientLight,
  BoxGeometry,
  Color,
  DirectionalLight,
  Group,
  Mesh,
  MeshStandardMaterial,
  PerspectiveCamera,
  PointLight,
  RingGeometry,
  Scene,
  TorusGeometry,
  WebGLRenderer
} from "three";
import { computeMaxPixelRatio, isPhoneViewport } from "./capabilities.js";

function clamp(value, min, max) {
  return Math.max(min, Math.min(max, value));
}

function disposeMaterial(material) {
  if (!material) return;
  const textureKeys = ["map", "normalMap", "roughnessMap", "metalnessMap", "emissiveMap", "alphaMap"];
  for (const key of textureKeys) {
    if (material[key] && typeof material[key].dispose === "function") {
      material[key].dispose();
    }
  }
  if (typeof material.dispose === "function") {
    material.dispose();
  }
}

export function mountHero3D({ stageEl, canvasEl, fallbackEl, captionEl }) {
  if (!stageEl || !canvasEl) {
    return null;
  }

  let renderer;
  try {
    renderer = new WebGLRenderer({
      canvas: canvasEl,
      alpha: true,
      antialias: true,
      powerPreference: "high-performance"
    });
  } catch {
    return null;
  }

  const scene = new Scene();
  const camera = new PerspectiveCamera(38, 1, 0.1, 50);
  camera.position.set(0, 0, 4.6);

  // Calm Graphite sculpture
  const rootGroup = new Group();
  scene.add(rootGroup);

  const outerGeo = new TorusGeometry(1.18, 0.055, 24, 96);
  const outerMat = new MeshStandardMaterial({
    color: new Color(0x1e2124),
    roughness: 0.42,
    metalness: 0.72
  });
  const outerRing = new Mesh(outerGeo, outerMat);
  rootGroup.add(outerRing);

  // 270-degree active arc matching EarnReels launcher icon
  const arcGeo = new TorusGeometry(0.98, 0.042, 20, 84, Math.PI * 1.5);
  const arcMat = new MeshStandardMaterial({
    color: new Color(0x8ab4f8),
    emissive: new Color(0x8ab4f8),
    emissiveIntensity: 0.32,
    roughness: 0.35,
    metalness: 0.5
  });
  const accentArc = new Mesh(arcGeo, arcMat);
  accentArc.rotation.z = Math.PI * 0.5;
  rootGroup.add(accentArc);

  const dialGeo = new RingGeometry(0.62, 0.65, 64);
  const dialMat = new MeshStandardMaterial({
    color: new Color(0x26292d),
    roughness: 0.6,
    metalness: 0.35
  });
  const innerDial = new Mesh(dialGeo, dialMat);
  rootGroup.add(innerDial);

  const handMat = new MeshStandardMaterial({
    color: new Color(0xededed),
    emissive: new Color(0xededed),
    emissiveIntensity: 0.08,
    roughness: 0.35,
    metalness: 0.25
  });
  const vHandGeo = new BoxGeometry(0.07, 0.36, 0.07);
  const vHand = new Mesh(vHandGeo, handMat);
  vHand.position.set(0, 0.15, 0.05);
  rootGroup.add(vHand);

  const hHandGeo = new BoxGeometry(0.28, 0.07, 0.07);
  const hHand = new Mesh(hHandGeo, handMat);
  hHand.position.set(0.11, 0, 0.05);
  rootGroup.add(hHand);

  // Lighting: neutral ambient + soft #8AB4F8 rim + muted #9A8FBF sleep fill
  const ambientLight = new AmbientLight(0xededed, 0.5);
  scene.add(ambientLight);

  const keyLight = new DirectionalLight(0xededed, 0.9);
  keyLight.position.set(2.2, 2.8, 3.5);
  scene.add(keyLight);

  const accentLight = new PointLight(0x8ab4f8, 3.6, 10);
  accentLight.position.set(-2.1, 1.4, 2.6);
  scene.add(accentLight);

  const sleepFillLight = new PointLight(0x9a8fbf, 1.5, 10);
  sleepFillLight.position.set(2.2, -1.6, 2.1);
  scene.add(sleepFillLight);

  // Runtime state
  let disposed = false;
  let isVisible = true;
  let isTabHidden = typeof document !== "undefined" ? document.hidden : false;
  let contextLost = false;
  let useExternalTicker = false;
  let rafId = 0;

  let targetPointerX = 0;
  let targetPointerY = 0;
  let currentRotX = 0;
  let currentRotY = 0;

  const sceneState = {
    spinSpeed: 0.18,
    tiltOffset: 0,
    targetScale: 1
  };
  const targetAccentColor = new Color(0x8ab4f8);
  const currentAccentColor = new Color(0x8ab4f8);

  function updateRendererSize() {
    if (disposed || contextLost) return;
    const rect = stageEl.getBoundingClientRect();
    const width = Math.max(180, Math.round(rect.width || 240));
    const height = Math.max(180, Math.round(rect.height || 240));
    renderer.setPixelRatio(computeMaxPixelRatio(isPhoneViewport(), window.devicePixelRatio || 1));
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
  }

  function show3DCanvas() {
    canvasEl.hidden = false;
    stageEl.classList.add("has-3d");
    if (fallbackEl) fallbackEl.hidden = true;
    if (captionEl) {
      captionEl.textContent = "Interactive Calm Graphite ring. Move pointer or tilt device.";
    }
  }

  function showStaticFallback() {
    canvasEl.hidden = true;
    stageEl.classList.remove("has-3d");
    if (fallbackEl) fallbackEl.hidden = false;
    if (captionEl) {
      captionEl.textContent = "Calm Graphite time ring. Runs 100% offline with zero trackers.";
    }
  }

  function shouldRender() {
    return !disposed && !contextLost && isVisible && !isTabHidden;
  }

  let lastTime = performance.now();

  function renderTick(nowMs) {
    if (!shouldRender()) {
      rafId = 0;
      return;
    }

    const dt = clamp((nowMs - lastTime) / 1000, 0, 0.05);
    lastTime = nowMs;

    // Smooth pointer / tilt / scene state easing
    const lerpAlpha = Math.min(1, dt * 6);
    currentRotY += (targetPointerX * 0.24 - currentRotY) * lerpAlpha;
    currentRotX += (-targetPointerY * 0.2 + sceneState.tiltOffset - currentRotX) * lerpAlpha;
    currentAccentColor.lerp(targetAccentColor, lerpAlpha);
    accentLight.color.copy(currentAccentColor);
    arcMat.color.copy(currentAccentColor);
    arcMat.emissive.copy(currentAccentColor);

    const nextScale = rootGroup.scale.x + (sceneState.targetScale - rootGroup.scale.x) * lerpAlpha;
    rootGroup.scale.setScalar(nextScale);

    rootGroup.rotation.y = currentRotY;
    rootGroup.rotation.x = currentRotX;
    accentArc.rotation.z += dt * sceneState.spinSpeed;
    outerRing.rotation.z -= dt * (sceneState.spinSpeed * 0.35);

    renderer.render(scene, camera);

    if (!useExternalTicker) {
      rafId = requestAnimationFrame(renderTick);
    }
  }

  function startLoop() {
    if (useExternalTicker || rafId !== 0 || !shouldRender()) return;
    lastTime = performance.now();
    rafId = requestAnimationFrame(renderTick);
  }

  function stopLoop() {
    if (rafId !== 0) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
  }

  function onPointerMove(event) {
    if (disposed) return;
    const xNorm = (event.clientX / Math.max(1, window.innerWidth)) * 2 - 1;
    const yNorm = (event.clientY / Math.max(1, window.innerHeight)) * 2 - 1;
    targetPointerX = clamp(xNorm, -1, 1);
    targetPointerY = clamp(yNorm, -1, 1);
  }

  function onDeviceOrientation(event) {
    if (disposed) return;
    if (typeof event.gamma === "number" && typeof event.beta === "number") {
      targetPointerX = clamp(event.gamma / 35, -1, 1);
      targetPointerY = clamp((event.beta - 35) / 35, -1, 1);
    }
  }

  function onVisibilityChange() {
    isTabHidden = document.hidden;
    if (isTabHidden) {
      stopLoop();
    } else {
      lastTime = performance.now();
      startLoop();
    }
  }

  function onContextLost(event) {
    event.preventDefault();
    contextLost = true;
    stopLoop();
    showStaticFallback();
  }

  function onContextRestored() {
    contextLost = false;
    updateRendererSize();
    show3DCanvas();
    lastTime = performance.now();
    startLoop();
  }

  const intersectionObserver =
    typeof IntersectionObserver !== "undefined"
      ? new IntersectionObserver(
          (entries) => {
            const entry = entries[0];
            isVisible = Boolean(entry && entry.isIntersecting);
            if (isVisible) {
              lastTime = performance.now();
              startLoop();
            } else {
              stopLoop();
            }
          },
          { threshold: 0.01 }
        )
      : null;

  if (intersectionObserver) {
    intersectionObserver.observe(stageEl);
  }

  const resizeObserver =
    typeof ResizeObserver !== "undefined"
      ? new ResizeObserver(() => updateRendererSize())
      : null;

  if (resizeObserver) {
    resizeObserver.observe(stageEl);
  }

  window.addEventListener("pointermove", onPointerMove, { passive: true });
  window.addEventListener("deviceorientation", onDeviceOrientation, { passive: true });
  window.addEventListener("resize", updateRendererSize, { passive: true });
  document.addEventListener("visibilitychange", onVisibilityChange);
  canvasEl.addEventListener("webglcontextlost", onContextLost);
  canvasEl.addEventListener("webglcontextrestored", onContextRestored);

  updateRendererSize();
  renderer.render(scene, camera);
  show3DCanvas();
  startLoop();

  return {
    setExternalTicker(enabled) {
      useExternalTicker = Boolean(enabled);
      if (useExternalTicker) {
        stopLoop();
      } else {
        startLoop();
      }
    },
    renderTick,
    setSceneState({ spinSpeed, accentHex, tiltOffset, targetScale }) {
      if (typeof spinSpeed === "number") sceneState.spinSpeed = spinSpeed;
      if (typeof tiltOffset === "number") sceneState.tiltOffset = tiltOffset;
      if (typeof targetScale === "number") sceneState.targetScale = targetScale;
      if (typeof accentHex === "number") {
        targetAccentColor.setHex(accentHex);
      }
    },
    dispose() {
      if (disposed) return;
      disposed = true;
      stopLoop();
      if (intersectionObserver) intersectionObserver.disconnect();
      if (resizeObserver) resizeObserver.disconnect();
      window.removeEventListener("pointermove", onPointerMove);
      window.removeEventListener("deviceorientation", onDeviceOrientation);
      window.removeEventListener("resize", updateRendererSize);
      document.removeEventListener("visibilitychange", onVisibilityChange);
      canvasEl.removeEventListener("webglcontextlost", onContextLost);
      canvasEl.removeEventListener("webglcontextrestored", onContextRestored);

      scene.traverse((obj) => {
        if (obj.geometry && typeof obj.geometry.dispose === "function") {
          obj.geometry.dispose();
        }
        if (Array.isArray(obj.material)) {
          obj.material.forEach(disposeMaterial);
        } else if (obj.material) {
          disposeMaterial(obj.material);
        }
      });

      renderer.dispose();
      showStaticFallback();
    }
  };
}
