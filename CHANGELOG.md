# Changelog

All notable changes to **Meru Browser** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] - 2026-12-07

### Added
- **Mozilla GeckoView Core:** Enhanced Tracking Protection (Standard & Strict), HTTPS-Only mode, Safe Browsing, Global Privacy Control (GPC), WebRTC IP leak protection, and isolated Private browsing sessions.
- **Graphite Monochrome Theme & Adaptive Toolbars:** True OLED Obsidian Dark and Alabaster Light modes with selectable Top, Bottom, and Split toolbar layouts and alternate launcher icons.
- **Tab Switcher & Tab Groups:** 2-column live thumbnail switcher with Regular/Private isolation, stacked 2×2 Tab Group cards, drag-and-drop and multi-select grouping, swipe-to-close, and a collapsible quick group browsing strip.
- **Proxy Hub:** Native Encrypted DNS (DoH) via GeckoView TRR, built-in WireGuard VPN tunnel support, Tor/Orbot routing, custom SOCKS5/HTTP proxy profiles, and IP check verification.
- **Built-in Password Manager & Autofill:** Android Keystore AES-256-GCM encrypted local vault with biometric/PIN gate, native GeckoView login save/update/autofill prompts (suppressed in Private Mode), strong password generator, and CSV import/export.
- **Web Apps & Cloned PWAs Hub:** Install websites as standalone distraction-free apps with home-screen shortcuts, plus isolated container cloning for multi-account sessions and a curated Discover directory.
- **Media & Playback Controls:** Background audio playback, automatic Picture-in-Picture (PiP), Autoplay policy selector, DRM/EME toggle, fullscreen brightness/volume/seek swipe gestures, playback speed controls, and Media Grabber defaults.
- **Built-in Power Tools WebExtension:** Media Grabber, Reader Mode, Live CSS/JS Page Editor, interactive JS Console, AI Summary Blocker, QR Code Scanner/Share, and Save as PDF.
- **Zero-Knowledge Encrypted Sync:** PBKDF2-SHA256 + AES-256-GCM vault backup/sync via Android SAF, WebDAV, or private GitHub Gist.
- **120 Hz Fluidity & Unified Motion:** Automatic high-refresh-rate display negotiation (90/120/144 Hz), VSync-aligned GeckoView rendering, off-main-thread cold-start hydration, and GPU-accelerated spring transitions (`MeruMotion`).

### Changed
- Licensed Meru Browser under **GNU General Public License v3.0 (GPLv3)** with full upstream open-source attribution.
- Wired built-in GitHub Releases updater to `Thefloatin-Cloud/meru-browser-`.
- Added Fastlane store metadata and automated signed GitHub Release workflow for Obtainium, IzzyOnDroid, F-Droid, and Accrescent distribution.
