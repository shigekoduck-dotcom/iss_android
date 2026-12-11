<p align="center"><img src="android/app/res/drawable-nodpi/logo.png" width="140" alt="Shigeko logo"></p>

<h1 align="center">Shigeko</h1>

<p align="center">An Android ARM64 port of <b>inFAMOUS Second Son</b>, for phones and handhelds with Snapdragon chips.<br>
<a href="https://github.com/shigekoduck-dotcom/iss_android/releases/latest">Download the latest build</a></p>

> **No game files are included.** You need your own copy of inFAMOUS Second Son, legally dumped from your own PS4. This project has no affiliation with Sony Interactive Entertainment or Sucker Punch Productions. inFAMOUS is a trademark of Sony Interactive Entertainment.

> **Version 0.1 is an early, experimental build.** Expect crashes, graphics glitches and uneven performance. Many recent changes have not been tested on a real phone yet.

## What it is

Shigeko runs the game's own code natively on your phone's ARM64 CPU. It is not an emulator: the first time you start the game, the app compiles the game's code for your phone once and keeps it in a cache. The PS4 system is reimplemented and the graphics are translated to Vulkan.

It is a fork of [erickmendes22/iss_android](https://github.com/erickmendes22/iss_android), the Android port by Daedalus Emulator, which is itself based on [HayatoG/iss_pc](https://github.com/HayatoG/iss_pc), the native PC port.

## Requirements

- Android 11 or newer, 64-bit (ARM64).
- A Snapdragon chip with an Adreno GPU. Adreno 8xx (for example Snapdragon 8 Elite) is the main target. Adreno 6xx and 7xx may work. Other GPUs (Mali, Xclipse, PowerVR) are not supported.
- Your own dump of **inFAMOUS Second Son, CUSA00004** (US), with its update. The app's compiled code targets this version.
- Enough free storage for the game plus the compiled code cache.

## Installing

1. Download `shigeko-0.1-buildN.apk` from [Releases](https://github.com/shigekoduck-dotcom/iss_android/releases/latest) and install it. Your phone may ask you to allow installs from your browser or file manager.
2. Open **Shigeko** and grant **All files access** when asked.
3. Select your extracted game folder. It must contain `eboot.bin`, `art/` and `sce_sys/param.sfo`. You can also install a game PKG straight into an empty folder from the app.
4. If needed, install the matching update PKG into the same folder.
5. Tap **PLAY**. The first start compiles the game's code and can take several minutes. Later starts use the cache. Changing some patches (resolution, motion blur, depth of field, shadows) compiles once more for that combination.

Shigeko installs next to the Daedalus app (`com.daedalus.iss.bionic`). It does not replace it, and the two do not share saves.

## Updates

The app checks this repository's latest release when it starts, and from the **Updates** card. When there is a newer build, it downloads it from GitHub and asks Android to install it. Builds from build 23 on install over each other and keep your settings and saves.

## Saves, backups and logs

- **Save backups** are ZIP files in `Download/Shigeko/save-backups`. One is made automatically before each play session and before you import or restore saves. The newest 10 automatic backups are kept.
- You can export and import saves from **Settings**.
- **Logs**: in the in-game menu, **Send log** saves the log to `Download/Shigeko/logs` and opens the share sheet. Please attach a log when you report a problem.

Backups in `Download/Shigeko` stay on your phone if you uninstall the app.

## Settings worth knowing

| Card | What |
| --- | --- |
| Display and performance | Frame-rate targets (30, 40, 45, 60, 120, 240), VSync, video and FSR options, graphics quality, and the Performance options (RAM saver, Fast cores, Cooler running, shader prebuild, Optimized CPU code and more). Each option explains what it does. |
| Patches | Resolution (original, 720p, 900p) and turning off motion blur, depth of field, depth blur or shadows. |
| Vulkan driver | Bundled Turnip drivers, the system driver, or a driver ZIP you import. |
| Language, HUD and controls | App and game language (English by default), the performance HUD, and touch or controller layouts. |
| Saves, Updates, Logs | Save import/export and backups, update checks, log export. |

Bloodframe frame generation needs a `Lossless.dll` that you supply yourself. It is not included.

## Known issues

- Most recent builds have only been checked on an AYN Odin 3 (Snapdragon 8 Elite). Other devices are untested.
- The **Precise 2** readback mode glitches on Adreno 830 and roughly halves the frame rate. Keep **Relaxed 1** (the default).
- Some smoke and power effects can be missing or look wrong.
- The first start, and the first start after changing patches, takes a long time while the game's code is compiled.
- Stutter can appear the first time new shaders are seen. **Shader prebuild** reduces it on later runs.

Please report problems in [Issues](https://github.com/shigekoduck-dotcom/iss_android/issues) with your device, Android version, build number and a log.

## Building from source

APKs are built by GitHub Actions with [`.github/workflows/fork-android-apk.yml`](.github/workflows/fork-android-apk.yml) on the `update/iss-pc-1.5` branch. The workflow builds the GPU library, the native runtime and the game loader from this repository, and builds the AOT CPU code with the pinned Bloodborne-Android sources.

## Credits

- [HayatoG/iss_pc](https://github.com/HayatoG/iss_pc): the native PC port this all builds on, with its contributors. The original PC documentation is in [README.upstream.md](README.upstream.md).
- [erickmendes22 / Daedalus Emulator](https://github.com/erickmendes22/iss_android): the Android port, Bionic runtime, launcher and controls this fork continues.
- [ducvd89/Bloodborne-Android](https://github.com/ducvd89/Bloodborne-Android) and [Bloodborne Android Rebuild Tool](https://github.com/ducvd89/Bloodborne-android-rebuild-tool) (bb-recomp): Android infrastructure and the AOT compiler.
- [Daedalus GoW3](https://github.com/erickmendes22/gow3_android_daedalus_fork): frame pacing, save backups and shared Android code.
- [shadPS4](https://github.com/shadps4-emu/shadPS4), [FEX-Emu](https://github.com/FEX-Emu/FEX), [fexdroid](https://github.com/cobrabm12/fexdroid), [Mesa/Turnip](https://mesa3d.org), [StevenMXZ / Adreno Tools Drivers](https://github.com/StevenMXZ/Adreno-Tools-Drivers), [Bloodframe](https://github.com/ducvd89/bloodframe), [orbis](https://github.com/videobitva/orbis), CPython and LLVM.
- Xbox-style button artwork by sunnyGeezy (GPL-2.0-or-later). It is drawn into a private copy of your own game files on the phone.

## License

The port is licensed under the GNU General Public License, version 2 or later. See [port/LICENSE](port/LICENSE). The bundled AOT compiler (bb-recomp) is GPL-3.0-or-later with additional attribution terms. Third-party components keep their own licenses, listed in [android/NOTICE.md](android/NOTICE.md) and inside the APK under `issport/licenses`.
