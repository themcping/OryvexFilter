# Privacy Policy — Oryvex Filter

**Created by Muvixo**

During a user-initiated probe session, **Oryvex Filter** sends direct HTTPS requests to your configured target domains (default: `telegram.org`, `www.youtube.com`, `www.instagram.com`) and two control hosts (`example.com`, `www.wikipedia.org`). These endpoints observe your public IP address, and your ISP or carrier can observe the outgoing connections.

## Local Storage
- Up to **500 probe summaries** are stored locally on-device in `oryvex_filter.db`.
- Clear all history anytime via **Settings → Clear All Probe History**.
- Zero analytics, advertising SDKs, or remote uploads.

## Permissions & Engines
- **Built-in Root (`su`) / Shizuku (optional):** Used strictly to read and toggle airplane mode via hardcoded system commands.
- **Phone State (optional):** Used by Call Safety Guard to avoid toggling airplane mode during active voice calls and to log radio type (LTE/5G).
- **Location:** Never requested.

## Exports & External Lookups
- Public IP recording (`api.ipify.org` / `api6.ipify.org`) can be toggled off in Settings.
- Optional ISP/ASN lookups (`ipapi.co`) run only after explicit confirmation.
- Use **Redacted Export** (`OryvexFilter-Redacted.json`) when sharing diagnostics externally to strip exact IP addresses, timestamps, and cell IDs.
