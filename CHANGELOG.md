# Changelog — Oryvex Filter

## 1.1.0 — 100% Kotlin Rewrite & Smooth 60/120fps Animations (Created by Muvixo)
- **Full Kotlin Rewrite:** Ported 100% of app source code (14 `.kt` files) and all unit/loopback HTTPS tests (6 `.kt` files) to idiomatic Kotlin 2.0.21 — zero Java source files remaining.
- **Dedicated Motion Engine (`Anim.kt`):** Added custom cubic-bezier (`PathInterpolator`) and spring-overshoot curves, tactile press-scale micro-interactions on buttons/cards/tabs, staggered card entrances, smooth tab crossfade transitions, animated expand/collapse accordions, animated status badge pop-ins, and smooth bottom-sheet slide-up/slide-down modals with dimmed backdrop fade.
- **Upgraded Live Radar & Timeline (`Art.kt`):** Added 60fps sweeping radar beam, expanding sonar pulse rings, breathing outer aura, and orbiting satellite dot in `Earth`, pulsing live status indicator `PulseDot`, and smooth animated scrubber glide in `Trace`.
- **Kotlin CI/CD Pipeline:** Updated `app/build.gradle`, `tools/build-apk.sh`, `tests/run.sh`, `.github/workflows/ci.yml`, and `.github/workflows/release.yml` to verify and build with Kotlin 2.0.21 (`kotlin-stdlib.jar` dexed in release mode).

## 1.0.0 — Oryvex Filter Rebrand, Custom Modals & Automated CI/CD (Created by Muvixo)
- **Rebrand:** Launched as **Oryvex Filter** (`com.muvixo.oryvexfilter`) by **Muvixo** with custom Nano Banana radar-shield icon and hero banner.
- **100% Custom Glassmorphic Modals:** Replaced every default Android `AlertDialog` with animated dark bottom-sheets, pickers, menu cards, confirmation sheets, and text input modals.
- **Built-in Root (`su`) + Shizuku Hybrid Engine:** Added native `su` Root radio cycling with zero external apps required, alongside Shizuku fallback and a backend selector in Settings.
- **Upgraded Features & Settings:** Added custom target HTTPS domain slots, configurable auto-stop match threshold (`1/3`, `2/3`, `3/3`), Top `/24` Prefix analytics in History, Redacted vs. Full JSON export, Auto-Copy Clean IP on match, Call Safety Guard toggle, and live Test Alert button.
- **Bundled English Font:** Bundled `NotoSans-Regular.ttf` and `NotoSans-Bold.ttf` (`SIL OFL 1.1`) with 100% English LTR UI.
- **Automated CI & Synced Release Pipelines:** Added `.github/workflows/ci.yml` and `.github/workflows/release.yml` with strict `app/build.gradle` ↔ Git tag synchronization, APK signing, and automatic GitHub Release publishing.
- **Strict Proprietary License & Brand Protection:** Added anti-cloning & trademark protection agreement (`LICENSE`).
