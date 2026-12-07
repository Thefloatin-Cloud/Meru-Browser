# Contributing to Meru Browser

Thank you for helping make **Meru Browser** faster, cleaner, and more private!

## Ways to Contribute

- **Report Bugs:** Open a GitHub Issue with your Android version, device model, app version, and clear reproduction steps.
- **Request Features:** Share privacy-respecting UX or engine ideas via GitHub Issues.
- **Submit Code / PRs:** Fix bugs, improve GeckoView compatibility, refine Compose performance, or add translations.

## Development Setup

1. **Fork & Clone** the repository:
   ```bash
   git clone https://github.com/Thefloatin-Cloud/meru-browser-.git
   cd meru-browser-
   ```
2. **Requirements:**
   - Android Studio (latest stable) or command-line Android SDK (`compileSdk 36`)
   - JDK 21 (or JDK 17+)
3. **Build & Verify:**
   ```bash
   gradle :app:assembleDebug
   ```

## Guidelines

- **100% FOSS Only:** Do not introduce proprietary SDKs, Google Play Services, Firebase analytics, or closed-source binary blobs.
- **Privacy First:** Never log sensitive user inputs (passwords, private browsing URLs, sync passphrases).
- **UI & Design:** Keep Jetpack Compose UI aligned with Meru's Graphite Monochrome Material 3 theme (`Theme.kt` / `LocalMeruColors`) and unified motion tokens (`MeruMotion.kt`), with proper accessibility `contentDescription`s and 48dp touch targets.
- **Keep PRs Focused:** Target one bug fix or feature per pull request, and include a concise summary (plus screenshots/recordings for UI changes).

## Licensing

By submitting a contribution to Meru Browser, you agree that your contribution will be licensed under the project's **GNU General Public License v3.0 (GPL-3.0-or-later)** (see [LICENSE](LICENSE)).

## Contact

Questions? Reach out via [GitHub Issues](https://github.com/Thefloatin-Cloud/meru-browser-/issues) or email **apoorvmane001@gmail.com**.
