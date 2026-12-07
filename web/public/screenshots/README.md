# EarnReels App Screenshots

Place real device screenshots captured from EarnReels here before deploying to production:

- `focus.png` — Focus timer screen
- `steps.png` — Today / Steps goal screen
- `sleep.png` — Sleep routine screen
- `wallet.png` — Reels Wallet ring / Blocker screen

`npm run build` warns locally while any of these files are missing, and `VERCEL=1 npm run build` (or `npm run build:prod`) fails if placeholders remain.
