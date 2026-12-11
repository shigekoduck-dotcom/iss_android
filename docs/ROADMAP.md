# inFAMOUS Second Son PC: roadmap

Port of inFAMOUS Second Son (Sucker Punch, PS4, CUSA00223, base 1.00 + update 1.07, SDK 4.00).
Updated 15/10/2026. The player-facing status is in the [README](../README.md#english).

**Playable, in development:** boot, title, intro and gameplay (tested up to "Go to Longhouse"), own
audio (no firmware file), saves, correct HUD, real or simulated motion sensor, simulated touchpad and
GPU particles with precise readbacks (default). 20–30 FPS typical on an RTX 2060, unstable.

Done since the last roadmap: the Qt launcher as the default (Tk as a fallback), configurable saves and data,
12 experimental fixes (BP01–BP12), the occlusion counter fix (headlights and light glare; confirmed on Windows and
Linux), mouse camera and touchpad mode, controller guides, the Support and Updates screens, and the F16C emulation.

Open, by priority: (1) performance — the game thread waits on GPU readbacks (2026-10-17: image-neutral fast paths on by default; `ISS_READBACK_LOCAL_JOIN`, `ISS_WRITE_MERGE_MIN`, `ISS_PHYS_CORES` to A/B); (2) shader-compile stutter — `ISS_GFX_DEFERRED_BIND=1` builds missed pipelines on a compiler
thread instead of the GPU command thread (to A/B); (3) real occlusion through Vulkan (done: mode 4, the default);
(4) flickering fog/water/fire and a fine dark grid (a candidate fix, to be confirmed in game: on GPUs with a default
subgroup size of 32 that support 64, compute shaders ran 64 lanes with the 32-lane wave64 lowering and are now lowered
for 64; the shader cache is rebuilt once after updating, and the log shows `GPU: host subgroup size`); (5) the missing blue drone-drain glow; (6) the RX 580/Polaris crash
on Windows; (7) GPUs with 4 GB of VRAM; (8) Quadro/Maxwell; (9) BC 1D textures; (10) an automatic updater (done in the Qt
launcher for packaged builds: download, SHA-256 check against the release's SHA256SUMS, install into a new
sibling folder; to be tried on a real release); (11) validating the mouse; (12) validating Windows on more PCs; (13) the 1.07 `param.sfo` in the
game view (make_game_view.py now links the newest one and the launcher warns about a 1.00 one; to be checked
with a real dump); (14) game languages from the game data (any of the PS4's 30 that the PlayGo chunks of `playgo-chunk.dat`
list, the 6 of CUSA00223 when it cannot tell; to be checked with a real dump; Turkish not applying, #204, is not
explained yet); (15) the `ISS_`/`TLG_`/`PSCORE_` prefix.
