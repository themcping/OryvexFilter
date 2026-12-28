# Changelog — Oryvex Filter

## 1.0.0 — Oryvex Filter Rebrand, Custom Modals & Automated CI/CD (Created by Muvixo)
- **Rebrand:** Launched as **Oryvex Filter** (`com.muvixo.oryvexfilter`) by **Muvixo** with custom Nano Banana radar-shield icon and hero banner.
- **100% Custom Glassmorphic Modals (`Ui.java`):** Replaced every default Android `AlertDialog` with animated dark bottom-sheets, pickers, menu cards, confirmation sheets, and text input modals.
- **Built-in Root (`su`) + Shizuku Hybrid Engine:** Added `RootRadio.java` so rooted devices can cycle airplane mode natively with zero external apps, alongside Shizuku fallback and a backend selector in Settings.
- **Upgraded Features & Settings:** Added custom target HTTPS domain slots, configurable auto-stop match threshold (`1/3`, `2/3`, `3/3`), Top `/24` Prefix analytics in History, Redacted vs. Full JSON export, Auto-Copy Clean IP on match, Call Safety Guard toggle, and live Test Alert button.
- **Bundled English Font:** Bundled `NotoSans-Regular.ttf` and `NotoSans-Bold.ttf` (`SIL OFL 1.1`) with 100% English LTR UI.
- **Automated CI & Synced Release Pipelines:** Added `.github/workflows/ci.yml` and `.github/workflows/release.yml` with strict `app/build.gradle` ↔ Git tag synchronization, APK signing, and automatic GitHub Release publishing.
- **Strict Proprietary License & Brand Protection:** Added anti-cloning & trademark protection agreement (`LICENSE`).
