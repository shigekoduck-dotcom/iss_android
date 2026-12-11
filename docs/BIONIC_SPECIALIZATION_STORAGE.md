# Results of logs 12/13 and specialization storage

## Result on the device

The full logs 12 (477 lines) and 13 (484 lines) run `4c452c4`,
1280x720, Relaxed, DMA off, Adreno 830 and Turnip Gen8 V37 Patched.
Descriptor reuse was on. Summed over all windows, there were
13,562,368 misses, zero hits and zero bypasses per raw command buffer.
The previous change did not save a single call in these tests.

Same relative slice of the BionicPerf reports, indices 5–9:

| Log | Build | Weighted FPS | Recorder CPU/frame | Command CPU/frame |
| --- | --- | ---: | ---: | ---: |
| 10 | 4667972 | 41.9265 | 17.5044 ms | 20.6594 ms |
| 11 | 4667972 | 43.5008 | 16.9639 ms | 18.8275 ms |
| 12 | 4c452c4 | 42.8514 | 16.4790 ms | 18.5656 ms |
| 13 | 4c452c4 | 43.6603 | 16.5548 ms | 18.1379 ms |

Route and temperature are not a controlled repetition. The results do not
show a causal FPS gain. The CPU times are thread clocks;
host waits on different threads overlap and do not measure GPU duration.

The full descriptor cache from `4c452c4` was removed, including snapshots,
comparisons, keys, counters and auxiliary invalidations. The earlier compact
templates, per-call push constants, vertex input reuse, readbacks and saves
were kept. The tests specific to the removed mechanism were reverted.

## Flatbuf: finding and limits

`Rasterizer::BindBuffers` copies `stage.FlatUserData()` with `StreamBuffer::Copy`
whenever it finds the special Flatbuf buffer. Even identical data gets another
offset, except on wrap; different offsets are different descriptors. The flatbuf
also holds the registers and tables that `Info::RefreshFlatBuf` updates.
This is a real obstacle to full reuse; the logs do not separate payload changes
from template lifetime changes and do not prove the cause of each miss.

No per-address cache was implemented and the offset was not ignored. A content
cache would need to prove enough repetition and invalidate on wrap, submission
or region reuse; without that it would add another comparison with no demonstrated
benefit. The upload still contains all the previous bytes.

## Work removed from shader selection

The fetch shader cache already revalidated the code bytes, but returned
`FetchShaderData` by value. Its attribute vector was copied into a temporary
`StageSpecialization` on every lookup. On the hot path of
`PipelineCache::GetProgram`, this object was built and destroyed for every
stage of every draw, whether or not there was a new compilation.

Now Bionic selection keeps a separate scratch per stage. `Refresh`
recomputes all the previous fields, but keeps the containers' capacity.
The parser gained an overload that assigns the result into the existing optional;
a hit can reuse the vector's capacity instead of allocating another.
The by-value API is still available to the other consumers.

The scratch belongs to `PipelineSelection` and is not shared with the recorder
or compilers. A miss can move it into a compilation/permutation; the next
lookup rebuilds its moved-from state normally. The preparation paths
with fault recovery keep using their previous temporary object.
Other platforms keep building local specializations in GetProgram.

No specialization result is assumed valid just by address or from the
previous draw: Info, RuntimeInfo, bindings, bitset, attributes,
buffers, images, FMASKs, samplers and tessellation constants are updated. Bytecode
validation and compiler snapshots stay active.

In addition, `RefreshGraphicsStages` moves the local optional into the selection,
removing a second copy of its vector. The return copy of GetProgram
still exists; it is not claimed that the whole pipeline became allocation-free.

## Validation and criteria for another APK

The test builds the real bodies of Refresh, the parser and the constructor with UBSan.
A frozen reference of the 4667972 constructor compares 10,000 varying
inputs: stages, sizes, resource validity, formats, divisors,
bindings, tessellation, bytecode changes and recovery of a moved-from object.
It also exercises a separate thread, a compiler snapshot, a disabled parser,
code shrinking/growing and the fetch shader disappearing/returning.

Across 100,000 warm parser hits with eight attributes, the previous API allocates
100,000 vectors; the overload with retained storage allocates zero after
warm-up. Restoring a temporary vector on each hit makes this test fail.
The decoder and resources are simulated: the test validates preservation of the
results and the parser's allocations, not the real cost of the game's shaders or FPS.
The metadata small_vectors are modelled by vectors in the Boost-free test;
the reported counts only measure the real std::vector of the fetch shader.

This fix removes identifiable CPU work and removes the experiment
that had zero useful coverage. It does not yet prove that the FPS gap to
Bachata is solved. No new APK is built just on this host evidence:
it is ready for a revision that justifies a new test on the device.
