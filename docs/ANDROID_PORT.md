> Historical Linux/glibc integration notes. For the current release, see [the README](../README.md) and the [Bionic player guide](ANDROID_BIONIC_PLAYER.md). Statements below about Bionic not being started describe the earlier glibc stage.

# inFAMOUS Second Son — Android port plan

The `iss_android` project is separate from the God of War III and Bloodborne ports. Upstream base: `HayatoG/iss_pc`, commit `1898d449a7edf506d12ef63445f8fc5432e60105`.

## State verified on 17/10/2026

| Stage | State | Evidence/limitation |
| --- | --- | --- |
| `guest_cpu` bridge, FEXCore, TLS and ARM64 fibers | Implemented; built | Independent FEX contexts; earlier synthetic tests do not replace a real test with the game |
| Vulkan library `libtlggpu.so` | Built for ARM64 | The PC inFAMOUS fixes are kept; rendering not yet validated on a device |
| glibc `iss-probe` loader | Built for ARM64 | Includes ARM64 FreeType; the x86 CPUID check is kept on PC only |
| Android launcher, controls, graffiti sensor, audio and image bridge | Built/packaged | Device interfaces not yet validated in game |
| Rootfs, game scripts and APK | Packaged/signed | [Android glibc Actions run passed](https://github.com/erickmendes22/iss_android/actions/runs/39031239053); APK v3 signature verified |
| Boot/menu/save/gameplay on Android | **Pending** | Needs a test on a real device and logs, with no performance promises |
| Migration to Bionic | **Not started on this branch** | Only after glibc is stable |

## Technical sequence

1. The x86-64 layer of `iss_pc` uses `guest_cpu`/FEX on the ARM64 Linux/glibc host, keeping PC execution intact.
2. In the first Android stage, the image goes through Xvfb/the fexdroid bridge to the app's `Surface`. Replacing this chain with truly native Android/Bionic presentation is a later stage.
3. The launcher takes an extracted folder with `eboot.bin` and runs the original module preparation/linking scripts before starting `iss-probe`. No game files are included in the APK.
4. The Android controller state is published to a state file consumed by the inFAMOUS runtime. L3+R3 toggles graffiti sensor mode without changing the PC controller configuration.
5. The `android-glibc` branch APK is produced by the `.github/workflows/android-glibc.yml` workflow. The artifact is signed with a **local development** key; successive installs may have different certificates.
6. Before any claim that it works, validate a clean install, glibc start-up, `iss-probe`, Vulkan presentation, controls, graffiti, saves, menus and gameplay, in that order.
7. Only after validating the essential blocks, plan the Bionic migration with the same CPU, GPU and HLE semantics.

## Integration rules

- Do not blindly carry over God of War III-specific addresses, executable patches, resolution, FPS or readback.
- Do not drop optimisations and fixes that only `iss_pc` has.
- Do not confuse an APK built in CI with proven compatibility on a device.
- Keep the `main` branch separate from the experimental integration and preserve credits/licences.
- Do not distribute game dumps, firmware, third-party saves or the game's proprietary libraries.

## Build failures fixed in this integration

- FEX's `CPUState` has a non-assignable signal counter. Copying the fiber states preserves each thread's internal components.
- The shader binary-info lookup uses run-time pointer conversions: functions are no longer declared as invalid `constexpr` in ARM64 Clang.
- FreeType uses `ft2build.h` under the `freetype2` directory of the ARM64 sysroot.
- `cpu_check.c` has x86 CPUID instructions and must not be linked into the ARM64 loader.

## Start-up fixes after a real test (17/10/2026)

The first APK's log stopped before the game opened: `/rootfs/usr/bin/mkdir: No such file or directory`.
The observable cause is that Android's `/system/bin/sh` picked a glibc ELF through `PATH`,
not a crash inside inFAMOUS. In addition, the legacy packager rewrote
`PT_INTERP` to `com.iss.android`, although the application ID is `com.daedalus.iss`.
This revision uses only `/system/bin` for the Android shell tools,
repairs the ARM64 interpreters of the cached rootfs, validates its executables/ICD and includes
`launch.py`, which was missing. The launcher now pre-validates the game's original files,
runs the `iss_pc` preparation with an explicit glibc and keeps
the PC port's graphics options. Logs now identify the preparation stages.

**State:** code fixes are not proof of boot, menus, rendering,
controls, audio or performance on a device. Those items still need a real test.

## Linux/glibc Vulkan (Adreno Gen8)

The first build contained the fexdroid rootfs `libvulkan_freedreno.so`,
but did not run `build_turnip.sh gen8` or include
`libvulkan_freedreno_gen8.so`. The CI step now builds the Gen8 variant
of Mesa/Turnip with KGSL support, its fixes and the matching Vulkan ICD;
APK assembly requires both files. The ARM64 helper
`kgsl-chip-id` queries `/dev/kgsl-3d0`; chip IDs `0x44...`
select the Gen8 ICD. Other IDs keep the rootfs base version.
The APK files are Linux/ARM64/glibc ELFs, not Android/Bionic drivers.
Building and packaging are separate checks from Vulkan start-up
and rendering on a device, which remain pending.

## Preventive review of the post-selection flow (17/10/2026)

- **Game data:** inFAMOUS uses `art/`, not `dvdroot_ps4/` or `*.psarc`.
  The preflight checks real dump files (`eboot.bin`, `sce_sys/param.sfo`,
  `libc.prx`, `libSceFios2.prx`) and access to `art/`, without reading ~33 GB of assets.
  `prepare.py` now reports categories and sizes under `art/`.
- **Parameters:** the Android launcher uses the preset from `port/launcher/infamous_run.py`
  (precise readbacks, write merge, deferred readback, 3500 MB cache,
  upscaler/jitter/object motion off). Explicit `ISS_*` options still take priority;
  no God of War III presets or patches are applied.
- **Configuration:** saves, shader cache and `tlg.ini` are in the `issport/user` directory;
  `ISS_CONFIG`/`TLG_CONFIG` point to the same place.
- **Restart:** on Android `runtime_restart` goes back to `run-iss.sh` using
  `/system/bin/sh` instead of the non-existent `bash run.sh`. A restart in game
  is still not validated in practice.
- **Automated checks:** tests with artificial folder structures
  check that `art/` is accepted and an incomplete dump is rejected.
  They are not a gameplay test, real modules or a physical GPU.

- **SDL3/audio:** the legacy `SDL_DISKAUDIOFILE` variables were replaced
  by the SDL3 hints API: `SDL_AUDIO_DISK_OUTPUT_FILE` points to
  `audio.fifo`, with stereo S16LE PCM at 48 kHz and zero time scale
  (reading in AudioTrack regulates the queue). The previous code would write
  `sdlaudio.raw` instead of using the Android bridge. The configuration was
  checked against the official SDL3 hints; playback on a device
  still needs confirmation.

## glibc library diagnosis (CUSA00004)

The CUSA00004 dump got past `prepare`, `link_modules`, `content_profile`
and `patches`. The `libpulsecommon-17.0.so` error (code 127) happens in the
`iss-probe` linker, before GPU/gameplay. The `DT_NEEDED` audit
now recursively walks the libraries present in the rootfs and the native
DLLs loaded in Vulkan, copying only the missing ones into a verified
Linux ARM64 overlay. The build requires `libpulsecommon` to be in the
package and runs `ld-linux-aarch64.so.1 --list` through QEMU as proof that
the chain resolves (without claiming a game test). The APK runs the same preflight
on the device before preparing the 130 MiB eboot.

## First guest/FEX run on CUSA00004

The log after the dependency repair confirms entering the game, Adreno 830 Vulkan,
FEX and audio working up to the start of the inFAMOUS logic. Found:
`NoExec instruction in entry block: 80858C000`, followed by SIGSEGV (139).

The boot had accidentally installed the draw-distance/LOD hooks
specific to **GoW III CUSA01623 v01.02** into **inFAMOUS CUSA00004 v01.00**.
Byte-signature checks without confirming the game allowed the
wrong match: `Draw distance: ready`. Fixed by identifying
TITLE_ID+APP_VER before changing the executable. All dynamic stubs
generated for the GoW hooks now also enter the FEX executable-region
registry, avoiding `NoExec` from a missing registration when used in the
right game. The FEX lookup still refuses unknown pages and
logs up to six misses; it does not disable protection or allow executing data.

This fix removes the provable corruption in the inFAMOUS code.
Gameplay success still depends on a test on the device.
