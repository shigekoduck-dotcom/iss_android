# Android screen / input regressions

The graffiti help overlay is an SDL input modal. Android TouchControllerOverlay
writes `android-pad.state`, not SDL keyboard events. The Vulkan overlay now
checks the same state for a **new** cross/circle/options press while visible,
closing the modal without faking gamepad events. A short-lived
`android-pad.state.guide` marker also permits pointer clicks on the real
"Got it" button without turning touchscreen taps into in-game R2 input.

The app's launcher offers a real **FPS HUD** (the native presenter timing),
`Fit 16:9` vs `Fill`, and 720p/1080p **output resolution**. Fit/Fill
affects only the Android SurfaceView (Xvfb remains 1280x720); output resolution
affects the Vulkan output target and must **not** be confused with game-internal
resolution patches. The latter require CUSA00004 01.00 offsets and signatures.

The recorded FPS oscillates from ~60 in lighter scenes to ~24 in heavy scenes.
A 12.3-second freeze recovered and texture allocation reached ~6 GiB against a
~3 GiB configured budget. No assumption is made that a display mode or FPS HUD
will fix these independent GPU memory / frame pacing problems.

## Internal patches for inFAMOUS CUSA00004 01.00

The supplied XML contains five patches for **01.00**: internal rendering at
1280x720 or 1600x900 (mutually exclusive), and turning off motion blur, depth of field and
depth blur. They are independent options, off by default.

The Android selector sends the selection through `ISS_PATCHES` to the patch
compiler. `Type="mask"` patches are searched only in the file-backed executable
memory of `eboot.bin` inside `boot-linked.bin`. Each signature
must match exactly once and each write must stay inside the valid region.
A missing, duplicated or overlapping signature stops the selection with an
explicit error, without producing a partial `patches.bin` or touching the original eboot.

The experimental files supplied are for `CUSA00223` and `01.07` or
`AppVer=mask`: they are not loaded on CUSA00004 01.00. The XMLs contain no
shadow patch; do not invent offsets. The "output resolution" option is
independent of the **internal resolution** patch.

## Comparison with BACHATA S4 0.2.5 Linux/glibc (17/10/2026)

Reference APK: `bachatas4-0.2.5-release(1).apk`. It contains two
distinct ARM64 runtimes: `lib/arm64-v8a/libbachata_native_runtime.so`
(Android Bionic) and `assets/runtime/runtime.zip`, with
`host/shadps4-arm64-fex` (Linux/glibc, ~75 MB, build ID
`b505e6d4f2dbf557e2d9577ca9029281d685fb96`). So it is not
correct to compare only Bionic. The Linux runtime uses the glibc distribution
and integrates FEX, Mesa/Vortek and BACHATA-specific graphics interfaces.

The `zenithblue-oss/shadps4-arm64` branch was checked in the
`image.cpp`, `image_info.cpp`, `texture_cache.cpp` and `pad.cpp` modules.
`iss_android` already has 2D/3D image copies that handle the layer
count, a Vulkan fallback for formats that do not support storage use,
tiled texture size calculation and its own backports. Do not
replace equivalent components with older implementations: that
could introduce regressions, and the BACHATA core is not directly compatible
with the presenter and loader specific to the inFAMOUS port.

The game log shows heavy graphics pressure, but **does not prove that
it causes the visual errors**. `BP09=0` was observed, plus an image copy
with 1 layer at the source and 256 at the destination, and frame-time variation.
The 1D/2D LUT alias fix `BP09`, which already existed in the fork, is now
enabled by default in the Android launcher and stays configurable.
`TLG_BC_TINY` is optional and off by default. The isolated `BP09`
change is grounded in where the textures come from; it is not
claimed to have fixed all textures or the flicker before a test
on the Adreno 830. The CUSA00004 v01.00 internal patches stay separate
and preserved.

Spray: only the **Android virtual** controller in synthetic motion mode
was tuned (0.48 vs 1.2 rad/s, ~100 ms stick-direction filter,
integration capped at 50 ms and smaller angles).
Other sticks, keyboard, real SDL controllers, R2, Cross and normal
commands were not changed.

Display: FIT = 16:9 uncropped (proportional bars); STRETCH =
fills the whole screen without cutting the HUD (distorted aspect); CROP =
proportional fill that crops the edges, an explicit option.
The Android navigation/status bar must not shrink the image in FIT:
all modes use an immersive window.
