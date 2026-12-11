# Packages with the Qt launcher

From this version on, the packages (`infamous-linux-x86_64.tar.gz`, `infamous-windows-x86_64.zip`)
open the **new (Qt Quick)** launcher by default. The old launcher (Tk) stays in the package as a fallback.

| Executable | Launcher |
|---|---|
| `inFAMOUS Second Son` (`.exe` on Windows) | Qt Quick, the default (menu shortcut, `install_desktop.sh`) |
| `inFAMOUS Second Son (classic)` | Tk, the fallback: use it if the new one does not open on your machine |

Both share the libraries (a single folder), the same settings, the same saves and the same
game start path (`infamous_run`). `--play`, `--script` and `--clear-shader-cache` work in both.

## How it is generated

- `port/packaging/launcher.spec` (PyInstaller) freezes both launchers; `packaging/linux/package.sh` and
  `packaging/windows/package.sh` only install the dependencies into `out/pyenv` (PyInstaller, iced-x86 and
  `PORT_QT_PACKAGE`, currently `PySide6-Essentials==6.12.0`) and call the spec. Variables in `packaging/port.env`:
  `PORT_LAUNCHER` (Qt), `PORT_LAUNCHER_CLASSIC` (Tk), `PORT_QT_PACKAGE`.
- Qt data (QML, `fonts/`, `i18n/`, and any new folder of non-code files in `launcher/qt/`,
  such as `assets/`) is picked up automatically into `qt/...` inside the package; `qt/app.py` finds it through `Path(__file__).parent`,
  which in the frozen executable points to that same place. The window icon goes to `infamous.png` at the root.
- The package carries a `VERSION` file (`vYYYY.MM.DD-<commit>`), written by `package.sh` when `GITHUB_SHA` exists (CI); the Updates screen uses it to know the installed version.
- Size reduction: PySide6 modules the launcher does not use are excluded (WebEngine, Multimedia, 3D,
  Quick3D, Pdf, Sql, Charts, Widgets, ...) and the spec drops files the launcher never loads: Qt Quick
  Controls styles other than Basic, Qt translations, QML debug plugins, platforms for
  embedded devices, the GTK3 theme (and the dozens of GTK libraries it pulls in on Linux),
  the Wayland compositor, QtTest. The `xcb`/`wayland`/`offscreen`/`minimal` platforms (Linux) and
  `windows`/`offscreen`/`minimal` (Windows) remain, along with the PNG/JPEG/SVG/GIF/ICO image formats.

## Self-test

`"inFAMOUS Second Son" --selftest` (Qt) loads the QML on the `offscreen` platform with the software
renderer, checks QML, fonts, icon and translations (complete pt-BR and en-US), visits every screen,
renders a frame and prints `selftest ok` (exit code 0). If something is missing, it prints `selftest FAILED: ...`
and exits with a non-zero code. It does not read the player's settings or saves (it uses a temporary
folder) and does not start the game. Since the Windows `.exe` is "windowed" (no console), the result
is also written to the file given by `ISS_SELFTEST_OUT`.

CI runs this test right after the Package step in the `linux` and `windows` jobs ("Smoke test" step);
a launcher that does not open fails the job before the release.

## Size (measured on Linux, Python 3.14, PySide6-Essentials 6.12.0)

| | launcher folder | folder tar.gz |
|---|---|---|
| Tk only (before) | 38 MB | 17 MB |
| Qt + Tk, untrimmed | 251 MB | n/a |
| Qt + Tk, as packaged | 186 MB | 75 MB |

`libicudata` (31 MB) and the Qt Core/Gui/Quick/Qml/Widgets libraries (~45 MB) are the floor. The final
package adds the native game (`out/`) to that, so expect about 55 MB more in the download because of Qt.
Windows (estimated, not measured): launcher folder ~140-170 MB, zip ~55-70 MB more than the Tk launcher.
