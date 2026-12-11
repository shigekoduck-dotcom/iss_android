# Launcher updates

The Qt launcher checks the latest published iss_pc release. Checking on startup
is optional and disabled by default; installation requires player confirmation.
New releases become available when the maintainer publishes them manually.

Packaged Windows builds verify the download using SHA-256 and replace only files
owned by `package-files.json` in the current folder. Game files, saves, settings,
caches and mods are preserved. A helper waits for the launcher to exit, then
applies a recovery journal. The previous version remains restorable until the
next update is confirmed.

If a completed update's temporary folder is deleted, recorded installed hashes
must match before its stale recovery state is retired. Rollback is then
unavailable. An interrupted update whose temporary folder was deleted is
reconciled automatically when every managed file is either all old or all new.
A mixture of versions, or a file matching neither, keeps the state file and needs
a reinstall of the release package into this same folder from the release page,
without deleting `user/` or the saves. Legacy state without completion evidence
still requires intervention. Automatic cleanup only removes completed backups
belonging to this installation.

Linux retains installation into a sibling folder. Windows in-place updates refuse
Git checkouts. On 2026-10-19, all 46 updater, disk recovery and Qt tests passed (42 before the
interrupted-update reconciliation, plus 4 for it).
Validated on 2026-10-19 on Windows with real tests: file locks, a second process holding the install lock, process waits and the tlg-probe.exe name; a manifest from the packaging command on a real package subset (A to B and exact restore); and a PyInstaller-frozen stand-in running handoff, apply, confirm and restore with real processes. Still missing: the full package built by package.sh, the frozen Qt launcher and the game. No game was launched during this work.
