# Experimental fixes and game menu options in the launcher

In the new (Qt) launcher it is the **Fixes** screen; in the fallback Tk launcher (**inFAMOUS Second Son (classic)**), the **Experimental fixes…** button opens a window with three tabs. Both read and write the same keys. Everything is saved in `tlg.ini` (the port's `user/` folder) and applies on the **next start**; items tagged "in game" can also be changed while playing, in the Insert menu. If you touch nothing, the port's defaults hold. Only what differs from the default is written: going back to the default removes the key.

- **Game menu (Insert):** the in-game menu options the rest of the launcher does not have (image, performance, controls, overlay). Display mode, VSync and the FPS overlay switch stay in the Video box.
- **Experimental fixes (BPnn):** the 12 fixes ported from other PS4 ports and from shadPS4 (`port/gpu/shadps4/common/backports.h`). Those off by default (BP07, BP09 and BP12) and BP06 (on, but experimental) are experimental; BP08 is on since 2026-10-16. Each shows its origin; the ones that change shaders warn that the first game after changing recompiles the shaders (it may flicker or look green for a while).
- **Diagnostic / A-B switches:** switches that were environment variables only, to find which change causes a problem. It includes the **occlusion mode** (`ISS_OCCLUSION_MODE`, default 4, real occlusion; see below), which also has a selector on the home screen. `TLG_PIPELINE_BINARIES` still crashes the game on the NVIDIA 595 driver.

Buttons: **Back to recommended** (clears every choice; the Recommended profile is the table defaults, rows in it carry a "recommended" badge; the window shows "Profile: Recommended" or "Profile: custom (N changes)") and **Like the previous release** (writes `bp01=0` ... for every BPnn that is on by default; same as starting with `TLG_BACKPORTS=0`, but the boxes show the state and you can turn single ones back on).

Variables: the launcher gives the game `ISS_<name>=0/1` (`tlg-probe` copies it to `TLG_<name>`; an `ISS_`/`TLG_` already set outside the launcher wins). The game menu options are read from `tlg.ini` by the game itself.

**Barrier comparisons:** **Advanced > Image workarounds** exposes **Explicit image barrier ranges** (`ISS_EXPLICIT_RANGE`, default 1) and **Split full-image barriers** (`ISS_BARRIER_SPLIT`, 0–2, default 0), the experiments from #232. Splitting requires explicit ranges; disable merging to compare split batches. Restart required.

**RX580 compatibility:** in **Graphics > Image** and **Advanced > Image workarounds**, the **RX580 compatibility** option controls `ISS_BARRIER_MERGE` (`TLG_BARRIER_MERGE` in the game). Both screens edit the same saved option. It is off by default and GPU detection does not enable it. The **RX 580 compatibility (experimental)** preset turns it on alongside the recommended AMD choices; all other built-in presets turn it off. Two RX 580 users reported improved compatibility in an earlier build; this combined version still needs validation and does not promise to fix a crash. You can also test the option on any GPU; an `ISS_BARRIER_MERGE` or `TLG_BARRIER_MERGE` set outside the launcher takes precedence.

## BPnn fixes

| Item | tlg.ini key | Variable | Default | Applies | Source |
|---|---|---|---|---|---|
| BP01 Free nested command buffers | `bp01` | ISS_/TLG_BP01 | on | in game (Insert) | shadPS4 #5258 |
| BP02 Faster texture lookup | `bp02` | ISS_/TLG_BP02 | on | in game (Insert) | shadPS4 145932bf (#5240) |
| BP03 Keep EXEC after empty branch | `bp03` | ISS_/TLG_BP03 | on | restarts the game, recompiles shaders | shadPS4 c34ca21f |
| BP04 Reciprocal/log without clamp | `bp04` | ISS_/TLG_BP04 | on | restarts the game, recompiles shaders | shadPS4 1c2b8f97 (#5346) |
| BP05 Saturate keeps NaN | `bp05` | ISS_/TLG_BP05 | on | restarts the game, recompiles shaders | shadPS4 #5257 |
| BP06 Maximal reconvergence | `bp06` | ISS_/TLG_BP06 | on | restarts the game, recompiles shaders, experimental | Shadow of the Colossus port 8d84cf7 |
| BP07 Async compile never skips draws | `bp07` | ISS_/TLG_BP07 | off | in game (Insert), experimental | bbport 10baf9d |
| BP08 Driver pipeline cache | `bp08` | ISS_/TLG_BP08 | on (since 2026-10-16) | restarts the game | Mrsuss b972798, 0xCydral bdb9769 |
| BP09 Every 1D image as 2D | `bp09` | ISS_/TLG_BP09 | off | restarts the game, recompiles shaders, experimental | CTR GetLostIn d26bcb2 |
| BP10 Vertex/index buffer barriers | `bp10` | ISS_/TLG_BP10 | on | in game (Insert) | shadPS4 #5262 |
| BP11 First instance counted once | `bp11` | ISS_/TLG_BP11 | on | restarts the game, recompiles shaders | shadPS4 #5348 |
| BP12 shadPS4 fix #5264 | `bp12` | ISS_/TLG_BP12 | off | in game (Insert) | shadPS4 #5264 |

## Diagnostic / A-B switches

| Item | tlg.ini key | Variable | Default | Applies | Source |
|---|---|---|---|---|---|
|  Whole quad mode | `wqm` | ISS_/TLG_WQM | on | restarts the game, recompiles shaders |  |
|  LDS barriers, small groups | `lds_small` | ISS_/TLG_LDS_SMALL | on | restarts the game, recompiles shaders |  |
|  LDS barriers, large groups | `lds_multi` | ISS_/TLG_LDS_MULTI | on | restarts the game, recompiles shaders |  |
|  LDS: constant ReadLane is uniform | `lds_readlane` | ISS_/TLG_LDS_READLANE | on | restarts the game, recompiles shaders |  |
|  Lane-varying branches | `lane_divergence` | ISS_/TLG_LANE_DIVERGENCE | on | restarts the game, recompiles shaders |  |
|  ReadFirstLane in every wide shader | `rfl_all` | ISS_/TLG_RFL_ALL | off | restarts the game, recompiles shaders |  |
|  BC 1D textures as 2D | `block1d` | ISS_/TLG_BLOCK1D | automatic | restarts the game, recompiles shaders |  |
|  Tiny BC textures on the CPU | `bc_tiny` | ISS_/TLG_BC_TINY | automatic | restarts the game, recompiles shaders |  |
|  Disable multisampling | `no_msaa` | ISS_/TLG_NO_MSAA | automatic | restarts the game, recompiles shaders |  |
|  Occlusion query (0 to 4) | `occlusion_mode` | ISS_/TLG_OCCLUSION_MODE | 4 | restarts the game | diagnostic (`liverpool.cpp`, `ZPASS_DONE`) |
|  Asynchronous shader compile | `async_shaders` | (read from tlg.ini) | off (since 2026-10-16: no skipped draws) | in game (Insert) |  |
|  Deferred GPU readbacks | `deferred_readback` | (read from tlg.ini) | on | restarts the game |  |
|  Stale readbacks | `stale_readback` | (read from tlg.ini) | off | restarts the game |  |
|  Load pipelines while playing | `background_warmup` | ISS_/TLG_BACKGROUND_WARMUP | on | restarts the game |  |
|  Pipeline binaries (VK_KHR_pipeline_binary) | `pipeline_binaries` | ISS_/TLG_PIPELINE_BINARIES | off | restarts the game |  |

**Occlusion mode (`occlusion_mode`):** the `ZPASS_DONE` counter the game reads to know how much of a light is visible was a fake, ever-growing number, which made headlights flicker and glare show through characters. `4` (default) measures real occlusion with Vulkan occlusion queries: the glare shows only where the light is in view. `3` (zero counts, the previous default) had already fixed the flicker, confirmed on Windows and on Linux, by treating every glare as hidden; `0` is the old behavior; `1` (lights hidden) and `2` (lights fully visible) are tests. If a scene looks worse with `4`, use `3`. `TLG_OCCLUSION_LOG=1` logs the counted queries.

`TLG_DEFERRED_READBACK` uses the launcher's existing option (settings.json); `TLG_ASYNC_SHADERS` and `TLG_STALE_READBACK` are read from `tlg.ini` by the game (the Insert menu writes the same keys).

## Game menu options

| Item | tlg.ini key | Variable | Default | Applies | Source |
|---|---|---|---|---|---|
|  Upscale with FSR 1 | `fsr1` | (read from tlg.ini) | off | in game (Insert) |  |
|  Sharpening (RCAS) | `rcas` | (read from tlg.ini) | on | in game (Insert) |  |
|  Sharpening strength | `rcas_strength` | (read from tlg.ini) | 60 | in game (Insert) |  |
|  Frame rate limit | `fps_limit` | (read from tlg.ini) | 0 | in game (Insert) |  |
|  Frames queued | `frames_queued` | (read from tlg.ini) | 1 | in game (Insert) |  |
|  Graffiti aiming speed | `sensor_aim` | (read from tlg.ini) | 100 | in game (Insert) |  |
|  Overlay: FPS | `overlay_fps` | (read from tlg.ini) | on | in game (Insert) |  |
|  Overlay: frame time | `overlay_frametime` | (read from tlg.ini) | on | in game (Insert) |  |
|  Overlay: upscaler | `overlay_upscaler` | (read from tlg.ini) | off | in game (Insert) |  |
|  Overlay: GPU | `overlay_gpu` | (read from tlg.ini) | on | in game (Insert) |  |
|  Overlay: CPU | `overlay_cpu` | (read from tlg.ini) | off | in game (Insert) |  |
|  Overlay: RAM | `overlay_ram` | (read from tlg.ini) | off | in game (Insert) |  |
|  Overlay: VRAM | `overlay_vram` | (read from tlg.ini) | on | in game (Insert) |  |
|  Overlay font size | `overlay_scale` | (read from tlg.ini) | 100 | in game (Insert) |  |
|  Overlay corner | `overlay_corner` | (read from tlg.ini) | 1 | in game (Insert) |  |
|  Overlay background opacity | `overlay_opacity` | (read from tlg.ini) | 50 | in game (Insert) |  |
|  Overlay layout | `overlay_layout` | (read from tlg.ini) | 0 | in game (Insert) |  |

The table is generated from `port/launcher/backports_table.py`; `port/tests/test_backports_table.py` keeps it in step with the sources.

On the first launcher start after updating, a one-time message explains that the new fixes are already on and how to go back ("Like the previous release"); the `backports_notice_seen` key in the launcher settings keeps it from repeating.

## In the log

Every log (`out/logs/run-*.log`) starts with `Build:` and a `Config:` block with the `tlg.ini` keys and the `TLG_`/`ISS_` variables that are set (no values that look like paths), followed by the `Backports:` lines (one per BPnn, with its state, plus the occlusion mode); with the frame statistics comes `Backport hits (total): BPnn n, ...`, counting how many times each fix actually ran (only the ones that moved). In a report that says which fixes were on.

The frame statistics (on in the launcher) also carry a `Frame waits:` line (waits for frames and for the flip queue, submissions per frame, CPU time of the helper threads). Diagnostic variables without a launcher switch (`ISS_WAIT_STATS`, `ISS_READBACK_STATS`, `ISS_FILE_DIRECT`, `ISS_THREAD_PRIO`, `ISS_READBACK_QUEUE_MB`/`_ENTRIES`, `ISS_PIPE_RING_SLEEP`, `ISS_FOREIGN_SERIALIZE`, `ISS_OWNER_ABORT`) and the freeze report (`FREEZE:`) are described in [`port/docs/parallel_gpu.md`](../port/docs/parallel_gpu.md#diagnostic-toggles-and-log-lines-2026-10-17).

## Source of the fixes

BP01–BP05, BP10–BP12: [shadPS4](https://github.com/shadps4-emu/shadPS4) (PR numbers/commits in the table). BP06: the native [Shadow of the Colossus](https://github.com/AjncSystem/ShadowOfTheColossus-PC) port. BP07: bbport ([bloodborne_pc](https://github.com/deadinside28/bloodborne_pc)). BP08: [Mrsuss60/bloodborne_pc_windows_port](https://github.com/Mrsuss60/bloodborne_pc_windows_port) and [0xCydral/bloodborne_pc](https://github.com/0xCydral/bloodborne_pc). BP09: [T3CHNOLOG1C/CTR](https://github.com/T3CHNOLOG1C/CTR). Details in `port/gpu/VENDOR.txt` and in the `Backport BPnn` commit messages.
