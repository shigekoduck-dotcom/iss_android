# Shader warm-up: what we know and what exists

Working note (15/10/2026). The game translates the PS4 (GCN) shaders to Vulkan at run time; while a new shader or pipeline compiles in the background, the draw that depended on it is skipped. That is the ground, buildings and effects that vanish for a few frames, mostly with a cold shader cache.

## What the project does today

- **Disk cache** of pipelines and shaders, with a key that includes a hash of the recompiler sources, and a background warm-up at boot (almost 6000 pipelines in ~6 s).
- **BP07** (off): important draws compile immediately instead of being skipped.
- **Short wait** (`ASYNC_WAIT_MS`, off): a draw whose shader or pipeline is still compiling waits up to N ms (and at most `ASYNC_WAIT_FRAME_MS` per frame) before being skipped. The log shows an `Async wait (total)` line every 5 s.
- **Driver cache** saved every 60 s (`DRIVER_CACHE_SAVE_S`).

## What we found

- The God of War III port (same base) has the same mechanism and acknowledges the same problem in its README; it has no precompilation or warm-up tool.
- The game's shaders are stored uncompressed in the `.xpps` packages under `art/cache` (`KCAP` container, `OrbShdr` header). `tools/shader_index.py` indexes all of them (10,374 unique in game version 1.07), and the index hash is the same one the port uses. Everything stays on the player's machine; nothing from the game is copied.
- A **complete** pre-translation without the game running is not possible: each shader becomes several variants depending on the draw state, and that state only appears in game.
- The game opens `bNN.xpps` packages per region, and bursts of pipeline requests follow right after. The trace (`TLG_REGION_TRACE=1`) records this in `region_trace.tsv` to study what each region needs.

## Next steps (proposed)

1. Measure with the trace and the wait turned on in new areas.
2. Prioritise, in the warm-up, the pipelines seen in each region, in the player's local cache.
3. Only then, a per-region state manifest and translation without the game (large, risky work).
