<p align="center">
  <img src="docs/banner.png" width="100%" alt="Oryvex Filter — Created by Muvixo">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Language-100%25%20Kotlin-7F52FF?style=for-the-badge&labelColor=0F172A" alt="100% Kotlin">
  <img src="https://img.shields.io/badge/Platform-Android%2010%2B-22D3EE?style=for-the-badge&labelColor=0F172A" alt="Android 10+">
  <img src="https://img.shields.io/badge/Version-1.2.0-6366F1?style=for-the-badge&labelColor=0F172A" alt="Version 1.2.0">
  <img src="https://img.shields.io/badge/Engine-Root%20%2B%20Shizuku-0EA5E9?style=for-the-badge&labelColor=0F172A" alt="Root + Shizuku">
  <img src="https://img.shields.io/badge/CI%2FCD-Auto%20Tag%20%26%20Release-10B981?style=for-the-badge&labelColor=0F172A" alt="CI/CD">
  <img src="https://img.shields.io/badge/License-Proprietary-FB7185?style=for-the-badge&labelColor=0F172A" alt="Proprietary License">
</p>

<p align="center">
  <strong>Censorship reachability diagnostics &amp; automated unfiltered IP monitor for Android — written 100% in Kotlin.</strong><br>
  <em>Created by Muvixo</em>
</p>

---

## Overview

**Oryvex Filter** is a modern, zero-bloat Android network diagnostics and unfiltered-IP hunting utility engineered in **100% Kotlin** by **Muvixo**. It tests direct HTTPS reachability over both **IPv4** and **IPv6** against customizable target endpoints (`telegram.org`, `www.youtube.com`, `www.instagram.com`) alongside control hosts (`example.com`, `www.wikipedia.org`), tracks top-performing `/24` IP prefixes locally, and automates cellular airplane-mode cycling via a **Built-in Root (`su`) + Shizuku hybrid engine**.

> **Important:** Oryvex Filter is **not** a VPN or proxy tunnel. It measures direct reachability on your active network and helps locate unfiltered carrier IP ranges automatically.

---

## Key Features

| Feature | Description |
| :--- | :--- |
| **100% Kotlin & Fluid 60/120fps Motion** | Completely written in idiomatic Kotlin with a dedicated motion engine (`Anim.kt`): custom cubic-bezier & spring curves, tactile press-scale micro-interactions, staggered card entrances, smooth tab crossfades, animated expand/collapse accordions, and a live 60fps radar globe with sonar pulse rings and orbiting satellite. |
| **Custom Modern Dark UI & Modals** | 100% custom animated glassmorphic bottom-sheets, pickers, input dialogs, and confirmation modals — zero stock Android `AlertDialog` popups — styled in Obsidian, Electric Cyan, and Indigo with bundled **Noto Sans** English typography. |
| **Built-in Root + Shizuku Engine** | Automatically uses built-in `su` Root radio cycling on rooted devices (zero external apps required) and seamlessly falls back to **Shizuku v13+** on non-rooted devices, with a configurable backend selector and Call Safety Guard. |
| **Customizable Targets & Thresholds** | Edit any of the 3 target HTTPS domains directly in Settings and choose your auto-stop threshold (`1/3`, `2/3`, or `3/3` targets). |
| **Top `/24` Prefix Analytics** | Automatically ranks the best-performing carrier IPv4 `/24` prefixes by unfiltered match rate inside the History tab. |
| **Privacy-Safe & Full JSON Export** | Export probe logs in either **Redacted Mode** (safe to share — strips exact IPs, timestamps, and cell IDs) or **Full Diagnostic Mode**. |
| **Alerts & Auto-Copy IP** | Built-in Test Alert sound/vibration button in Settings and optional **Auto-Copy Clean IP** to clipboard the instant a match is found. |
| **Automated CI/CD & Version-Synced Releases** | Includes `ci.yml` (Kotlin 2.0.21 unit + loopback HTTPS tests + APK verification) and `release.yml` (reads `versionName` from `app/build.gradle`, validates zero tag mismatch, signs the APK, creates the matching `v<version>` tag, and publishes the GitHub Release with `SHA256SUMS`). |

---

## Automated CI/CD & Zero-Conflict Versioning

`app/build.gradle` is the **single source of truth** for versioning (`versionName` & `versionCode`):

- **`.github/workflows/ci.yml`** runs on every push and pull request: installs verified Kotlin 2.0.21, verifies bundled dependency checksums, runs unit and loopback HTTPS probe tests (`tests/run.sh`), builds an aligned unsigned APK, and uploads it as a CI artifact.
- **`.github/workflows/release.yml`** runs on pushes to `main`, `v*` tag pushes, or manual dispatch:
  1. Reads `versionName` from `app/build.gradle` (e.g., `1.2.0`) and computes `v1.2.0`.
  2. If triggered by a tag push, it strictly verifies `tag == v<versionName>` (preventing version/tag drift).
  3. If triggered on `main` and `v<versionName>` does not yet exist, it runs all tests, builds & signs `OryvexFilter-<versionName>.apk`, generates `SHA256SUMS`, creates tag `v<versionName>`, and publishes the GitHub Release automatically. If the tag already exists, it skips gracefully without conflict.

To cut a new release, simply bump `versionName` and `versionCode` in `app/build.gradle` and push to `main`.

*(Optional signing secrets: configure `KEYSTORE_BASE64`, `KEYSTORE_PASS`, `KEY_ALIAS`, and `KEY_PASS` in GitHub Repository Secrets to sign releases with your persistent release key; otherwise, the workflow generates a valid signing key automatically.)*

---

## Building Locally

### Requirements
- JDK 11+
- Kotlin 2.0.21 CLI compiler (`KOTLIN_HOME` or `kotlinc` in `PATH`)
- Android SDK 35 (`platforms/android-35/android.jar` and `build-tools/35.0.0`)

```bash
export ANDROID_HOME=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
bash tools/build-apk.sh
```

Run tests:
```bash
bash tests/run.sh /path/to/json-20240303.jar
```

---

## Privacy & Security

- **Zero Analytics & Zero Telemetry:** No ad SDKs, crash reporters, or cloud uploads.
- **Local SQLite Storage:** Up to 500 recent probes stored on-device (`oryvex_filter.db`), clearable anytime in Settings.
- **Optional External Queries:** Public IP recording (`ipify`) can be disabled in Settings; ISP/ASN lookup (`ipapi.co`) only runs after explicit confirmation.

See [docs/privacy.md](docs/privacy.md) for full details.

---

## License & Brand Protection

**Copyright © 2026 Muvixo. All Rights Reserved.**

Oryvex Filter is governed by the **Oryvex Filter Proprietary Source-Available License & Brand Protection Agreement** (see [LICENSE](LICENSE)).

- Personal inspection and unmodified personal non-commercial builds are permitted.
- Unauthorized copying, cloning, rebranding, redistributing, or publishing derivatives is strictly prohibited.
- The names **Oryvex**, **Oryvex Filter**, **Muvixo**, package ID `com.muvixo.oryvexfilter`, and all visual assets are protected trademarks and brand property of **Muvixo**.

---

<p align="center">
  <strong>Created by Muvixo</strong> · Oryvex Filter v1.2.0 (100% Kotlin)
</p>
