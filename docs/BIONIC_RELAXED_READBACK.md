# Relaxed readback without waiting on the command thread

## Evidence from log 22

The test of `281421d` confirmed direct draw execution, zero preparation
workers/scanner and a 2+1 shader budget. Over the last six five-second
windows, the average FPS was 28.55, against 27.64 in log 21. These are
separate runs, with no guarantee of an identical route and thermal conditions.

The diagnostics identify `BufferCache::DownloadMemory` as the source of the
waits in gameplay: 154–388 calls per window, consuming roughly
1.05–1.30 seconds per window in the last six samples. This method records the
copy and calls `Scheduler::Finish`, blocking the command thread while
the GPU runs it. The eight-submission limit does not show up as the source of these
waits. Raising it does not fix the observed serialisation.

Relaxed still preserves GPU data on a CPU write fault:
`MemoryTracker::InvalidateRegion` calls the readback if the page has data
modified by the GPU. The write must preserve the bytes it does not overwrite.
Turning this download off would lose those bytes.

The existing `TLG_DEFERRED_READBACK` mechanism, introduced in `63a2197`, already
moved the wait to the guest thread in Precise. Although the variable was
enabled in the launcher, the mode check turned it off completely in Relaxed.

## Change

Enable deferred readbacks in Relaxed only on native Bionic,
honouring `TLG_DEFERRED_READBACK=0` and the existing comparison toggle.
Precise and the defaults of the other systems keep their policies.

1. The command thread records and submits the copy of the modified ranges.
2. The guest thread waits for that copy's tick. The command thread can
   keep processing other commands during the wait.
3. In Relaxed, publishing the copy is sent back to the command thread.
   It revalidates the copy in order with the cache's other uses. It does not publish the
   snapshot directly from the guest thread. Requesters of the same copy
   share the wait and the publish through `std::call_once`, without holding cache
   locks during the wait.
4. After publishing, each guest thread makes its write transition under the region
   lock, through the existing `MarkRegionAsCpuModifiedUnlessGpu` method. If the GPU
   has modified the page again, that method keeps the protection: the guest
   instruction faults again and recovers the new data before writing. It is the same
   check used by the Precise path.
5. If a new write made the copy stale, the existing path recovers
   the ranges and uses the synchronous download. The old snapshot is not published.

The change keeps the checks per actually copied page, the region
locks, staging invalidation and the lifetime of deferred staging.
Faults on the command thread itself stay synchronous. The
`TLG_HOT_PAGES=1` mode keeps the synchronous path in Relaxed: it can leave pages
writable without protection faults, a condition incompatible with this later
publishing. Eager readback and write merge stay restricted to Precise.

## Validation

The `test_bionic_relaxed_deferred.py` test builds the real methods
`ReadMemory`, `FinishDeferredReadback` and `DeferredReadbackEnabled`, using a
queue with its own thread and a controlled GPU completion. It checks that the
queue keeps progressing before GPU completion, publishing by the owner,
byte preservation, two threads sharing the copy, a stale snapshot
before and after GPU completion, inline faults, a window without data, the variable
turned off, Disabled readbacks, hot pages, and that the Precise path and
the other systems' restriction are kept.

## Fewer repeated completions, after log 23

Log 23 recorded 3,960 copies and 7,229 requests that shared copies.
Before this adjustment each requester did its own `Semaphore::Wait` and
sent a publish callback, even if other requesters were
waiting for exactly the same snapshot. The GPU copied once, but the host
repeated the completion work per requester.

Now one requester waits on the driver and asks the owner to publish; the
others wait for that shared completion. The test with 16 requesters
checks for one driver wait and one publish, keeping one initial
request per requester. The test builds the real methods and fails with the
previous code. Another test builds the real CPU transition method and
checks that a newer GPU write, under the region lock, prevents
the guest thread from making the page writable.

The `relaxed shared completions` counter reports the wait/publish leaders.
The accumulated wait time in `BionicPerf` may drop simply because
it now measures one driver wait per snapshot; followers wait on the host.
This does not represent an equivalent reduction in GPU work. Judge the gain
by the FPS in the same stretch, the CPU times and the readback results.
It does not change window size, submission frequency, resolution, affinity,
driver, draw preparation, write merge or eager readback.

These tests validate software behaviour with mocks. The FPS gain,
the fallback frequency and the graphics result on Adreno need to be
checked on the device. The launcher enables the readback counters together
with `ISS_COMPARE_STATS`, keeping `TLG_READBACK_STATS=0` as an override. The
counters distinguish applied copies from staleness fallbacks, so as
not to credit a gain to a variable that stays inactive.
