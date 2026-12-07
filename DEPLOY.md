# Deploying EarnReels Website to Vercel

## Exact Vercel Project Settings

| Setting | Value |
|---|---|
| **Root Directory** | `web` |
| **Framework Preset** | `Other` (Vite static export) |
| **Build Command** | `npm run build` |
| **Output Directory** | `dist` |
| **Install Command** | `npm install` (default) |

These build and header settings are also encoded in [web/vercel.json](web/vercel.json).

---

## Strict CSP & Security Headers

[web/vercel.json](web/vercel.json) enforces:
- `Content-Security-Policy`: `default-src 'self'; script-src 'self'; style-src 'self'; font-src 'self'; img-src 'self' data:; connect-src 'self'; base-uri 'self'; form-action 'none'; frame-ancestors 'none'; object-src 'none'`
- `X-Content-Type-Options`: `nosniff`
- `Referrer-Policy`: `no-referrer`
- `Permissions-Policy`: `camera=(), microphone=(), geolocation=(), browsing-topics=()`

`web/vite.config.js` sets `build.assetsInlineLimit = 0` so no styles, fonts, scripts, or SVGs are inlined as `data:` URIs that could violate `default-src 'self'`.

---

## Real Screenshot Gate Before Production Deploy

- Real device screenshots belong in `web/public/screenshots/` (`focus.png`, `steps.png`, `sleep.png`, `wallet.png`).
- Running `npm --prefix web run build` locally or on a Vercel **Preview** (`VERCEL_ENV=preview`) warns while placeholders remain so development and preview testing can proceed.
- Running a Vercel **Production** build (`VERCEL_ENV=production npm run build`) or running `npm --prefix web run build:prod` (`REQUIRE_SCREENSHOTS=1`) **fails the build** if placeholders remain.

---

## Local Build & Preview Verification

```bash
npm --prefix web ci
npm --prefix web run build
npm --prefix web run preview
node scripts/verify-web.mjs
```

After your Vercel production URL is live, confirm `AppMetadata.PRIVACY_POLICY_URL` in [AppMetadata.kt](app/src/main/kotlin/com/earnreels/app/config/AppMetadata.kt) matches your deployed `https://<domain>/privacy.html` URL.
