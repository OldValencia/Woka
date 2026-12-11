<p align="center">
  <img src="./docs/assets/brand/woka-logo.svg" alt="Woka Logo" width="460px"/>
</p>

<p align="center">
  <b>A minimalist, lightning-fast, and aesthetic desktop media viewer & editor.</b><br/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Windows%20(Tested)%20%7C%20macOS%20(Untested%2C%20no%20installer)%20%7C%20Linux%20(Untested%2C%20no%20installer)-blue?style=flat-square" alt="Platforms"/>
  <img src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Multiplatform"/>
  <img src="https://img.shields.io/badge/UI-Compose%20for%20Desktop-4285F4?style=flat-square" alt="Compose Desktop"/>
  <img src="https://img.shields.io/badge/Engine-Skia%20%26%20FFmpeg-FF9F0A?style=flat-square" alt="Skia & FFmpeg"/>
  <a href="https://github.com/OldValencia/Woka"><img src="https://img.shields.io/badge/License-MIT-green?style=flat-square" alt="License"/></a>
</p>

---

## Overview

### Main Window — Library & Folder Navigation
Fluid sidebar navigation with pinned shortcuts, smart folder stack previews, and responsive media grid.

<p align="center">
  <img src="./docs/assets/screenshots/main-window.png" alt="Woka Main Window" width="100%"/>
</p>

<br/>

### Photo Viewer — Color Fidelity & Deep Zoom
Hardware-accelerated Skia rendering with HDR tone-mapping, ambient background illumination, and quick frame strips.

<p align="center">
  <img src="./docs/assets/screenshots/photo-viewer.png" alt="Woka Photo Viewer" width="100%"/>
</p>

<br/>

### Video Player — Precision Playback & Subtitles
FFmpeg-powered playback engine with frame-accurate scrubbing, multi-track audio, subtitle rendering (SRT, ASS), and Picture-in-Picture.

<p align="center">
  <img src="./docs/assets/screenshots/video-viewer.png" alt="Woka Video Player" width="100%"/>
</p>

<br/>

### Audio Player — Your Music Folder, Played as It Is
A minimalist player for the music already on your disk: cover art and tags read from the file, the folder played through or shuffled, and playback that carries on in **Now Playing** after the viewer closes. No library to build, no tags to edit.

<p align="center">
  <img src="./docs/assets/screenshots/audio-player.png" alt="Woka Audio Player" width="100%"/>
</p>

---

## Key Features

- **Local-First & Private:** Everything runs on your machine. Zero telemetry, no mandatory cloud accounts, and no data tracking.
- **Fast Media Browsing:** Instantly traverse folders containing thousands of high-resolution stills and raw clips without UI stalls.
- **Fluid Inspection & Zoom:** Smooth sub-pixel pan and zoom gestures (`Ctrl` + scroll, trackpad pinch) with auto-centering and fit presets.
- **True HDR & Wide Color:** Skia-powered tone-mapping pipeline for HDR10, PQ, and HLG content, displaying accurate highlights and shadows on any display.
- **Dolby Vision, Profile 5 included:** Plays Dolby Vision films with correct colours — including Profile 5, which many releases use and most players show green and purple. Profile 5 is converted on the GPU, so 4K plays smoothly.
- **High-Performance Video Playback:** Powered by JavaCV and Bytedeco FFmpeg. Handles HEVC, AV1, VP9, ProRes, and H.264 up to 4K/8K with low CPU overhead. 8K HEVC at 150 Mbit/s plays at 60 fps on NVIDIA GPUs (CUDA decoding).
- **Subtitles & Multi-Track Audio:** Full subtitle stream extraction (SRT, ASS, VTT) with configurable styling, language selection, and volume boost.
- **Picture-in-Picture (PiP):** Detach any video into an independent, borderless floating window that stays on top while you browse other folders.
- **Minimalist Audio Player:** Embedded cover art (or `cover.jpg` beside the file), title and artist from the tags, repeat, shuffle and playback speed. A folder plays through on its own, even with the viewer closed; album, sample rate and bitrate are in the Info panel.
- **Now Playing:** One sound source for the whole app. Music or a PiP video keeps playing in a sidebar row — or a floating bubble in a window corner when the sidebar is hidden — with play/pause, progress and a click back to the source.
- **Built-in Precision Image Editing:** Crop, rotate, color adjustments (brightness, contrast, saturation).
- **Keyboard-Driven Workflow:**
  - `Space` — Quick Look preview
  - `Esc` — To deselect item
  - `Arrow keys` — To select items
  - `Enter` / Double Click — Open in full viewer
  - `Ctrl + F` — Quick library search
  - `Ctrl + I` — Detailed EXIF & video stream metadata
  - `P` — Picture-in-Picture toggle
  - `F` / Double Click — Fullscreen mode

---

## Supported Formats

Woka is built to replace bloated third-party viewers with a single, lightning-fast local media player and viewer supporting **154 media formats** natively.

### 🖼️ Images & Graphics (73 formats)

| Category | Extensions | Capabilities |
| :--- | :--- | :--- |
| **Standard Raster** | `.jpg`, `.jpeg`, `.jfif`, `.jpe`, `.png`, `.webp`, `.bmp`, `.dib`, `.rle`, `.gif` | Viewing, frame extraction, built-in non-destructive editor (crop, rotate, adjust) |
| **Modern & High-Efficiency** | `.heic`, `.heif`, `.hif`, `.avif` | Hardware-accelerated decode, HDR tone mapping, burst/multi-frame support, editor |
| **JPEG XL & JPEG XR** | `.jxl`, `.jxr`, `.wdp` | Bundled libjxl and jxrlib — nothing to install; animated JPEG XL, Xbox / Game Bar HDR screenshots |
| **High-Fidelity & Print** | `.tif`, `.tiff` | Multi-page TIFF navigation, high dynamic range viewing & editing |
| **High Dynamic Range** | `.exr`, `.hdr` | OpenEXR via FFmpeg, Radiance RGBE, mapped to the display |
| **Camera RAW** | `.dng`, `.cr2`, `.cr3`, `.crw`, `.nef`, `.nrw`, `.arw`, `.sr2`, `.raf`, `.orf`, `.ori`, `.rw2`, `.pef`, `.ptx`, `.3fr`, `.fff`, `.iiq`, `.cap`, `.rwl`, `.bay`, `.dcr`, `.dcs`, `.drf`, `.k25`, `.kdc`, `.erf`, `.mef`, `.mos`, `.mrw`, `.mdc`, `.pxn`, `.raw` | Full development via LibRaw (camera white balance), fast half-size previews and grid tiles |
| **Netpbm & Graymaps** | `.pbm`, `.pgm`, `.ppm`, `.pnm` | Portable AnyMap format suite support via FFmpeg |
| **Game Textures & Legacy** | `.tga`, `.qoi`, `.jp2`, `.pcx`, `.dds` | Instant viewing with transparency, fast thumbnail caching via Skia/FFmpeg pipeline |
| **Icons & Cursors** | `.ico`, `.cur` | Opens on the largest size, every size browsable, transparency kept |
| **X11 Bitmaps** | `.xbm`, `.xpm` | X BitMap and X PixMap, with transparency |
| **Vector Graphics** | `.svg` | Skia-powered vector rendering (viewing only) |
| **Adobe Photoshop** | `.psd`, `.psdt`, `.pdd`, `.psb` | **Read-only**: Full-quality composite preview of Photoshop documents, Large Document Format included |
| **Adobe Illustrator** | `.ai` | **Read-only**: the artwork of PDF-compatible files (Illustrator CS and later) |
| **Windows Paint Projects** | `.paint` | **Read-only**: every layer composed, as Paint shows it on reopening |

### 🎬 Video (49 formats)

Powered by bundled **FFmpeg 8.x** with frame-accurate scrubbing and hardware-accelerated playback:

| Category | Extensions | Features |
| :--- | :--- | :--- |
| **Modern & Web Video** | `.mp4`, `.m4v`, `.mov`, `.webm`, `.mkv`, `.mk3d` | 4K/8K playback, HDR (PQ/HLG, Dolby Vision incl. Profile 5), multi-track audio, subtitles (SRT, ASS, VTT), Picture-in-Picture |
| **Broadcast & Transport Streams** | `.ts`, `.m2ts`, `.mts`, `.tp`, `.tod`, `.rec` | MPEG transport stream demuxing, multi-channel audio, frame-accurate seeking |
| **Optical Disc & Production** | `.vob`, `.vro`, `.evo`, `.mxf` | DVD Video Object, Enhanced VOB, broadcast Material Exchange Format |
| **MPEG Standards** | `.mpg`, `.mpeg`, `.mpeg1`, `.mpeg2`, `.mpeg4`, `.mpg4`, `.mpv`, `.mpv2` | MPEG-1/2/4 video streams and elementary streams |
| **Windows Media & Legacy PC** | `.avi`, `.wmv`, `.asf`, `.divx`, `.gvi` | AVI, Windows Media Video, Advanced Systems Format, DivX, Google Video |
| **Flash & Streaming** | `.flv`, `.f4v` | Flash Video and Flash MP4 containers |
| **Mobile & Telecom** | `.3gp`, `.3g2` | 3GPP and 3GPP2 mobile multimedia containers |
| **Specialized & Open Formats** | `.dv`, `.drc` | Digital Video and Dirac container/codecs |
| **Ogg & RealMedia** | `.ogv`, `.ogm`, `.ogx`, `.rm`, `.rmvb` | Theora/Vorbis in Ogg, OGM, RealVideo with Cook audio |
| **Broadcast, CCTV & Capture** | `.gxf`, `.dav`, `.xesc` | General eXchange Format, Dahua DVR exports, Expression Encoder screen captures |
| **Legacy Web, Players & Games** | `.nsv`, `.amv`, `.mtv`, `.bik`, `.thp`, `.rpl` | Nullsoft Streaming Video, MP4-player AMV/MTV, Bink 1, Nintendo THP, ARMovie |

### 🎵 Audio (31 formats)

Played on the same FFmpeg engine, with embedded cover art, tags, seeking and speed control:

| Category | Extensions | Features |
| :--- | :--- | :--- |
| **Everyday Lossy** | `.mp3`, `.mpga`, `.mp1`, `.aac`, `.m4a`, `.m4b`, `.m4r`, `.wma` | MP3, AAC and Windows Media Audio; audiobooks and ringtones in MPEG-4 |
| **Lossless & Uncompressed** | `.flac`, `.wav`, `.wave`, `.aiff`, `.aif`, `.w64`, `.caf`, `.tta` | FLAC, PCM in WAV / AIFF / Wave64 / Core Audio, True Audio |
| **Open & Web** | `.ogg`, `.oga`, `.opus`, `.spx` | Vorbis, Opus and Speex in Ogg |
| **Surround & Home Theater** | `.ac3`, `.a52`, `.eac3`, `.dts`, `.mlp`, `.aob` | Dolby Digital (Plus), DTS, Dolby TrueHD / MLP, DVD-Audio |
| **Mobile & Voice** | `.amr`, `.3ga` | AMR voice recordings, 3GPP audio |
| **Legacy** | `.voc`, `.vqf`, `.oma` | Creative Voice, TwinVQ, Sony ATRAC3+ |

### 📄 Documents (1 format)

Drawn by bundled **hayro** in a small worker process of its own, so a broken file never takes Woka down:

| Category | Extensions | Features |
| :--- | :--- | :--- |
| **PDF** | `.pdf` | **Read-only**: pages as a scroll, 1–4 across, deep zoom; find, select and copy text; links and Contents; password-protected files; copy a page as a picture; night reading; presentation mode |

---

## Architecture

| Layer | Technologies |
| :--- | :--- |
| **UI Framework** | [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) (Desktop) |
| **Runtime** | [GraalVM Native Image](https://www.graalvm.org/latest/reference-manual/native-image/) — Woka ships as a native Windows executable, no bundled JVM: a photo is on screen in about 0.2 s |
| **Graphics Engine** | [Skia](https://skia.org/) (via Skiko & Compose) for hardware-accelerated image pipeline and tone-mapping |
| **Video & Audio Engine** | [JavaCV](https://github.com/bytedeco/javacv) (FFmpeg native bindings) for high-efficiency demuxing and decoding |
| **Dependency Injection** | [Koin](https://insert-koin.io/) |
| **Reactive State** | Kotlin Coroutines & `StateFlow` |

---

## Getting Started

### Prerequisites

- **Windows 10/11** — the only tested platform
- **JDK 25** or higher to run from source (Oracle JDK, OpenJDK, Temurin, or Corretto)
- To build the installer: **Oracle GraalVM for JDK 25** and **Visual Studio** with the C++ desktop tools

> [!NOTE]
> Woka is developed and tested on Windows only. It is built on Compose Multiplatform, so macOS and Linux may well run it from source (after building the bundled natives with `natives/*/build.sh`), but that has never been tested — which is why no DMG or DEB installers are published. Support may come if someone needs it.

### Running from Source

Clone the repository and launch via Gradle:

```bash
# Clone the repository
git clone https://github.com/OldValencia/Woka.git
cd Woka

# Standard run
./gradlew :desktopApp:run

# Development run with hot reload
./gradlew :desktopApp:hotRun --auto
```

On Windows PowerShell:
```powershell
.\gradlew.bat :desktopApp:run
```

### Building the Installer

The installer is a native image built with GraalVM. Point Gradle at GraalVM once — `woka.graalvm.home`
in `~/.gradle/gradle.properties`, or the `GRAALVM_HOME` environment variable — then:

```powershell
.\gradlew.bat :desktopApp:packageMsi "-Pwoka.native=true"
```

The MSI lands in `desktopApp/build/compose/binaries/main/msi/`. `:desktopApp:nativeAppImage` builds
just the runnable folder. Quote the `-P` arguments in PowerShell, which otherwise splits them at the dot.

---

## Contributing & Support

See the [documentation index](docs/README.md) for the roadmap, feature specs, and development conventions.

Contributions, feedback, and bug reports are welcome! Feel free to open an issue or submit a pull request on GitHub.

If you enjoy using Woka, consider supporting ongoing development:

- 💖 **GitHub Sponsors:** [sponsor @OldValencia](https://github.com/sponsors/OldValencia)
- ☕ **Buy Me a Coffee:** [buymeacoffee.com/oldvalencia](https://buymeacoffee.com/oldvalencia)
- 🍵 **Ko-fi:** [ko-fi.com/oldvalencia](https://ko-fi.com/oldvalencia)

---

## License

This project is licensed under the [MIT License](LICENSE).

The Windows installer contains runtime components of Oracle GraalVM, redistributed free of charge
under the [GraalVM Free Terms and Conditions](https://www.oracle.com/downloads/licenses/graal-free-license.html);
their license and notices are installed in `licenses\graalvm`.