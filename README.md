<div align="center">
  <br />
  <img src="src-tauri/icons/128x128@2x.png" alt="VetroWave Desktop" width="108" />
  <h1>VetroWave Desktop</h1>
  <p>
    <strong>Music Streaming &amp; Hi-Res Local Audio — Reimagined in Liquid Glass for Windows</strong>
  </p>
  <p>
    <sub>Native Rust Audio Engine &nbsp;·&nbsp; Word-Synced Motion Lyrics &nbsp;·&nbsp; AMOLED Dark &amp; Pure Light &nbsp;·&nbsp; 0–12s Crossfade &amp; Automix DJ</sub>
  </p>
  <br />
  <p>
    <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"><img src="https://img.shields.io/badge/Release-v1.0.0%20Windows%20x64-0ea5e9?style=for-the-badge&logo=windows" alt="Release v1.0.0 Windows x64" /></a>
    <a href="https://tauri.app/"><img src="https://img.shields.io/badge/Built%20With-Tauri%20v2%20%C2%B7%20Rust%20%C2%B7%20React%2019-2563eb?style=for-the-badge" alt="Tauri v2 · Rust · React 19" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Source--Available%20(Personal%20Build)-f59e0b?style=for-the-badge" alt="Source-Available Personal-Use License" /></a>
    <a href="https://github.com/joshipriyanshu91-ai/VetroWave"><img src="https://img.shields.io/badge/Companion-VetroWave%20Android-10b981?style=for-the-badge&logo=android" alt="VetroWave Android" /></a>
    <a href="#support--sponsorship"><img src="https://img.shields.io/badge/Sponsor-Support%20VetroWave-ec4899?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Sponsor & Support VetroWave" /></a>
  </p>
  <p>
    <a href="#installation--personal-build"><strong>Download &amp; Install</strong></a> &nbsp;·&nbsp;
    <a href="#feature-spotlights"><strong>Feature Spotlights</strong></a> &nbsp;·&nbsp;
    <a href="#hd-screen-gallery"><strong>Gallery</strong></a> &nbsp;·&nbsp;
    <a href="#faq"><strong>FAQ</strong></a> &nbsp;·&nbsp;
    <a href="#support--sponsorship"><strong>Support</strong></a> &nbsp;·&nbsp;
    <a href="#credits--license"><strong>Credits &amp; License</strong></a>
  </p>
  <br />
  <img src="screenshots/desktop-home.png" alt="VetroWave Desktop Home Overview" width="920" />
  <br />
  <sub><em>Personalized Home greeting, mood filter pills, Liquid Glass sidebar &amp; compact transport bar running natively on Windows 11.</em></sub>
</div>

---

## Feature Spotlights

<table>
  <tr>
    <td width="45%" valign="middle">
      <h3>Now Playing &amp; Drag-to-Reorder Up Next</h3>
      <p>
        Immerse yourself over a frosted translucent backdrop (<code>blur(48px)</code>) that softly carries your ambient colors without distracting text bleed-through.
      </p>
      <ul>
        <li>Flush spring-physics capsule tabs across <strong>Up Next · Lyrics · Comments · Related</strong></li>
        <li>Clean <strong>Like 👍</strong> &amp; <strong>More ⋯</strong> menu housing Sleep Timer, Download, Dislike, Playlist Picker &amp; Share</li>
        <li>Drag any track upward in <strong>Up Next</strong> (<code>≡</code>) or click Play Next to queue it right after the active song</li>
        <li>Keyboard ready: <kbd>Space</kbd> play/pause · <kbd>Esc</kbd> collapse · <kbd>F11</kbd> fullscreen</li>
      </ul>
    </td>
    <td width="55%" align="center" valign="middle">
      <img src="screenshots/desktop-now-playing.png" alt="Now Playing & Draggable Up Next Queue" />
    </td>
  </tr>
  <tr>
    <td width="55%" align="center" valign="middle">
      <img src="screenshots/lyrics-demo.gif" alt="Live Word-Synced Lyrics Animation (1280x720 24fps)" />
    </td>
    <td width="45%" valign="middle">
      <h3>Word-Synced Motion Lyrics &amp; Classic Sync</h3>
      <p>
        Follow every syllable in real time with Apple Music-style staggered glow and blur depth powered by <code>binimum/am-lyrics</code>, or switch cleanly to <strong>Classic Sync</strong>.
      </p>
      <ul>
        <li>Live syllable illumination with <strong>Click any lyric to seek</strong> playback instantly</li>
        <li>Seamless fallback across YouTube Music timed lyrics &amp; LRCLib without stalling during playback</li>
        <li>Fullscreen bars auto-hide while reading and slide back smoothly on hover</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="45%" valign="middle">
      <h3>AMOLED Dark, Pure Light &amp; Liquid Glass Themes</h3>
      <p>
        Craft the exact window atmosphere you want — from pitch-black OLED minimalism to shimmering glass surfaces driven by live album art.
      </p>
      <ul>
        <li><strong>AMOLED Dark</strong> (true pixel-pure <code>#000000</code> canvas) &amp; neutral studio <strong>Pure Light</strong></li>
        <li>18+ curated presets plus custom Primary, Secondary &amp; Deep color pickers</li>
        <li><strong>Clear Glass</strong>, <strong>Frosted</strong>, or <strong>Solid</strong> surface finishes &amp; 4 mini-player docks (<em>Auto · Toolbar · Floating · Sidebar</em>)</li>
      </ul>
    </td>
    <td width="55%" align="center" valign="middle">
      <img src="screenshots/desktop-appearance.png" alt="AMOLED Dark, Pure Light & Curated Glass Themes" height="440" />
    </td>
  </tr>
  <tr>
    <td width="55%" align="center" valign="middle">
      <img src="screenshots/desktop-audio-mix.png" alt="Rust Audio Engine & Crossfade Mixer" height="440" />
    </td>
    <td width="45%" valign="middle">
      <h3>Native Rust Hi-Res Audio &amp; DJ Crossfade</h3>
      <p>
        Built around a dedicated Rust mixer (<code>symphonia</code> · <code>rubato</code> · <code>cpal</code>) engineered for instant playback and seamless transitions.
      </p>
      <ul>
        <li>Streaming HLS startup prefetches <code>init</code> + 2 segments (~1s playback start, zero whole-song waits)</li>
        <li><strong>0–12s Crossfade</strong> with <em>Smart Silence</em> trim &amp; <em>Equal Power / Linear / S-Curve</em> blends</li>
        <li><strong>Gapless Albums</strong>, <strong>Automix DJ (Beta)</strong> 7s blends &amp; <code>-14 LUFS</code> loudness matching</li>
        <li>Decodes local <strong>FLAC, ALAC, WAV, AIFF, Opus, Vorbis, AAC &amp; MP3</strong> natively</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="45%" valign="middle">
      <h3>Instant Glass Search &amp; Continuous Discovery</h3>
      <p>
        Jump straight to any song, artist, album, or playlist with zero page reloads and infinite scroll loading.
      </p>
      <ul>
        <li>Hit <kbd>Ctrl</kbd>+<kbd>F</kbd> anywhere to focus search with instant suggestions &amp; artist avatars</li>
        <li><strong>Auto-load on scroll</strong> across Home, Search, Playlists, Library &amp; Comments</li>
        <li>Universal <strong>⋯ Track Menu</strong> on every song row &amp; card: <em>Play Next, Add to queue, Liked songs, Playlist, Download, Artist &amp; Share</em></li>
        <li><strong>Endless Continuation:</strong> automatically spins up related tracks &amp; shelves once albums finish</li>
      </ul>
    </td>
    <td width="55%" align="center" valign="middle">
      <img src="screenshots/desktop-search-bar.png" alt="Frosted Instant Search Suggestions & Hits" height="440" />
    </td>
  </tr>
</table>

---

## HD Screen Gallery

<table>
  <tr>
    <td align="center" width="50%">
      <img src="screenshots/desktop-explore.png" alt="Explore New Releases & Moods" />
      <br />
      <strong>Explore, Charts &amp; Moods</strong>
      <br />
      <sub>New releases, regional shelves, charts &amp; clickable artist profiles</sub>
    </td>
    <td align="center" width="50%">
      <img src="screenshots/desktop-lyrics.png" alt="Fullscreen Motion Lyrics View" />
      <br />
      <strong>Fullscreen Motion Lyrics</strong>
      <br />
      <sub>Word-synced illumination against translucent album artwork</sub>
    </td>
  </tr>
</table>

---

## Native All the Way Down

<table>
  <tr>
    <td width="25%" valign="top">
      <strong>Welcome &amp; Greeting</strong><br />
      <sub>Two-step Liquid Glass setup flow with Google Sign-In or skip, plus dynamic <em>Good morning / afternoon / evening</em> Home headers.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>Offline Vault</strong><br />
      <sub>Downloads audio streams with embedded cover art &amp; ID3/MP4 metadata tags via <code>lofty</code> for offline listening.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>Local Hi-Res &amp; Sources</strong><br />
      <sub>Scans local lossless folders plus pluggable <code>M3U</code>, <code>M3U8</code> &amp; <code>JSON Feed</code> external audio sources.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>Tray &amp; Sleep Timer</strong><br />
      <sub>Close-to-tray background playback with media controls, plus <code>15–60m</code>, <em>End of song</em>, and custom minute timers.</sub>
    </td>
  </tr>
  <tr>
    <td width="25%" valign="top">
      <strong>DPAPI Auth Vault</strong><br />
      <sub>YouTube Music &amp; Brand Channel cookies stay encrypted locally using Windows <code>CryptProtectData</code>.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>Pooled HTTP/2</strong><br />
      <sub>Fast <code>reqwest</code> TLS keep-alive pools, async playback pings &amp; instant track switching.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>Compact Responsive UI</strong><br />
      <sub>CSS container queries adapt the toolbar cleanly so icons never overlap on small windows.</sub>
    </td>
    <td width="25%" valign="top">
      <strong>43 Native Unit Tests</strong><br />
      <sub>Verified parsers, Opus/PCM decoder, EJS challenge solver, crossfade curves &amp; DPAPI roundtrip.</sub>
    </td>
  </tr>
</table>

---

## Installation & Personal Build

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Option A — Windows Releases</h3>
      <p>Download prebuilt Windows x64 packages directly from GitHub Releases:</p>
      <ul>
        <li><strong>NSIS Setup:</strong> <code>VetroWave_1.0.0_x64-setup.exe</code></li>
        <li><strong>MSI Installer:</strong> <code>VetroWave_1.0.0_x64_en-US.msi</code></li>
      </ul>
      <p>
        <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"><strong>Go to Releases →</strong></a>
      </p>
    </td>
    <td width="50%" valign="top">
      <h3>Option B — Build From Source (Personal Use)</h3>
      <p>Requires <strong>Windows 10/11 (x64)</strong>, <a href="https://rustup.rs/">Rust + MSVC Build Tools</a>, <strong>Node.js 20+</strong>, and WebView2 Runtime:</p>
<pre><code>git clone https://github.com/priyanshuujoshi/VetroWave-Desktop.git
cd VetroWave-Desktop
npm install
npm run tauri dev    # run locally
npm run tauri build  # build release exe + setup</code></pre>
    </td>
  </tr>
</table>

<details>
<summary><strong>Tech Stack &amp; Crate Architecture</strong></summary>
<br />

| Layer | Technologies |
| :--- | :--- |
| **Desktop Shell** | Tauri `2` (`tray-icon`), Windows System Tray, Native WinForms Folder Picker |
| **Frontend UI** | React `19.1`, TypeScript `5.8`, Vite `6`, CSS Container Queries & Custom Glass Shaders |
| **Lyrics Motion** | `@uimaxbai/am-lyrics` (`1.11.2`, Web Component) + InnerTube / LRCLib Fallback |
| **Audio & Tags** | `cpal 0.18`, `symphonia 0.6`, `symphonia-opus 0.1`, `rubato 5`, `lofty 0.26` |
| **Core & Crypto** | `ytm_core` (Rust), `tokio`, `reqwest 0.13` (`native-tls`, HTTP/2), `boa_engine 0.22` (`yt-dlp/ejs`), Windows DPAPI (`windows-sys 0.61`) |

</details>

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

If **VetroWave Desktop** improves your daily listening, you can support ongoing development using **GitHub Sponsors / International Cards** or **Indian UPI**:

<table>
  <tr>
    <td width="50%" valign="middle" align="center">
      <h3>India — Google Pay &amp; Any UPI App</h3>
      <img src="assets/support-upi-qr.png" alt="Priyanshu Joshi GPay UPI QR Code" width="230" />
      <br /><br />
      <strong>UPI ID:</strong> <code>priyanshujoshi1521@okhdfcbank</code>
      <br />
      <sub>Scan using Google Pay, PhonePe, Paytm, BHIM, or any Indian UPI app.</sub>
    </td>
    <td width="50%" valign="middle" align="center">
      <h3>International Support</h3>
      <p>
        Support globally via GitHub Sponsors, Buy Me a Coffee, or Ko-fi using international cards or PayPal:
      </p>
      <p>
        <a href="https://github.com/sponsors/priyanshuujoshi">
          <img src="https://img.shields.io/badge/GitHub%20Sponsors-priyanshuujoshi-ea4aaa?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="GitHub Sponsors" />
        </a>
      </p>
      <p>
        <sub>Click the <strong>Sponsor</strong> button at the top of the repository anytime to choose a funding option.</sub>
      </p>
      <p>
        <sub><em>Note: Buy Me a Coffee &amp; Ko-fi quick-tip links can be activated directly in <a href=".github/FUNDING.yml"><code>.github/FUNDING.yml</code></a>.</em></sub>
      </p>
    </td>
  </tr>
</table>

---

## Credits & License

- **Creators:** Designed &amp; engineered by **Priyanshu &amp; Antigravity** (`Copyright (c) 2026 Priyanshu`).
- **License ([`LICENSE`](LICENSE)):** Released under the **VetroWave Desktop Source-Available Personal-Use License** — you are welcome to view the source code and build **VetroWave Desktop** for your own **personal, non-commercial use**. **Redistribution, republishing, hosting, or commercial distribution of source modifications or compiled binaries is strictly prohibited without prior written permission.**
- **Third-Party Open-Source Acknowledgements ([`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md)):**
  - **[kasvith/ytms](https://github.com/kasvith/ytms)** — Original macOS reference client (`MIT License`, Copyright (c) 2026 Kasun Vithanage).
  - **[binimum/am-lyrics](https://github.com/binimum/am-lyrics)** — Apple Music-style synced lyrics web component (`@uimaxbai/am-lyrics`, `MPL-2.0 License`).
  - **[yt-dlp/ejs](https://github.com/yt-dlp/ejs)** — Stream challenge solver scripts (`Unlicense` / `ISC` / `MIT`).
