# inFAMOUS Second Son — Daedalus Fork v0.1

This build adds Android game classification, native fixed-format PCM audio output, and an optional Fullscreen switch only in Home → Video that defaults to off. Off automatically uses 16:9 and disables mode selection; on enables stretch or crop. Vulkan drivers are only in Settings. Output resolution follows the resolution patch (720p, 900p or native 1080p).

Initial public Android Bionic release of inFAMOUS Second Son — Daedalus Fork. Includes the themed launcher and in-game menu, English/Portuguese selection, FPS/VSync settings, Bloodframe, configurable HUD and controls, incremental touchpad swipes, PKG installation, save transfer and driver ZIP import.

This build restores the GPU paths preceding the recent PC performance and subgroup/ballot ports after a reported lighting regression. The individual culprit is not yet isolated; on-device visual confirmation is pending. Shader caches refresh automatically. Safe cache-saver startup ordering is retained. 16:9 now keeps Android system bars hidden and uses the available display height. Fullscreen still controls image filling.

Requires Android 11+, ARM64 and a compatible Vulkan GPU/driver. Snapdragon/Adreno is the primary target. The APK retains the previous Bionic package and signing certificate, with version code 11. No game files, firmware, keys or Lossless.dll are included. Supply your own compatible game and, for frame generation, your own Lossless Scaling DLL.
