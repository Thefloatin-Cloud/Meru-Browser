# Meru Browser — Release & Alternative Store Submission Guide

Repository: **https://github.com/Thefloatin-Cloud/meru-browser-**  
Application ID: **`com.merubrowser.app`**  
License: **GNU GPLv3 (`GPL-3.0-or-later`)**  
Initial Public Release: **`v1.1.0` (`versionCode = 2`)**

---

## Step 1: Generate Your Private Release Keystore (One-Time Setup)

Run this once on your own computer (**never commit the `.jks` file to Git**):

```bash
keytool -genkeypair -v \
  -keystore meru-release.jks \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -alias meru-release
```

1. **Back up `meru-release.jks` and both passwords offline** (password manager / encrypted USB). Losing it means existing users cannot install future updates without uninstalling first.
2. Base64-encode the keystore for GitHub Actions:
   - **macOS / Linux:** `base64 -w 0 meru-release.jks` (on macOS: `base64 -i meru-release.jks | tr -d '\n'`)
   - **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("meru-release.jks"))`
3. In GitHub, go to **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `SIGNING_KEY_BASE64` — the single-line Base64 string above
   - `KEY_ALIAS` — `meru-release`
   - `STORE_PASSWORD` — your keystore password
   - `KEY_PASSWORD` — your key password

---

## Step 2: Publish `v1.1.0` on GitHub Releases (Unlocks Direct Download + Obtainium)

Once your code is pushed and the 4 secrets are added:

```bash
git tag v1.1.0
git push origin v1.1.0
```

GitHub Actions (`.github/workflows/release.yml`) automatically builds, aligns, signs, verifies, and publishes:
- `MeruBrowser-1.1.0-release.apk` (ready for direct sideloading, Obtainium, IzzyOnDroid, Uptodown, Amazon)
- `MeruBrowser-1.1.0-release.aab` (ready for Accrescent & Samsung Galaxy Store)
- `SHA256SUMS.txt`

Users can immediately install & auto-update via **Obtainium** by pasting:
`https://github.com/Thefloatin-Cloud/meru-browser-`

---

## Step 3: Add Screenshots for Store Listings

Before submitting to IzzyOnDroid / F-Droid / Accrescent, capture **4–6 PNG phone screenshots** from your device or emulator (e.g., Home screen, Tab Switcher with Tab Groups, Proxy Hub, Privacy & Security / Passwords, Media Settings, Standalone Web App) and place them in:

```text
fastlane/metadata/android/en-US/images/phoneScreenshots/
  1_home.png
  2_tab_groups.png
  3_proxy_hub.png
  4_privacy_passwords.png
  5_web_apps.png
  6_media_controls.png
```

`icon.png` (512×512), `featureGraphic.png` (1024×500), `title.txt`, `short_description.txt`, `full_description.txt`, and `changelogs/2.txt` are already pre-populated.

---

## Step 4: Submit to Alternative Android Stores

### 1. IzzyOnDroid (Fastest F-Droid-Compatible Repo — Appears in Droid-ify & Neo Store)
- Open a new inclusion request at **https://codeberg.org/IzzyOnDroid/repo/issues** (or via IzzyOnDroid's GitLab tracker).
- Provide:
  - **App Name:** Meru Browser
  - **Package ID:** `com.merubrowser.app`
  - **Source Repo:** `https://github.com/Thefloatin-Cloud/meru-browser-`
  - **License:** `GPL-3.0-or-later`
  - **Fastlane Metadata:** Present in `fastlane/metadata/android/en-US/`
  - **Release APK:** Attached to GitHub Releases (`v1.1.0`)

### 2. Official F-Droid
- Submit an RFP (Request for Packaging) or Merge Request to **https://gitlab.com/fdroid/fdroiddata**.
- Starter metadata recipe (`metadata/com.merubrowser.app.yml`):

```yaml
Categories:
  - Internet
License: GPL-3.0-or-later
AuthorName: Apoorv Mane
AuthorEmail: apoorvmane001@gmail.com
SourceCode: https://github.com/Thefloatin-Cloud/meru-browser-
IssueTracker: https://github.com/Thefloatin-Cloud/meru-browser-/issues
Changelog: https://github.com/Thefloatin-Cloud/meru-browser-/blob/main/CHANGELOG.md

AutoName: Meru Browser

RepoType: git
Repo: https://github.com/Thefloatin-Cloud/meru-browser-.git

Builds:
  - versionName: 1.1.0
    versionCode: 2
    commit: v1.1.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 1.1.0
CurrentVersionCode: 2
```

*(Note: Because Meru includes an optional GitHub Releases update checker, F-Droid may note `AntiFeatures: UpdateCheck` unless disabled in F-Droid builds—this is normal and accepted by F-Droid.)*

### 3. Accrescent (Modern Privacy-First Store for GrapheneOS & Android)
- Register at **https://accrescent.app** (free for FOSS apps).
- Upload `MeruBrowser-1.1.0-release.aab` from your GitHub Release.
- Link Privacy Policy: `https://github.com/Thefloatin-Cloud/meru-browser-/blob/main/PRIVACY.md`.

### 4. Mainstream Non-Play Stores (Optional Wider Reach)
All use the exact same signed APK/AAB, Fastlane icon/feature graphic, screenshots, and `PRIVACY.md` link:
- **Samsung Galaxy Store:** https://seller.samsungapps.com (upload `.aab` or `.apk`)
- **Uptodown:** https://developers.uptodown.com (upload `.apk`)
- **Amazon Appstore:** https://developer.amazon.com/apps-and-games (upload `.apk`)
- **Huawei AppGallery:** https://developer.huawei.com (upload `.apk` or `.aab`)
