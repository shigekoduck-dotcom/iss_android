# inFAMOUS Second Son — PC port

By HayatoG · YouTube: [@hayatog-dev](https://www.youtube.com/@hayatog-dev) · Discord: [discord.gg/UMkdMYZh9g](https://discord.gg/UMkdMYZh9g) · Code: [github.com/HayatoG/iss_pc](https://github.com/HayatoG/iss_pc)

**No game files are included.** You need your own copy of inFAMOUS Second Son for PS4.

Playable, in development: the game boots and reaches gameplay, but performance is still unstable and there are known graphics glitches.

---


### Required game files

Everything comes from **your own** PS4 (GoldHEN + Itemzflow). None of it is in the download. Use **inFAMOUS Second Son CUSA00223 (US), base game 1.00 with update 1.07**, merged into one folder, with the base game and the update on top. About 33 GB.

| File | From | Purpose |
|---|---|---|
| `eboot.bin` | update 1.07 | the game code (must be the 1.07 one) |
| `sce_module/libc.prx`, `sce_module/libSceFios2.prx` | update 1.07 | the game's own libraries |
| `sce_sys/` (`param.sfo`, `playgo-chunk.dat`, `icon0.png`, `pic1.png`) | base game (+ the update's `param.sfo`) | metadata, install info and the launcher art |
| `art/` (`cache/`, `movies/`, `ui/`) | base + update | game content |
| `playgo.pgm`, `sce_discmap.plt`, `sce_discmap_patch.plt` | base + update | file map and install info |

**From the console firmware:** nothing. The `system_lib/` folder stays empty.

**How to build the folder:**
1. In Itemzflow, dump the game (`CUSA00223`) and the update (`CUSA00223-patch`) to an exFAT USB drive.
2. On the PC, copy the base game folder, then copy the update's contents **over it**, replacing files.
3. The 1.07 `param.sfo` is at `/system_data/priv/appmeta/CUSA00223/param.sfo` on the PS4: copy it into the merged folder's `sce_sys/`.

**PC:** 64-bit Windows 10 (1903+)/11 or x86-64 Linux (glibc 2.39+), a graphics card with Vulkan 1.3 (6 GB of VRAM recommended) and ~33 GB free.

### How to play

1. Extract the package anywhere (on Windows, outside the .zip).
2. Open **inFAMOUS Second Son** (`inFAMOUS Second Son.exe` on Windows). On Windows, if "Windows protected your PC" appears, click *More info*, then *Run anyway*. The program is not digitally signed.
3. Under **Game folder**, choose the folder that has `eboot.bin` and click **Play**.

The launcher has 10 screens, including **Mods / Cheats** and **Advanced**. The old launcher stays in the same folder as **inFAMOUS Second Son (classic)**, only as a legacy, **unsupported** option: it is untested and may not start the game or use the button artwork. Use the main (Qt) launcher or RecompLauncher, which are the supported paths.
- **Skip the boot intro:** on **Mods / Cheats**, enable **Skip intro movie**. This skips only the logo video before the title screen; story cutscenes are unchanged. It is off by default.

- **Game language:** it follows your system by default ("Automatic"); you can pick English, Português (Brasil), Español (Latinoamérica), Français (Canada), Türkçe or Русский on the **Play** screen. It only works if your game files have that language. The launcher interface is in Portuguese or English.
- **Saves:** they live in `user/`, next to the game. Updating deletes nothing, but **extracting the new zip into another folder makes the game open without saves** (they stay in the old folder, under `user/savedata`). To update without losing anything, open **Saves & data**, make a backup and pick a fixed folder outside the game (the screen copies your saves there); it also finds saves in other folders, imports and exports `.zip`, and backs up before every play session.
- **Lights:** the flickering headlights and the glare showing through characters are fixed ("Light glare (occlusion)" selector on the **Play** screen; default 3). If light glare looks weak, pick 0.
- **Experimental fixes:** the **Fixes** screen turns 12 fixes (BP01–BP12) and diagnostic switches on and off. The default is the Recommended profile; "Like the previous release" turns the new ones off to compare.
- **Updates:** the screen only checks whether a newer release exists and opens the page to download it; it installs nothing.

On Linux, `./install_desktop.sh` adds the game to the applications menu.

### While playing
- **F10**: FPS counter · **F1** (or R3 + L2): the port's menu
- PS4/PS5, Xbox and 8BitDo controllers via SDL3, over USB or Bluetooth.

### Motion sensor and touchpad
For the graffiti, absorbing powers (smoke, neon...), opening doors and other sensor or touchpad scenes. On a DualShock 4/DualSense, the gyro and the touchpad work as is.
- **Sensor mode:** one tap on **L3+R3** together turns it on, another turns it off (or Share on an Xbox Series, Capture on a Switch Pro, the microphone button on a DualSense). While on, it is the graffiti's spray can: the controller is **on its side**, **cross/A shakes**, **R2 sprays** and the **left stick aims** (the graffiti cursor); Delsin neither walks nor jumps, so turn it off after the scene. A notice on screen shows the state.
- **Touchpad:** **View/Select** clicks (hold = hold the touchpad, to absorb powers); **hold View/Select + right stick** to swipe ("Open Door", hand scanner); **View/Select + R1** presses both ends (lifting the car off Reggie).
- **Mouse:** moving turns the camera; left = R2, right = L2, middle = R3; **Esc** releases the mouse and a click captures it again. **Hold Left Ctrl (or the X1 side button)** to use the mouse as the touchpad: left touches/clicks (hold = absorb a power), left + drag swipes ("Open Door", scanner), right = two fingers (Reggie's car). `ISS_MOUSE=0` turns it off.
- **Keyboard:** **T/G** turn the controller sideways (while held, the **arrow keys** or the **mouse** aim), **Y** or a **quick side-to-side wiggle of the mouse** (or spinning the wheel) shakes, **F** or the left button is R2 (spray); **Tab/Backspace** click the touchpad, **Tab + arrow keys** swipe, **Tab + Backspace** press both ends.
- **Launcher:** "Stick dead zone" (default 10%), if something moves on its own. The **Controller guides** screen has Xbox, Switch Pro and 8BitDo images of these steps, to save or copy.
- The mouse is new and has not been tested much in game: if it misbehaves, `ISS_MOUSE=0` turns it off.

### Problems
- **Does not start or closes by itself**: the **Support** screen > **Report a problem** builds the report (GPU, driver, version) with the log **without personal paths**, and lets you copy it, save a `.zip` or open an issue. Logs are in `out/logs/run-*.log` and start with a `Config:` block with your options. If the log is big, compress it into a `.zip` before attaching (GitHub refuses big files). Send it on [Discord](https://discord.gg/UMkdMYZh9g) or in an [issue](https://github.com/HayatoG/iss_pc/issues).
- **AMD RX 580 / Polaris on Windows** closes right after the logos (`amdvlk64.dll+0xebbbb`): the cause is still under investigation; update the driver and try `ISS_BP09=1`.
- **GPU with 4 GB of VRAM**: texture memory can run out; lower the resolution. The "GPU accuracy: Fast" option darkens the image.
- **NVIDIA Quadro / Maxwell**: may be below the port's minimum.
- **Frozen screen (the game stops, the window stays open)**: after 10 s without a new frame, `out/last_run.log` gets a `FREEZE:` block with what each thread is waiting on. Close the game and send that log. `ISS_FREEZE_REPORT_SECONDS` changes the time (`0` turns it off).

---

This project is not affiliated with Sony Interactive Entertainment or Sucker Punch Productions. inFAMOUS is a trademark of Sony Interactive Entertainment.

## Support development

☕ [Buy me a coffee](https://buymeacoffee.com/hayatog)

Optional support for continued port development. The ports remain free.

---

## Licences and credits

The input-button artwork (keyboard, mouse and matte Xbox) is original work by sunnyGeezy under GPL-2.0-or-later; its letters use the Barlow font (SIL OFL 1.1, `OFL-Barlow.txt`). Some launcher artwork was generated with AI tools; none of it contains game data.
