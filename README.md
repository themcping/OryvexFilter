<p align="center">
  <img src="docs/banner.png" width="100%" alt="Oryvex Filter — Created by Muvixo">
</p>

<p align="center">
  <img src="https://img.shields.io/static/v1?label=Platform&message=Android+10%2B&color=22D3EE&labelColor=0F172A&style=for-the-badge" alt="Android 10+">
  <img src="https://img.shields.io/static/v1?label=Version&message=1.0.0&color=6366F1&labelColor=0F172A&style=for-the-badge" alt="Version 1.0.0">
  <img src="https://img.shields.io/static/v1?label=Engine&message=Root+%2B+Shizuku&color=0EA5E9&labelColor=0F172A&style=for-the-badge" alt="Root + Shizuku">
  <img src="https://img.shields.io/static/v1?label=CI%2FCD&message=Auto+Tag+%26+Release&color=10B981&labelColor=0F172A&style=for-the-badge" alt="CI/CD">
  <img src="https://img.shields.io/static/v1?label=License&message=Proprietary&color=FB7185&labelColor=0F172A&style=for-the-badge" alt="Proprietary License">
</p>

<p align="center">
  <strong>Censorship reachability diagnostics &amp; automated unfiltered IP monitor for Android.</strong><br>
  <em>Created by Muvixo</em>
</p>

---

## Overview

**Oryvex Filter** is a modern, zero-bloat Android network diagnostics and unfiltered-IP hunting utility engineered by **Muvixo**. It tests direct HTTPS reachability over both **IPv4** and **IPv6** against customizable target endpoints (`telegram.org`, `www.youtube.com`, `www.instagram.com`) alongside control hosts (`example.com`, `www.wikipedia.org`), tracks top-performing `/24` IP prefixes locally, and automates cellular airplane-mode cycling via a **Built-in Root (`su`) + Shizuku hybrid engine**.

> **Important:** Oryvex Filter is **not** a VPN or proxy tunnel. It measures direct reachability on your active network and helps locate unfiltered carrier IP ranges automatically.

---

## Key Features

| Feature | Description |
| :--- | :--- |
| **Custom Modern Dark UI & Modals** | 100% custom glassmorphic bottom-sheets, pickers, input dialogs, and confirmation modals with smooth animations — zero stock Android `AlertDialog` popups — styled in Obsidian, Electric Cyan, and Indigo with bundled **Noto Sans** English typography. |
| **Built-in Root + Shizuku Engine** | Automatically uses built-in `su` Root radio cycling on rooted devices (zero external apps required) and seamlessly falls back to **Shizuku v13+** on non-rooted devices, with a configurable backend selector and Call Safety Guard. |
| **Customizable Targets & Thresholds** | Edit any of the 3 target HTTPS domains directly in Settings and choose your auto-stop threshold (`1/3`, `2/3`, or `3/3` targets). |
| **Top `/24` Prefix Analytics** | Automatically ranks the best-performing carrier IPv4 `/24` prefixes by unfiltered match rate inside the History tab. |
| **Privacy-Safe & Full JSON Export** | Export probe logs in either **Redacted Mode** (safe to share — strips exact IPs, timestamps, and cell IDs) or **Full Diagnostic Mode**. |
| **Alerts & Auto-Copy IP** | Built-in Test Alert sound/vibration button in Settings and optional **Auto-Copy Clean IP** to clipboard the instant a match is found. |
| **Automated CI/CD & Version-Synced Releases** | Includes `ci.yml` (automated unit + loopback HTTPS tests + APK verification) and `release.yml` (reads `versionName` from `app/build.gradle`, validates zero tag mismatch, signs the APK, creates the matching `v<version>` tag, and publishes the GitHub Release with `SHA256SUMS`). |

---

## Automated CI/CD & Zero-Conflict Versioning

`app/build.gradle` is the **single source of truth** for versioning (`versionName` & `versionCode`):

- **`.github/workflows/ci.yml`** runs on every push and pull request: verifies bundled dependency checksums, runs unit and loopback HTTPS probe tests (`tests/run.sh`), builds an aligned unsigned APK, and uploads it as a CI artifact.
- **`.github/workflows/release.yml`** runs on pushes to `main`, `v*` tag pushes, or manual dispatch:
  1. Reads `versionName` from `app/build.gradle` (e.g., `1.0.0`) and computes `v1.0.0`.
  2. If triggered by a tag push, it strictly verifies `tag == v<versionName>` (preventing version/tag drift).
  3. If triggered on `main` and `v<versionName>` does not yet exist, it runs all tests, builds & signs `OryvexFilter-<versionName>.apk`, generates `SHA256SUMS`, creates tag `v<versionName>`, and publishes the GitHub Release automatically. If the tag already exists, it skips gracefully without conflict.

To cut a new release, simply bump `versionName` and `versionCode` in `app/build.gradle` and push to `main`.

*(Optional signing secrets: configure `KEYSTORE_BASE64`, `KEYSTORE_PASS`, `KEY_ALIAS`, and `KEY_PASS` in GitHub Repository Secrets to sign releases with your persistent release key; otherwise, the workflow generates a valid signing key automatically.)*

---

## Building Locally

### Requirements
- JDK 11+
- Android SDK 35 (`platforms/android-35/android.jar` and `build-tools/35.0.0`)

```bash
export ANDROID_HOME=/path/to/android-sdk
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
  <strong>Created by Muvixo</strong> · Oryvex Filter v1.0.0
</p>
