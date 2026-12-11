# Android Bionic interface — Shigeko 0.1

The home screen brings together folder selection, game/update installation from a PKG,
video and patches, BloodFrame, HUD, controls and save transfer.

## PKG

Select a local PKG and an empty folder for the base game. Extraction happens
straight into that folder, without duplicating the PKG. Cloud files must be
downloaded first. An update uses the selected folder and requires the same TITLE_ID;
the matching files are replaced. If it fails, the files already
extracted stay in the folder for inspection. The extractor does not install firmware or
provide keys for protected packages. Saves stay in the app's data area.

## In-game menu

Tap the small bar on the left edge, swipe from that edge to the right, or
press Back/Guide on the controller. The menu offers resume, restart, video,
BloodFrame, HUD, controls, layout editing/restore and quit. The game keeps
running while the menu is open; controller input is released.
On a physical controller, directions navigate, A confirms and B closes.

## BloodFrame / Lossless Scaling

Import the **Lossless.dll from your own Lossless Scaling installation**.
Choose off, 2×, 3× or 4×, optical-flow scale, performance mode and FP16.
Changes are read between frames; the engine warms up its history before generating.
The API keeps the Vulkan driver chosen by the game. Adreno 830 with Turnip Gen8 uses
the same host-synchronisation path fixed in the GoW3 port.
If start-up fails, presentation continues without generation; check the log.
Lossless.dll and its shaders are not included in the APK.

## HUD and controls

The HUD shows FPS in green and GPU/CPU in magenta/cyan, on two lines. Choose
left/centre/right and top/centre/bottom, or drag the HUD to one of those positions.
With generation on, it shows the measured source and presentation rates. Usage
counters the system does not provide appear as N/A.

The controls use the inFAMOUS charcoal/red/orange theme. In **Automatic**,
the runtime reads the game's real menu counter: the D-pad and X keep their
navigation functions, and graffiti is suspended while a menu is open. When the menu
is closed by any option, the gameplay mapping comes back without needing another Start.
This reading is only enabled when two code signatures and the memory
region match the analysed executable. On another version, Start/Options
is the fallback; automatic detection still needs to be confirmed on a device.

The **AUTO / MENU / GAME** button switches the mode manually. On a physical controller,
hold **L1 + R1** and press **Start** to switch without sending Start to the game.
Pressing Start normally goes back to Automatic. The game mode is independent of the
port's settings menu (Back/Guide).

In gameplay, the physical and on-screen D-pad swipe the touchpad progressively while
held; releasing lifts the finger. The option can be turned off to send normal
directions. **On-screen swipepad**, off by default, lets you drag a finger in
any direction, with absolute coordinates and without turning the gesture into a click.
TOUCH still presses both ends to lift the car. The editor can also
move/resize the swipepad and the mode selector; the layout is saved.

## Language, FPS and drivers

The app and game are in English by default; you can choose another language, or Automatic (follow the phone), in Settings → Language.
The video options offer 30/40/45/60/120/240 FPS targets and VSync. Targets above 60
need a compatible display/driver and enough performance for the scene.

Automatic selection: Turnip Gen8 V38 Patched on Adreno 8xx and Turnip v27.0.0-R1
on Adreno 6xx/7xx. You can import a driver ZIP in the video options.

## Updating

Update without clearing data to keep saves, imported drivers and settings.
The shader cache changes automatically when needed; the first run after an update may recompile shaders.

## Fullscreen and native audio

Fullscreen is available directly on the home screen and starts off. When off,
the image stays at 16:9 and the system bars stay visible. When on, it hides the
bars and uses the image fit selected in the video options.

The app is classified as a game in the Android manifest, like GoW3. The
manufacturer's game interface uses that classification.

AudioOut and Audio3d send their streams to the native PCM mixer. Output to the
AudioBridge is always s16 stereo at 48 kHz, regardless of each game
port's format. The log records the FIFO opening and the first non-silent output.

### Mobile controls and regional language selection

The default Mobile layout uses the approved Direto arrangement: aim, power and spray on the upper left, camera drag and combat actions on the right. Movement floats under the left thumb; the fire button also supports camera drag. The optional rounded swipepad sits at the top, with tap/hold click inside and no duplicate Touch button. Auxiliary controls include sensor-mode activation for graffiti; hold Spray on the left and drag on the right to paint. Classic left-stick sensor aiming remains available. The optional Classic layout retains its original saved positions. Both layouts preserve the same PadBridge mappings, swipepad, physical controller and native automatic menu detection. Each layout has independent move/resize/reset preferences.

Settings → Language defaults to Automatic. Supported UI languages: English, Portuguese, Spanish, French, German, Italian, Russian, Japanese, Korean and simplified Chinese. Unsupported system languages resolve to English; explicit choices override the system. Technical diagnostics without a translation retain English. On next boot, the launcher scans only metadata under art/ for lang_<language>_text.xpps and lang_<language>_audio.xpps names (also accepting .xpp). Language-specific PlayGo metadata can identify archive layouts without visible packages. A visible locale requires both base text and audio packages; missing resources select PS4 English (1). ISS_LANGUAGE and TLG_LANGUAGE are set together so an inherited environment cannot override the UI choice.

The existing mask catalog now lists CUSA00004, CUSA00223 and CUSA00263. The supplied eboot SHA-256 `2d1ca79630d7bbe6fa29575f59aa7996d43071d74ac8e4f7d40137967d9039ab` permits the regional APP_VER mismatch; other mismatched builds remain rejected. Every selected signature still must match exactly once in executable PT_LOAD ranges. The game binary is never modified or distributed.

### Optional render patches

Patches includes experimental 960x540, 854x480 and 640x360 internal rendering,
plus independent switches to disable shadow-map draws and spotlight light beams.
Game output remains 1920x1080. The shadow switch preserves the shared depth
pre-pass and forces the engine's own clear for cached maps. The beam switch
preserves the main lighting and final composition. Both render switches require
the exact validated ELF hash as well as unique masks and stay off by default.
Binary execution and conflict checks do not replace on-device visual validation.
