# Security Policy

## Supported Versions

Only the latest release of **VetroWave Desktop** receives security fixes. Please update from the [Releases](https://github.com/priyanshuujoshi/VetroWave-Desktop/releases) page before reporting an issue.

| Version | Supported |
| :--- | :--- |
| Latest release | Yes |
| Older releases | No |

## Reporting a Vulnerability

**Please do not open a public issue or pull request for a security vulnerability.**

Report vulnerabilities privately via the GitHub **Security** tab (**Report a vulnerability**) on [`priyanshuujoshi/VetroWave-Desktop`](https://github.com/priyanshuujoshi/VetroWave-Desktop/security), or email `zeusliveff@gmail.com`.

Please include:
- A clear description of the issue and its impact
- Affected component (`desktop`, `sharedUi`, `Offline Wi-Fi Transfer`, `LAN Connect`, or native SMTC bridge) and app version
- Steps to reproduce or a minimal proof of concept

## Scope
In scope:
- **VetroWave Desktop** Windows installers and portable builds published from this repository
- Local LAN Connect encryption (`DesktopConnectCrypto`), pairing, and Offline Wi-Fi Transfer HTTP portal (`DesktopWifiAndConnect`)
- Credential storage and release artifacts published on GitHub Releases

Out of scope:
- Third-party APIs/services (YouTube, Spotify, Discord, Last.fm, ListenBrainz)
- Modified forks or unauthorized third-party repacks
