# Two Vulkan recorders, with ordered host publishing

## Result of the previous test

Log 14 confirms `5336947849d6d35f170a7ecc63194589b6e55ec8`, CUSA00004
01.00, Relaxed, 1280x720, DMA off and Turnip Gen8 V37 Patched.
The BionicPerf 5–9 slice used in the earlier comparisons contains 1,079
frames in 25.04 s: **43.0911 FPS**, with no gain shown against logs
12/13 (42.8514 / 43.6603 FPS). Recorder CPU was 17.0171 ms/frame;
that clock includes busy-waiting and is neither GPU duration nor isolated useful work.
There were 1,159 Vulkan wait calls in that slice, with host durations that
must not be read as GPU time per frame. The 18 compilations
added up to 4.79 ms in that interval and do not explain the FPS level.

Over the whole session, the native overwrite applied 90 of 11,209 candidates
(0.8029%); there were 9,656 coverage rejections and none for backing. Point
`0x5421fb` had 7,435 slow faults. The HLE merge still had no applications.
The coverage limit stays: freeing the page after only 16 bytes of
write cannot discard other bytes modified by the GPU.

## Structural difference adapted

[Bloodborne Android 9271e86](https://github.com/ducvd89/Bloodborne-Android/tree/9271e86a14e4e8c1d63ce1e11eee854ede55cee6)
spreads segments across recorders with their own pools. The previous Second Son
ran every chunk against a single `current_cmdbuf`.

This adaptation allows two recorders on Bionic with at least eight CPUs
available. Each recorder uses its own command pool. A batch contains
**at most two primary command buffers**, submitted together in the original
order and protected by the same tick, fence and earlier semaphores.

The split happens only before the bindings of a draw that already needs to
start another render pass. It does not suspend a pass in the middle and does not create extra
clears/loads: ending the previous pass was already required. Descriptors,
push constants, vertices, indices and dynamic state of the next draw stay
whole in the new segment; the dynamic state and vertex format
caches are invalidated at the split. Splitting inside `BeginRendering` would be
too late, since part of those bindings would already have been emitted in the previous
segment. There is also no split right before the existing submission
for the draw limit, which would only add a second empty buffer.

The split target uses half the bytes of the previous batch, bounded to 64 KiB–2 MiB;
the first target is 256 KiB. It does not increase the number of vkQueueSubmit calls or the
eight-submission window. The two-buffer limit matters on Adreno: Turnip
emits cleans at the end of command buffers, so dozens of small
segments could trade CPU savings for extra GPU work.

It is not a full copy of BB's scheduler: it does not introduce pass suspend/resume,
hoisting, asynchronous submit or twins. Capture/frame recorder keep
one segment; builds with Tracy GPU and other platforms keep the previous
recorder. `TLG_PARALLEL_RECORDING=0` turns the adaptation off for diagnostics.

## Ordering, copies and readback

The Vulkan closures of the two buffers can run at the same time,
since they share no command buffer or command pool state. A host copy
or signal publish from segment 1 can only run after the
final marker of segment 0. These effects keep the previous order, including
the completion sequence used by WaitHostCopies. A signal is not released
just because the later recorder finished first.

In the first implementation, WaitPrefix blocked recorder 1 when it hit
such a copy/signal. Now AfterPrefix queues the pending effect and lets it
keep recording the following Vulkan commands. Segment 0's marker
drains the pending effects in order; if recorder 1 finds new effects
during that drain, it appends them to the same queue. A single executor owns
the ordered queue, even after the prefix has finished. Sync also waits for the
queue and its executor, besides the two recorders. It adds no threads or
submissions. The only producer of effects for this queue is recorder 1; recorder 0's
effects stay inline, before its marker. Copies capture
Item by value and signals capture EOP by value, without depending on data from
a RecordChunk that could be recycled during the deferred execution.

The ownership hook runs before capturing the segment of a copy
or signal: it can drain draws and change the segment. Capturing the old number
before the hook could lose the prefix wait.

`SyncRecording` waits for both recorders. Raw access uses the last buffer
only after that wait; if it is the first use of the second segment,
it is begun by the producer while the worker is idle. Pools can only
be used by that producer or by the respective worker, never at the same time.
A new batch starts only after both recorders finish.

Submission still waits for host copies and publishes the
device-to-host barrier in the **last** command buffer before ending and submitting
both. The dependency covers earlier commands on the same queue, including those in the
first buffer. Readbacks, snapshots, CPU bytes, ticks and the native overwrite
checks stay active.

## Validation and observation

The fixture builds the real Record/RecordData methods, chunk transfer,
splitting, synchronisation, copies, signals, raw access, the host barrier and buffer
closing. It uses two real threads: it blocks the first recorder and requires
the second to advance even AFTER finding copies and signals whose prefix
is blocked; those effects stay pending until it completes.
Another scenario blocks the copy itself while the first recorder drains
the queue: new effects stay ordered, Vulkan commands advance and Sync
does not return before the copy finishes. It checks snapshots of data mutated
after recording, 100 recycles of the same handles, copy order, owner
changes, state cache, short batches and raw start of the second segment.
The submission test exercises one/two command buffers and keeps the
semaphore window, callbacks and simulated GPU completion. The earlier readback tests
still run. The concurrent fixture also passed
in a local run with ThreadSanitizer.

`BionicParallelRecording: batches=... split=... command_buffers=...` shows
how many batches actually used two buffers. `recorder_cpu_ms` now adds up
the CPU clocks of both recorders; it must not be read as serial duration
or GPU time. The counters do not show an FPS gain.
`deferred_host` counts copies/signals diverted to the queue, aggregated only
after Sync, without adding a statistics atomic per copy.

## Logs 15/16: no gain shown, blocking reproduced

Both confirm bd5b101, Relaxed, 720p and two active recorders. In the same
BionicPerf 5–9 slice (zero-based indices):

| Measure | Log 14 | Log 15 | Log 16 |
| --- | ---: | ---: | ---: |
| Frames / seconds | 1079 / 25.04 | 1088 / 25.04 | 1060 / 25.08 |
| FPS | 43.0911 | 43.4505 | 42.2648 |
| Host wait in SyncRecording, ms/frame | 2.3793 | 3.4323 | 3.6176 |
| Command CPU, ms/frame | 18.8274 | 18.2040 | 19.0020 |
| Recorders' CPU summed, ms/frame | 17.0171 | 15.6379 | 16.5136 |
| vkQueueSubmit host, ms/frame | 0.1476 | 0.1718 | 0.1731 |

In logs 15/16, 2343 of 5348 / 2271 of 5253 batches split: 43.81% /
43.23%, adding roughly 2.15 / 2.14 command buffers per frame.
It is not a failure to activate the second recorder. Sync duration went up,
but the logs do not measure in isolation how much of that comes from WaitPrefix,
from imbalance between segments, from driver execution or from scheduling.
Host durations can overlap and are not additive parts of GPU time.
The sessions are not controlled replays: no causality is attributed to the small
FPS variation, and the initial parallelism is not considered a validated gain.

In the concurrent fixture, bd5b101's old queue, with an adapter that calls
WaitPrefix, fails the requirement to advance the command AFTER the pending copy;
the fixed queue passes, keeping copies and signals blocked. This proves
removal of that concrete blocking, not an FPS gain on the device. Bloodborne's
ordered queue allows that progress; this limited adaptation keeps
the conservative prefix marker and does not import its asynchronous submit.

This is a structural recording change, with concurrency and ordering
validation. The size of the gain and the cost of the extra command buffers still
need to be measured on the device; there is no promise of beating Bachata.
