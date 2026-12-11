> Build 76 follow-up: R1–R8, N1–N4 and N9 integrated with Android-specific preservation and fallbacks. N5–N8, R9/R10 and V1–V5 remain outside this build. The audit below describes the pre-integration Build 75 comparison. Device validation is pending.

# PC → Android Bionic: performance, graphics and stability audit

Date: 23/10/2026. Code audit; no new measurements on the device.

## Scope and method

- Android: `experimental-bionic`, HEAD `97d1fb8afd1137895d0d5fe943993cf55fcba166` (Build 75).
- The later local subtitle/start-up changes were kept. They do not affect the GPU/HLE comparison.
- PC: checkout of the default `developer` branch, pinned at `7a48167dcba8b25ef66fb3f99d712415f225790f`.
- Releases consulted: stable `v1.0` (`cde38af`) and the 23/10 beta notes.
- Direct comparison of `port/gpu`, `port/src`, settings, history and `port/gpu_v2`.
  The raw diff of `port/gpu` contains 134 changed/added/removed files;
  that does NOT mean 134 fixes that should be ported.
- Also read: `BIONIC_PC_PERFORMANCE_PORT.md`, the rollback notes and
  `docs/TEST_PR227_MAIN.md` on PC. A reverted change is not new.
- Absence was checked at the consumer and in the build path, not just in the launcher variables.
- Nothing from this audit was merged into the renderer. Source compatibility does not prove a gain or visual safety on Turnip.

## Missing candidates, independent of porting the whole Renderer v2

| ID | Change and origin | Evidence / path | Feasibility and validation needed |
|---|---|---|---|
| N1 | Dynamic compute buffer stride, PR #402 | PC: `shader_recompiler/recompiler_toggles.h`, `info.h`, `specialization.h`, `ir/passes/resource_patching_pass.cpp`, descriptor capture. Android has no `DynamicBufferStride`/`UsesDynamicStride`. | Strong graphics candidate: PC reports smoke without flicker and fewer variants. Port the whole set, including post-fetch operations and the cache salt; test smoke, fire and moving particles. It is not just turning on a variable. |
| N2 | Real Vulkan occlusion, `900ba47` / PR #402 | PC adds `vk_occlusion.{h,cpp}`, rasterizer/runtime/Liverpool integration and query resources in the Instance. Android answers synthetic counters, mode 3, without those classes. | A visibility fix for glare/headlights, not turning lighting off. Depends on host query reset and driver capabilities. Keep mode 3 as fallback and do not introduce a query wait per draw. Validate lights behind walls and in view. |
| N3 | Batched GC write-backs, `af14cf5` | `texture_cache.cpp/.h`, `TLG_GC_BATCH_DOWNLOAD`; selects images, records copies and does one wait for the batch before write-back/free. Missing on Android. | Adaptable, optional on PC. Keep images and page protection until write-back, bound staging (PC uses up to 256 MiB per batch) and avoid double frees. Compare stutter and peak RAM. Little effect when there are no evictions with downloads. |
| N4 | 64 MiB VMA blocks, PR #547 | V2 `gpu/overrides/vk_instance.cpp`: `preferredLargeHeapBlockSize`, `ISS_VMA_BLOCK_MB`. Android uses VMA's default size. | The policy can be adapted to the current Instance without native passes. The value is a preferred block size, not an allocation limit or total budget. The benefit of up to ~300 MB belongs to the PC test; measure fragmentation, allocation count and failures on Android. |
| N5 | Deferred graphics pipeline construction without skipping draws, `e3f7e99` | `vk_graphics_pipeline.{h,cpp}`: `TLG_GFX_DEFERRED_BIND`, durable create-info storage, work on the compiler and a wait on Handle/bind. Missing on Android. | Experimental, off on PC. It can overlap compilations, but still waits when the pipeline is needed. Requires correct lifetimes of pointers, layouts, callbacks and teardown; keep the Android templates and worker limit so it does not compete too much with FEX. |
| N6 | Reseed worker caches after new pipelines, `e3f7e99` | `vk_pipeline_cache.cpp`, `TLG_RESEED_WORKER_CACHES`, new-pipeline marker and idle queue. Android only does the initial seed. | Optional/off on PC. It can reduce redundant recompilation; merging also costs time and memory. Run with idle workers and compare compile counts and merge duration. |
| N7 | Merge adjacent image barriers | `texture_cache/barrier_merge.h`, `image.cpp`, `test_barrier_merge.cpp`; `TLG_BARRIER_MERGE=1`. Missing on Android. | Experimental: only merge the same image, states, accesses, layouts, families and adjacent subresources. Keep the Android barrier and tracking rules. PC did not prove that this solves the Polaris crash; do not advertise it as a crash fix. |
| N8 | Local readback join | `buffer_cache.cpp/.h`, `TLG_READBACK_LOCAL_JOIN`: wait for an already registered copy without another trip to the GPU command thread. Missing on Android. | Precise/deferred path; the Bionic default is Relaxed, so it is not automatically an active improvement in our use. Integrate only while preserving write generation, invalidation and scheduler ownership. |
| N9 | Cap the forced budget at the integrated GPU's current budget, `fa7beb9` | `TextureCache::GarbageCollectImages`: min(forced budget, current budget). Android uses the forced one when given; normal Bionic boot deliberately does not force 3500 MB. | A small useful protection for overrides; with the current default the problem condition is not triggered. Do not sell it as a new automatic RAM manager. |
| N10 | Diagnostic mask with all bits, PR #272 | `runtime_memory.c::toggle_watcher`: separate the unread state from the ULLONG_MAX sentinel. Android still uses the sentinel. | Small diagnostic-tool fix. It does not raise FPS or fix normal rendering. |
| N11 | Rate-limit repeated rumble, PR #508 | `runtime_pad.c`, `rumble_gate.h`: rate limit before SDL_RumbleGamepad. Missing on Android. | Solves an SDL/InputPlumber path overload on PC. It only has an effect if the controller actually uses that rumble backend; it is not assumed to fix Android's Java event path. |

## Missing because they were reverted after the lighting regression

The changes below had already been approved/ported in the Android history.
They are candidates for selective reintroduction, not new features. The culprit of the
set's regression was not isolated by a device test. Do not apply them all together again.

| ID | Origin | Missing in Build 75 / caution |
|---|---|---|
| R1 | `9743950` | Sampler memo with a generation to invalidate handles after GC. Needs invalidation and LRU under a lock, not simple pointer reuse. |
| R2 | `9743950` | Persistent storage for descriptor writes. Keep the active count and the three Android paths: template, push and normal update; clear inactive pointers. |
| R3 | `7326e04` | Summary of GPU-modified pages to skip empty regions. Update counters in every readback mode and do not create false negatives. |
| R4 | `af14cf5` | Early return in ProcessDownloadImages with no work, avoiding waits/locks on empty fences. Mark every enqueue/clear/erase; pending copies are still retired. |
| R5 | `e3f7e99` | Load saved programs on every normal miss, even without warmup/lazy_programs. Separate indices/variants and invalidate the cache when shaders change. |
| R6 | `e3f7e99` | Move blobs/paths into the async writer instead of copying them; keep atomic writes and lifetime. |
| R7 | `8dec022` | Do not serialise/merge the driver cache without new pipelines, and cap the file at 1024 MiB. It does not limit RAM/VRAM during the run. The fix of starting the saver after the worker list was already kept on Android; it is not new. |
| R8 | `028f31c` | Skip the presentation clear only when the blit covers the whole destination. Do not copy the desktop swapchain: adapt AHB and Bloodframe, keeping the 16:9 bar clearing and correct filters. |
| R9 | `b37381d` | Translation profile with the real compute subgroup size and requiredSubgroupSize only on stages the driver allows. It is a Vulkan consistency fix, but it was part of the reverted batch; it needs isolated validation with a new cache. Do not force wave64 universally. |
| R10 | `e51a229` | Explicitly align the ballot load to 8 bytes. Do not treat it as an independent gain/visual fix: in the inspected backend EmitLoadSharedU64 already does offset >> 3, and (offset & ~7) >> 3 gives the same index. The PC TEST_PR227_MAIN document confirms this limitation. |

## Renderer v2: real absences, with bigger dependencies

| ID | Change | Decision |
|---|---|---|
| V1 | PR #497, `ClampHugeRead`: read-only bindings >1024 MiB get a 64 MiB window; also applied to the native material/pass/recorder paths | Adapting it to the current rasterizer can be studied, but do not apply a blind cut. The code itself says reads outside the window return zero through robust buffer access. Identify the shaders/tables/ranges actually used in our eboot; do not cut writers or the smaller heap used by draws. The ~2.4 GB gain is from PC. |
| V2 | PR #501, v2's automatic texture budget | Do not confuse it with the dynamic budget we already have. V2 computes the texture budget taking arena, staging and other uses into account; its dedicated-card headroom numbers are not a preset for a phone's shared RAM. Adaptable as a policy, with integrated accounting. |
| V3 | Native passes / materials and segmented recording | Not a flag implemented in the APK: `port/gpu_v2` is not even part of the Bionic build. Requires a new backend, Android presentation paths, synchronisation, translator/driver, and hooks compatible with the x86-64 guest under FEX and the ARM64 host. US 1.07 addresses cannot be reused for another region. |
| V4 | PR #490 and #548: protection against dead images in templates and relearning | Depend on V3. Without native templates, there is no specific bug of a template stuck in fallback forever or using a dead image view. Bring them along if V3 is implemented, not earlier as an isolated patch. |
| V5 | v2's compute AOT and graphics jobs | Potential for fewer compilations during gameplay; requires v2's format and collector, its own precompile/caches, per-build/driver compatibility and a worker/RAM budget. Do not ship a binary cache from another GPU and do not promise to remove all shader stutter. |

## What already exists and must not be counted as new

- VK_EXT_memory_budget and budget/usage queries; Bionic does not pin 3500 MB on normal boot.
- GC that moves non-discardable images to the end of the LRU and limits the search to 256 images.
- GC write-back before freeing the image/page protection.
- Persistent driver cache, compute compilation on workers and shader/SPIR-V caches.
- Deferred/precise readbacks and several Bionic-specific protections; Relaxed game default.
- LTO, AHB presentation, CPU/worker tuning, descriptor templates and Android Bloodframe.
- Android fixes in ExpandImage (protect the destination and refresh the source) and the MaybeCpuDirty image hash.
  The corresponding PC code still has older versions of some of these parts.

Do not replace whole files just because PC is newer: that would remove these protections,
the ARM64 paths and the presentation/coherence fixes that are not on desktop.

## Exclusions

- Dedicated NVIDIA/AMD profiles, InputPlumber, Win32/GDI, ICU/Qt packaging and core-14 affinity: not Android presets.
- `TLG_ASYNC_SHADERS=1` with skipped draws: already exists; it reduces waiting by temporarily sacrificing draws, it is not a new safe fix for shader stutter.
- `TLG_LAGGED_READS`/stale reads: can deliver old GPU state. Besides the visual/logic risk, it is not the default Relaxed path.
- Unified memory through host import: requires driver extension, alignment and coherence. Shared RAM does not imply Vulkan support; PC even reports worse waits/FPS. Do not recommend it by default.
- SPIR-V reconvergence/float/contraction and the Android readback fixes must not be replaced wholesale by PC defaults.
- PR #541 / #226 / #273 and the stall trace: diagnostics, not a proven fix for the white screen or performance.
- PR #617: camera/mouse, ultrawide/HUD and karma are separate functional work, not a proven Android performance improvement.

## Suggested order and validation

1. Reintroduce R4, R5, R6, R7, R3 individually; then R1/R2 and R8.
2. N4 and N9 as memory policies with fallback; N3 with an adapted staging limit.
3. N1 and N2 in separate graphics tests; R9 isolated. Renew the shader key and measure after recompiling.
4. N5/N6/N7/N8 optional and judged by logs, with no new silent defaults.
5. V1 only after validating the accesses; V3/V4/V5 are a separate project.

Use the same save/scene: still camera and movement; graffiti; smoke/fire; night/headlights;
interiors; area changes; opening/closing the menu; 16:9 and fullscreen; Bloodframe on/off.
Compare frame-time peaks, compilations, GC/write-backs, resident/staging memory,
timeouts and images. Average FPS alone does not validate stutter or a visual fix.

## Sources

- https://github.com/HayatoG/iss_pc/tree/7a48167dcba8b25ef66fb3f99d712415f225790f
- https://github.com/HayatoG/iss_pc/releases/tag/v1.0
- https://github.com/HayatoG/iss_pc/pull/402
- https://github.com/HayatoG/iss_pc/pull/497
- https://github.com/HayatoG/iss_pc/pull/501
- https://github.com/HayatoG/iss_pc/pull/547
- https://github.com/HayatoG/iss_pc/pull/548
- https://github.com/HayatoG/iss_pc/blob/7a48167dcba8b25ef66fb3f99d712415f225790f/docs/TEST_PR227_MAIN.md
- Local Android history: docs/BIONIC_PC_PERFORMANCE_PORT.md and docs/RELEASE_NOTES_v0.1.md.
