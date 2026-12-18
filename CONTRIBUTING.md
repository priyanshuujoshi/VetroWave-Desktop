# Contributing to VetroWave Desktop

Thank you for contributing to **VetroWave Desktop**! Follow these guidelines to keep contributions clean and consistent across the Windows Desktop app and shared KMP UI modules.

## Proposing Changes
- For significant layout, theme, or cross-device protocol changes, open a GitHub Issue first to discuss design details.
- Bug fixes, UI polish, documentation updates, and focused tests can be opened directly as Pull Requests.

## Pull Request Workflow
1. Fork **priyanshuujoshi/VetroWave-Desktop** and branch from `main` (e.g., `fix/mini-player-corners` or `feat/tray-control`).
2. Keep pull requests scoped to one change and include screenshots or test verification where relevant.

## Development Setup
- **JDK**: Java 17 (Eclipse Temurin 17 recommended).
- **OS**: Windows 10/11 (`x64`).
- **Audio & Video Backend**: `ffmpeg` / `ffprobe` available on `PATH` for desktop stream playback.

## Build & Test Commands
From the repository root:

```powershell
# Run VetroWave Desktop directly
.\gradlew.bat :desktop:run

# Run all shared and desktop unit tests
.\gradlew.bat :shared:jvmTest :sharedUi:jvmTest :desktop:test

# Build Windows installers (.exe / .msi) and portable bundle
.\gradlew.bat :desktop:createDistributable :desktop:packageExe :desktop:packageMsi
```

## Code Quality
- Follow idiomatic Kotlin and Jetpack Compose Desktop conventions (`DM Sans` typography, `desktopVetroGlass` modifiers, state-driven controllers).
- Keep all window Chrome, Mini Player, Lyrics, and Settings surfaces consistent across Light, Dark, and System Default modes.
- Verify `:shared:jvmTest`, `:sharedUi:jvmTest`, and `:desktop:test` pass before submitting.

## License
**VetroWave Desktop** is free software licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [`LICENSE`](LICENSE). All contributions must be compatible with **GPL-3.0**.
