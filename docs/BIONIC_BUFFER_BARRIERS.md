# Buffer barriers and publishing to the CPU

## The concrete problem

`Runtime::FlushBarriers` gathers only the buffer tracker's accesses into
`MemoryBarrier2`; image states are separate dependencies.
Even so, the destination was `ALL_COMMANDS / MEMORY_READ | MEMORY_WRITE`.
In Turnip's access mapper this includes depth, render targets,
input attachments, descriptors and RTU, besides the buffer consumers.

Mapped readback also marked any arena write with a publish barrier
`ALL_COMMANDS / MEMORY_WRITE -> HOST / HOST_READ` per submission.
So a shader write was presented as if it could include depth,
colour, CP and sysmem writes. The cost was not only CPU work: these
categories feed the driver's emission of cache operations.

## Fix

* Bionic uses every implemented buffer consumer as the tracker's destination:
  indirect, index, vertex, uniform, shader read/write and transfer
  read/write. The stage stays ALL_COMMANDS. It is not limited to the next draw:
  the flush clears the whole tracker and must cover later uses too.
* Generic or unmodelled producers keep the previous conservative destination.
  Other systems keep the previous behaviour.
* Publishing to the CPU accumulates the stages and accesses of the writes actually
  notified, including all exact ranges of CopyBuffer batches.
  Submission consumes and resets that accumulator. The call without arguments stays
  conservative for an unknown producer.
* The tracker now recognises indirect command read. The draw/dispatch paths
  already notified it, but READ_MASK did not record it as a read; that could
  lose an execution dependency for a later writer.

Image states/layouts, completion waits, memory coherence,
noncoherent invalidation, partial snapshots and preservation of CPU writes
are not changed. Images use their own allocations; guest memory aliases are
synchronised through copies and transitions, not through a physical alias with the arena.

## Checking against the driver

The Gen8 V37 Patched binary pinned in driver.json has SHA256
`31b4f16fed6bc0c60d80715067845d1ae34761fcbc1fc37e41e80d1de29a8b4e` and
identifies as Mesa `26.3.0-devel git-aa35464ee5`. The release also contains downstream
patches; the reference below checks the upstream base algorithms,
without claiming it represents all of the binary's source.

The offline test builds `vk2tu_access`, its filters and `tu_flush_for_access`
from commit [aa35464ee50c1311eb6cebb9882d02738642b692](https://github.com/chaotic-cx/mesa-mirror/tree/aa35464ee50c1311eb6cebb9882d02738642b692/src/freedreno/vulkan),
with the original enums, Vulkan-Headers and the real implementation of our
barriers. The MIT excerpt is kept in the fixture, with attribution.

| Case, cache with no prior dirt | Before | After |
| --- | --- | --- |
| Shader/copy buffer, sysmem, global destination | Depth invalidation requested | No depth operation requested |
| Arena shader -> host | Clean UCHE, clean colour/depth in sysmem, wait for CP writes | Clean UCHE |
| Arena copy -> host, sysmem | Generic categories | Colour clean kept, since Turnip uses CCU for the copy |
| Shader + copy -> host, sysmem | Generic categories | Clean UCHE and colour kept |
| Real prior colour/depth dirt -> host | Required cleans | Required cleans kept |

On the emission path, a depth invalidation includes a prior clean;
avoiding it removes that sequence artificially caused by the buffer.
This does not remove the mandatory cleans at the end of the command buffer or those
that other image dependencies really require.

The tests cover sysmem/GMEM, sparse aliasing on/off, shaders,
copies and mixes. For 12,000 random cache states, they check that the
new barrier covers the operations each of the eight buffer consumers
needs: 96,000 comparisons. They also check deferred-queue snapshots,
exact preservation of the image barrier, tracker and epoch reset, accumulation
and reset between submissions and the conservative fallback. The write hook test runs
the real AccessBuffer/CopyBuffer and the readback test keeps all the previous
visibility and publishing scenarios. CI repeats with the pinned headers.

These results show unnecessary cache operations requested
by the previous code and their removal in the driver's algorithm. They do not measure FPS,
how often these barriers occur in the game, or guarantee the size of the gain
on the device. No host fixture gain is presented as FPS.

Local validation: full suite, 91 tests passed in 83.760 s, with UBSan
on the C++ fixtures. A complete Android build is validated by the Bionic workflow.
