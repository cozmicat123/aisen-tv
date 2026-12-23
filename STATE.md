# STATE.md — aisen-tv
Active Phase: Phase 3 — Clean OnePlus 12 IR Remote Profile
Next: Inspect `/vendor/tvconfig/config/ir_config.ini` and `/vendor/usr/keylayout/Vendor_3697_Product_0001.kl` on the TV to map all standard NEC `0x4040` keys (including `TV_INPUT` / Source) plus optional safe factory-menu keys from `0x8890` (excluding reset keys), then build and test a clean OnePlus 12 IR remote profile.
Stop When: Complete verified IR keymap is documented, a clean OnePlus 12 IR remote profile is built and live-tested on the TV (power, navigation, volume, home, back, menu, source/HDMI), and no destructive factory-reset keys are exposed.

## Setup, Target & Pins
- **Workspace:** `~/aisen-tv` (`https://github.com/cozmicat123/aisen-tv`, `main`, public)
- **Pack output:** `/sdcard/Download/pack-aisen-tv.txt` (via `./pack.sh`; excludes `KNOWLEDGE.md`)
- **KNOWLEDGE.md Index (read on demand):** `§1 Hardware & OS Specs`, `§2 Partition Map & Backup Targets`, `§3 Packages & RAM Baseline`, `§4 IR Protocol & Keymaps`, `§5 Kernel & Linux Container Features`, `§6 Root & Wireless ADB Workflow`
- **Host:** OnePlus 12 (`CPH2573`), unrooted YAAP, IR blaster, Termux-only, no PC; `$PREFIX/bin/wadb` (`@tv` alias bound to `CloudTV518`; pass `@tv` as `args[0]`, use `WADB_WAIT=15 wadb @tv ...`).
- **Target:** Aisen `A43FDS963` (India, Cloud TV UI), board `TP.SK518D.PB802` (`SK518`), SoC `mt5862` (4x Cortex-A53 `armv7l`, `Mali-G31MP2`), panel `HV430FHB-F90` (BOE ADS/IPS LCD), Android `9.0` (`PPR2.180905.006.A1`, `userdebug`), Linux `4.9.118+`, firmware `20220604_082743`, upgrade image `allupgrade518_8GB_1GB_ref75.bin`, 899 MB RAM (+500 MB `zram0`), 8 GB eMMC, Widevine `L1`.
- **External Pins / Backups:** Local pre-reset full backup at `~/aisen-tv-backups/pre-reset/` (`2.8G`, `SHA256SUMS.all.txt`, `36/36` OK, strictly outside git; never commit dumps, SN, MACs, burned keys, or LAN IPs).

## Locked Plan & Invariants
- **Root:** Native `adb root` via `wadb @tv root` (`uid=0`, `u:r:xu:s0`) — no `boot`/`recovery` flashing.
- **Safety:** Reversible user-space changes only (`pm disable-user` / `pm uninstall --user 0`); keep `/system` and `/vendor` read-only unless a verified USB firmware recovery fallback exists. Never touch core CVTE/MediaTek TV HAL, input, settings, `FallbackHome` (`com.example.user.myapplication`), or factory menu packages. Never write `0` to `/sys/class/backlight/backlight/brightness` (drops panel VCC GPIO 7 without restoring it).
- **Factory Menu:** `MENU + 1147` (keep `UART DEBUG`, `SAVE LOGCAT`, `BLUETOOTH DEBUG` OFF; avoid `SHIPPING INIT`, `BOARD INIT`, `SW UPGRADE`).
- **Debloat / Launcher / Suite:** `org.cosinus.launchertv/.Launcher` (`LauncherTV v2.0.2`) is default HOME; 19 bloat/ad/assistant packages reversibly disabled; installed native `armeabi-v7a` suite: `SmartTube` (`32.99s`), `NOVA Video Player` (`v6.6.16`), `Material Files` (`v1.7.5`); TV browser skipped (stock WebView is Chrome `66.0.3359.158`).
- **IR Profile:** Build from verified `/vendor/tvconfig/config/ir_config.ini` (NEC `0x01`, header `0x4040`; optional safe factory-menu key from `0x8890`, excluding reset keys).
- **Linux Runtime (Phase 4):** Conditional Go for minimal headless `armv7` Alpine via static `ruri` (recommended) or plain `/system/bin/chroot` (no Termux needed on TV).

## Key Paths & Assets
- `$PREFIX/bin/wadb` & `~/.config/wadb/state.json`: Termux wireless ADB tool (`@tv` alias).
- `~/aisen-tv-backups/pre-reset/SHA256SUMS.all.txt`: verified pre-reset backup manifest (`36/36`, local only).
- `/vendor/tvconfig/config/ir_config.ini` & `/vendor/usr/keylayout/Vendor_3697_Product_0001.kl`: stock TV IR tables.

## Decisions & Dead Ends (do not retry failed paths)
| Decision | Why (with evidence) | Dead Ends Ruled Out |
| --- | --- | --- |
| Native `adb root` + `wadb @tv` | `userdebug`, `ro.debuggable=1`, `ro.adb.secure=0`; `persist.service.adb.enable=1` + port `5555` survive reboot & Factory Data Reset | `APatch`/`KernelPatch` (`armv7l`); GhostLock/Sesame; Magisk `boot`/`recovery` `dd` (no verified USB `.bin`) |
| `LauncherTV v2.0.2` + reversible debloat + native suite | Pure Java/C++ (`LauncherTV`, `SmartTube`, `NOVA`, `Material Files`); 19 bloat packages disabled; `+58 MB` avail RAM post-reboot; `/data` `272M`/`3.2G` (`9%`) | `/system`/`/vendor` APK deletion; Flutter/AI launchers; TV browser (stock WebView is Chrome `66.0.3359.158`); disabling `FallbackHome` |
| NEC `0x4040` IR profile | Verified in `/vendor/tvconfig/config/ir_config.ini` | Guessing generic TV IR databases |
| `ruri` or plain `chroot` (Alpine `armv7`) | Kernel has `mnt`/`uts`/`ipc`/`cgroup`, `SECCOMP`, `LOOP`, `EXT4`, `SQUASHFS`, `DEVTMPFS`; no Termux needed on TV | `Droidspaces`, `LXC`, Docker (lacks `PID_NS`, `NET_NS`, `USER_NS`, `SYSVIPC`, `VETH`, `OVERLAY_FS`, `MEMCG`) |
| Avoid backlight sysfs node | Writing `0` cuts both BL GPIO 201 and VCC GPIO 7; writing `1` leaves VCC off | `/sys/class/backlight/backlight/brightness` and `/sys/class/gpio/gpio201/value` (no-op) |

## Active Findings / Open Items (VERIFIED vs. HYPOTHESIS)
- **VERIFIED:** `36/36` pre-reset local backups (`2.8G`); Factory Data Reset preserved `ADB ENABLE` + TCP `5555`; `LauncherTV v2.0.2` persists as default HOME across reboot; 19 bloat packages disabled; post-reboot RAM `725 MB` used / `173 MB` avail (`+58 MB` vs `115 MB` post-reset stock), `zram0` `51 MB`; HDMI/Settings/`MENU + 1147` intact; native suite installed (`SmartTube 32.99s`, `NOVA v6.6.16`, `Material Files v1.7.5`, `/data` `272M` / `9%`); stock `com.android.webview` is `66.0.3359.158`.
- **HYPOTHESIS:** Exact scan code for `TV_INPUT` / Source button (Phase 3); whether a clean backlight-only toggle exists via `/dev/mik!pwm` or CVTE HAL (Phase 4).

## Milestones & Log
- [x] Phase 0: Research & Feasibility Gate (Go/No-Go)
- [x] Phase 1: Backup/Recovery & Root Setup
- [x] Phase 2: Debloat & Clean Launcher
- [ ] Phase 3: Clean OnePlus 12 IR Remote Profile
- [ ] Phase 4: Optional Linux/Server Experimentation (`ruri` / `chroot` headless Alpine `armv7`)
- [ ] Final Phase: Verification, Audit & Wrap-up
- 2026-12-23: Phase 0 & 1 complete; Phase 2 complete (Factory Data Reset, `LauncherTV v2.0.2`, 19 bloat packages disabled, `+58 MB` RAM, native `SmartTube`/`NOVA`/`Material Files` suite installed).
