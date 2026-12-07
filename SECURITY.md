# Security Policy

## Supported Versions

Security updates and GeckoView engine upgrades are provided for the latest release line:

| Version | Supported |
| ------- | --------- |
| 1.1.x   | Yes       |
| < 1.1.0 | No        |

## Reporting a Vulnerability

If you discover a security or privacy vulnerability in Meru Browser (for example, in the Android Keystore password vault, Private Mode isolation, intent handling, WebExtension messaging, or Proxy Hub routing), **please do not open a public GitHub issue**.

Instead, report it responsibly via either:

1. **GitHub Private Security Advisories:** https://github.com/Thefloatin-Cloud/meru-browser-/security/advisories/new
2. **Direct Email:** `apoorvmane001@gmail.com` with subject `[Meru Security] <brief summary>`

Please include:
- Steps to reproduce or proof-of-concept details
- Affected app version and Android OS version
- Potential impact

You can expect an acknowledgment within **72 hours** and coordinated disclosure once a fix is ready.

## Engine Vulnerabilities

Core web-rendering and JavaScript engine vulnerabilities in Mozilla GeckoView are tracked upstream by Mozilla and addressed via timely `org.mozilla.geckoview` dependency updates (monitored weekly by Dependabot).
