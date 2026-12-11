# port/ — loader, runtime and video core

This directory holds the code that runs the game's original `eboot.bin` (it started from the The Last Guardian PC port, PS4 CUSA03627 v1.03):

- `scripts/`: preparing and linking the eboot with the game and console modules (`prepare.py`, `link_modules.py`);
- `src/`: loader (`probe.c`) and the runtime that reimplements the PS4 libraries (`runtime_*.c`, `runtime_tlg.c`);
- `gpu/`: GPU translation to Vulkan (the shadPS4 core, plus the overlay/menu in `gpu/shim/`);
- `launcher/`: graphical launcher (`tlg_launcher.py`) and run core (`tlg_run.py`).

Documentation, status and usage instructions are in the [main README](../README.md).
The code's origin (gow3_pc → bloodborne_pc, shadPS4) and the licence (GPL-2.0-or-later) are in
[UPSTREAM.md](UPSTREAM.md) and [LICENSE](LICENSE).
