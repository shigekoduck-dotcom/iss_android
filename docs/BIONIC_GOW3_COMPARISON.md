# Comparison with GoW3 Bionic — 18/10/2026

Pinned references so the comparison can be repeated:

- [GoW3 experimental-bionic, f8a774887263](https://github.com/erickmendes22/gow3_android_daedalus_fork/tree/f8a7748872631015d9d3389ee12ebaf03726f35a).
- inFAMOUS before this adaptation: `06021e211fce87ad44634c778b4ab4f0ab297dad`.

The GoW3 code has CPU policy differences that were still missing here.
This identifies candidates to test; it does not show that GoW3 measured a
gain from these policies or that they close the gap to Bachata.

| Area | GoW3 Bionic | Previous inFAMOUS, 8 CPUs | Decision |
| --- | --- | --- | --- |
| Speculative preparation | 0 workers on Android | 4 workers + scanner | Adapt: 0 on native Bionic |
| Draw execution | Direct path on Android | Pipeline with an extra consumer | Adapt: direct path on native Bionic |
| Async compilation | 2 compilers, 1 capturer | 4 compilers, 2 capturers | Adapt the mobile budget |
| Capture priority | Low on Android | High | Adapt to low priority |
| Stream buffer | Device by default outside NVIDIA | Host cached | Keep; need to compare the memory types VMA picks on Adreno and measure CPU/GPU |
| Parallel copies | Same batching mechanism | Already present | No port needed |
| GPU build | RelWithDebInfo, LTO off | Release, LTO on | Keep inFAMOUS |
| Resource recycling | Older pool and staging code | Completion/reuse fixes and bounded GC | Keep inFAMOUS |
| Persistent Vulkan cache | No equivalent mechanism in the compared file | Blob per GPU/driver, periodic writes | Keep inFAMOUS |
| Textures | Partial hash on the MaybeCpuDirty path | Hash of the same range used by the reference | Keep the flicker fix |
| Predication | Additional implementation in GoW3 | Command not implemented yet | Do not port partially; depends on PM4 semantics, counters and Vulkan support, and log 21 shows no evidence of this cost |

The changes are limited to `__ANDROID__ && ISS_ANDROID_BIONIC`; the glibc and
desktop defaults stay the same. They do not change affinity, driver, resolution,
Relaxed readback, saves or the texture and synchronisation fixes.

With preparation off, `DrawPreparation::Build` returns before copying
the command buffer, counting draws and allocating results. It is not just
creating workers that then sit idle. The direct path also avoids the
packets and handoffs to the draw pipe consumer. The ownership guards
remain available when that pipeline is explicitly turned on.

## Validation and comparison on the device

The host tests build the real policies with and without the Bionic macros,
checking defaults at 2/8/32 CPUs, limits, invalid values and overrides.
The resource reuse, submission limit, constant ring and preparation
lifetime tests stay in the suite. This does not replace gameplay on Adreno.

Log 21 confirms the four preparation workers and the scanner active. Its
last windows stay below Bachata even with zero compilations;
reducing compilers alone does not explain that stretch. The main candidate
of this adaptation is removing the preparation and extra handoffs of each draw.

Compare the same save, route, resolution and thermal state, with a warm cache,
against the `06021e2` APK. The new logs show `draw execution: direct`,
zero scanner/workers and `2 compile, 1 capture`. Accumulated thread CPU
times are not exclusive times and cannot be added up to infer FPS.

Overrides in the native process make it possible to isolate the difference:

| Experiment | Variables |
| --- | --- |
| New default | No overrides |
| Previous preparation only | `TLG_PREP_WORKERS=4` |
| Previous draw pipe only | `TLG_DRAW_PIPE=1` |
| Both previous | `TLG_PREP_WORKERS=4 TLG_DRAW_PIPE=1` |
| Previous compile budget | `TLG_GPU_COMPILER_WORKERS=4` (capture stays at 1) |

No FPS gain is promised before that measurement. In particular, removing
useful parallelism can reduce throughput; the overrides keep the A/B without
removing the implementation or its race fixes.
