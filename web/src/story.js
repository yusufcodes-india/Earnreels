import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import Lenis from "lenis";
import "lenis/dist/lenis.css";

gsap.registerPlugin(ScrollTrigger);

export const STORY_SCENES = [
  {
    id: "focus",
    indexLabel: "01 / 04",
    label: "Focus",
    title: "Uninterrupted Pomodoro blocks",
    reward: "+3m to +10m",
    accentHex: 0x8ab4f8,
    spinSpeed: 0.28,
    tiltOffset: 0.06,
    targetScale: 1.0,
    screenshot: "/screenshots/focus.png",
    screenshotAlt: "EarnReels Focus timer screen",
    placeholderFile: "focus.png"
  },
  {
    id: "steps",
    indexLabel: "02 / 04",
    label: "Steps",
    title: "Daily steps & workouts",
    reward: "+10m steps · +15m workout",
    accentHex: 0xededed,
    spinSpeed: 0.42,
    tiltOffset: 0.16,
    targetScale: 1.04,
    screenshot: "/screenshots/steps.png",
    screenshotAlt: "EarnReels Steps and workout tracking screen",
    placeholderFile: "steps.png"
  },
  {
    id: "sleep",
    indexLabel: "03 / 04",
    label: "Sleep",
    title: "Consistent sleep routine",
    reward: "+5m bedtime · +5m duration",
    accentHex: 0x9a8fbf,
    spinSpeed: 0.09,
    tiltOffset: -0.14,
    targetScale: 0.96,
    screenshot: "/screenshots/sleep.png",
    screenshotAlt: "EarnReels Sleep routine screen",
    placeholderFile: "sleep.png"
  },
  {
    id: "wallet",
    indexLabel: "04 / 04",
    label: "Reels Wallet",
    title: "Capped intentional scroll",
    reward: "30m cap · calm pause at 0m",
    accentHex: 0x8ab4f8,
    spinSpeed: 0.18,
    tiltOffset: 0.0,
    targetScale: 1.0,
    screenshot: "/screenshots/wallet.png",
    screenshotAlt: "EarnReels Wallet ring and calm pause screen",
    placeholderFile: "wallet.png"
  }
];

export function initScrollStory({ getHero3D } = {}) {
  const stepEls = Array.from(document.querySelectorAll(".story-step[data-scene]"));
  const tabButtons = Array.from(document.querySelectorAll(".story-tab[data-scene-tab]"));
  const phoneImg = document.getElementById("story-phone-img");
  const phonePlaceholder = document.getElementById("story-phone-placeholder");
  const phoneBadge = document.getElementById("story-phone-badge");
  const phoneTitle = document.getElementById("story-phone-title");
  const phoneNote = document.getElementById("story-phone-note");

  let activeSceneId = STORY_SCENES[0].id;
  let lenis = null;
  let tickerAdded = false;
  let mm = null;

  function applyScene(sceneId) {
    const scene = STORY_SCENES.find((s) => s.id === sceneId) || STORY_SCENES[0];
    activeSceneId = scene.id;

    for (const el of stepEls) {
      el.classList.toggle("is-active", el.getAttribute("data-scene") === scene.id);
    }
    for (const btn of tabButtons) {
      const active = btn.getAttribute("data-scene-tab") === scene.id;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-pressed", active ? "true" : "false");
    }

    if (phoneBadge) phoneBadge.textContent = `${scene.indexLabel} · ${scene.label}`;
    if (phoneTitle) phoneTitle.textContent = scene.title;
    if (phoneNote) {
      phoneNote.textContent = `Real screenshot pending: web/public/screenshots/${scene.placeholderFile} (${scene.reward})`;
    }

    if (phoneImg) {
      phoneImg.alt = scene.screenshotAlt;
      if (phoneImg.getAttribute("src") !== scene.screenshot) {
        phoneImg.hidden = true;
        if (phonePlaceholder) phonePlaceholder.hidden = false;

        const targetSceneId = scene.id;
        fetch(scene.screenshot, { method: "HEAD" })
          .then((resp) => {
            const contentType = resp.headers.get("content-type") || "";
            if (resp.ok && contentType.startsWith("image/") && activeSceneId === targetSceneId) {
              phoneImg.setAttribute("src", scene.screenshot);
            }
          })
          .catch(() => {
            // Keep placeholder visible when real screenshot is not yet added
          });
      }
    }

    const hero3d = typeof getHero3D === "function" ? getHero3D() : null;
    if (hero3d && typeof hero3d.setSceneState === "function") {
      hero3d.setSceneState(scene);
    }
  }

  if (phoneImg) {
    phoneImg.addEventListener("load", () => {
      if (phoneImg.naturalWidth > 0) {
        phoneImg.hidden = false;
        if (phonePlaceholder) phonePlaceholder.hidden = true;
      }
    });
    phoneImg.addEventListener("error", () => {
      phoneImg.hidden = true;
      if (phonePlaceholder) phonePlaceholder.hidden = false;
    });
  }

  for (const btn of tabButtons) {
    btn.addEventListener("click", () => {
      const targetId = btn.getAttribute("data-scene-tab");
      if (targetId) applyScene(targetId);
    });
  }

  // Single unified GSAP ticker driving Lenis, ScrollTrigger, and Three.js
  function onGsapTick(timeSec) {
    if (lenis) {
      lenis.raf(timeSec * 1000);
    }
    const hero3d = typeof getHero3D === "function" ? getHero3D() : null;
    if (hero3d && typeof hero3d.renderTick === "function") {
      hero3d.renderTick(timeSec * 1000);
    }
  }

  gsap.ticker.lagSmoothing(0);
  if (!tickerAdded) {
    gsap.ticker.add(onGsapTick);
    tickerAdded = true;
  }

  function setupResponsiveTriggers() {
    mm = gsap.matchMedia();

    // Desktop with motion enabled: Lenis smooth scroll + pinned right stage + scene triggers
    mm.add("(min-width: 768px) and (prefers-reduced-motion: no-preference)", () => {
      lenis = new Lenis({
        duration: 1.05,
        smoothWheel: true
      });
      lenis.on("scroll", ScrollTrigger.update);

      const stage = document.getElementById("showcase-stage");
      const showcase = document.getElementById("showcase");
      const stepsWrap = document.getElementById("story-steps");

      const triggers = [];
      if (stage && showcase && stepsWrap) {
        triggers.push(
          ScrollTrigger.create({
            trigger: showcase,
            pin: stage,
            start: "top 24px",
            endTrigger: stepsWrap,
            end: "bottom bottom",
            pinSpacing: false,
            invalidateOnRefresh: true
          })
        );
      }

      for (const el of stepEls) {
        const sceneId = el.getAttribute("data-scene");
        triggers.push(
          ScrollTrigger.create({
            trigger: el,
            start: "top 55%",
            end: "bottom 45%",
            onEnter: () => applyScene(sceneId),
            onEnterBack: () => applyScene(sceneId)
          })
        );
      }

      return () => {
        for (const st of triggers) st.kill();
        if (lenis) {
          lenis.destroy();
          lenis = null;
        }
      };
    });

    // Phones (< 768px) with motion enabled: lighter no-pin branch preserving native touch scroll
    mm.add("(max-width: 767px) and (prefers-reduced-motion: no-preference)", () => {
      const triggers = [];
      for (const el of stepEls) {
        const sceneId = el.getAttribute("data-scene");
        triggers.push(
          ScrollTrigger.create({
            trigger: el,
            start: "top 65%",
            end: "bottom 35%",
            onEnter: () => applyScene(sceneId),
            onEnterBack: () => applyScene(sceneId)
          })
        );
      }

      return () => {
        for (const st of triggers) st.kill();
      };
    });

    // Reduced motion: purely static branch (no Lenis, no pinning, manual tab/click switching works)
    mm.add("(prefers-reduced-motion: reduce)", () => {
      applyScene(STORY_SCENES[0].id);
      return () => {};
    });
  }

  applyScene(STORY_SCENES[0].id);
  setupResponsiveTriggers();

  return {
    getActiveSceneId() {
      return activeSceneId;
    },
    attachHero3D(hero3d) {
      if (!hero3d) return;
      hero3d.setExternalTicker(true);
      const current = STORY_SCENES.find((s) => s.id === activeSceneId) || STORY_SCENES[0];
      hero3d.setSceneState(current);
      ScrollTrigger.refresh();
    },
    destroy() {
      if (mm) {
        mm.revert();
        mm = null;
      }
      if (tickerAdded) {
        gsap.ticker.remove(onGsapTick);
        tickerAdded = false;
      }
      if (lenis) {
        lenis.destroy();
        lenis = null;
      }
    }
  };
}
