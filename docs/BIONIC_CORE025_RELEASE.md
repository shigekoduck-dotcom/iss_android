# Audit of the Bachata 0.2.5 binary

Static analysis on 18/10/2026; inFAMOUS reference `7c1ff82`.

## Identity and scope

APK supplied: `bachatas4-0.2.5-release(1).apk`, 211009680 bytes.
SHA-256: `1df49463f396df8b6f042230bdc1bb9f948b8e69894c378915920875c40ab0ee`.
`assets/runtime/runtime.zip` contains a Linux AArch64 PIE executable
`host/shadps4-arm64-fex`, 75323616 bytes, glibc interpreter.
SHA-256 confirmed against the manifest:
`96a31d08f6cc12446f4245e96e6da34072df4cdcb2665979e54bc6a50998e3d2`.
Build ID: `b505e6d4f2dbf557e2d9577ca9029281d685fb96`.
Runtime: `runtime-b7db79837e56`; FEX
`f2b679f6028ce1c38875233aecfcf5d3f8ebecec`.

This release does not name the ELF `shadps4-arm64-025`. The diagnostic
`BS4-20261018-81874ACC`, however, is from the modified APK 0.2.6, runtime
`50c8b90b09b433ab0767de44af2d0731cb0748b7`, executable with the `-025` suffix.
The SHA `9addfd4c...` in the diagnostic identifies `GUEST_RUNTIME_BUILD`; it does not
prove the identity of the host ELF. The runtime revision,
the guest hash and the ELF hash must not be treated as interchangeable. Identity between the two
ELFs was not demonstrated. This audit describes the recovered 0.2.5 release.
The APK also has `libbachata_native_runtime.so`; it was not used as a
substitute for the glibc executable that matters for the Bachata/Turnip comparison.

The public source consulted is `zenithblue-oss/shadps4-arm64` at
`be6bc2e9c60799e071dd2fafa6216e8d80ec619c`. The differences below are against
that tree, not against a source that necessarily matches the release.

## Method and limits

ELF without internal symbols: sections, dynamic imports, relocations and the
`.eh_frame_hdr` table are preserved. AArch64 disassembly with LLVM 20, ADRP/ADD
references and BL calls checked along the functions' flow. Addresses are
VAs relative to the ELF, before relocation/ASLR. Bounds taken from the
unwind table are approximate; names of helpers without symbols are
interpretations of the flow, not recovered symbols.

Strings were used to locate functions, not to declare features
active. The ELF was not run on the device, and there was no GPU measurement or
FPS validation of this release during the audit.

## Confirmed differences

| Feature | Evidence in the release | State in inFAMOUS Bionic |
| --- | --- | --- |
| Batched download | `0x11efd08` gathers ranges and calls helper `0x11fe6b0`; batch limit `0x02000000` (32 MiB), at `0x11f02bc` and `0x11f030c` | `CollectDownloads`, `DownloadMemory` and deferred readback already batch ranges |
| Reused download buffer | `0x11febc0–0x11fec4c`: checks retained pointer/capacity and allocates only without enough capacity | The staging pool already reuses blocks; different lifetime model |
| Readback prefetch | `0x11fe144–0x11fe168` rounds buffer-relative start/end to 64 KiB; on failure it tries the original range at `0x11fe2fc` | Configurable window, default 512 KiB, bounded to the arena |
| Per-page ticks and mapped reads | `0x11fe3d0` queries a vector indexed by 4 KiB page, reduces to the highest tick, checks a flag and obtains the mapping before providing a wait callback | Sparse arenas and copy to staging; this same direct path does not exist |
| Detailed metrics | `ReportReadbackMetrics` at `0x11ed9e0`; counters for requests/bytes/prefetch/batches/copies/allocations/reuses/retained and per-phase times | `BionicReadbacks` measures our model; compare equivalent parts, not names |
| Alternative GPU publishing | `StorageImageSync`, code missing from the public tree consulted | Not proof of a gain for this game: the release's whitelist excludes `CUSA00004` |

### Mapped read: the most relevant new candidate

In helper `0x11fe3d0`:

- The buffer's vector at `+168..+176` holds values per 4 KiB page;
  the scalar and NEON flow selects the highest value for the requested range.
- At `0x11fe480` the cache flag at `+13921` is checked; the constructor
  receives it from a configuration field at `+3141` (`0x11ecbfc–0x11ecc04`).
  Further analysis identified its source as a flag in the internal per-game
  compatibility block; it is not the Direct Memory Access menu option.
- With the flag on, a tick earlier than the current tick and a mapping available,
  it provides a callback to `DownloadBufferMemory` at `0x11fe4ec`.
- `0x11e9f94` gets the existing mapping pointer or tries to map
  through the allocation layer; it can return null. Being unified memory is not enough.
- Callback `0x11fe5fc` calls the wait routine `0x12f8a48` with the range's
  tick. That routine only forces a submission when the requested tick is not yet
  earlier than the current one; then it waits on the semaphore.
- `0x11efd54–0x11efd68` obtains a mapping only when there is a callback.
  In the batch helper, the mapped pointer at `0x11fe6e4` selects the branch
  `0x11fe730`: it runs the callback, invalidates memory (`0x11fe790`) and publishes
  ranges from the mapping. Without a mapping it uses staging, records a
  copy and waits for the current tick at `0x11fee50–0x11fee5c`.

So there is a concrete optimisation that the public source of `ReadMemory` /
`DownloadBufferMemory` consulted does not represent: for eligible buffers,
it can avoid a new copy and wait for the last relevant write.
**The further analysis below confirms the flag is enabled for CUSA00004.**
That still does not prove the mapping succeeds or how often it is used on the device.
The allocation types used by the game and all the tick
producers must be checked before adapting. In our model, sparse arenas
do not offer an equivalent contiguous mapped pointer. Waiting on an old
tick without tracking every write, or ignoring Vulkan invalidation/barriers,
could publish old data and bring the flicker back. Changing `Finish()` is not enough.

The publish branch still saves/restores CPU ranges registered in
cache structures. That reinforces that the path is part of a larger coherence
model; equivalence for every CPU write was not demonstrated.

### What does not explain an advantage active by default

`StorageImageSync` at `0x12ecd20` recognises the IDs `CUSA01623`, `CUSA01715`
and `CUSA01740` before selecting the alternative publishing. Other IDs go
to mode zero and the synchronous publishing log at `0x12ece98–0x12ecf30`.
inFAMOUS's own recent diagnostic also reports
`GPU buffer publication mode=disabled; using synchronous publication`.
Do not enable that path on the assumption that Bachata already uses it for this game.

The `FHDImageStagingPool` in `ObtainBufferForImage` requires a size of at
least 7 MiB and `BACHATA_STAGING_FHD_RING` set/true
(`0x11f750c–0x11f7520`). The public source already contains this mechanism and documents
graphics corruption when forcing the path for every FHD image on Turnip. It is not
a universal optimisation left out of the earlier comparison.

`BACHATA_STAGING_TICK_LAG`, `BACHATA_BUFFER_CACHE_TICK_LAG` and the strict flags
are conditional options: `0x1206fd0` initialises lags/flags to zero and only
changes them with valid variables. Strings for these options do not prove use in the release.

The constructor sizes (`0x11ec794–0x11ec7ec`) are staging upload
512 MiB, stream 64 MiB, download 32 MiB and device local 128 MiB; staging
upload can drop to 64 MiB under a device/Mali condition. These values already
appear in the public source. There is no evidence for blindly enlarging
our pools because of the 512 MiB figure.

## Consequence for the investigation

The earlier public comparison did not fully cover the release. The
priority new finding is direct publishing of mappable buffers, tied to
per-page write tracking and enabled by ID for CUSA00004. Staging batching and retention already
exist in our core and do not on their own justify a new runtime revision.

The initial stage recorded evidence and method without changing the runtime code.
The later timer slack adaptation is described at the end and has no
FPS measurement on the device yet. The `7c1ff82` APK
is still the one that tests the Bloodborne host copy adaptation. To
implement the mapped path safely, allocation ownership,
GPU→host visibility and tick producer coverage are still missing. The
per-ID eligibility was confirmed in the further investigation below.

## Further investigation after logs 25 and 26

### CUSA00004 enables the path; the flag was traced to its source

The hypothesis of an unidentified setting was resolved:

1. `Run`, at `0x13a46b4–0x13a46c0`, passes size, serial data and the
   settings instance block at `+3124` to `0x13ae324`.
2. That block's initialiser compares several IDs and writes their flags.
   `0x13ae33c`, `0x13ae348` and `0x13ae354` build `CUSA0000` in `x22`.
3. `0x13ae910` compares the first eight bytes; `0x13ae914–0x13ae918`
   compares the ninth with ASCII 52 (`4`). The equal branch at `0x13ae91c`
   goes to `0x13ae9b4`, where the path writes **1** into flag `+17`
   (`0x13ae9b8`, `0x13ae9c4`). So the ID is **CUSA00004**.
4. `3124 + 17 = 3141`: exactly the byte the buffer cache constructor
   reads at `0x11ecbfc` and stores at `cache + 13921`.
5. The readback helper checks `cache + 13921` at `0x11fe478–0x11fe488`.
   Then it checks tick and mapping; if both allow it, it uses the range's
   wait callback. An unavailable mapping keeps the fallback.

**Eligibility is confirmed statically for the game, not observed at
run time.** The field's original C++ name was not recovered; its role
is determined by how the machine code consumes it. It is not the
`GPU.direct_memory_access_enabled` option: its value comes from the serial comparison,
independently of that Setting. The recent diagnostic with Direct Memory
Access false does not rule out this other mechanism.

The tool `tools/android/runtime/core025_release_audit.py` reads the ELF or the APK,
rejects unknown SHA-256s, checks 73 instructions of the chain, rebuilds the
ID and computes the branch target. It does not run the core. Example:

```sh
python tools/android/runtime/core025_release_audit.py --apk /path/bachatas4-0.2.5-release.apk
```

The verified output was kept in `docs/CORE025_RELEASE_EVIDENCE.json`.
The full disassembly was done with LLVM; the reduced tool keeps the
instructions of the main conclusion checkable without depending on LLVM.

### Allocation and tracking: how the release makes the path possible

The release uses per-range buffers instead of our sparse arenas:
`0x11f8b54–0x11f8b68` builds a Buffer with MemoryUsage 0 (DeviceLocal).
The constructor calls the allocation, queries physical properties and stores
host-coherent / host-visible (`0x11e9e5c–0x11e9e94`). `0x11e9f94` uses an
existing mapping or tries to obtain one on demand when host-visible. That
walk reaches the VMA layer at `0x1229808`; there is a failure return and the
readback keeps the conventional copy. The VMA flag table at
`0x210b910` is `{0, 0x404, 0x804, 0x404}`: there is no evidence of a universal
switch from DeviceLocal to host memory just from enabling the flag.

`0x11ee3f4` records the buffer's current tick. The following flow limits the
per-page vector to buffers of **up to 64 MiB**, indexed per **4 KiB**;
larger buffers keep the coarse tick. The vector is initialised with a
conservative tick before receiving per-range updates. Equivalent inline
updates appear in copy/write paths and in buffer joins
(`0x11f3b44–0x11f3c2c`, `0x11f9274–0x11f9360`, among others).
Do not mistake the standalone helper for full coverage: the compiler
inlined the producers into multiple functions.

In our core, `arena_memory_type_index` already picks a DeviceLocal type,
but `Backing` only stores VkDeviceMemory and offset. It does not expose a CPU
pointer to the resident allocations. That does not mean the hardware cannot
map: it means our layer does not implement that access. Arenas
can be gigabytes; copying the tick vector of a small Buffer to each whole
arena would also change cost and precision.

A proper adaptation requires:

- Mapping/invalidating **the resident allocations**, translating each range
  through Backing and its offset; do not assume a contiguous arena pointer.
- Keeping allocations/mappings alive while there are readers; handling
  allocation rollback, migration, unmap and shutdown.
- Tracking the ticks of every producer, including uploads, fill/copy,
  shader writes and image→buffer. A use/read tick does not replace a write tick.
- Guaranteeing GPU→host visibility before waiting on the already-submitted tick. Waiting
  on an old number or invalidating the CPU cache alone does not establish the whole
  memory dependency. Reference: Khronos documentation on
  [synchronisation](https://docs.vulkan.org/spec/latest/chapters/synchronization.html)
  and [invalidate](https://github.com/KhronosGroup/Vulkan-Docs/blob/main/chapters/memory.adoc).
- Preventing concurrent reads with later GPU writes and preserving CPU-modified
  bytes; integrating per-page invalidation into the deferred readbacks.

The reason to prioritise this path is what it avoids: in our
`StartDeferredReadback`, `runtime.CopyBuffer` and `scheduler.Flush` create
new work before the wait. In the release, a mappable range whose tick
has already been submitted can wait for the earlier write and publish without that copy
or forcing submission of the open command buffer. The gain depends on how often
these cases really occur; it was not measured. Staging batching does not get the same effect.

### What log 26 adds

Logs 25 and 26 show the same build date (`18/10 17:54:58`), observable
settings and host-copy tracking active. The log does not print the executable's SHA;
so this identifies the same apparent revision, it does not prove binary identity.

| Sample | First eight gameplay windows | Duration | Full gameplay average |
| --- | --- | --- | --- |
| Log 24 | 35.984 FPS | 40.10 s | 36.615 FPS over 45.12 s |
| Log 25 | 35.921 FPS | 40.12 s | 35.921 FPS over 40.12 s |
| Log 26 | 37.655 FPS | 40.37 s | 38.231 FPS over 45.39 s |

Averages weighted by `window_s`, excluding the first three
boot/menu/transition windows in each file. Aligning by window does not guarantee the
same camera, route or thermal state. Log 26 beats 25 by ~4.8% in the
slice, but there is no observable code change between them to credit
with that gain. The pipelines were also warmer in the second test:
warm-up of 0.51 s against 0.75 s and build time of 0.057 against 1.266 thread-s.

The stale fallback was 136/(11033+136) = **1.218%** in log 26,
against 288/(10376+288) = **2.701%** in 25. These counters have their own
windows and include a transition; they are not exactly the table's slice.
The recorder's accumulated wait in log 26 is between ~237 and 629 ms per gameplay
window; readback still shows up as a relevant wait. None
of these per-thread sums identifies the frame bottleneck on its own.
There is no GPU execution measurement and not enough evidence to claim that the
last adaptation raised FPS, or to confirm the absence of flicker.

## Continuing with DMA off: short-sleep tuning

The user confirmed that **DMA was not used in the tests**. That condition was
kept. The mappable-buffer mechanism does not require shader DMA mode, but
its real use on the device is still not measured; it is not a proven cause
of the FPS gap. The investigation moved on to other release flags.

A second compatibility-specific optimisation was found that does not
depend on that path or on DMA:

- The same `CUSA0000` prefix and ninth byte ASCII `4` are compared at
  `0x13aeac0–0x13aead0`. The branch goes to `0x13aeb64`, sets 1 and writes
  flag **+24** at `0x13aeb6c`. In the instance, `3124 + 24 = 3148`.
- The sleep wrapper at `0xa83828` validates the timespec and computes the total
  duration in nanoseconds. At `0xa8388c–0xa8389c`, it only enters the
  tuning path for a duration **up to 999999 ns**, including zero.
- `0xa8393c` checks exactly the `settings +3148` byte. A TLS byte avoids
  repeating the tuning on the same thread. `0xa83964–0xa83980` calls
  `prctl(PR_SET_TIMERSLACK=29, 1, 0, 0, 0)`.
- Then `0xa83994` calls `AccurateSleep`; that function still uses
  `nanosleep`, even for a zero duration (`0x78dd7c`). It does not change the game's
  duration to 1 us and does not depend on the external sleep patch having been applied.

Timer slack is the tolerance the kernel may use to group wake-ups.
Reducing it does not guarantee waking exactly on time and does not remove
scheduler delays. It is different from affinity, priority or busy waiting. Reference:
[Linux PR_SET_TIMERSLACK](https://man7.org/linux/man-pages/man2/PR_SET_TIMERSLACK.2const.html).

On the analysis host machine, a diagnostic with 300 samples per case and
`nanosleep` through ctypes observed a median of ~59.6 us for a 1 us request
with 50000 ns slack, against ~15.2 us with 1 ns slack. For a zero request,
~58.7 against ~15.1 us. These numbers include Python/ctypes overhead and are
**only a host diagnostic of the mechanism**, not a Snapdragon measurement
or an FPS prediction. The original value was restored in the test process.

### Adaptation applied in the port

`runtime_prepare_short_sleep` in `port/src/runtime_kernel.c` applies the tuning
once per thread, limited to Android/Bionic and to requests under 1 ms.
The real `sleep_ns` path calls this function before sleeping; the vendored
libraries also go through it in `Libraries::Kernel::sceKernelUsleep`.
The requested sleep, EINTR handling and the loop's error return stay the same.

`TLG_SHORT_SLEEP_SLACK=0` restores the previous policy for A/B. If `prctl`
fails, the thread keeps the system's sleep policy; there is no fatal failure
and the syscall is not repeated on every sleep. The previous errno is preserved.
The `BionicSleep` log records once per thread the previous/current value,
the configuration result and the first request. It lets you check whether the
game actually reached the path and whether Android accepted the tuning.

The tests build the production C functions with controlled syscalls:
thresholds including zero and 1 ms, one application per thread under concurrency,
failure/override, errno, the original request and continuing after EINTR. They also
check that the non-Bionic path does not change timer slack. No FPS gain
is claimed before the APK is tested on the device.

### Other active flags checked

Reading the full compatibility table for CUSA00004 also led
to affinity flags at `0x11d5e7c`, `0x11d5fd4`, `0x11d6134`. The release log
identifies the mechanism as `Big-core affinity target=GpuComm`.
It was only identified, not adapted, as the user asked.

Byte `+3126` raises the readback mode to at least Relaxed, without turning
Relaxed into Precise (`0x13abfd0–0x13abff0`). Since the tests already use mode 1,
this rule offers no further optimisation. The flags used by helper
`0x13af1b4` belong to other IDs; they were not transplanted to inFAMOUS.

## Continuing: arithmetic contraction in fragment shaders

Internal flag `+9`, still without an equivalent in our port, was traced to
its consumer. In the release it is written with value 1 at the end of the initialiser
(`0x13af194–0x13af198`), including on the CUSA00004 path. It does not depend on DMA.
At `0x12640a4–0x12640bc`, the compiler loads `settings+3133` and writes
`PipelineCache+456`: the profile starts at `+400`, so it is `Profile+56`.
The SPIR-V context constructor stores the profile reference at `+280`
(`0x115e0f0`). This tracing avoids confusing byte `+56` of the logging
object, used by many functions, with byte `+56` of the profile.

Helper `0x11552f4–0x1155380` and its inline versions in the FP emitters
check this field. The `NoContraction` decoration (SPIR-V value 42) is only
omitted when all of the following tests pass:

- Profile flag on (`0x1155300–0x1155310`).
- Hardware stage 0, fragment (`0x1155318–0x115531c`).
- No component zero of the depth export: bit 0 in
  `Info+7770` (`0x1155324–0x1155328`). The same field selects the definition
  of the FragDepth output, BuiltIn 22, at `0x116240c–0x116241c` and `0x11625ac`.
- At most one exported colour target: the eight bytes `Info+7762..+7769`
  become bits by comparing with zero, a weight mask
  `[1,2,4,8,16,32,64,128]` (constant `0x2a64de0`) and a horizontal sum;
  `mask & (mask - 1)` tests whether there is more than one bit (`0x115532c–0x1155358`).
  The colour output definition routine also uses base `7762`
  (`0x1161fc8`). Targets are counted, not RGBA components.

In all other cases it calls Sirit Decorate with 42
(`0x115535c–0x115536c`). Zero targets also satisfies the release's rule.
The port and the pinned public source decorated these operations unconditionally;
so it is an effective difference in the distributed executable, not just an
option found by name or an inference from the public tree.

### Adaptation

The Bionic profile enables the rule above and the context computes eligibility
once per shader. The emitters stop imposing `NoContraction` only in the
eligible case. The driver may form FMA in multiply/add chains; this does not
force fusion and does not enable FP16 or general fast-math flags. Other stages,
MRTs and shaders with a depth export keep the decoration.

`TLG_FRAGMENT_CONTRACTION=0` restores the previous emission. The mode appears in the
start-up log (`GPU: fragment contraction on/off`). The new field is
part of the serialised `Shader::Profile` comparison, including the A/B switch;
the policy field uses a 32-bit word to widen the profile
size, without interpreting old padding as a bool. The shader binary version
goes from 9 to 10 to reject earlier metadata/SPIR-V.
There is no need to delete saves. The first session recompiles shaders; compare
already-warm sessions of each mode, over the same stretch, driver and settings.

Contraction changes the rounding of some expressions: the image needs checking
on the device, particularly post-processing/lighting. The restricted
rule keeps the release's more conservative policy for depth
and multiple targets, but does not prove the absence of a visual regression in the port.
It also does not prove an FPS increase: the host tests check the policy and the
emission of the decoration with a simulated sink, they do not run shaders on Adreno.

The reproducible audit went from 44 to 73 verified instructions and checks the
eight weights of the constant. The new tests build the real header/profile and the
real `Decorate` helper with a SPIR-V sink: they go through all 256 target
masks and the enable/stage/depth combinations, checking the
instruction's return, presence/absence of the decoration, the override, non-Bionic
isolation and the profile difference for cache invalidation.

Final validation: 71 host tests passed (39.120 s); the audit of the original APK
and of the extracted ELF agree, 73 instructions and the weight constant verified.
The Android build and performance/visual quality on the device still depend
on the workflow and the APK test.
