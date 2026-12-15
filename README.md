<div align="center">
  <br />
  <img src="src-tauri/icons/128x128@2x.png" alt="VetroWave Desktop" width="96" />
  <h1>VetroWave Desktop</h1>
  <p>
    <strong>Music Streaming &amp; Hi-Res Local Audio — Reimagined in Liquid Glass for Windows</strong>
  </p>
  <p>
    <sub>Native Rust Audio Engine &nbsp;·&nbsp; Word-Synced Motion Lyrics &nbsp;·&nbsp; AMOLED Dark &amp; Pure Light &nbsp;·&nbsp; 0–12s Crossfade &amp; Automix DJ</sub>
  </p>
  <p>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"><img src="https://img.shields.io/badge/Release-v1.0.0%20Windows%20x64-0ea5e9?style=for-the-badge&logo=windows" alt="Release v1.0.0 Windows x64" /></a>
    <a href="https://tauri.app/"><img src="https://img.shields.io/badge/Built%20With-Tauri%20v2%20%C2%B7%20Rust%20%C2%B7%20React%2019-2563eb?style=for-the-badge" alt="Tauri v2 · Rust · React 19" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Source--Available%20(Personal%20Build)-f59e0b?style=for-the-badge" alt="Source-Available Personal-Use License" /></a>
    <a href="https://github.com/joshipriyanshu91-ai/VetroWave"><img src="https://img.shields.io/badge/Companion-VetroWave%20Android-10b981?style=for-the-badge&logo=android" alt="VetroWave Android" /></a>
    <a href="#support--sponsorship"><img src="https://img.shields.io/badge/Sponsor-Support%20VetroWave-ec4899?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Sponsor & Support VetroWave" /></a>
  </p>
  <p>
    <a href="#feature-spotlights"><strong>Spotlights</strong></a> &nbsp;·&nbsp;
    <a href="#installation--personal-build"><strong>Download</strong></a> &nbsp;·&nbsp;
    <a href="#faq"><strong>FAQ</strong></a> &nbsp;·&nbsp;
    <a href="#support--sponsorship"><strong>Support</strong></a> &nbsp;·&nbsp;
    <a href="#contact"><strong>Contact</strong></a> &nbsp;·&nbsp;
    <a href="#credits--license"><strong>License</strong></a>
  </p>
</div>

<br />

<div align="center">
  <img src="screenshots/desktop-home.png" alt="VetroWave Desktop Home Overview" width="100%" />
  <br />
  <sub><em>Personalized time-of-day Home greeting, mood filters, Liquid Glass sidebar &amp; compact transport bar running natively on Windows 11.</em></sub>
</div>

---

## Feature Spotlights

### Now Playing & Drag-to-Reorder Up Next

Immerse yourself over a frosted translucent backdrop (`blur(48px)`) that softly carries your ambient colors without distracting text bleed-through.

- **Flush Liquid Glass Capsule Tabs:** Spring-physics pills across **Up Next · Lyrics · Comments · Related**
- **Clean Action Controls:** **Like** & **More (`⋯`)** menu housing Sleep Timer, Download, Dislike, Playlist Picker & Share
- **Drag-to-Reorder Queue:** Drag any track upward in **Up Next** (`≡`) or tap Play Next to queue it right after the active song
- **Keyboard Shortcuts:** <kbd>Space</kbd> play/pause · <kbd>Esc</kbd> collapse · <kbd>F11</kbd> fullscreen

<div align="center">
  <img src="screenshots/desktop-now-playing.png" alt="Now Playing & Draggable Up Next Queue" width="100%" />
</div>

---

### Word-Synced Motion Lyrics & Classic Sync

Follow every syllable in real time with Apple Music-style staggered glow and blur depth powered by [`binimum/am-lyrics`](https://github.com/binimum/am-lyrics), or switch cleanly to **Classic Sync**.

- Live syllable illumination with **Click any lyric line to seek** playback instantly
- Reliable fallback across YouTube Music timed lyrics & LRCLib without stalling during playback
- Fullscreen header bars auto-hide while reading and slide back smoothly on hover

<div align="center">
  <img src="screenshots/lyrics-demo.gif" alt="Live Word-Synced Lyrics Animation (1280x720 24fps)" width="100%" />
  <br />
  <sub><em>1280×720 · 24 fps live capture showing Apple Music Motion word-by-word illumination.</em></sub>
</div>

<br />

<div align="center">
  <img src="screenshots/desktop-lyrics.png" alt="Fullscreen Word-Synced Motion Lyrics View" width="100%" />
</div>

---

### Explore, Charts & Continuous Discovery

Browse new albums, singles, curated mood hubs, and regional charts — with continuous scroll pagination (`IntersectionObserver`) and clickable artist profiles.

<div align="center">
  <img src="screenshots/desktop-explore.png" alt="Explore New Releases & Moods" width="100%" />
</div>

---

### Instant Glass Search

Hit <kbd>Ctrl</kbd>+<kbd>F</kbd> anywhere to open live query suggestions alongside top Artist, Song, Album, and Playlist matches — plus universal **`⋯` track menus** on every song row and card (**Play Next**, **Add to queue**, **Liked songs**, **Playlist**, **Download**, **Go to artist**, **Dislike**, **Share**).

<div align="center">
  <img src="screenshots/desktop-search-bar.png" alt="Frosted Instant Search Suggestions & Hits" width="360" />
</div>

---

### AMOLED Dark, Pure Light & Liquid Glass Themes

Craft your ideal window atmosphere — from true pixel-pure `#000000` **AMOLED Dark** and clean studio **Pure Light** to dynamic **Album Art** color extraction across 18+ presets and custom color pickers. Switch surface materials between **Clear Glass**, **Frosted**, and **Solid**, and dock your player via **Auto**, **Toolbar**, **Floating**, or **Sidebar**.

<div align="center">
  <img src="screenshots/desktop-appearance.png" alt="AMOLED Dark, Pure Light & Curated Glass Themes" width="360" />
</div>

---

### Native Rust Hi-Res Audio & DJ Crossfade

Engineered around a dedicated Rust mixer (`symphonia` · `rubato` · `cpal`) for fast startup and seamless transitions:

- **Zero-Stall Streaming HLS:** Prefetches `init` + initial segments for ~1s playback start instead of waiting for whole tracks
- **0–12s Crossfade Studio:** **Smart Silence** trim or **Fixed Time** fades with **Equal Power**, **Linear**, and **S-Curve** curves
- **Gapless Albums & Automix DJ (Beta):** Automatic same-album continuity, 7-second harmonic DJ blends & `-14 LUFS` loudness matching
- **Native Multi-Format Decoding:** Plays local **FLAC, ALAC, WAV, AIFF, Opus, Vorbis, AAC & MP3** files cleanly
- **Sleep Timer & Endless Autoplay:** Built-in presets (`15m–60m`), **End of song**, custom `1–720` minute timers, and endless related song continuation

<div align="center">
  <img src="screenshots/desktop-audio-mix.png" alt="Rust Audio Engine & Crossfade Mixer" width="360" />
</div>

---

## Architecture Highlights

- **Two-Step Onboarding & Personalized Greeting:** Theme-driven setup flow (`Welcome to VetroWave` → Google Sign-In or skip) paired with dynamic *Good morning / afternoon / evening* Home greetings.
- **Offline Downloads Vault:** Downloads streams alongside embedded artwork & ID3/MP4 metadata tags via `lofty` for offline listening.
- **Local Hi-Res & Pluggable Sources:** Scans local lossless folders cleanly and connects external `M3U`, `M3U8`, and `JSON Feed` audio streams.
- **Windows System Tray & DPAPI Security:** Close-to-tray background playback with transport controls, while Google cookies stay encrypted locally using Windows DPAPI (`CryptProtectData`).
- **43 Native Rust Unit Tests:** Covers InnerTube parsers, Opus/PCM decoding, `yt-dlp/ejs` challenge resolution, crossfade curves, local tag scanning, and DPAPI encryption roundtrips.

<details>
<summary><strong>Tech Stack & Crate Breakdown</strong></summary>
<br />

- **Desktop Shell:** Tauri `2` (`tray-icon`), Windows System Tray, Native WinForms Folder Picker
- **Frontend UI:** React `19.1`, TypeScript `5.8`, Vite `6`, CSS Container Queries & Custom Glass Shaders
- **Lyrics Motion:** `@uimaxbai/am-lyrics` (`1.11.2`, Web Component) + InnerTube / LRCLib Fallback
- **Audio & Tags:** `cpal 0.18`, `symphonia 0.6`, `symphonia-opus 0.1`, `rubato 5`, `lofty 0.26`
- **Core & Crypto:** `ytm_core` (Rust), `tokio`, `reqwest 0.13` (`native-tls`, HTTP/2), `boa_engine 0.22` (`yt-dlp/ejs`), Windows DPAPI (`windows-sys 0.61`)

</details>

---

## Installation & Personal Build

### Option A — Prebuilt Windows Releases

Download the Windows x64 installer directly from the **[Releases](https://github.com/priyanshuujoshi/VetroWave-Desktop/releases)** page:
- **NSIS Setup:** `VetroWave_1.0.0_x64-setup.exe`
- **MSI Installer:** `VetroWave_1.0.0_x64_en-US.msi`

### Option B — Build From Source (Personal Use)

Requires **Windows 10/11 (x64)**, [Rust + MSVC Build Tools](https://rustup.rs/), **Node.js 20+**, and the Microsoft Edge WebView2 Runtime:

```powershell
git clone https://github.com/priyanshuujoshi/VetroWave-Desktop.git
cd VetroWave-Desktop
npm install
npm run tauri dev    # run locally
npm run tauri build  # build release exe + setup installers
```

---

## FAQ

<details>
<summary><strong>Do I need to sign in with Google to use VetroWave Desktop?</strong></summary>
<p>No. You can choose <strong>Continue without signing in</strong> during onboarding to browse Explore, stream music, play local Hi-Res files, and view synced lyrics immediately. Signing in with Google unlocks your YouTube Music Liked Songs, Library, Playlists, History, and Brand Channels.</p>
</details>

<details>
<summary><strong>Does it play local lossless audio alongside YouTube Music?</strong></summary>
<p>Yes. Add your music folders in <strong>Local Hi-Res</strong> to scan and play <code>FLAC</code>, <code>ALAC</code>, <code>WAV</code>, <code>AIFF</code>, <code>Opus</code>, <code>Vorbis</code>, <code>AAC</code>, and <code>MP3</code> files with embedded cover art, sample-rate/bit-depth metadata, and full crossfade/loudness support.</p>
</details>

<details>
<summary><strong>How are my Google session cookies stored?</strong></summary>
<p>Session cookies are encrypted at rest on your PC using Windows Data Protection API (<strong>DPAPI</strong> / <code>CryptProtectData</code>) — no plaintext session tokens are saved to disk or included in source control.</p>
</details>

<details>
<summary><strong>Can I keep music playing when closing the window?</strong></summary>
<p>Yes. Keep <strong>Background tray playback</strong> enabled in <strong>Audio &amp; Mix</strong> and closing the window minimizes VetroWave cleanly to the Windows System Tray with Play/Pause, Next, Previous, Show, and Quit controls.</p>
</details>

---

## Support & Sponsorship

If **VetroWave Desktop** brings joy to your music setup, consider supporting ongoing development:

### International Payments & Sponsorship

<div align="center">
  <p>
    <a href="https://github.com/sponsors/priyanshuujoshi">
      <img src="https://img.shields.io/badge/GitHub%20Sponsors-priyanshuujoshi-ea4aaa?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="GitHub Sponsors" />
    </a>
  </p>
  <p>
    <sub>Supports international cards &amp; PayPal via GitHub Sponsors, or click the <strong>Sponsor</strong> button at the top of this repository (Ko-fi can also be linked in <a href=".github/FUNDING.yml"><code>.github/FUNDING.yml</code></a>).</sub>
  </p>
</div>

<br />

### Scan to Pay (Google Pay / UPI)

<div align="center">
  <img src="assets/support-upi-qr.png" alt="Priyanshu Joshi Google Pay QR Code" width="300" />
  <br /><br />
  <strong>Google Pay / UPI ID:</strong> <code>priyanshujoshi1521@okhdfcbank</code>
  <br />
  <sub>Scan cleanly with Google Pay or any supported UPI app.</sub>
</div>

---

## Contact

Have feedback, bug reports, or questions about **VetroWave Desktop**? Reach out directly:

<div align="center">
  <p>
    <a href="mailto:zeusliveff@gmail.com">
      <img src="https://img.shields.io/badge/Email-zeusliveff%40gmail.com-ea4335?style=for-the-badge&logo=gmail&logoColor=white" alt="Email zeusliveff@gmail.com" />
    </a>
    <a href="https://www.reddit.com/user/zeusliveff/">
      <img src="https://img.shields.io/badge/Reddit-u%2Fzeusliveff-ff4500?style=for-the-badge&logo=reddit&logoColor=white" alt="Reddit u/zeusliveff" />
    </a>
    <a href="https://discord.com/users/998245249530990633">
      <img src="https://img.shields.io/badge/Discord-Connect-5865f2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord Profile" />
    </a>
    <a href="https://x.com/Priyanshu210808">
      <img src="https://img.shields.io/badge/X-%40Priyanshu210808-000000?style=for-the-badge&logo=x&logoColor=white" alt="X @Priyanshu210808" />
    </a>
  </p>
</div>

- **Email:** [zeusliveff@gmail.com](mailto:zeusliveff@gmail.com)
- **Reddit:** [reddit.com/user/zeusliveff](https://www.reddit.com/user/zeusliveff/)
- **Discord:** [discord.com/users/998245249530990633](https://discord.com/users/998245249530990633)
- **X (Twitter):** [x.com/Priyanshu210808](https://x.com/Priyanshu210808)

---

## Credits & License

- **Creators:** Designed & engineered by **Priyanshu & Antigravity** (`Copyright (c) 2026 Priyanshu`).
- **License ([`LICENSE`](LICENSE)):** Released under the **VetroWave Desktop Source-Available Personal-Use License** — you are welcome to view the source code and build **VetroWave Desktop** for your own **personal, non-commercial use**. **Redistribution, republishing, hosting, or commercial distribution of source modifications or compiled binaries is strictly prohibited without prior written permission.**
- **Third-Party Open-Source Acknowledgements ([`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md)):**
  - **[kasvith/ytms](https://github.com/kasvith/ytms)** — Original macOS reference client (`MIT License`, Copyright (c) 2026 Kasun Vithanage).
  - **[binimum/am-lyrics](https://github.com/binimum/am-lyrics)** — Apple Music-style synced lyrics web component (`@uimaxbai/am-lyrics`, `MPL-2.0 License`).
  - **[yt-dlp/ejs](https://github.com/yt-dlp/ejs)** — Stream challenge solver scripts (`Unlicense` / `ISC` / `MIT`).
