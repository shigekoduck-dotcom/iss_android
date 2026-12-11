# Follow-up after logs 27 and 28

## Observed result

Same slice as before: exclude the first three boot/menu/transition windows
and use the next eight, about 40 seconds.
Averages weighted by window duration:

| Log | FPS | Recorder CPU per presented frame | GPU waits per presented frame |
| --- | --- | --- | --- |
| 26 | 37.655 | 16.372 ms | 14.040 ms |
| 27 | 36.286 | 16.660 ms | 14.570 ms |
| 28 | 37.428 | 17.235 ms | 13.667 ms |

CPU is the difference in the thread's CPU clocks; waits are sums of host
durations, may come from different threads and are not the GPU execution time of
a frame. They must not be added to compute frame time. Without a controlled route
and thermal conditions, these samples do not isolate a regression or
show a gain from the shader contraction policy.

Log 28 confirms contraction enabled, Relaxed, 1280x720 output and the same
12 patch writes. No `BionicSleep` line: it does not confirm use of the
sleep adjustment. Warm-up took 0.53 s, against 0.94 s in 27; the builders'
accumulated work dropped from 1.611 to 0.034 thread-s. That indicates a warmer
pipeline cache, without an equivalent sustained gain in gameplay.
Readback discards were 114 for 10,678 applications (1.056% of
applied+discarded); on their own they do not explain the performance level.

`WorkSinceSubmit` was also checked: the counter is reset on submission;
no missing reset was found there that would justify a fix.

## UBO hypothesis ruled out

The pinned public reference `zenithblue-oss/shadps4-arm64`,
`be6bc2e9c60799e071dd2fafa6216e8d80ec619c`, contains uniform buffer
infrastructure. However, `BufferResource::IsStorage` in `src/shader_recompiler/resource.h`
returns `true` unconditionally; the use of `profile.max_ubo_size` is commented out.
So the existence of these fields does not show an active optimisation
missing from the port. No blanket conversion to UBO was made.

## New descriptor submission optimisation

The previous `Pipeline::BindResources` path copied the whole array of
`vk::WriteDescriptorSet`, then each array of buffer/image/texel infos, and
fixed up the pointers. The recorder handed these structures to the driver
on every draw/dispatch. Push constants were another closure.

On the new Bionic path, each pipeline with push descriptors builds a
`VkDescriptorUpdateTemplate` once, using its real layout, bind point and set 0.
On each call only the descriptor payloads are packed: buffer infos,
image infos and texel views, including arrays and bindings with gaps. The copy
into the chunk uses 64-bit words to keep alignment. A single closure
sends the same push constants and descriptors with
`vkCmdPushDescriptorSetWithTemplateKHR`, in the same order as before.

This reduces the bytes copied into the recorder, removes the copy and pointer
fix-up of the WriteDescriptorSets and lets the driver reuse the update
format. It is a new optimisation in the port; it was not identified as an active
feature of release 025. It does not change shaders, images, barriers, readback mode,
waits, affinity or the driver. There is no measurement of an FPS gain from this change.

### Fallback and lifetime

- `TLG_DESCRIPTOR_TEMPLATES=0` keeps the previous path for A/B.
- Outside Bionic the policy stays disabled.
- Without entry points, push descriptors or bindings, no template is created.
- An unsupported type, payload limit or creation failure keeps the previous
  emission; they do not drop the draw or stop the game.
- The pack validates binding, type, array size, array element, `pNext` and
  pointers. A mismatch uses the original writes, without emitting a partial payload.
- The template belongs to the pipeline and is destroyed before its layout. The
  closures hold snapshots of the payloads; they do not depend on the producer's
  temporary structures. Switching to direct recording during `RecordData` also keeps
  the data alive until the driver consumes it immediately.
- Creation happens after the pipeline layout, including warm-up. It does not change
  SPIR-V or cache formats; it does not require clearing saves or caches.

`GPU: descriptor templates policy=on available=1` reports capability; it does not
prove use. `BionicDescriptors: template_calls=... legacy_calls=... payload_bytes=...`
reports the actual coverage per window. Check these numbers before
attributing any FPS difference to the new path.

The build script now injects `TLG_BUILD_COMMIT` into the probe, replacing
`Build: unknown` with a verifiable SHA in the next logs.

## Validation

The packing test builds the production helper with UBSan and checks
mixed payloads, arrays, null handles, whole size, sources changed after the
snapshot, boundaries, overflow and rejection of incompatible formats.

The integration test builds the real `BuildDescriptorTemplate` and
`BindResources` methods against the same Vulkan-Headers v1.4.363 as CI
(commit `6802bb4733b63ed5efd3adb308a6c885ef180ea1`), with a simulated driver and scheduler.
It checks direct/deferred submission, graphics/compute, arrays, size/alignment,
push constant ordering, snapshot after producer reuse, switching to direct
mode, disabled/unavailable templates, creation errors, unsupported
descriptors, a different format, zero bindings and the fallback to descriptor sets.
It does not run commands on the Adreno GPU. The workflow repeats this test after installing
the pinned headers, before the full native build.

API references:

- https://docs.vulkan.org/refpages/latest/refpages/source/vkCmdPushDescriptorSetWithTemplate.html
- https://docs.vulkan.org/refpages/latest/refpages/source/VkDescriptorUpdateTemplateCreateInfo.html
- https://docs.vulkan.org/refpages/latest/refpages/source/VkDescriptorUpdateTemplateEntry.html

Final validation: 73 host tests passed in 55.264 s, with no skips, including
the integration with the pinned headers. `git diff --check` and `bash -n` of the native
build also passed. Building the APK and testing on the device are separate
from this host validation.
