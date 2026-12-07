# Privacy Policy for Meru Browser

**Effective Date:** December 7, 2026  
**Maintainer:** Apoorv Mane  
**Contact:** apoorvmane001@gmail.com  
**Source Code:** https://github.com/Thefloatin-Cloud/meru-browser-

---

## Core Principle

**Meru Browser does not collect, sell, share, or transmit your personal data, browsing history, telemetry, crash analytics, or advertising identifiers.** There are no third-party analytics SDKs, ad networks, or Google Play Services tracking libraries included in the app.

---

## Data Stored Locally on Your Device

All personal browser data stays strictly inside your device's private app storage unless you explicitly export or sync it:

- **Saved Passwords:** Encrypted locally with AES-256-GCM using keys stored in the hardware-backed Android Keystore and protected by your device's biometric/PIN lock.
- **Bookmarks, History, Tabs, Tab Groups & Preferences:** Stored locally in your device's app-private directory. You can clear browsing data selectively or completely at any time under **Settings → Privacy & Security**.
- **Private Mode Tabs:** Run in isolated ephemeral GeckoView contexts. Closing all Private tabs clears Private cookies, cache, storage, and prompts immediately, and credentials are never prompted for saving in Private Mode.
- **Installed & Cloned Web Apps (PWAs):** Each cloned Web App runs in an isolated GeckoView container with separate cookies and site storage that you can clear per app.

---

## Network Connections Made by Meru Browser

Meru Browser only initiates network connections for websites you visit or optional features you configure:

1. **Websites & Search Engines:** When you navigate to a URL or run a search, your request is sent directly to that website or your chosen search engine (default: DuckDuckGo).
2. **Optional Encrypted DNS (DoH):** If enabled, DNS queries are encrypted over HTTPS to the provider you select (e.g., Cloudflare, Quad9, Mullvad, NextDNS, AdGuard, or your custom DoH URL).
3. **Optional Proxy Hub (WireGuard / Tor / Custom Proxy):** If enabled, traffic is routed strictly through the WireGuard configuration, Orbot/Tor proxy, or custom proxy server you specify.
4. **Optional Zero-Knowledge Sync:** If you configure WebDAV or a private GitHub Gist sync, your data is encrypted locally with PBKDF2-SHA256 + AES-256-GCM using your passphrase *before* leaving your device.
5. **Optional GitHub Release Update Check:** Meru Browser can query the public GitHub Releases API (`api.github.com/repos/Thefloatin-Cloud/meru-browser-/releases/latest`) to notify you when a newer release APK is available. No personal identifiers are sent.
6. **Optional Mozilla Add-ons / WebExtensions:** Only contacted if you explicitly browse or install an extension from addons.mozilla.org or a custom XPI URL.

---

## Permissions Explained

Meru Browser requests only permissions needed for browser features you actively use:

- **Internet / Network State:** Required to load webpages and detect connectivity.
- **Biometric / Device Lock:** Used solely to unlock saved passwords before viewing, copying, editing, exporting, or autofilling.
- **Camera / Microphone / Location / Notifications:** Requested at runtime only when a website or tool (such as the QR code scanner or a video call site) asks for them, and can be denied or revoked at any time.
- **VPN Service (`BIND_VPN_SERVICE`):** Activated only if you enable the built-in WireGuard VPN mode in Proxy Hub.

---

## Contact

If you have questions or privacy concerns, open an issue on [GitHub](https://github.com/Thefloatin-Cloud/meru-browser-/issues) or email **apoorvmane001@gmail.com**.
