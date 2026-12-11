# Qt Quick launcher (the packages' default)

> This describes the PC launcher from HayatoG/iss_pc. The Android app has its own interface; see [ANDROID_BIONIC_PLAYER.md](ANDROID_BIONIC_PLAYER.md).

The launcher uses Qt Quick (PySide6) and is the **default** in the packages (see [QT_PACKAGING.md](QT_PACKAGING.md)); the Tk launcher (`infamous_launcher.py`) stays in the package as **inFAMOUS Second Son (classic)**, as a fallback. The navigation rail on the left has eight screens: **Play** (with the Play button, the game language and the occlusion selector), **Graphics**, **Controls**, **Fixes** (BP01-BP12 and A/B switches), **Saves & data**, **Controller guides**, **Support** and **Updates**. The interface comes in pt-BR and en-US (system language by default).

It **reimplements nothing**: it uses `infamous_run.py` (`prepare`, `launch`, `build_env`, `save_experimental`), `backports_table.py`, `shader_cache.py` and `tlg_vulkan.py`. The same `settings.json` and the same `tlg.ini` apply to both launchers.

## How to run

```bash
python3 -m venv .venv-qt
.venv-qt/bin/pip install -r port/launcher/qt/requirements.txt   # PySide6-Essentials >= 6.7
./infamous_launcher_qt.sh        # or: python3 port/launcher/infamous_launcher_qt.py
```

On Windows: `py -m venv .venv-qt`, `.venv-qt\Scripts\pip install -r port\launcher\qt\requirements.txt` and `.venv-qt\Scripts\python port\launcher\infamous_launcher_qt.py`. The `--play`, `--script` and `--clear-shader-cache` arguments work as in the Tk launcher.

Without PySide6 the entry point prints how to install it and exits. The fonts (Big Shoulders Stencil Display and Barlow, OFL licence, `OFL-*.txt` files) are in `port/launcher/qt/fonts/` and are loaded at run time; without them, the system font is used.

## Game language (Play)

The "Game language" selector sits in the corner of the hero area, under **Choose the game folder**. The first option is **Automatic (system language)**, the new default (`settings['game_language'] = 'auto'`); then come the languages from `infamous_run.GAME_LANGUAGES` (the PS4's 30 languages, each with its id) that the dump has, according to the PlayGo chunks in `sce_sys/playgo-chunk.dat` (`game_language_choices`); without that file (FTP dumps) the 6 of CUSA00223 appear (`_DEFAULT_LANGUAGES`). With "auto" active, "Automatic: <language in effect>" appears below.

`infamous_run.system_game_language()` reads `LC_ALL`, `LC_MESSAGES`, `LANG`, then `locale.getlocale()` and, on Windows, `GetUserDefaultLocaleName`; by prefix: pt (including pt_PT) becomes `pt_BR`, es `es_LA`, fr `fr_CA`, tr `tr`, ru `ru`, everything else `en`. `resolve_game_language()` returns the explicit choice, or the system language for `auto` and invalid values. `build_env` uses this function (`ISS_LANGUAGE` from the environment still wins): en=1, pt_BR=17, es_LA=20, fr_CA=22, tr=19, ru=8. Anyone who already had `pt_BR` (or another) saved keeps it. The Tk launcher uses the same box and the same function.

Choosing saves the key through `save_settings` and applies on the next session; the help text says so, and that it only works if the game files have that language. It is separate from the interface language (PT-BR / EN-US). Code: `Backend.gameLanguageOptions/gameLanguageIndex/gameLanguageNow/setGameLanguage`.

## Occlusion (Play)

The **Light glare (occlusion)** selector on the Play screen, with the five values of `ISS_OCCLUSION_MODE` (0 as before, 1 lights hidden, 2 lights fully visible, 3 zero count, 4 real occlusion, the default); it saves `occlusion_mode` through the same table as the Fixes screen (`Backend.occlusionOptions/occlusionIndex/setOcclusion`) and applies on the next session. Mode 3 fixed the flickering headlights and the glare showing through characters (confirmed on Windows and Linux); see the [original README](../README.upstream.md#lights-and-occlusion). The Tk launcher has the same box.

## What the Play screen reads

| Item | Source |
|---|---|
| GPU and Vulkan | `vulkaninfo --summary`, with the same environment as the game (`tlg_vulkan.configure`), on a thread |
| Game folder and version | `infamous_run.check_game` (accepts only update 1.07) |
| Profile | `backports_table.changes`: Recommended or custom (N changes) |
| Shader cache | `infamous_run.shader_cache_size` |
| Controller | `/proc/bus/input/devices` (Linux; on Windows the chip says there is no detection) |
| Continue | the newest `param.bin`/`param.sfo` in `user/savedata` (SUBTITLE and DETAIL); without a save, the button just says "Start the game" |
| What's new | the first 3 lines of "What's new" in `README.md` (or fixed text) |
| Hero art | `sce_sys/pic1.png` from the player's dump, read at run time; without it, the neon-and-rain gradient drawn in `qt/app.py`. Nothing from Sony goes into the repository |

## Saves & data

The **Saves & data** entry in the rail (green highlight). The problem it solves: with the data in `<port folder>/user`, someone who updates by extracting the zip to another folder (or inside the old one, or deleting the old one) opens the game without saves and thinks the update deleted them. The update never deletes anything (the zip has no `user/`), but the saves stayed in the old folder.

**Data folder** (`infamous_run.user_dir()`, rules in `launcher/userdata.py`), in this order:

1. the `ISS_USER_DIR` environment variable (`TLG_USER_DIR` still works);
2. a per-user pointer file, **outside** the game folder: Windows `%APPDATA%\inFAMOUS-PC\launcher.json`, Linux `$XDG_CONFIG_HOME/infamous-pc/launcher.json` (keys `user_dir`, `backup_extra_dir`, `backup_keep`);
3. `<port folder>/user` (portable mode, as it always was).

The same value goes to `--user`, `ISS_CONFIG` (`tlg.ini`), `TLG_GPU_USER_DIR`/shader cache, backups and the save list, in the Qt and Tk launchers and in `run.py`. Stable suggestions: `Documents\inFAMOUS-PC` (Windows) and `~/.local/share/infamous-pc` (Linux).

**Changing the folder** copies, never moves: if the old one has saves and the new one is empty, the launcher asks "Copy saves and settings to the new folder?" (saves, backups and `tlg.ini`; the shader cache is rebuilt). It checks free space, copies to a temporary name and renames; nothing is deleted from the old folder. With `ISS_USER_DIR` set, the choice is locked on the screen.

**Saves from other installs:** a limited scan (depth, number of folders and 8 s) in Downloads, Desktop, Documents, home, `C:\Games`, `D:\`..., sibling and parent folders of the current one, including a folder inside a folder (`infamous-windows-x86_64\infamous-windows-x86_64\user`). It shows "We found saves in ... Import?" on the screen and a notice on Play when the current folder has no saves.

**Save list:** one card per slot (`infamousssAuto0/1`, `infamousssUser0..N`) with the title from `param.bin` (subtitle: chapter, karma, %), date, size and the save's own `icon0.png` thumbnail (read on the fly; nothing is copied to the repository). Actions: export `.zip`, duplicate (to the next `infamousssUserN`), delete. Top bar: **Back up now** (all saves), import `.zip`, export all.

**Backups:** a list of `savedata_backups` (date, number of saves, size) with **Restore**; keep the last N (default 10) and an **extra backup folder** (another disk) that receives a copy of each backup. A backup is made before every session (skipped if nothing changed since the last one).

**Safety** (`launcher/savemanager.py`, tests in `test_savemanager.py`, `test_userdata.py`, `test_qt_saves.py`):

- every operation that can replace or delete a save goes through `guarded()`/`backup_now()`: the game cannot be running (`tlg-probe` process), the safety backup is made first (and copied to the extra folder); if the backup fails, nothing changes;
- copy to a temporary and rename; slot swaps with undo on error; restore swaps by renaming;
- a `.zip` is validated before any byte is written: structure `savedata/<user>/CUSA00223/<slot>[.sce_sys]/...` (up to 2 wrapper folders), outright refusal of `../`, absolute paths, `C:`, links and absurd sizes (5000 files / 1 GiB); it never overwrites without asking (the screen lists "new" and "replaces your ... with ...");
- errors (permission, disk full) become clear messages in pt-BR/en-US; with the game open, actions that write to `savedata` are disabled.

`param.bin` format read: `title[128]`, `subtitle[128]`, `detail[1024]`, a 64-bit time at `0x508` (it also reads PSF `param.sfo`).

## Graphics

The **Graphics** entry (blue `#4d8bff`). It gathers, without new keys, what the Tk launcher (Video box) and the Image/Performance/Overlay tabs of the Insert menu already had. It reads and writes through the same path as the other screens: `settings.json` (window mode, VSync, show FPS, GPU precision 0/1/2, read-ahead, write without waiting, VRAM budget) and `tlg.ini` via `Backend.setFix` (the same `backports_table.py` table as the Fixes screen: FSR 1, RCAS sharpening and strength, FPS limit, queued frames, async compilation, deferred/delayed reads, background pipelines, overlay items). Each option is labelled **in game** (also changes from Insert, immediately) or **restarts the game**.

- **Presets** (`qt/gfxlogic.py`; they only touch VSync, FPS limit, queued frames, FSR 1, RCAS, async compilation, deferred/delayed reads and background pipelines; window mode, VRAM, GPU precision and overlay stay as they are): **Performance** (VSync off, 2 queued frames, FSR 1), **Balanced** (everything at the table defaults; it is the "back to default" for these keys), **Quality** (FSR 1, reads up to date), **PS4-faithful** (30 FPS, no FSR or sharpening, reads up to date). The screen says which preset is in effect or "custom". Two **complete** presets come before the four: **Currently recommended** (the author's configuration: Precise precision, read-ahead off, FSR 1, BP07/BP08; view distance and LOD always native) and **AMD cards** (the same, with BP06 maximum reconvergence and the BP08 driver pipeline cache off and the 1D image workarounds on; it does not fix the RX 580 crash, which has no fix yet). They also set GPU precision, which the four simple ones do not, and only touch the keys they list (`presets_current.py`, `presets_amd.py`).
- **Export and import configuration** (`preset_share.py`, no Qt; the same buttons are in the Tk fixes window): saves the graphics options, the BPnn, the A/B switches and the game menu options into a `.iss-preset.json` (`{"format": "iss-preset", "version": 1, "game": "CUSA00223", "name", "what", "exported", "port_version", "settings", "items"}`). It does not carry the VRAM budget, window mode, languages, folders, saves or the AMD fixes in Automatic. On import, the launcher validates the file (format, version, game, unknown ids ignored, out-of-range values refused), shows how many options change and, on confirmation, applies it as a complete preset (`gfxlogic.custom_targets` and `apply_targets`); the profile shows as custom with the file name.
- **VRAM:** "Your GPU (name) has X GB of VRAM. Suggested budget: N MB", read on a thread from `nvidia-smi`, then `/sys/class/drm/card*/device/mem_info_vram_total` (amdgpu) and finally the `DEVICE_LOCAL` heaps from `vulkaninfo`. The rule is the Tk one (6 GB: 3500, 8: 5000, 12: 8500, 16: 12000, 24: 19000; interpolated in between), with a "Use N MB" button and a warning when the budget exceeds 90% of the card. Without a reading, it shows the Tk rule text.
- **Shader cache:** size (`shader_cache_size`) and **Clear cache** (`clear_shader_cache`) with confirmation, disabled while the game is open; the texts are the Tk ones.
- **Not included:** output resolution, temporal upscalers (FSR 3/4, TAA, DLSS) and render resolution do not exist in inFAMOUS (the game menu only has FSR 1 and RCAS; see the comment in `tlg_overlay.cpp`), so there is no control for them.

## Controls

The **Controls** entry (neon `#ff3d9a`). Logic and key names are in `launcher/padsettings.py`, checked against the game code (`port/src/runtime_pad.c`, `port/gpu/shim/tlg_settings.cpp`) by `test_qt_screens_a.py`.

- **Controller:** detected name and type (the same detector as the Play chip), stick dead zone (0-40%, `stick_deadzone`, restarts) and graffiti aim speed (`sensor_aim`, in game). A short text about sensor/touchpad and a button to the **Controller guides** screen (shown only if that screen exists).
- **Mouse:** `mouse_enabled`, `mouse_sensitivity`, `mouse_invert_y`, `mouse_smoothing`, `mouse_accel`, `mouse_deadzone` in `tlg.ini` (the key is removed when it goes back to default) and the **Turn off the mouse** button (`mouse_enabled=0`, the same as `TLG_MOUSE=0`). Mouse touchpad mode: `settings.json` (`mouse_pad`, `mouse_pad_key`, `mouse_pad_mode`, `mouse_pad_sens`, `mouse_pad_drag`) becomes `ISS_MOUSE_PAD`, `ISS_MOUSE_PAD_KEY` (left Ctrl or X1 by default), `ISS_MOUSE_PAD_MODE` (`hold`/`toggle`), `ISS_MOUSE_PAD_SENS` and `ISS_MOUSE_PAD_DRAG` in `build_env`, only when they differ from the default. The mouse as camera and as touchpad is already in the game; it has had little testing by other players.
- **Keyboard:** a table of the default map (read from `key_map` in `runtime_pad.c`; a test compares them) and the advanced `TLG_KEY_MAP` field (`button=key`, commas, `|` for several sources, `none`, up to 1023 characters and 8 sources per button; buttons and mouse names as in `apply_button_map`). Format errors block the Save button; a key name the launcher's list does not know is only a warning (SDL decides in the game). The value goes to `settings.json` (`key_map`) and comes out as `ISS_KEY_MAP`; a system `TLG_KEY_MAP`/`ISS_KEY_MAP` takes priority.

## Support and Updates

**Support** (cyan) has three blocks. *Known problems for your GPU*: a local table in `qt/data/known_issues.json` (GPU/vendor/driver/OS/VRAM and what to do; those matching the detected GPU are on top, the others behind a button). *Report a problem*, in 3 steps: (1) local collection: GPU, driver and VRAM (`vulkaninfo`, with the same environment as the game), OS, CPU with SSE4A/AVX2/F16C (`/proc/cpuinfo`; on Windows the `tlg-probe --cpu-features` probe), RAM, port version (the package's `VERSION` file, or the commit from the `Build:` line of the last log), game (TITLE_ID and APP_VER from `param.sfo`); (2) log: lists `out/logs/run-*.log` (the newest is marked), shows the summary (`Build:`, the `Config:` block, `Fault:`/`STOP:`/`FREEZE:` and average FPS) and makes a **redacted** copy; (3) output: *Copy report* (markdown), *Save .zip* (report + redacted log) and *Open a GitHub issue* (`webbrowser.open` on `.../issues/new?title=&body=`; a body over 6000 characters, or a URL over 7500, carries only the summary and asks you to attach the .zip). Links: Discord, YouTube, GitHub and the logs folder.

Redaction (`qt/report.py`): the name in `C:\Users\<name>`, `/home/<name>`, `/Users`, `/var/home`, `/run/media` and `/media` becomes `<user>`, plus this machine's login/home/hostname wherever they appear loose; the rest of the text stays the same. The report and log are checked again before the .zip is written (`leftover_home_paths`): if a personal path remains, nothing is written. **No network calls**, and nothing is sent without the player's click.

**Updates** (yellow): installed version, *Check for updates* (a single HTTPS GET to `api.github.com/repos/HayatoG/iss_pc/releases/latest`, 10 s timeout, only the `iss_pc-launcher/<version>` `User-Agent`; no player data), release notes in the interface language (the body CI generates has `## Novidades` and `## What's new`; `<!-- notes:pt-BR -->` blocks are also read) and *Release page*, which opens the release in the browser. *Check on open* is **off** by default (`check_updates_on_open` in `settings.json`). The yellow dot on the rail appears only when the latest known version (`update_seen` in settings) is newer than the installed one. Network errors become simple messages (no internet, timeout, GitHub limit, odd response).

*Download and install* (`qt/updater.py`, packaged builds only; in a git checkout the screen shows a `git pull` + `build.sh` hint): takes from the same API response the asset for this platform (`infamous-linux-x86_64.tar.gz` or `infamous-windows-x86_64.zip`) and, if the release has one, the `SHA256SUMS` (generated by the Publish step of `.github/workflows/build.yml`). Three confirmations, each on a card: (1) download: size, new folder, what stays; the download runs off the UI thread, with a progress bar and *Cancel*, HTTPS only (also on redirects) and only from `github.com/HayatoG/iss_pc/releases/download/`, into a temporary file next to the install; the size must match the API exactly and the SHA-256 must match `SHA256SUMS` (without it, only the size, and the card says so); a wrong file is deleted; (2) install: extracts into a **new** sibling folder (`<package>-<tag>`, `-2`... if it already exists) through a hidden temporary folder, refusing members with absolute paths, `..` or links pointing outside, and checks that the launcher is there; the folder in use is never overwritten (on Windows the open .exe cannot be replaced); if the data folder is inside the current install (portable mode, `user/`), it is copied to the new one, except the shader cache; if it is outside (`ISS_USER_DIR` or the `userdata.py` pointer file), the new version uses the same one; `settings.json` is already outside; (3) restart: opens the launcher from the new folder (detached, with `PYINSTALLER_RESET_ENVIRONMENT=1` and the original `LD_LIBRARY_PATH`) and closes this one; *Later* leaves an *Open the new version* button. The old folder stays intact: to go back, just open its launcher. Tests: `port/tests/test_updater.py` (no network: downloads through a fake `opener`).

Version: the package now carries a `VERSION` file with the release name (`vYYYY.MM.DD-<commit>`, written by `packaging/*/package.sh` when `GITHUB_SHA` exists). Without it, only the commit from the log's `Build:` line is known and the comparison says "a different version" instead of "newer". Tests: `port/tests/test_qt_support.py` (no network: the GET uses a test `opener`).

## Advanced

The **Advanced** screen (last in the menu) gathers the fine-tuning parameters of the GPU and runtime that the Fixes screen does not cover: synchronisation and timing, threads and queues, GPU reads and memory, shaders and pipelines, image workarounds and diagnostics (logs). Each parameter is a switch, a number with a unit and valid range, or a list; where the game decides on its own, "Automatic" appears.

- **Only what you change applies.** A value equal to the default is not stored. Changed values go to `tlg.ini` (`adv_<name>`), become `ISS_<NAME>` for the session and appear in the log's `Config:` block. A variable already set outside the launcher still wins.
- **Search, restore defaults and copy my combination** (the changed variables, to paste into an issue).
- **These are testing settings.** A wrong value can drop FPS, break an effect or stop the game from opening; restoring the defaults undoes everything on this screen. "Experimental" labels mark the riskiest ones.
- The table lives in `port/launcher/advanced_table.py` (one line per parameter, texts in PT-BR and EN-US) and the `tests/test_backports_table.py` test checks that each name exists in the code.

Two new parameters deserve a mention: `ASYNC_WAIT_MS` (a short wait for a shader or pipeline being compiled, instead of skipping the draw; 0 = off, the default) and `DRIVER_CACHE_SAVE_S` (how often the driver cache is written; 60 s, previously 180 s).

## Structure

- `qt/qml/Launcher/Theme.qml`: all colours, sizes and icons (in one place).
- `qt/logic.py`: logic without Qt (texts, chips, what's new, saves, fix groups); covered by `port/tests/test_qt_launcher.py`.
- `qt/backend.py`: the object the QML uses (`Backend`).
- `qt/graphics.py`, `qt/controls.py`, `qt/gfxlogic.py`, `launcher/padsettings.py`, `qt/rowsmodel.py`: the Graphics and Controls screens (controllers, Qt-free logic, row model); the `OptionRow`, `LevelSlider`, `SectionTitle` and `NoteBar` components in `qml/Launcher/`.
- `qt/i18n/strings.json`: new texts in pt-BR and en-US; texts the Tk launcher already has (`exp_live`, `exp_recommended`...) are reused from `infamous_launcher.TEXT`.

## Screenshots without opening the game

```bash
cd port/launcher
QT_QPA_PLATFORM=offscreen QT_QUICK_BACKEND=software python3 -m qt.screenshots ../../shots
```

Uses demo data and a temporary config folder; it does not touch your saves or `settings.json`.

## Controller guides

The **Controller guides** entry (neon highlight). Xbox / Nintendo Switch Pro / 8BitDo chips (pre-selects the detected controller; Xbox if none), the guide image in the launcher language (pt-BR or en-US) fitted to the window width with scrolling and zoom (+/−/Fit), **Save image…** (PNG), **Copy image** (clipboard, to paste into Discord) and **Open image folder**. A short text explains that the port simulates the gyroscope and touchpad, with a link to the README section about keyboard and mouse.

The 6 images are in `port/launcher/qt/assets/controller_guides/inFAMOUS-controle-{xbox,switch,8bitdo}-{pt-BR,en-US}.png` and are read at run time; if they are missing, the screen shows "Images not included in this package" (you can replace them with your own illustrations using the same names). When packaging (PyInstaller), include `qt/assets` as data, together with `qt/qml`, `qt/fonts` and `qt/i18n`. The generator is `port/tools/controller_guides/make_guides.py` (README next to it; the base photos are not in the repository).
