# VetroWave Desktop — License & Attribution Notice

VetroWave Desktop is licensed under the **GNU General Public License v3.0 (GPL-3.0)** (see `LICENSE`).

## Upstream Credits & Derivative Disclosure
- **BitChord (<https://github.com/kushagrasinghx/BitChord>):** Created by **Kushagra Singh** and contributors under the **GNU General Public License v3.0 (GPL-3.0)**. Provides the core audio/playback engine, offline downloads, Equalizer, Automix, Replay, and Jetpack Compose player foundation upon which **VetroWave Desktop** is built.
- **Apple Music Synced Lyrics & Multi-Provider Timing Credits:**
  - **[`binimum/am-lyrics`](https://github.com/binimum/am-lyrics)** (`@uimaxbai/am-lyrics` by **binimum / uimaxbai**, `MPL-2.0`) & **BiniLyrics** (`lyrics-api.binimum.org`) — Apple Music TTML word/syllable-synced lyrics architecture, ISRC recording index, wipe easing, and blur-depth motion-lyrics inspiration.
  - **[`boidushya/better-lyrics`](https://github.com/boidushya/better-lyrics)** (**BetterLyrics** by **Boidushya**) — Keyless Apple Music TTML word timings (`lyrics-api.boidu.dev`), Unison, & Portato karaoke timings.
  - **[`lrc.red`](https://lrc.red)** — ISRC-indexed Apple Music syllable-synced TTML lyrics.
  - **LyricsPlus**, **LRCLIB**, **KuGou**, and **YouTube Music** — Multi-provider community synced lyrics & fallback catalogues.
- **Liquid Glass Chrome:** Floating bottom bar & backdrop lens shaders reference **Echo-Music** (`EchoMusicApp/Echo-Music`, GPL-3.0) and open-source Compose backdrop libraries credited in `LICENSE` / Gradle dependencies.
- **BitChord-PC (<https://github.com/TeamBitChord/BitChord-PC>):** (`GPL-3.0`) — Reference architecture for desktop AutoMix transitions (`equal-power crossfade`, `bass swap`, `tempo folding`, `rising high-pass drain`) and bundled ONNX audio models (`vocals_umxhq_int8.onnx`, `beat_this_final0_q8.onnx`).
- **AutoMix by David Finnegan (`AGPL-3.0`):** Referenced via BitChord-PC for equal-power blend envelopes, midpoint bass swap, and tempo-folding transitions.
- **Beat This! (`MIT`, Johannes Kepler University Linz):** Pre-trained quantized beat/downbeat detection model (`beat_this_final0_q8.onnx`).
- **Open-Unmix / UMX-HQ (`MIT`):** Quantized vocal isolation ONNX model (`vocals_umxhq_int8.onnx`).
- **Exhale (<https://github.com/ozyern/exhale>, `GPL-3.0`):** Reference UI design, slider geometry, and desktop player patterns.
- **BitChord-Desktop-Revived (<https://github.com/Bntagaaa/BitChord-Desktop-Revived>):** Reference layout for Desktop Replay '26 cards & year-in-review presentation.

## Disclaimer & Non-Affiliation
VetroWave Desktop is an independent open-source project and has **no connection, affiliation, endorsement, or sponsorship** with **Google LLC** (**YouTube / YouTube Music / Google Drive**), **Apple Inc.** (**Apple Music**), **Spotify AB**, **Dolby Laboratories**, **Last.fm**, **Discord Inc.**, **Genius**, or any other technology companies or services referenced or supported by this application. All trademarks, logos, and media belong to their respective owners.

## Maintainer Contact (VetroWave)
- Website: <https://vetrowave.pages.dev>
- GitHub: <https://github.com/priyanshuujoshi/VetroWave-Desktop>
- Reddit: <https://www.reddit.com/user/zeusliveff/>
- X: <https://x.com/Priyanshu210808>
- Email: <mailto:zeusliveff@gmail.com>
