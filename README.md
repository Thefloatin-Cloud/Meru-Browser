# Meru Browser

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84.svg)](app/build.gradle.kts)
[![Release](https://img.shields.io/github/v/release/Thefloatin-Cloud/meru-browser-)](https://github.com/Thefloatin-Cloud/meru-browser-/releases)
[![Engine](https://img.shields.io/badge/Engine-Mozilla%20GeckoView-FF7139.svg)](https://mozilla.github.io/geckoview/)

**Meru Browser** is a privacy-first, 100% open-source Android browser built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Mozilla GeckoView** — with zero proprietary Google Play Services, zero analytics, and zero telemetry.

---

## Key Features

### Privacy & Network Control
- **Mozilla GeckoView Engine:** Native Enhanced Tracking Protection (Standard & Strict), HTTPS-Only mode, Safe Browsing, Global Privacy Control (GPC), WebRTC IP leak protection, and isolated Private browsing sessions with full teardown.
- **Built-in Proxy Hub:**
  - **Encrypted DNS (DoH):** Native GeckoView TRR with Cloudflare, Quad9, Mullvad, NextDNS, AdGuard, or Custom HTTPS DoH endpoints (Automatic & Strict modes).
  - **WireGuard VPN:** Built-in `wireguard-tunnel` integration supporting `.conf` import and quick connect.
  - **Tor / Orbot Routing & Custom SOCKS5/HTTP Proxies:** Route traffic through Orbot or custom proxy hosts with built-in IP verification.
- **Built-in Password Manager & Autofill:** Android Keystore AES-256-GCM encrypted local vault gated by device biometrics (fingerprint/face/PIN fallback), native GeckoView login save/update/autofill prompts (strictly disabled in Private Mode), strong password generator, and CSV import/export.
- **Zero-Knowledge Encrypted Sync:** PBKDF2-SHA256 + AES-256-GCM encrypted vault sync via Android Storage Access Framework (SAF), self-hosted WebDAV, or private GitHub Gist.

### Browsing Experience & Power Tools
- **Graphite Monochrome Design & 120 Hz Fluidity:** True OLED Obsidian Dark and Alabaster Light themes, adaptive Top / Bottom / Split toolbar layouts, native 90/120/144 Hz display mode negotiation, and GPU-accelerated spring animations.
- **Tab Switcher & Tab Groups:** 2-column preview grid with Regular/Private isolation, stacked 2×2 Tab Group cards, drag-and-drop grouping, multi-select grouping, swipe-to-close, and a collapsible quick group browsing strip.
- **Web Apps & Isolated Cloned PWAs:** Install any website as a distraction-free standalone Web App with home-screen shortcuts, or **Clone Web Apps** into isolated GeckoView session containers to run multiple independent accounts side by side.
- **Media & Playback Controls:** Background audio playback, automatic Picture-in-Picture (PiP), Autoplay policy (Allow All / Muted Only / Block All), DRM/EME toggle, fullscreen swipe gestures (left-edge brightness, right-edge volume, horizontal seek), and playback speed controls.
- **Built-in Power Tools WebExtension (`meru-tools@merubrowser.app`):** Media Grabber (HLS/DASH/video stream sniffer & downloader), Reader Mode, Live CSS/JS Page Editor, interactive JS Console, AI Summary Blocker, QR Code Scanner & Share, and Save as PDF.

---

## Installation

### GitHub Releases (Direct APK)
Download the latest signed APK from the [Releases page](https://github.com/Thefloatin-Cloud/meru-browser-/releases) and verify its checksum against `SHA256SUMS.txt`.

### Obtainium (Automatic Updates from GitHub)
Add `https://github.com/Thefloatin-Cloud/meru-browser-` in [Obtainium](https://github.com/ImranR98/Obtainium) to track and auto-install signed releases directly from GitHub.

### Alternative Open-Source Stores
Meru Browser includes complete [Fastlane metadata](fastlane/metadata/android/en-US/) and zero proprietary dependencies for distribution on **IzzyOnDroid**, **F-Droid**, **Accrescent**, **Droid-ify**, and **Neo Store**. See [STORE_SUBMISSION.md](STORE_SUBMISSION.md) for store packaging and release signing instructions.

---

## Building from Source

### Prerequisites
- **JDK 21** (or JDK 17+)
- **Android SDK** with `compileSdk 36` (Android 16) and Build Tools
- **Gradle 8.x+**

### Build Commands
```bash
# Clone the repository
git clone https://github.com/Thefloatin-Cloud/meru-browser-.git
cd meru-browser-

# Build Debug APK
gradle :app:assembleDebug

# Build Release APK (minified + resource-shrunk)
gradle :app:assembleRelease
```

The built APK will be placed in `app/build/outputs/apk/debug/` or `app/build/outputs/apk/release/`.

### Automated CI & Signed Releases
- **Continuous Integration:** `.github/workflows/android-ci.yml` builds and uploads a debug APK artifact on every push and pull request.
- **Signed Releases:** `.github/workflows/release.yml` builds, aligns, signs with your repository keystore secrets, generates `SHA256SUMS.txt`, and publishes a GitHub Release automatically whenever you push a tag like `v1.1.0`.

---

## Privacy & Security

- Read our full [Privacy Policy](PRIVACY.md)
- Report security issues via [SECURITY.md](SECURITY.md) or email `apoorvmane001@gmail.com`
- Want to contribute? See [CONTRIBUTING.md](CONTRIBUTING.md)

---

## License & Attribution

**Meru Browser** is licensed under the **GNU General Public License v3.0 (GPL-3.0-or-later)**.  
Copyright © 2026 **Apoorv Mane** (`apoorvmane001@gmail.com`).

Meru Browser carries open-source attribution to `REBEL-ROOT/omni-browser` and `OpenChatGit/OmniBrowser` (MIT License). See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for full third-party component licenses.
