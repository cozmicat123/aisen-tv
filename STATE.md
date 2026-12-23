# STATE.md — aisen-tv
Active Phase: Phase 4 — Optional Linux/Server Experimentation (`ruri` / `chroot` headless Alpine `armv7`)
Next: Inspect `/dev/mik!pwm`, CVTE HAL, and `init*.rc` on the TV to verify whether a clean backlight-only toggle exists (screen dark while SoC stays awake), check `CONFIG_TUN` and USB mount paths, and test minimal headless Alpine `armv7` via static `ruri` or `/system/bin/chroot`.
Stop When: Backlight-only/screen-off feasibility is verified (or declared No-Go for 24/7 use), minimal headless Alpine `armv7` via `ruri` or `chroot` is live-tested with clean unmount/rollback, and viable lightweight workloads (e.g. Prosody/Ergo/TinyIB/AdGuard Home) are documented without harming TV usability.

## Setup, Target & Pins
- **Workspace:** `~/aisen-tv` (`https://github.com/cozmicat123/aisen-tv`, `main`, public)
- **Pack output:** `/sdcard/Download/pack-aisen-tv.txt` (via `./pack.sh`; excludes `KNOWLEDGE.md`)
- **KNOWLEDGE.md Index (read on demand):** `§1 Hardware & OS Specs`, `§2 Partition Map & Backup Targets`, `§3 Packages & RAM Baseline`, `§4 IR Protocol & Keymaps`, `§5 Kernel & Linux Container Features`, `§6 Root & Wireless ADB Workflow`
- **Host:** OnePlus 12 (`CPH2573`), unrooted YAAP, IR blaster (`android.hardware.consumerir`), Termux-only, no PC; `$PREFIX/bin/wadb` (`@tv` alias bound to `CloudTV518`; pass `@tv` as `args[0]`, use `WADB_WAIT=15 wadb @tv ...`); local APK toolchain (`aapt2`, `javac`, `d8`, `apksigner`, `.cache/android.jar`).
- **Target:** Aisen `A43FDS963` (India, Cloud TV UI), board `TP.SK518D.PB802` (`SK518`), SoC `mt5862` (4x Cortex-A53 `armv7l`, `Mali-G31MP2`), panel `HV430FHB-F90` (BOE ADS/IPS LCD), Android `9.0` (`PPR2.180905.006.A1`, `userdebug`), Linux `4.9.118+`, firmware `20220604_082743`, upgrade image `allupgrade518_8GB_1GB_ref75.bin`, 899 MB RAM (+500 MB `zram0`), 8 GB eMMC, Widevine `L1`.
- **External Pins / Backups:** Local pre-reset full backup at `~/aisen-tv-backups/pre-reset/` (`2.8G`, `SHA256SUMS.all.txt`, `36/36` OK, strictly outside git; never commit dumps, SN, MACs, burned keys, or LAN IPs).

## Locked Plan & Invariants
- **Root:** Native `adb root` via `wadb @tv root` (`uid=0`, `u:r:xu:s0`) — no `boot`/`recovery` flashing.
- **Safety:** Reversible user-space changes only (`pm disable-user` / `pm uninstall --user 0`); keep `/system` and `/vendor` read-only unless a verified USB firmware recovery fallback exists. Never touch core CVTE/MediaTek TV HAL, input, settings, `FallbackHome` (`com.example.user.myapplication`), or factory menu packages. Never write `0` to `/sys/class/backlight/backlight/brightness` (drops panel VCC GPIO 7 without restoring it).
- **Factory Menu:** `MENU + 1147` (keep `UART DEBUG`, `SAVE LOGCAT`, `BLUETOOTH DEBUG` OFF; avoid `SHIPPING INIT`, `BOARD INIT`, `SW UPGRADE`).
- **Debloat / Launcher / Suite:** `org.cosinus.launchertv/.Launcher` (`LauncherTV v2.0.2`) is default HOME; 19 bloat/ad/assistant packages reversibly disabled; installed native `armeabi-v7a` suite: `SmartTube` (`32.99s`), `NOVA Video Player` (`v6.6.16`), `Material Files` (`v1.7.5`); TV browser skipped (stock WebView is Chrome `66.0.3359.158`).
- **IR & Hybrid Remote:** Verified Flipper `.ir` (`ir/aisen_a43fds963.ir`, NEC `0x4040` + safe `0x8890` in `88:90` byte order; destructive keys excluded) + pure-Java `Aisen Remote v1.1` (`remote-app/`, `33 KB` APK, `ConsumerIrManager` + LAN auto-discovering ADB root `:5555`, `/dev/input/event0` scancodes, Source/HDMI, keyboard/digits, SmartTube search/share, offline STT intent).
- **Linux Runtime (Phase 4):** Conditional Go for minimal headless `armv7` Alpine via static `ruri` (recommended) or plain `/system/bin/chroot` (no Termux needed on TV); keep write-heavy data/uploads on external USB.

## Key Paths & Assets
- `$PREFIX/bin/wadb` & `~/.config/wadb/state.json`: Termux wireless ADB tool (`@tv` alias).
- `~/aisen-tv-backups/pre-reset/SHA256SUMS.all.txt`: verified pre-reset backup manifest (`36/36`, local only).
- `ir/aisen_a43fds963.ir`: portable Flipper `.ir` profile (`0x4040` + safe `0x8890`, no reset/aging keys).
- `remote-app/` (`build.sh`, `src/com/aisen/remote/`): pure-Java Hybrid IR + ADB remote (`remote-app/build/aisen-remote.apk`, gitignored).

## Decisions & Dead Ends (do not retry failed paths)
| Decision | Why (with evidence) | Dead Ends Ruled Out |
| --- | --- | --- |
| Native `adb root` + `wadb @tv` | `userdebug`, `ro.debuggable=1`, `ro.adb.secure=0`; `persist.service.adb.enable=1` + port `5555` survive reboot & Factory Data Reset | `APatch`/`KernelPatch` (`armv7l`); GhostLock/Sesame; Magisk `boot`/`recovery` `dd` (no verified USB `.bin`) |
| `LauncherTV v2.0.2` + reversible debloat + native suite | Pure Java/C++ (`LauncherTV`, `SmartTube`, `NOVA`, `Material Files`); 19 bloat packages disabled; real `MemAvailable` `~468 MB`; `/data` `272M`/`3.2G` (`9%`) | `/system`/`/vendor` APK deletion; Flutter/AI launchers; TV browser (Chrome `66.0.3359.158`); disabling `FallbackHome` |
| Pure-Java Hybrid IR + ADB APK (`remote-app/`) + Flipper `.ir` | Stock OnePlus IR app lacks import; `33 KB` native APK gives `0x4040`+safe `0x8890` IR + auto-discovering ADB root (`CloudTV518`), `/dev/input/event0`, Source/HDMI, keyboard/digits, SmartTube `VIEW` search | Stock OnePlus IR import; `rdevz-ph/IR-Remote`/`Controlix`; Flutter IR apps; BT HID phone-as-TV-mic; SmartTube `SearchableActivity` intent |
| `ruri` or plain `chroot` (Alpine `armv7`) | Kernel has `mnt`/`uts`/`ipc`/`cgroup`, `SECCOMP`, `LOOP`, `EXT4`, `SQUASHFS`, `DEVTMPFS`; no Termux needed on TV | `Droidspaces`, `LXC`, Docker (lacks `PID_NS`, `NET_NS`, `USER_NS`, `SYSVIPC`, `VETH`, `OVERLAY_FS`, `MEMCG`) |
| Avoid backlight sysfs node | Writing `0` cuts both BL GPIO 201 and VCC GPIO 7; writing `1` leaves VCC off | `/sys/class/backlight/backlight/brightness` and `/sys/class/gpio/gpio201/value` (no-op) |

## Active Findings / Open Items (VERIFIED vs. HYPOTHESIS)
- **VERIFIED:** `36/36` pre-reset backups (`2.8G`); `LauncherTV v2.0.2` + 19 disabled bloat packages + native suite (`SmartTube`/`NOVA`/`Material Files`); real `/proc/meminfo` `MemAvailable` `478,828 kB` (`~468 MB`) + `388,876 kB` free `zram0` swap (`19 MB` phys for `123 MB` swapped); IR `0x4040` + safe `0x8890` (`88:90` byte order) live-verified via `Aisen Remote v1.1`; `cw_keycode.properties` routes `KEYCODE_TV_INPUT` (`178`) to disabled `tv.cloudwalker.apiservice`, while ADB `com.cvte.tv.globalui/.InputSourceActivity` and direct `HDMI1` (`791`)/`HDMI2` (`792`)/`AV1` (`787`)/`AV2` (`788`) work cleanly; YAAP Vanilla host has no default `RECOGNIZE_SPEECH` provider (install offline FOSS STT e.g. FUTO Voice Input to activate `Mic` button).
- **HYPOTHESIS:** Clean backlight-only toggle via `/dev/mik!pwm` or CVTE HAL (Phase 4 24/7 Go/No-Go); `CONFIG_TUN` support for VPN/mesh past ISP CGNAT; USB-backed lightweight chat/imageboard viability (Prosody, Ergo, SimpleX `smp-server`, TinyIB).

## Milestones & Log
- [x] Phase 0: Research & Feasibility Gate (Go/No-Go)
- [x] Phase 1: Backup/Recovery & Root Setup
- [x] Phase 2: Debloat & Clean Launcher
- [x] Phase 3: Clean OnePlus 12 IR Remote Profile
- [ ] Phase 4: Optional Linux/Server Experimentation (`ruri` / `chroot` headless Alpine `armv7`)
- [ ] Final Phase: Verification, Audit & Wrap-up
- 2026-12-23: Phases 0–2 complete (`36/36` backups, `LauncherTV v2.0.2`, 19 bloat disabled, native app suite).
- 2026-12-23: Phase 3 complete (verified NEC `0x4040` + safe `0x8890` [`88:90`] keymap, exported `ir/aisen_a43fds963.ir`, built & live-tested `33 KB` pure-Java Hybrid IR + ADB `remote-app` v1.1 with LAN auto-discovery, keyboard/digits, Source/HDMI, SmartTube search/share, and verified `~468 MB` real `MemAvailable`).
