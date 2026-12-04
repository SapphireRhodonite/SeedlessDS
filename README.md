# SeedlessDS

<p align="center">
  <img src=".github/images/readme/readme-header.png" width="900" alt="SeedlessDS — Controller-first Nintendo DS emulation" />
</p>

A controller-first Nintendo DS emulator for ARM64 Android handhelds, with flexible single- and dual-screen layouts. SeedlessDS uses a lighter core that prioritizes performance over emulation accuracy.

<p align="center">
  <a href="https://github.com/SapphireRhodonite/SeedlessDS/releases/latest"><img src=".github/images/readme/github-download-apk.png" width="147" alt="Download APK on GitHub" /></a>
  <a href="https://play.google.com/apps/testing/com.seedlessds.app.playstore"><img src=".github/images/readme/play.png" width="147" alt="Play beta" /></a>
  <a href="#install-and-update"><img src=".github/images/readme/obtainium-official.png" width="147" alt="Get it on Obtainium" /></a>
  <a href="https://github.com/SapphireRhodonite/SeedlessDS/issues/new/choose"><img src=".github/images/readme/report.png" width="147" alt="Report a bug" /></a>
</p>

[Install and update](#install-and-update) · [Quick start](#quick-start) · [Release notes](https://github.com/SapphireRhodonite/SeedlessDS/releases) · [Build from source](#build-from-source)

<p align="center">
  <img src=".github/images/readme/library.jpg" width="255" alt="SeedlessDS game library showing Mario Kart DS and Phantom Hourglass" />
  <img src=".github/images/readme/mario-kart-ds.jpg" width="255" alt="Mario Kart DS title menu and touch controls in SeedlessDS" />
</p>

## Install and update

| Channel | How to get it |
| --- | --- |
| **GitHub APK** | Open the [latest stable release](https://github.com/SapphireRhodonite/SeedlessDS/releases/latest) and download the APK from **Assets**, not the source archive. |
| **Obtainium** | Install [Obtainium](https://github.com/ImranR98/Obtainium), choose **Add App**, and paste `https://github.com/SapphireRhodonite/SeedlessDS`. Use the GitHub APK and leave pre-releases off for stable updates. |
| **Google Play** | [Request access to the closed beta group](https://groups.google.com/g/sapphire-lair-play-beta/about), then [join the SeedlessDS test](https://play.google.com/apps/testing/com.seedlessds.app.playstore) from the same Google account. |

GitHub and Google Play use different app IDs. Both can be installed, but Android treats them as separate apps, with separate settings and app-private storage. Back up your saves before switching channels. SeedlessDS requires an ARM64 Android device. Check the release notes for installation requirements and known limitations.

## Quick start

1. Open the app and add the folder that contains your own DS games. No games are included.
2. Open a game. Use the pause menu to change the layout or adjust **Dual Screen Presets** on a compatible device.
3. For local play, start from **Multiplayer** in the library and host or join a room before using the game's own local multiplayer menu. Cross-play with [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS) is available for compatible games; it does not mean all games or editions can play together.

### Which emulator should I use?

Both emulators are controller-first. Choose **SeedlessDS** for better performance on lower-powered Android handhelds, with some trade-offs in emulation accuracy. Choose [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS) when faithful Nintendo DS emulation matters most, especially with its Vulkan renderer.

## What it is

SeedlessDS combines a game library, settings, input mapping, save states, cheats and RetroAchievements with a renderer for one or two physical displays. The Android frontend and reconstructed core communicate through JNI and the core's C API.

Performance depends on the game, device and internal resolution. Start at native resolution if you need to establish a baseline.

## Displays and controls

### DualScreen Presets

Presets coordinate scale, aspect ratio, alignment, position and touch mapping across both displays. Layouts can also be adjusted for a single display.

### Dual-panel rendering

The app coordinates each emulated frame and its presentation through EGL/OpenGL ES, with a separate presentation thread for the external display. This helps games that connect the two DS screens into one scene. Behavior still depends on the device's display implementation.

### Controller-first interface

The interface supports D-pad navigation, shoulder-button tab switching and configurable emulator shortcuts. On supported dual-display layouts, the second panel can show information about the selected item.

## Features

### Local multiplayer

- Host or join local rooms, with cross-play between SeedlessDS and WatermelonDS.

### Library

- User-selected game folders, favorites and accent-insensitive search.
- Library filters, a Continue Playing section and per-game save slots.
- Box art from libretro thumbnails, with a bundled index and disk cache.

### Emulation

- Save states with screenshots, quick save and quick load.
- Bundled cheat database and custom cheat codes.
- Global settings, per-game overrides and profiles.
- Editable on-screen controls, screen layouts, image filters and integer scaling.
- Internal resolution settings from 1x to 8x.

### RetroAchievements

The integration uses [`rcheevos`](https://github.com/RetroAchievements/rcheevos), pinned to v12.3.0. It provides achievements, leaderboards and profile information, including casual and hardcore score displays. Compatibility is still being tested; a score display alone does not imply that every Hardcore feature is supported.

### Built for a gamepad

Map DS buttons and emulator actions to physical controls: fast-forward, quick save/load, swapping screens, cycling layouts, microphone input and turbo.

### Front-end friendly

Launchers can start a game through the `LaunchGame` activity alias:

```sh
am start -n com.seedlessds.app/com.seedlessds.app.LaunchGame \
    -e rom_path /storage/emulated/0/roms/nds/game.nds \
    --ei load_slot 1
```

Add the ROM folder to the SeedlessDS library before launching from a frontend. A filename by itself must match exactly one game in the accessible library folders. The launch uses the save location selected in SeedlessDS settings.

The app recognizes `.nds`, `.dsi`, `.srl` and `.ids` game files and includes archive handling for ZIP, 7z and RAR. File recognition does not guarantee that a game or every archive layout is compatible. Device testing of the 7z/RAR paths remains in progress.

## How it is built

| Layer | Implementation |
|---|---|
| Android app | Kotlin, Jetpack Compose, Material 3 and Android Views |
| Emulation | [SeedlessCoreDS](core/README.md), in the `core/` submodule |
| Core library | `librecon_fn.so`, compiled from C and AArch64 assembly |
| JNI | `librecon.so`, connecting Android to the core |
| App helpers and achievements | `libseedless_bridge.so` and rcheevos |
| Display and audio | EGL/OpenGL ES and OpenSL ES |
| Supported ABI | `arm64-v8a` |
| Minimum Android API | 21 for GitHub APK; 24 for Google Play |

### Build from source

Initialize the submodules from the repository root:

```sh
git submodule update --init --recursive
```

Use JDK 25, Android SDK 36 with Build Tools 36.0.0, NDK `30.0.16248370` and CMake `3.22.1`. The Gradle wrapper selects Gradle `9.7.0`, with Android Gradle Plugin `9.3.1` and Kotlin/Compose compiler `2.4.21`. Set the SDK location through `local.properties` or your Android SDK environment. The Gradle daemon requires a locally installed JDK 25. Java/Kotlin bytecode remains targeted to Java 17 and is converted to Android DEX; the minimum Android API level remains 21. The native build downloads pinned libarchive, unarr and LZMA SDK sources with SHA-256 verification; see [third-party licenses](core/third_party/LICENSES.md).

Build the debug app (`com.seedlessds.app.debug`):

```sh
./gradlew assembleDebug
```

For the signed release (`com.seedlessds.app`), configure `MELONDS_KEYSTORE`, `MELONDS_KEYSTORE_PASSWORD`, `MELONDS_KEY_ALIAS` and `MELONDS_KEY_PASSWORD` in your untracked `local.properties`, then run:

```sh
./gradlew assembleRelease
```

On Windows, use `gradlew.bat` with the same arguments. APKs are written under `app/build/outputs/apk/`. Keep signing credentials and the release keystore outside version control. The tracked debug keystore is only for debug builds.

## Roadmap

The reconstructed core is now built from source. Future work includes broader compatibility testing, performance improvements and continued refinement of the Android interface. A Linux frontend remains a future direction; there is no released Linux application in this repository.

## Credits and distribution

DraStic was created by its original authors, including Exophase. SeedlessCoreDS is reconstructed from DraStic r2.6.0.4a; this is not a claim of an independently designed core. SeedlessDS is a separate project and is not an official DraStic release.

Games and original Nintendo BIOS/firmware images are not included. The app includes replacement BIOS assets. Third-party source and assets retain their respective attribution and license terms. Nintendo and game names belong to their respective owners; the project is not affiliated with Nintendo.

## Current known notes

- SeedlessDS supports ARM64 Android devices.
- Game compatibility, performance and dual-display behavior vary by device.
- RetroAchievements and archive handling need further compatibility testing.
- The interface is still being refined.

## Reporting issues

[Report a bug or suggest a feature](https://github.com/SapphireRhodonite/SeedlessDS/issues/new/choose). For a bug, include the exact app build, device model, Android version, steps, and what you expected versus what happened. Add a redacted log or screenshot when it helps. Do not upload game files, BIOS or firmware.

Development updates and community posts are on [Sapphire Rhodonite’s Patreon](https://www.patreon.com/SapphireRhodonite).

## License

Original or authorized project code is licensed under GPL-3.0-or-later; see [LICENSE](LICENSE) and [LICENSING.md](LICENSING.md). Bundled dependencies and resources retain their individual terms, including the DeadSkullzJr cheat catalog's AGPL-3.0 and XML source.

Release source archives include exact app/core revisions, dependency sources, resource sources, generators and build instructions. The checked-out Android product builds directly with Gradle as described above.
