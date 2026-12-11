# In-depth comparison after log 24

References pinned on 18/10/2026:

- inFAMOUS Bionic: `41113e92484d4ba6547e331e9497a4c60cdba580` (log 24).
- [Bloodborne Android 0.11.1](https://github.com/ducvd89/Bloodborne-Android/tree/9271e86a14e4e8c1d63ce1e11eee854ede55cee6),
  commit `9271e86`; the zfitness fork consulted points to the same commit.
- [GoW3 experimental-bionic](https://github.com/erickmendes22/gow3_android_daedalus_fork/tree/f8a7748872631015d9d3389ee12ebaf03726f35a),
  commit `f8a7748`.
- [shadps4-arm64](https://github.com/zenithblue-oss/shadps4-arm64/tree/be6bc2e9c60799e071dd2fafa6216e8d80ec619c),
  commit `be6bc2e`: a code reference, **not proof of identity with the core025
  packaged** in Bachata. The run comparison uses the diagnostic
  `BS4-20261018-81874ACC`, from APK 0.2.6 with the `shadps4-arm64-025` executable.

## What the logs let us conclude

The deferred readback from `ed1c09c` took inFAMOUS from ~28 to ~37 FPS in these
tests. Sharing copy completion in `41113e9` reduced driver wait calls
from ~258/s to ~82/s, but brought no clear FPS gain.
That is consistent with the low cost of the driver queries: they add up to a few
milliseconds per five-second window, not all of the GPU wait time.

The full gameplay average was 36.67 FPS in log 23 and 36.61 in 24. In the
first ~40 seconds it was 36.67 against 35.99. Route, duration and thermal
conditions are not controlled, so they show neither a gain nor a regression
caused by the last revision. The fallback grew from ~1.28% to ~2.86%; there is also
not enough evidence to attribute it to the shared completion.

In log 24, `submission_host_ms` is often between 450 and 590 ms per
five seconds, while `queue_submit_ms` is ~31–40 ms. The former
includes waiting for the recorder and host copies, the submission callback and
allocating the next command buffer. It is not GPU execution time. The
new counters separate waiting for copies from recorder synchronisation;
those parts can overlap and must not be added to the total.

## Differences found and applicability

| Path | Bloodborne | GoW3 Bionic | inFAMOUS Bionic before this revision |
| --- | --- | --- | --- |
| Vulkan recording | Segments, two recorders by default on 8 CPUs; own pools | One recorder | One recorder |
| Submission | Asynchronous through the recorders, batches with their own order and completion | Producer waits for recording/copies and submits | Producer waits for recording/copies and submits |
| Copies inside passes | Hoisting/prepass and suspend/resume per segment | No equivalent BB integration | No equivalent BB integration |
| `WRITE_DATA` writes | Waits for host sources overlapping the destination; fences stay ordered | Global wait for copies | Global wait for copies |
| Small copy in direct mode | Immediate snapshot | Goes into the copy queue | Goes into the copy queue |
| CPU write into GPU bytes | Twins enabled in the Relaxed launcher, configured limit 64 KiB | Synchronous download | Deferred download, with synchronous fallback |
| Separate readback queue | Conditional on a compute family without graphics; last write tick per range | No BB path | No BB path |
| Stream memory | BB's own policy; in-place model off in the Android launcher | Device outside NVIDIA | Cached; existing override |

### Implemented in this revision

Adapt the per-range wait for host copies, independently of BB's
parallel recorder. Sources are registered on every asynchronous
buffer cache path: small snapshots, texture data and groups
of larger uploads. Before `WRITE_DATA`, the draw queue is drained so
that sources registered by the consumer are visible. A disjoint
write does not need to bring forward every copy of other buffers.

Fences and submission still use the full global wait. The
DMA paths that really write through the CPU also wait for overlapping
sources and earlier signals. The small copy in direct mode is done
immediately: leaving the snapshot in a batch run only at the next submission
could copy the value after a command had rewritten its source.

Tracking uses 64 KiB granularity and bounded slots. Collisions
become wildcards; large or overflowing ranges require a full wait.
Completing a wait only retires sources seen before it started:
new sources stay pending. False positives only wait longer;
losing an overlap is not allowed.

The default is limited to native Bionic. `TLG_HOST_COPY_RANGES=0` restores
the previous policy for A/B. `BionicHostCopies` reports skips, required
waits, full-wait time and recorder synchronisation.
A high number of skips is not assumed to mean an FPS gain.

### Bigger differences that cannot be enabled by a variable

- **Parallel recorders and asynchronous submit:** BB ties closures to batches
  and segments, uses per-worker command pools and tracks ticks already submitted.
  Here `RecorderThread` runs each chunk against `current_cmdbuf`, which only changes
  after `SyncRecording`. Removing that wait or moving submission without changing
  command buffer ownership could record into the wrong buffer or use the
  same command pool concurrently. It is a structural integration; the recorder
  wait time will show how relevant it is for this game.
- **Twins:** BB compares guest bytes with an earlier snapshot and keeps
  only the differing bytes during upload/download. inFAMOUS still waits
  for the GPU result before releasing the CPU write. This change has great
  potential, but requires reconciling ranges in deferred readbacks too,
  uploads, unmaps and writes outside page tracking. Comparing values does not detect
  a CPU write that restores the same old value; so it is not a universally
  equivalent replacement for synchronisation. It was not enabled on resemblance alone.
- **Separate readback queue:** besides a compatible queue, BB tracks the
  last write tick of each region and creates buffers shareable across
  families. The current log does not say whether the device's driver offers the
  required family. The code existing does not prove that this gain is active
  in Bloodborne running on the same Adreno.
- **Device/Cached stream:** the real difference in memory types selected
  on Adreno needs to be checked; GoW3's per-vendor policy includes decisions
  for desktop GPUs. Changing the label does not show a physical change or a gain.

## Bachata: confirmed facts and the limits of the comparison

The diagnostic runs core025, Relaxed, linear images off, copy GPU buffers on,
direct memory access off and the same 12 resolution/effects patches. Its
driver is Turnip whitebelyash 26.2.99; the port keeps the requested V37 Patched.
The log records `GPU buffer publication mode=disabled; using synchronous
publication`; that does not describe every form of readback, but it rules out
assuming that any asynchronous mechanism in the public code was active.

In the reference code, the buffer cache uses per-range buffers and does
`DownloadBufferMemory<false>` on CPU faults, with a download ring and `Finish`.
The port uses sparse arenas, page tracking and deferred snapshots.
The memory models are different: copying the GC policy or the ring size
in isolation does not make the paths equivalent. Asynchronous publishing
of old copies also does not replace the version-based protection
used by the current deferred readbacks.

GoW3 does not contain a missing universal optimisation that on its own explains
this level: preparation, the mobile shader budget and direct execution have already
been adapted. Its shaders, draw counts, passes and memory patterns
belong to another game. Beating Bachata there does not establish a
percentage gain transferable to Second Son.

## Validation of this revision

Tests build the real tracker, the real wait and copy methods, and
the `RunWriteData` handler. They exercise the granularity boundary, collisions,
wildcards, overflow, new sources during a wait, snapshot preservation
before overwriting the source, disjoint destinations, keeping the fences,
the A/B override and the original policy outside Bionic. Gameplay and visual
inspection on the device are still needed; host tests do not measure the Adreno GPU.
