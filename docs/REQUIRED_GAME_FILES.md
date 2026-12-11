# Required game files

Everything comes from **your own** PS4 (GoldHEN + Itemzflow). None of it is in the download. Use **inFAMOUS Second Son CUSA00223 (US), base game 1.00 with update 1.07**, merged into one folder, with the base game and the update on top. About 33 GB (27 GB base game + 6.4 GB update).

| File | From | Purpose |
|---|---|---|
| `eboot.bin` | update 1.07 | the game code (must be the 1.07 one) |
| `sce_module/libc.prx`, `sce_module/libSceFios2.prx` | update 1.07 | the game's own libraries (the 1.00 `libc.prx` does not work) |
| `sce_sys/` (`param.sfo`, `playgo-chunk.dat`, `icon0.png`, `pic1.png`) | base game (+ the update's `param.sfo`) | metadata, install info and the launcher art |
| `art/` (`cache/`, `movies/`, `ui/`) | base + update | game content (the update replaces part of `art/cache` and `art/movies`) |
| `playgo.pgm`, `sce_discmap.plt`, `sce_discmap_patch.plt` | base + update | file map and install info |

**Game versions:** tested with **CUSA00223 (1.00 + update 1.07)**; the launcher only accepts the folder with the 1.07 update. There is a report that CUSA00004 also boots (not tested in depth yet). Languages: the launcher only offers the languages your dump's `sce_sys/playgo-chunk.dat` lists, out of the PS4's 30 (a European dump has, for example, Italian, Polish, German and Spain Spanish); without that file (FTP does not show it) it offers the 6 of CUSA00223 (English, Brazilian Portuguese, Latin American Spanish, Canadian French, Turkish and Russian), and each only works if your dump's files have that language.

**PC requirements:** 64-bit Windows 10 (1903+)/11 or x86-64 Linux (glibc 2.39+), a graphics card with Vulkan 1.3 (6 GB of VRAM recommended) and ~33 GB free for the game. The `sce_sys/pic1.png` from your dump is used as the launcher's background (read from your folder, never distributed).

**From the console firmware:** nothing. This game uses no PS4 system module (`libSceNgs2`, `libSceSecure` and `libSceJobManager` are not imported). The package's `system_lib/` folder stays empty.

**How to build the folder:**
1. In Itemzflow, dump the game (`CUSA00223`) to an exFAT USB drive. For the update (`CUSA00223-patch`), use either an Itemzflow dump or GoldHEN's FTP with the game running (`/mnt/sandbox/pfsmnt/CUSA00223-patch0`).
2. On the PC, copy the base game folder, then copy the update's contents **over it**, replacing files. Or use `scripts/make_game_view.py <base> <update> <out> [1.07 param.sfo]`, which builds the folder with links and uses no extra space.
3. The update's `sce_sys` does not carry the 1.07 `param.sfo`. On the PS4 it is at `/system_data/priv/appmeta/CUSA00223/param.sfo` (get it through GoldHEN's FTP and copy it into the merged folder's `sce_sys/`). With `make_game_view.py`, pass that file as the 4th argument or put it in a `patch-meta/` folder inside the base game (e.g. `dump/patch-meta/param.sfo`): the view uses the newest `param.sfo`. Without it the game starts, but the launcher warns and mods made for 1.07 are not listed.
4. Check the sizes. No file of this game is over 4 GB, so GoldHEN's FTP works too.
