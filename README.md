<div align="center">
  <br />
  <img src="src-tauri/icons/128x128@2x.png" alt="VetroWave Desktop Logo" width="112" />
  <h1>VetroWave Desktop</h1>
  <p>
    <strong>Liquid Glass YouTube Music &amp; Hi-Res Local Audio Client for Windows</strong>
  </p>
  <p>
    <sub>Native Rust DSP • 3D Morphing Glass UI • Word-Synced Motion Lyrics • Offline Vault &amp; Pluggable Sources</sub>
  </p>
  <br />
  <p>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"><img src="https://img.shields.io/badge/Windows%2010%20%2F%2011-x64%20Native-0ea5e9?style=for-the-badge&logo=windows" alt="Platform: Windows x64" /></a>
    <a href="https://tauri.app/"><img src="https://img.shields.io/badge/Engine-Tauri%20v2%20%C2%B7%20Rust%20%C2%B7%20React%2019-2563eb?style=for-the-badge" alt="Tauri v2 · Rust · React 19" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Source--Available%20(Personal%20Build)-f59e0b?style=for-the-badge" alt="License: Personal Build Only" /></a>
    <a href="https://github.com/joshipriyanshu91-ai/VetroWave"><img src="https://img.shields.io/badge/Android-VetroWave%20Mobile-10b981?style=for-the-badge&logo=android" alt="Companion: VetroWave Android" /></a>
  </p>
  <p>
    <a href="#download--personal-build"><strong>Download Installer</strong></a> &nbsp;·&nbsp;
    <a href="#live-motion-lyrics-showcase"><strong>Live Animation</strong></a> &nbsp;·&nbsp;
    <a href="#desktop-gallery"><strong>Screenshots</strong></a> &nbsp;·&nbsp;
    <a href="#architecture--features"><strong>Features</strong></a> &nbsp;·&nbsp;
    <a href="#credits--license"><strong>Credits &amp; License</strong></a>
  </p>
  <br />
</div>

---

<div align="center">
  <h2>Live Motion Lyrics Showcase</h2>
  <p><sub>Real-time word-by-word animated glow over a frosted translucent Now Playing canvas (1280×720 · 24 fps)</sub></p>
  <img src="screenshots/lyrics-demo.gif" alt="VetroWave Desktop Word-Synced Lyrics Animation" width="900" />
</div>

---

## About the Project

**VetroWave Desktop** reimagines a flagship streaming and Hi-Res local audio player natively for **Windows 10/11**. Powered by a zero-stall **Rust** audio backend (`symphonia` + `rubato` + `cpal`) and a layered **Liquid Glass UI** in **Tauri v2 + React 19**, every interaction feels tactile — from flush spring-physics capsule tabs and adaptive album-art backdrops to drag-to-reorder queues, true pixel-pure **AMOLED Dark**, and studio **Pure Light** modes.

> Mobile listener? Also check out the companion **[VetroWave Android Edition](https://github.com/joshipriyanshu91-ai/VetroWave)**.

---

## Desktop Gallery

<table>
  <tr>
    <td align="center" width="50%">
      <img src="screenshots/desktop-home.png" alt="Home Screen with Greeting & Liquid Glass UI" />
      <br />
      <strong>Home &amp; Time-of-Day Greeting</strong>
      <br />
      <sub>Dynamic greeting, mood filters, adaptive Liquid Glass sidebar &amp; compact transport cluster</sub>
    </td>
    <td align="center" width="50%">
      <img src="screenshots/desktop-explore.png" alt="Explore New Releases & Moods" />
      <br />
      <strong>Explore, Charts &amp; Moods</strong>
      <br />
      <sub>New releases, top shelves, genre hubs &amp; continuous scroll auto-pagination</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="screenshots/desktop-now-playing.png" alt="Now Playing Screen & Up Next Drag Queue" />
      <br />
      <strong>Now Playing &amp; Drag-to-Reorder Up Next</strong>
      <br />
      <sub>Frosted translucent backdrop, flush glass tabs, <code>👍 / ⋯</code> menu &amp; draggable queue</sub>
    </td>
    <td align="center" width="50%">
      <img src="screenshots/desktop-lyrics.png" alt="Fullscreen Word-Synced Motion Lyrics" />
      <br />
      <strong>Distraction-Free Motion Lyrics</strong>
      <br />
      <sub>Syllable-synced glow with hover-revealed top bar &amp; instant engine switching</sub>
    </td>
  </tr>
</table>

### UI & Audio Spotlights

<table>
  <tr>
    <td align="center" width="33.3%">
      <img src="screenshots/desktop-search-bar.png" alt="Search Suggestions & Instant Results" height="430" />
      <br />
      <strong>Instant Glass Search</strong>
      <br />
      <sub>Frosted popover with live suggestions, artists, tracks &amp; albums (<code>Ctrl+F</code>)</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="screenshots/desktop-appearance.png" alt="Appearance & Curated Glass Themes" height="430" />
      <br />
      <strong>AMOLED Dark, Pure Light &amp; Themes</strong>
      <br />
      <sub>True <code>#000000</code> OLED black, Pure Light, Album Art sync &amp; Clear/Frosted/Solid glass</sub>
    </td>
    <td align="center" width="33.3%">
      <img src="screenshots/desktop-audio-mix.png" alt="Audio & Crossfade Mixer Controls" height="430" />
      <br />
      <strong>Audio &amp; Mix Studio</strong>
      <br />
      <sub>0–12s crossfade curves, Smart Silence trim, Automix DJ (Beta), Gapless &amp; Tray mode</sub>
    </td>
  </tr>
</table>

---

## Architecture & Features

| Category | Capabilities |
| :--- | :--- |
| **Liquid Glass & Themes** | • **Two-step onboarding** (`Welcome to VetroWave` → Google Sign-In or skip) & live **Home time greeting**<br />• **AMOLED Dark** (`#000000`), **Pure Light**, 18+ curated glass presets, **Album Art** color extraction, & **Custom** pickers<br />• **Clear Glass / Frosted / Solid** finishes + **Auto / Toolbar / Floating / Sidebar** mini-player docks<br />• Flush spring-morphing **3D glass capsule tabs** (`MorphGlassTabs`) with pointer drag & hover polish |
| **Word-Synced Lyrics** | • **Apple Music Motion** syllable-level glow & staggered depth (`binimum/am-lyrics`)<br />• **Classic Sync** timed & plain fallback sourced from YouTube Music + LRCLib (`Click any line to seek`)<br />• Auto-hide fullscreen top navigation & lyrics mode bars that reveal cleanly on hover |
| **Rust Hi-Res Audio** | • Zero-stall **streaming HLS** (`init` + 2-segment prefetch) over pooled HTTP/2 keep-alive connections<br />• **FLAC, ALAC, WAV, AIFF, Opus, Vorbis, AAC & MP3** decoding (`symphonia`, `symphonia-opus`, `rubato`, `cpal`)<br />• **0–12s Crossfade** (`Smart Silence` / `Fixed Time`, `Equal Power` / `Linear` / `S-Curve`), **Gapless Albums**, **Automix DJ (Beta)** & **`-14 LUFS`** normalization |
| **Queue & Discovery** | • **Drag-to-reorder Up Next** + universal **`⋯` context menu** (**Play Next**, **Add to queue**, **Liked songs**, **Playlists**, **Download**, **Go to artist**, **Dislike**, **Share**)<br />• **Endless continuation** auto-queues related tracks & next shelves when any playlist or album ends, plus **Shuffle / Repeat (`Off / All / One`)**<br />• **Auto-load on scroll** (`IntersectionObserver`) across Home, Search, Collections, Library & Comments<br />• **Sleep Timer** (`Off`, `15m–60m`, `End of song`, and Custom `1–720 min`) |
| **Local, Offline & System** | • **Offline Downloads Vault** saving M4A/audio with embedded cover art & tags via `lofty`<br />• **Local Hi-Res Scanner** for Windows Music & custom folders + **Pluggable M3U / M3U8 / JSON Sources**<br />• **Windows System Tray** (`Show`, `Play/Pause`, `Next`, `Previous`, `Quit`) + close-to-tray background playback<br />• Local Google cookies encrypted at rest using Windows **DPAPI** (`CryptProtectData`) |

<details>
<summary><strong>Tech Stack & Under the Hood Details</strong></summary>
<br />

| Layer | Technologies |
| :--- | :--- |
| **Desktop Shell** | Tauri `2` (`tray-icon`), Windows System Tray, Native WinForms Folder Picker |
| **Frontend UI** | React `19.1`, TypeScript `5.8`, Vite `6`, CSS Container Queries & Custom Glass Shaders |
| **Lyrics Engine** | `@uimaxbai/am-lyrics` (`1.11.2`, Web Component) + InnerTube / LRCLib Fallback |
| **Audio & Tags** | `cpal 0.18`, `symphonia 0.6`, `symphonia-opus 0.1`, `rubato 5`, `lofty 0.26` |
| **Core & Crypto** | `ytm_core` (Rust), `tokio`, `reqwest 0.13` (`native-tls`, HTTP/2), `boa_engine 0.22` (`yt-dlp/ejs`), Windows DPAPI (`windows-sys 0.61`) |

</details>

---

## Download & Personal Build

### Option 1 — Prebuilt Windows Releases
Download the latest Windows x64 installer (**`VetroWave_1.0.0_x64-setup.exe`** or **`VetroWave_1.0.0_x64_en-US.msi`**) directly from the **[Releases](https://github.com/priyanshuujoshi/VetroWave-Desktop/releases)** page.

### Option 2 — Build Locally From Source (Personal Use)

1. **Install prerequisites (Windows 10 / 11 x64):**
   - [Rust & Cargo](https://rustup.rs/) (MSVC toolchain) + Visual Studio C++ Build Tools
   - [Node.js 20+](https://nodejs.org/) & Microsoft Edge WebView2 Runtime
2. **Clone & build:**
   ```powershell
   git clone https://github.com/priyanshuujoshi/VetroWave-Desktop.git
   cd VetroWave-Desktop
   npm install

   # Run in dev mode
   npm run tauri dev

   # Or compile your own release binary & Windows installers
   npm run tauri build
   ```
3. Compiled outputs appear under:
   - `target/release/vetrowave-desktop.exe`
   - `target/release/bundle/nsis/VetroWave_1.0.0_x64-setup.exe`
   - `target/release/bundle/msi/VetroWave_1.0.0_x64_en-US.msi`

---

## Roadmap

- Handoff sync between VetroWave Desktop and VetroWave Android
- Dedicated macOS & Linux desktop packages
- Hardware WASAPI Exclusive / ASIO output support

---

## Credits & License

- **Creators:** Designed & engineered by **Priyanshu & Antigravity** (`Copyright (c) 2026 Priyanshu`).
- **License ([`LICENSE`](LICENSE)):** Published under the **VetroWave Desktop Source-Available Personal-Use License** — you are welcome to view the source code and build **VetroWave Desktop** for your own **personal, non-commercial use**. **Redistribution, republishing, hosting, or commercial distribution of source modifications or compiled binaries is strictly prohibited without prior written permission.**
- **Third-Party Open-Source Acknowledgements ([`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md)):**
  - **[kasvith/ytms](https://github.com/kasvith/ytms)** — Original macOS reference client (`MIT License`, Copyright (c) 2026 Kasun Vithanage).
  - **[binimum/am-lyrics](https://github.com/binimum/am-lyrics)** — Apple Music-style synced lyrics web component (`@uimaxbai/am-lyrics`, `MPL-2.0 License`).
  - **[yt-dlp/ejs](https://github.com/yt-dlp/ejs)** — Stream challenge solver scripts (`Unlicense` / `ISC` / `MIT`).
