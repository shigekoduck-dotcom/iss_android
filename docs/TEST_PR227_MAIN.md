# Local test: main + PR #227

- Base main: `48022f0` (includes RX580 #232/#278 and support #284).
- PR #227: `cba0486c40f3d24040b44af33e60baecbbe9c3a4`.
- Branch: `feat/test-pr227-main`, worktree `~/decomp/infamous_pc-pr227`.
- Local integration for testing; it does not change main or publish a release.

Conflicts were resolved keeping main's performance diagnostics and the PR's changes. In batch GC, each image is freed exactly once and keeps its discard reason in the diagnostic events. The SPIR-V cache is loaded on every path as in the PR, keeping the translation/read events. Local readback stays opt-in. The manual release triggers and conditions of main were checked.

## Plan

1. Open this branch's launcher and start manually with the player's current options; the new experimental options stay at the PR's defaults.
2. Compare the same save/scene with main: FPS, stutter, smoke, particles, lights, water and fire. The translator change renews the cache key; wait for the initial compilation before comparing performance.
3. Check automatic language and the options detected in the dump, saves, mods and normal shutdown.
4. Test VSync and resizing; do not install an update through the launcher during this branch test.

Build, local tests and gameplay results are recorded in `~/decomp/iss_pr227_review/` and in the workspace status docs. The user does the visual validation; no gameplay result is assumed.

## Local validation on 19/10/2026

A full Linux build with `ISS_LTO=OFF ISS_PGO=off` passed, as did the C suite of `build.sh --test-only`, the `recompiler-fixes-test` executables (defaults and LDS/WQM off), `barrier-merge-test`, `readback-queue-test` and `async-pipeline-cache-test` on the RTX 2060. Qt source `--selftest` passed. Python: 601 tests, 84 skipped and two old import errors in the GoW3 tests (`tlg_launcher_win`, `tlg_assets` missing), with no other failures. The old files were not removed.

The textual merge left two references to the removed `lazy_programs` field in the diagnostics. They were fixed keeping the request events and real cache loads. The binaries were built and tested with that fix before the final commit; the build identifier may show the integration commit with `+dirty`.

### Limits of the ballot hypothesis

Checked in this branch's backend: `EmitLoadSharedU64` already computes the index with `offset >> 3`. The new explicit mask `offset & ~7u` does not change that index. The PR's new test checks the shape of the IR, not a difference in the emitted SPIR-V. Keeping the change on the branch allows testing the requested set, but this part alone does not prove a flicker fix. Other changes in the PR may alter the image/performance; validation is up to the user playing.
