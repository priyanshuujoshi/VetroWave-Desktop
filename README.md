<div align="center">
  <br />
  <img src="desktop/src/main/resources/logo_minimal.png" alt="VetroWave Desktop" width="96" />
  <h1>VetroWave Desktop</h1>
  <p>
    <strong>YouTube Music, Spotify Sync &amp; Hi-Res Local Audio for Windows — Crafted in Clear Liquid Glass</strong>
  </p>
  <p>
    <sub>AMOLED White &amp; Dark Themes &nbsp;·&nbsp; Word-Synced Motion Lyrics &nbsp;·&nbsp; Spotify &amp; Link Import &nbsp;·&nbsp; Listen Together Parties</sub>
  </p>
  <p>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/latest"><img src="https://img.shields.io/github/v/release/priyanshuujoshi/VetroWave-Desktop?style=for-the-badge&labelColor=0d1117" alt="Latest Release" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/github/license/priyanshuujoshi/VetroWave-Desktop?style=for-the-badge&labelColor=0d1117" alt="License GPL-3.0" /></a>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"><img src="https://img.shields.io/github/downloads/priyanshuujoshi/VetroWave-Desktop/total?style=for-the-badge&labelColor=0d1117" alt="Downloads" /></a>
    <a href="https://vetrowave-presence.pages.dev/api/stats/live"><img src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fvetrowave-presence.pages.dev%2Fapi%2Fstats%2Flive%3Fformat%3Djson&query=%24.total&style=for-the-badge&label=LISTENING%20NOW&labelColor=0d1117&color=10b981" alt="Listening now" /></a>
  </p>
  <p>
    <a href="https://vetrowave.pages.dev">
      <img src="https://img.shields.io/badge/Website-vetrowave.pages.dev-38bdf8?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Website" />
    </a>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/latest">
      <img src="https://img.shields.io/badge/Download%20for%20Windows-v2.0.8%20x64-0A84FF?style=for-the-badge&logo=data%3Aimage%2Fsvg%2Bxml%3Bbase64%2CPHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAyNCAyNCIgZmlsbD0id2hpdGUiPjxwYXRoIGQ9Ik0yIDJoOS4zdjkuM0gyVjJ6bTEwLjcgMEgyMnY5LjNoLTkuM1Yyek0yIDEyLjdoOS4zVjIySDJ2LTkuM3ptMTAuNyAwSDIyVjIyaC05LjN2LTkuM3oiLz48L3N2Zz4%3D&logoColor=white" alt="Download for Windows" />
    </a>
    <a href="https://github.com/priyanshuujoshi/VetroWave">
      <img src="https://img.shields.io/badge/Companion-VetroWave%20Android-10b981?style=for-the-badge&logo=android&logoColor=white" alt="VetroWave Android" />
    </a>
    <a href="#support--sponsorship">
      <img src="https://img.shields.io/badge/Sponsor-Support%20VetroWave-ec4899?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Support VetroWave" />
    </a>
  </p>
  <p>
    <a href="#update-highlights--whats-new-in-v208"><strong>What's New</strong></a> &nbsp;·&nbsp;
    <a href="#feature-comparison-v205--v206"><strong>Changelog</strong></a> &nbsp;·&nbsp;
    <a href="#visual-showcase"><strong>Showcase</strong></a> &nbsp;·&nbsp;
    <a href="#themes--appearance-options"><strong>Themes</strong></a> &nbsp;·&nbsp;
    <a href="#download--installation"><strong>Download</strong></a> &nbsp;·&nbsp;
    <a href="#credits--upstream-attribution"><strong>Credits</strong></a> &nbsp;·&nbsp;
    <a href="#contact"><strong>Contact</strong></a>
  </p>
</div>

<br />

> [!NOTE]
> **Free Software & Attribution:** **VetroWave Desktop** is free software licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md). Built on the open-source playback and library architecture of [**BitChord**](https://github.com/kushagrasinghx/BitChord) (`GPL-3.0`) alongside Compose Multiplatform Desktop, Liquid Glass chrome, 27+ curated themes, word-synced motion lyrics inspired by [`binimum/am-lyrics`](https://github.com/binimum/am-lyrics), Spotify account/link imports, and Listen Together rooms.

---

## Update Highlights & What's New in v2.0.8

- **Vio (Beta) Voice Assistant on PC:** Built-in voice assistant with hands-free wake word, custom auto-recording global hotkey, parallel offline English &amp; Hindi speech recognition (`Parakeet TDT v3` + `AI4Bharat IndicConformer`), song search, and playback/window commands.
- **Karaoke &amp; Smart AutoMix:** Real-time mid-side vocal reduction (250 Hz – 4.2 kHz) and equal-power Smart AutoMix transitions with bass swap &amp; tempo folding.
- **Redesigned Settings &amp; Theme Studio:** Clean centered translucent cards across every page with live **Theme &amp; accent** preview, Custom Theme Studio, compact segmented pills, and deep sub-setting search.
- **Live Audio Pipeline:** View the real-time signal chain (Source → DSP → EQ/Karaoke/AutoMix → Output DAC) directly from the Audio Output sheet.

### Previous (`v2.0.6`)

<div align="center">
  <img src="screenshots/release-highlights.png" alt="VetroWave Desktop v2.0.6 Feature Highlights" width="100%" />
</div>

<br />

- **Self-Updater ZIP Staging Fix:** Fixed a staging failure (`staged-v2.0.x\runtime\legal\java.base\ADDITIONAL_LICENSE_INFO (The system cannot find the path specified)`) caused by Windows backslash directory entries in ZIP archives. Portable release archives are now packaged with POSIX `/` directory separators for seamless in-app upgrades from `v2.0.4+` as well as future releases.
- **Clean In-App Changelog Formatting:** Strips inline HTML tags (`<kbd>`, etc.) inside the **New update available** modal instead of showing raw markup.

### Previous (`v2.0.5`)

- **YouTube Music Playlists Sync Fix:** Signed-in YouTube Music playlists (user-created, saved, radio mixes, and Liked Music) now fetch concurrently via `libraryPlaylistsAll` and appear immediately inside **All Playlists** and the **Sidebar Playlists** list without blocking behind full Library Songs pagination or failing if non-playlist shelves are still loading.
- **Google Sign-In Session & Brand Channel Persistence:** Captures live `ytcfg` identity (`DELEGATED_SESSION_ID`, `DATASYNC_ID`, `SESSION_INDEX`) during Chrome sign-in, persists the active Google / Brand channel across restarts, applies `Innertube.selectChannel` before Library loads, and automatically detects Brand Account playlists when switching or resuming sessions.

### Previous (`v2.0.4`)

- **True Self-Updating Install & Auto-Restart:** Clicking **Download Now** in the update prompt downloads & verifies the release archive in the background with live byte progress and reveals **Install & Restart**, which cleanly swaps the app runtime in-place, updates Windows uninstall metadata, and relaunches the new version automatically (like Android) instead of opening a `.zip` in Explorer.
- **Crystal-Clear Update Dialog & Clean Changelog Formatting:** Fixed excessive transparency bleed-through behind **New update available** in Clear Glass mode and formatted GitHub release notes cleanly without raw Markdown image tags or symbols.
- **Album & Playlist Background Gradient Toggle:** Added an on-by-default **Album & Playlist Background Gradient** toggle under **Settings → Appearance** so Light Mode users can turn off artwork-sampled header washes while preserving crisp black/accent Play pill contrast.

### Previous (`v2.0.3`)

- **Live Wi-Fi File Transfer Size & Byte Progress:** Dynamically formats every track, staged queue, nearby peer catalog, and batch size in **GB / MB / KB** across both VetroWave Desktop UI and the offline browser portal, showing real-time **bytes transferred / total**, speed (`MB/s`), percentage bar, single-track pull from nearby phones, and a **Cancel** control.
- **Real-Time Browser XHR Upload Progress:** Phone/browser uploads to Windows now stream via `XMLHttpRequest` (`upload.onprogress`) so senders see live `MB / MB (pct%)` per track instead of static status text.
- **Stability & Socket Hardening:** Added `CoroutineExceptionHandler` isolation on both Wi-Fi Transfer & LAN Connect scopes, atomic `.part` file staging with auto-cleanup on failed/cancelled transfers, clean thread-pool shutdown on server stop, and guaranteed `HttpURLConnection.disconnect()` cleanup.

### Previous (`v2.0.2`)

- **Default Centered Player, Larger Artwork & Clean Minimal Modes:** Enlarged single-column centered album artwork (`480–490dp`) with proportional controls, cleanly centered grouping when hiding player controls, **Album Art & Title Only** support inside **Lyrics mode** too, hover-only window controls, and **Best Part** chorus-jump pill (YouTube Heatmap & chorus resolution) with crisp clipped glass rendering.
- **3 Controller Bar Styles & Borderless Fullscreen Video:** Switch smoothly between **Top Bar**, **Bottom Docked Bar**, and **Floating Glass Pill**; watch official videos inside an adaptive borderless player with corner **Lyrics** and **Queue** drawers; refined Mini Player corner radius & custom dark system-tray popup menu.
- **Consistent DM Sans Typography, Progressive Blur & Theme Studio:** Bundled **DM Sans** font across windows, popups, and context menus; refined `18dp` progressive top fade; Clear/Frosted/Solid Liquid Glass options; **System Default**, **Light**, **Dark** + **27+ Themes**; **Accent-colored iOS Toggle Switches**; phone-style scrollable **Appearance** settings; and **Heart (`♥`)** likes across Artist pages too.
- **Cross-Device Phone Sync, Offline Wi-Fi Transfer & Windows Integration:** Discover paired phones on LAN for playback handoff & remote control; scan QR (`http://<ip>:8787`) for two-way offline Wi-Fi music file transfer; Windows SMTC / WacOS Dynamic Island metadata publishing; **VetroPerfect Output** audio routing; and background GitHub release update alerts (<kbd>F1</kbd>).

---

## Feature Comparison (`v2.0.5 → v2.0.6`)

| Feature Area | Previous (`v2.0.5`) | New (`v2.0.6`) |
| :--- | :--- | :--- |
| **In-App Update ZIP Staging** | Failed on Windows `\` directory entries (`java.base\ADDITIONAL_LICENSE_INFO`) | POSIX `/` release ZIP packaging + backslash-safe `DesktopSelfUpdater.extractStagedZip` |
| **Changelog Dialog Markup** | Rendered literal `<kbd>F1</kbd>` tags | Strips inline HTML tags (`<kbd>`, etc.) cleanly |

### Previous (`v2.0.4 → v2.0.5`)

| Feature Area | Previous (`v2.0.4`) | New (`v2.0.5`) |
| :--- | :--- | :--- |
| **Playlists Section Loading** | Blocked behind full `LIBRARY_SONGS` loop & dropped saved mixes/Liked Music | Instant concurrent `libraryPlaylistsAll()` merge showing every playlist in Library + Sidebar |
| **Google Channel Scope** | Dropped `ytcfg` on sign-in & forgot selected Brand Channel on restart | Captures `ytcfg`, persists selected channel, & auto-detects Brand Account libraries |

### Previous (`v2.0.3 → v2.0.4`)

| Feature Area | Previous (`v2.0.3`) | New (`v2.0.4`) |
| :--- | :--- | :--- |
| **In-App Updates** | Downloaded `-portable.zip` and opened Windows Explorer | **Download Now → Install & Restart** automatically swaps files & relaunches new version |
| **Update Popup Visuals** | Clear glass modal bled underlying artwork & dumped raw Markdown | Crisp readable modal surface, formatted changelog notes, live MB progress & Cancel |
| **Album & Playlist Gradient** | Header gradient always enabled | On by default; toggleable off in **Settings → Appearance** for Light Mode |

---

## Visual Showcase

*(Every screenshot below is captured live from **VetroWave Desktop v2.0.1** in the **AMOLED White · Clear Glass** theme featuring **"Sienna" by The Marías**, tightly cropped edge-to-edge, upscaled & sharpened, and sized responsively so 2-column grids align side-by-side on PC while automatically expanding to full screen width on mobile.)*

### 1 · Live Feed Scrolling, Explore & `[V] radio`

Dynamic time-of-day **Home** greeting, mood pills, featured playlists paired with balanced song grids, smooth inertial feed scrolling, full-artwork **Explore** tiles, and **`[V] radio`** live On Air stations.

<p align="center">
  <img src="screenshots/browse-scroll-demo.gif" alt="Smooth Scrolling VetroWave Desktop Home Showcase" width="812" />
</p>

<p align="center">
  <img src="screenshots/desktop-explore.png" alt="Explore Moods and Genres in White Theme" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-radio.png" alt="VetroWave Radio in White Theme" width="400" />
</p>

---

### 2 · Full-Bleed Artist Profiles, Search & Liquid Glass Popups

Browse full-bleed **Artist** hero pages (**The Marías · *Submarine***), press <kbd>Ctrl</kbd>+<kbd>K</kbd> anywhere for instant catalog search, and control playback cleanly from **Liquid Glass overlays** (the Now Playing `⋯` menu, **Sleep Timer**, and frosted search suggestions).

<p align="center">
  <img src="screenshots/desktop-artist.png" alt="The Marias Artist Hero Playing Sienna" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-search.png" alt="Instant Search Results for Sienna The Marías" width="400" />
</p>

<p align="center">
  <img src="screenshots/desktop-overlays-showcase.png" alt="Liquid Glass 3-Dot Menu, Frosted Sleep Timer & Search Suggestions" width="812" />
</p>

---

### 3 · Live Motion Lyrics, Clean Cover Mode & Fullscreen (`"Sienna" by The Marías`)

Real-time **Apple Music-style syllable-by-syllable illumination** and smooth multi-line upward scrolling during **"Sienna" by The Marías** (*Submarine*), paired with borderless **1080p Fullscreen** (`Esc`/`F11`), hover-only top controls, and a minimalist **Album Art & Title Only** cover mode inside `⋯`.

<p align="center">
  <img src="screenshots/lyrics-demo.gif" alt="Live Animated Synced Lyrics — Sienna by The Marías" width="812" />
</p>

<p align="center">
  <img src="screenshots/desktop-now-playing.png" alt="Windowed Now Playing — Sienna by The Marías" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-clean-cover.png" alt="Minimal Album Art and Title Only Mode — Sienna" width="400" />
</p>

<p align="center">
  <img src="screenshots/desktop-lyrics.png" alt="Windowed Synced Motion Lyrics — Sienna" width="812" />
</p>

<p align="center">
  <sub><em>Animated GIF captures live Chorus word-synced illumination &amp; upward scrolling for <strong>"Sienna" by The Marías</strong>. Download the full 1080p MP4 clip in <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/latest">v2.0.1 Release assets</a>.</em></sub>
</p>

---

### 4 · Settings, Account Sync, Listen Together & Direct Updates

Left-attached Settings with sub-page search, **Google YouTube Music**, **Spotify Account Connect**, **Paste Playlist Link** importer, **Listen Together** rooms, **0–12s Crossfade**, **Smart AutoMix**, **10-Band EQ**, and direct **GitHub Release Updates**.

<p align="center">
  <img src="screenshots/desktop-settings.png" alt="Left-Attached Settings Overview in White Theme" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-appearance.png" alt="Appearance Studio, Glass Styles and 5 VetroWave Logos" width="400" />
</p>

<p align="center">
  <img src="screenshots/desktop-integrations.png" alt="Account Sync, Spotify and Playlist Link Importer" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-listen-together.png" alt="Listen Together Synced Parties" width="400" />
</p>

<p align="center">
  <img src="screenshots/desktop-playback-eq.png" alt="Playback Crossfade, AutoMix and Audio Settings" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/desktop-updates.png" alt="VetroWave Desktop v2.0.1 Direct GitHub Updater" width="400" />
</p>

---

## Themes & Appearance Options

VetroWave Desktop ships with deep theming controls so you can adapt every pane, card rim, and backdrop blur:

- **Core Modes (`Basics`):** **Basic Light**, **Normal Dark**, **Slate Grey**, pure `#000000` **AMOLED Dark**, and crisp **AMOLED White**.
- **Curated Aura & Color Palettes (`27+` Presets):** Organized across **Aura**, **Blue & Teal** (*Cobalt Sky, Deep Navy, Ocean Slate, Pacific Teal, Emerald Night, Mint Breeze*), **Red & Warm** (*VetroWave Classic, Rose Quartz, Sakura Rose, Peach Silk*), and **Purple** (*Violet Dusk, Lavender Mist*), plus a **Custom Theme Studio** and **Follow Playing Artwork Palette**.
- **Glass Materials, Accents & Logos:** Switch surfaces between **Clear Glass**, **Frosted**, and **Opaque / Solid**, customize your **Accent Color**, toggle **Progressive Blur**, and choose from **5 VetroWave Logos** (**Minimal V**, **OG Gradient**, **Nothing Matrix**, **Monochrome**, **Crimson Glass**).

<p align="center">
  <img src="screenshots/theme-amoled-dark.png" alt="AMOLED Dark Frosted Theme" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/theme-cobalt-sky.png" alt="Cobalt Sky Clear Theme" width="400" />
</p>

<p align="center">
  <img src="screenshots/theme-rose-quartz.png" alt="Rose Quartz Light Frosted Theme" width="400" />
  &nbsp;&nbsp;
  <img src="screenshots/theme-emerald-night.png" alt="Emerald Night Clear Theme" width="400" />
</p>

---

## Download & Installation

### Option A — Prebuilt Windows Releases

<div align="center">
  <p>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/latest">
      <img src="https://img.shields.io/badge/Download%20for%20Windows-v2.0.8%20Latest%20Release-0A84FF?style=for-the-badge&logo=data%3Aimage%2Fsvg%2Bxml%3Bbase64%2CPHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAyNCAyNCIgZmlsbD0id2hpdGUiPjxwYXRoIGQ9Ik0yIDJoOS4zdjkuM0gyVjJ6bTEwLjcgMEgyMnY5LjNoLTkuM1Yyek0yIDEyLjdoOS4zVjIySDJ2LTkuM3ptMTAuNyAwSDIyVjIyaC05LjN2LTkuM3oiLz48L3N2Zz4%3D&logoColor=white" alt="Download for Windows" />
    </a>
  </p>
</div>

1. Click **Download for Windows** above to open the latest **`v2.0.8`** release on GitHub.
2. Pick your preferred Windows x64 package:
   - **`VetroWave-Desktop-v2.0.8-win-x64-setup.exe`** *(Recommended — compact ~128 KB VetroWave Dark Glass Setup Wizard with instant offline/web install & uninstaller)*
   - **`VetroWave-Desktop-v2.0.8-win-x64.msi`** *(~720 KB MSI package launching the identical branded Dark Glass Setup Wizard + `/qn` silent deploy)*
   - **`VetroWave-Desktop-v2.0.8-win-x64-portable.zip`** *(Zero-install offline portable archive)*
3. Existing installs update automatically in-app (**Download Now → Install & Restart**) from **Settings → Updates** (<kbd>F1</kbd>).

### Option B — Build From Source

Requires **Windows 10/11 (x64)**, **JDK 17**, and `ffmpeg` on `PATH` (for media decoding):

```powershell
git clone https://github.com/priyanshuujoshi/VetroWave-Desktop.git
cd VetroWave-Desktop
.\gradlew.bat :desktop:run         # launch VetroWave Desktop locally
.\installer\build_setup.ps1        # build compact dark-glass Setup Wizard (~140 KB)
.\gradlew.bat :desktop:packageMsi  # build Windows .msi package
.\gradlew.bat :desktop:test        # run desktop unit tests
```

---

## Support & Sponsorship

If **VetroWave Desktop** upgrades your daily music listening setup, consider supporting ongoing maintenance & updates:

<div align="center">
  <p>
    <a href="https://github.com/sponsors/priyanshuujoshi">
      <img src="https://img.shields.io/badge/GitHub%20Sponsors-priyanshuujoshi-ea4aaa?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="GitHub Sponsors" />
    </a>
  </p>
  <sub>Supports international cards &amp; PayPal via GitHub Sponsors, or click the <strong>Sponsor</strong> button at the top of this repository.</sub>
  <br /><br />
  <img src="assets/support-upi-qr.png" alt="Priyanshu Joshi Google Pay QR Code" width="260" />
  <br /><br />
  <strong>Google Pay / UPI ID:</strong> <code>priyanshujoshi1521@okhdfcbank</code>
</div>

---

## Contact

<div align="center">
  <p>
    <a href="mailto:zeusliveff@gmail.com">
      <img src="https://img.shields.io/badge/Email-zeusliveff%40gmail.com-ea4335?style=for-the-badge&logo=gmail&logoColor=white" alt="Email" />
    </a>
    <a href="https://www.reddit.com/user/zeusliveff/">
      <img src="https://img.shields.io/badge/Reddit-u%2Fzeusliveff-ff4500?style=for-the-badge&logo=reddit&logoColor=white" alt="Reddit" />
    </a>
    <a href="https://discord.com/users/998245249530990633">
      <img src="https://img.shields.io/badge/Discord-Connect-5865f2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord" />
    </a>
    <a href="https://x.com/Priyanshu210808">
      <img src="https://img.shields.io/badge/X-%40Priyanshu210808-000000?style=for-the-badge&logo=x&logoColor=white" alt="X" />
    </a>
  </p>
</div>

---

## Disclaimer & Non-Affiliation

> [!IMPORTANT]
> **Strict Non-Affiliation Notice:** **VetroWave Desktop** is an independent, community open-source project maintained by Priyanshu Joshi and has **no connection, affiliation, endorsement, partnership, or sponsorship** with **Google LLC** (**YouTube**, **YouTube Music**, **Google Drive**), **Apple Inc.** (**Apple Music**), **Microsoft Corporation** (**Windows**), **Spotify AB**, **Discord Inc.**, **Last.fm / MetaBrainz**, or any other technology companies, platforms, or record labels whose services or protocols are referenced or interoperated with by this application. All trademarks, logos, album artwork, and audio streams remain the property of their respective owners.

---

## Credits, Upstream Attribution & License

VetroWave Desktop is free open-source software licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [`LICENSE`](LICENSE) and [`NOTICE.md`](NOTICE.md):

- **[`kushagrasinghx/BitChord`](https://github.com/kushagrasinghx/BitChord) (`GPL-3.0`):** Created by **Kushagra Singh** and contributors — forms the core shared Kotlin Multiplatform catalog, InnerTube client, player state architecture, EQ/Automix design, and Listen Together foundation integrated into VetroWave Desktop.
- **Apple Music Word-Synced Lyrics Contributors & Architecture:**
  - **[`binimum/am-lyrics`](https://github.com/binimum/am-lyrics)** (`@uimaxbai/am-lyrics` by **binimum / uimaxbai**, `MPL-2.0`) & **BiniLyrics** (`lyrics-api.binimum.org`) — Apple Music syllable/word-synced TTML timing structure, ISRC recording resolution, wipe easing curves, and motion-lyrics visual design.
  - **[`boidushya/better-lyrics`](https://github.com/boidushya/better-lyrics)** (**BetterLyrics** by **Boidushya**) — Keyless Apple Music TTML syllable timing provider (`lyrics-api.boidu.dev`).
  - **[`lrc.red`](https://lrc.red)**, **LyricsPlus**, **LRCLIB**, and **KuGou** — Community synced lyrics catalogs & fallback timing providers.
- **[`EchoMusicApp/Echo-Music`](https://github.com/EchoMusicApp/Echo-Music) (`GPL-3.0`), `NewPipeExtractor`, `Coil 3`, `Compose Multiplatform`, and `KizzyRPC`:** Liquid Glass surface inspiration, stream extraction, media artwork caching, and Discord Rich Presence.
