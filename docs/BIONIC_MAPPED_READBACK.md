# Mapped readback for the inFAMOUS Bionic sparse arenas

## Why this change

Log 32 (`586172f`) removed 90.84% of vertex input resends, but
stayed at ~37 FPS. In the first eight gameplay intervals
(40.10 s), there were 3762 semaphore waits, ~93.82/s, with 21,488.89 ms
of **aggregated** host waiting. The profiles point mostly to the
deferred readbacks and their synchronous fallback. That total can overlap
waits across threads; it is not GPU time per frame and must not be added to CPU.

The audit of the Bachata 0.2.5 release, documented in
`BIONIC_CORE025_RELEASE.md`, found a concrete difference: the branch at
`0x11fe3d0` can provide a mapping and wait for the range's last write tick;
`0x11fe730` publishes that data without a new GPU copy. The flag
is statically enabled for CUSA00004, regardless of the DMA option.
The audit does not prove how often the path is used on the device.

The previous port always asked for staging, recorded a copy and submitted the
current tick, even for data written in an earlier submission. So
the guest could wait for current work unrelated to the range.
This revision adapts the mechanism to our sparse allocations; it does not replace
the arenas with buffers from Bachata's public model.

## New path

1. `Runtime::AccessBuffer` reports every write registered in sparse
   arenas, with guest address, size and tick. A tracker over 4 KiB
   pages keeps the highest tick. Lazy trees per 64 MiB block allow
   marking gigabyte uploads without iterating each page. Arena migration
   does not lose the information because the key is the guest address.
2. A submission containing these writes ends with an
   `ALL_COMMANDS/MEMORY_WRITE → HOST/HOST_READ` barrier, before ending the command
   buffer and signalling the semaphore. There is at most one per submission with
   relevant writes; the disabled path does not request this barrier.
3. `PrepareMappedReadback` checks the ranges actually collected, not
   the whole prefetch window. It first tries a 64 KiB mapped window,
   like the release's, so that a recent write elsewhere in the 512 KiB
   does not disqualify old data. It requires a known tick **earlier than the current one**,
   complete backing coverage and a successful mapping. It translates each
   part to the right VkDeviceMemory and physical offset, including when it
   spans two allocations. It keeps the DeviceLocal type chosen earlier.
   If the prefetch fails, it restores the ranges and tries only the requested
   pages, like the release's fallback to the original range (`0x11fe2fc`).
   The attempt is rounded to whole pages to preserve every
   GPU-modified island before unprotecting a page. If that also fails,
   it restores the ranges and runs the conventional 512 KiB readback.
4. An eligible readback asks for no GPU staging, records no `copyBuffer` and does not
   call `Flush`. Followers still share a single completion;
   the guest waits only for the highest tick of the relevant writes.
5. Publishing stays on the cache owner. After completion, it revalidates the
   ticks and stale flags, invalidates the non-coherent atoms and gathers the physical
   spans into a CPU snapshot. The existing mechanism publishes only the bytes
   copied from pages still GPU-modified, under the region locks.

The extra CPU snapshot avoids changing the publish logic for page groups,
but has a host allocation/copy cost. The saving sought is the
GPU copy and the submission/wait for the current tick, not removing every memcpy.

## Producer coverage

| Write into buffer backing | Registration point |
| --- | --- |
| Direct/indirect draw and dispatch | `Rasterizer::ResetBindings` → `Runtime::AccessBuffer`, after recording the command |
| Buffer copy and upload, including chunked upload | `Runtime::CopyBuffer` → `AccessBuffer` for the destination |
| Clear and inline data | `Runtime::FillBuffer` / `InlineData` → `AccessBuffer` |
| Image-to-buffer download | `Runtime::DownloadImage` → `AccessBuffer` |
| Image tiling into the arena | `TileManager::TileImage` → `AccessBuffer` |
| Copy HLE shader | `vk_shader_hle.cpp` → `AccessBuffer` for the destination |

`Runtime::CopyImageWithBuffer` only receives pool staging from its current
caller; it does not write the residency allocations. Motion/upscalers/presenter
use their own images and buffers. The DMA fault processor writes its
auxiliary buffers; arbitrary shader access through BDA is **excluded** from this
path. `CollectShaderInfoPass` clears `uses_dma` when the DMA option is off.
New producers that write arenas must keep notifying AccessBuffer.

## Coherence and fallback

- Only enabled on Android Bionic, Relaxed, deferred readback active,
  hot pages off and DMA off. It does not turn DMA on. Precise/glibc keep the
  previous path. Mode and DMA are rechecked before preparing/capturing.
- No other memory type is forced. Without HOST_VISIBLE, the path stays
  off. A `vkMapMemory` failure keeps the conventional readback.
- A current/unknown tick, a residency gap, an offset outside the allocation or an
  invalidation error also keep the conventional path.
- A mapped pointer is not read before the tick's completion is confirmed.
  A later write to the same page invalidates the mapped readback, including
  upload/tiling. Revalidating the ticks gives a second check.
- Mapped publishing always uses the cache owner, even if the mode changes
  during a request. There is no concurrent guest publishing from the arena.
- Non-coherent memory is only eligible with an atom <=4 KiB. Residency offsets have
  >=16 KiB alignment; rounding invalidation to the atom stays within the
  pages covered by the write tracker. There is no CPU write through
  this mapping that an invalidation could discard.
- The allocation list keeps size and pointer; residency rollback
  unmaps before freeing the allocation. Mapped readbacks are not
  returned to the staging pool, since they have no GPU staging.
- Stale ranges go back to `gpu_modified_ranges`, as on the previous path.
  The 512 KiB window is not entirely unprotected/published.

Synchronisation references: [Khronos examples](https://docs.vulkan.org/guide/latest/synchronization_examples.html),
[vkMapMemory](https://docs.vulkan.org/refpages/latest/refpages/source/vkMapMemory.html) and
[vkInvalidateMappedMemoryRanges](https://docs.vulkan.org/refpages/latest/refpages/source/vkInvalidateMappedMemoryRanges.html).

## Validation and measurement on the device

The tests build the real allocation/rollback, preparation,
capture, start/join, publish, recovery and pruning methods with the real
Vulkan-Hpp types pinned in the project and UBSan. They exercise non-zero physical
offsets, two allocations, sparse data, waiting for tick 7 with current tick 10,
no copy/Flush/staging in eligible cases, stale on the same page,
a disjoint write in the same window, a current write outside the 64 KiB but inside
the 512 KiB, a current write inside the 64 KiB but outside the requested pages,
revalidation, non-coherent memory and mapping/invalidation
failures. The real AccessBuffer hook is exercised with
shader/transfer/memory writes, including memoised ranges on new ticks;
reads and staging do not request the host barrier. The tracker is checked
against a per-page reference over 20 thousand random operations, crossing
blocks, with out-of-order ticks, limits and overflow. Precise, DMA on,
override off and building outside Bionic are separate cases.

For A/B, `TLG_MAPPED_READBACK=0` turns off mapping, the extra tracking,
allocation registration and host barriers of this policy. There is no need to
invalidate the shader/pipeline cache. Boot reports host-visible, coherent,
atom and the active policy. `mapped readbacks` in the reports shows scheduled,
applied, snapshot capacity, current/unknown fallbacks, mapping and
capture rejections. Scheduled does not mean published or an FPS gain.

The new visibility barrier, tick upkeep and CPU snapshot have a
cost. The benefit depends on how often ranges come from earlier
submissions. Earlier logs do not measure that eligibility, and host tests
do not run Turnip or prove an FPS gain. The next run needs to
confirm mapped publishes and compare FPS/waits/recorder over the same stretch.

## Revision after the first mapped test (`f0705a7`)

Log `iss-android.log(2).txt` confirms HOST_VISIBLE/coherent, DMA off and
2128 mapped publishes. Comparing seven gameplay windows (~35 s),
without the three boot windows, weighted FPS went from 37.30 (log 32) to 38.84;
without the first transition window, from 37.80 to 40.38. These are separate runs,
not a controlled measurement. Wait calls dropped from 92.79/s to
50.24/s, but the recorder rose from 14.88 to 16.43 ms/frame. There is no
per-function profile that attributes this increase to the tracker. At the end, the
mapped publishes per report dropped to 47 and 1. The `mapped_stale` counter only measures
capture rejections, not invalidations detected before it.

This revision removes two costs proven by the code flow:

- A fixed 64-entry memo keeps the page ranges already registered
  on the same tick. Repeated writes to the same bindings avoid walking the
  tree, taking `deferred_mutex` and searching for overlapping readbacks again.
  The key includes the first/last pages and the tick; collisions just redo the
  full path. A new submission updates the tracker again. It is
  safe to skip the second invalidation because no mapped readback can
  be prepared for those pages on the current tick: it requires an earlier tick.
  This depends on the existing contract of registering every write on the
  scheduler's current tick, before submission. The host barrier is still
  requested even on a memo hit.
- After mapped preparation, the owner checks completion without blocking.
  If the tick has already finished, it captures/revalidates/publishes immediately and returns an
  already-applied object, without inserting it into the pending list. The guest avoids both
  the wait and the second publish request on the queue. This closes the window
  between those two requests in which a write could invalidate a read
  that was already ready. `mapped ready on owner` counts this case. If the GPU
  has not finished yet or capture fails, it keeps the previous asynchronous path and
  recovery. It does not force a Flush or a GPU wait on the owner.

The tests exercise the production methods with immediate publishing across
two sparse allocations, invalidation failure after readiness is detected,
per-page deduplication with distinct bytes, new/out-of-order ticks and
comparison with the page reference. The concurrent queue test checks
that the guest of an already-applied object makes only one request to the owner and zero
waits; a later GPU write keeps its GPU bit and is not unprotected
by the old completion. The incomplete-GPU cases still check
that the recorder progresses while the guest waits.

The revision does not make current-tick writes eligible and does not solve every
discard. Any further FPS gain needs a test on the device; host tests
do not show that gain or the absence of flicker.

## Investigating log `iss-android.log (1)(1).txt` (`eddd39a`)

The test confirms 1918 immediate publishes, but no additional FPS gain:
38.84 -> 37.79 over the first seven gameplay intervals; excluding the first two
transition windows, 40.73 -> 40.53. The recorder dropped from 16.43 to
15.70 ms/frame in the first slice. The new log has 685 stale fallback
occurrences in the reports and 2317 current/unknown **attempts**. The readback
report windows do not line up exactly with BionicPerf. They are not
685 distinct snapshots: several guests can share one readback.

### Difference found in the invalidation flow

`ReadMemory` shared the first wait/publish through `call_once`, but
if the snapshot was invalidated, each guest went straight to `flush_request`.
That callback uses `DownloadMemory`, which records another copy and calls
`Scheduler::Finish` on the owner. Even when the new write had already been submitted,
the path did not check again whether it could be read through the mapping.

Now a Bionic/Relaxed request can make **a single new attempt** through
`StartDeferredReadback`. The entry goes through `PruneDeferredReadbacks`, which
recovers the ranges removed from stale snapshots before collecting the
new bytes. Simultaneous requests can share that replacement snapshot,
mapped or staging, and the wait stays on the guest. This also avoids
waiting on an old tick already known to be useless: the stale/recovered flags are
checked before and after the wait. After a second invalidation, the previous
synchronous download remains to guarantee progress. Precise and other
platforms keep a single attempt. `TLG_READBACK_RETRY=0` turns the
new attempt off on Bionic.

This change does not reuse bytes from the invalidated copy and does not declare the
old snapshot applied. Each guest evaluates the replacement object it received;
its pages are only released by the validated publish, under the same locks.
A new GPU write after publishing is still protected by the
`MarkRegionAsCpuModifiedUnlessGpu` recheck.

### Unnecessary staging copy for current-tick writes

The two older mapped paths (64 KiB/requested pages) require a tick
**earlier** than the current one. That criterion stays the same, so that an old
read does not have to submit current work. Release 025 also has this
criterion at `0x11fe49c–0x11fe4a0`; the extension below is a new optimisation
for the sparse arenas, not a claim that another private branch was found.

If both older attempts fail, there is already a set of copies
collected for the 512 KiB fallback. When all its ranges have a known
tick <= current and complete mappable backing, that fallback can
use the physical spans directly. For the current tick, it does **one Flush** and
waits for the tick it signals, without allocating staging or recording the GPU copy.
That keeps the previous fallback's sharing/prefetch window.
The eligible old case still has no Flush; it was not switched to this route.
`TLG_MAPPED_READBACK_CURRENT=0` turns off the current-tick extension.

Submitting is mandatory: the scheduler callback resolves the sparse binds;
`FlushHostReadBarrier` records `ALL_COMMANDS/MEMORY_WRITE -> HOST/HOST_READ`
after closing the render pass/recording/host copies and before ending
the command buffer and signalling the semaphore. `CaptureMappedReadback` still
requires confirmed completion and tick revalidation. An unknown tick,
a mapping failure, DMA on, the policy off or a different mode keep the
conventional staging. New writes to the same page invalidate the read,
including when the mapping was prepared before the Flush.

### Validating both flows

The tests of the real methods check a mapped current tick with exactly
one Flush, zero staging/copies, the host barrier, zero publishing before
completion, coherent/non-coherent memory, immediate completion, a write on the
next tick and recovery. The override off and a map failure keep staging.

The queue test runs production `ReadMemory`/`FinishDeferredReadback` with
16 guests: after the first snapshot is invalidated, they all share a new
generation. The owner processes a probe command while the replacement tick
is still incomplete; only the new bytes are published, exactly once.
Also tested: retry exhaustion, an already stale/recovered snapshot without an
obsolete wait, a retry that finds no more dirty bytes, override off and the
previous modes/platforms.

The `mapped current submitted` line counts submissions without a staging copy.
`deferred retries` measures requests that retried and how many ended with an
applied snapshot; `stale (downloaded)` still counts only the final
synchronous fallback. These counters check that the paths are used, not an FPS gain.
The CPU and GPU still have to complete the necessary writes; the revision
removes avoidable copies and blocking, without promising to remove every wait.
