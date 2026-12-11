# Reusing the vertex input description on Bionic

## Evidence and limits

Log 30 ran `319901203c22e60a545e92ec298504007bbec0dc`.
In the first eight gameplay intervals (~40 s), it measured 37.04 FPS,
16.45 ms of recorder CPU per frame and 18.83 ms of command-thread CPU
per frame. Log 28 measured 37.43 FPS; the descriptor change has not yet
shown a consistent FPS gain. The logs have no individual timing for
`vkCmdSetVertexInputEXT`: the relevance of this new path is a
hypothesis, not a bottleneck measured per function.

The previous `EmitVertexBuffers` copied the binding/attribute descriptions
into chunks and recorded `vkCmdSetVertexInputEXT` on **every draw**, even
when the descriptions were identical. The reference Bloodborne
`ducvd89/Bloodborne-Android@9271e86a14e4e8c1d63ce1e11eee854ede55cee6`
also resends these descriptions on every draw in its `EmitVertexBuffers`.
This change is a local optimisation, not a proven difference that
explains Bloodborne's or Bachata's advantage.

## Change

`Scheduler::RecordVertexInput` keeps the command buffer's last format
on the producer, with the same ownership discipline as `dynamic_state`.
With identical descriptions, it skips the copy into the chunk, the closure and the
driver call. The comparison covers every field of the structures,
including binding, location, format, offset, stride, input rate and divisor;
it uses no hash and does not compare padding. The stored description is its own
copy; closures keep their independent snapshots.

Buffer addresses, offsets and contents are still resolved
and bound on every draw. This change adds no cache of guest resources, shaders,
textures, descriptors or vertex data.

Default: enabled only on Android Bionic. For A/B:
`TLG_VERTEX_INPUT_CACHE=0`. The log reports the policy and
`BionicVertexInput: issued=... skipped=...`. These numbers measure removed
commands; they do not replace measuring FPS on the device.

## Invalidation

- Every command buffer begin invalidates the state, even if the handle is
  recycled by the pool.
- Every exposure through `Scheduler::CommandBuffer()` invalidates, even if the
  recorder is already in direct mode: raw callers may switch pipelines.
- The depth/stencil resample in `vk_scene_resolution.cpp` invalidates before
  queuing its graphics pipeline with static vertex input.
- Graphics blits use `CommandBuffer()`; the presenter's post-process uses
  its separate command buffer. The rasterizer's other graphics binds,
  including square passes, use the `GraphicsPipeline` global dynamic
  vertex input policy.
- Structures with a non-null `pNext` are not reused.

A pipeline that declares `VK_DYNAMIC_STATE_VERTEX_INPUT_EXT` does not disturb
this description when bound. A pipeline with static state can
invalidate it. Reference: [Vulkan, Pipelines / Dynamic State](https://docs.vulkan.org/spec/latest/chapters/pipelines.html).
New graphics helpers with static state must invalidate before
recording their commands, or get the command buffer through the already-guarded raw API.

## Validation

The test builds the real `RecordVertexInput`, `CommandBuffer`,
`InvalidateVertexInput`, `AllocateWorkerCommandBuffers` and
`Rasterizer::EmitVertexBuffers` methods against Vulkan-Headers pinned at
`v1.4.363` (`6802bb4733b63ed5efd3adb308a6c885ef180ea1`), with UBSan and a
controlled driver. It exercises direct/deferred recording, switching to direct
mode, changing each field, producer mutation before execution,
different buffers/offsets with the same format, empty formats, chains,
helper invalidation, repeated raw access and recycling of the same handle.
It also exercises the cache turned off and building outside Bionic.

FPS gains and visual preservation require a test on the Redmagic; host
validation does not run Turnip or measure the GPU. DMA, Relaxed, linear images,
readback synchronisation and affinity were not changed.
