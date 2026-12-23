# STATE.md — aisen-tv
Active Phase: Phase 2 — Debloat & Clean Launcher
Next: Decide whether to run a clean Android Settings Factory Data Reset first (never MENU+1147 SHIPPING/BOARD INIT) and re-verify `wadb @tv` + `adb root`, then install and test a lightweight replacement launcher before reversibly disabling CloudWalker and OEM bloat packages.
Stop When: Replacement launcher is verified as default HOME across a reboot, unwanted bloat/ad packages are reversibly disabled for user 0, core TV/HDMI/Settings/Factory Menu functions remain intact, and before/after RAM baseline is recorded.

## Setup, Target & Pins
- **Workspace:** `~/aisen-tv` (`https://github.com/cozmicat123/aisen-tv`, `main`, public)
- **Pack output:** `/sdcard/Download/pack-aisen-tv.txt` (via `./pack.sh`; excludes `KNOWLEDGE.md`)
- **KNOWLEDGE.md Index (read on demand):** `§1 Hardware & OS Specs`, `§2 Partition Map & Backup Targets`, `§3 Packages & RAM Baseline`, `§4 IR Protocol & Keymaps`, `§5 Kernel & Linux Container Features`, `§6 Root & Wireless ADB Workflow`
- **Host:** OnePlus 12 (`CPH2573`), unrooted YAAP, IR blaster, Termux-only, no PC; `$PREFIX/bin/wadb` (`@tv` alias bound to `CloudTV518`; pass `@tv` as `args[0]`, use `WADB_WAIT=15 wadb @tv ...`).
- **Target:** Aisen `A43FDS963` (India, Cloud TV UI), board `TP.SK518D.PB802` (`SK518`), SoC `mt5862` (4x Cortex-A53 `armv7l`, `Mali-G31MP2`), panel `HV430FHB-F90` (BOE ADS/IPS LCD), Android `9.0` (`PPR2.180905.006.A1`, `userdebug`), Linux `4.9.118+`, firmware `20220604_082743`, upgrade image `allupgrade518_8GB_1GB_ref75.bin`, 899 MB RAM (+500 MB `zram0`), 8 GB eMMC, Widevine `L1`.
- **External Pins / Backups:** Local pre-reset full backup at `~/aisen-tv-backups/pre-reset/` (`2.8G`, `SHA256SUMS.all.txt`, `36/36` OK, strictly outside git; never commit dumps, SN, MACs, burned keys, or LAN IPs).

## Locked Plan & Invariants
- **Root:** Native `adb root` via `wadb @tv root` (`uid=0`, `u:r:xu:s0`) — no `boot`/`recovery` flashing.
- **Safety:** Reversible user-space changes only (`pm disable-user` / `pm uninstall --user 0`); keep `/system` and `/vendor` read-only unless a verified USB firmware recovery fallback exists. Never touch core CVTE/MediaTek TV HAL, input, settings, or factory menu packages. Never write `0` to `/sys/class/backlight/backlight/brightness` (drops panel VCC GPIO 7 without restoring it).
- **Factory Menu:** `MENU + 1147` (keep `UART DEBUG`, `SAVE LOGCAT`, `BLUETOOTH DEBUG` OFF; avoid `SHIPPING INIT`, `BOARD INIT`, `SW UPGRADE`).
- **Debloat / Launcher:** Install and test replacement launcher before disabling `tv.cloudwalker.cwnxt.launcher.com`.
- **IR Profile:** Build from verified `/vendor/tvconfig/config/ir_config.ini` (NEC `0x01`, header `0x4040`; optional safe factory-menu key from `0x8890`, excluding reset keys).
- **Linux Runtime (Phase 4):** Conditional Go for minimal headless `armv7` Alpine via static `ruri` (recommended) or plain `/system/bin/chroot` after Phase 2 debloat.

## Key Paths & Assets
- `$PREFIX/bin/wadb` & `~/.config/wadb/state.json`: Termux wireless ADB tool (`@tv` alias).
- `~/aisen-tv-backups/pre-reset/SHA256SUMS.all.txt`: verified pre-reset backup manifest (`36/36`, local only).
- `/vendor/tvconfig/config/ir_config.ini` & `/vendor/usr/keylayout/Vendor_3697_Product_0001.kl`: stock TV IR tables.

## Decisions & Dead Ends (do not retry failed paths)
| Decision | Why (with evidence) | Dead Ends Ruled Out |
| --- | --- | --- |
| Native `adb root` + `wadb @tv` | `userdebug`, `ro.debuggable=1`, `ro.adb.secure=0`; `persist.service.adb.enable=1` + port `5555` survive reboot | `APatch`/`KernelPatch` (`armv7l` kernel, needs `aarch64`); GhostLock/Sesame (Android 12+/arm64/GKI); Magisk `boot`/`recovery` `dd` (bootloop risk without verified USB `.bin`) |
| Reversible userspace debloat | `/system` and `/vendor` are `ro`; CloudWalker launcher uses 173 MB RSS; stock ROM preserves CVTE TV HAL | Direct `/system`/`/vendor` APK deletion; custom kernel/ROM/GSI/LKM (`MODVERSIONS`, no board kernel source, breaks CVTE TV stack) |
| NEC `0x4040` IR profile | Verified in `/vendor/tvconfig/config/ir_config.ini` | Guessing generic TV IR databases |
| `ruri` or plain `chroot` (Alpine `armv7`) | Kernel has `mnt`/`uts`/`ipc`/`cgroup`, `SECCOMP`, `LOOP`, `EXT4`, `SQUASHFS`, `DEVTMPFS` | `Droidspaces`, `LXC`, Docker (kernel lacks `PID_NS`, `NET_NS`, `USER_NS`, `SYSVIPC`, `VETH`, `OVERLAY_FS`, `MEMCG`) |
| Avoid backlight sysfs node | Writing `0` cuts both BL GPIO 201 and VCC GPIO 7; writing `1` leaves VCC off | `/sys/class/backlight/backlight/brightness` and `/sys/class/gpio/gpio201/value` (no-op) |

## Active Findings / Open Items (VERIFIED vs. HYPOTHESIS)
- **VERIFIED:** `36/36` pre-reset local backups (`2.8G`, all 30 non-`userdata`/`cache` partitions + `boot0`/`boot1` + GPT + `tvconfig`/`tvcertificate`/`factory` tarballs); `ADB ENABLE` + TCP `5555` survive reboot (`adb reboot` parks in Standby, Power wakes cleanly); `wadb @tv` works when `@tv` is `args[0]`; `armv7l` kernel lacks `PID_NS`/`SYSVIPC`/`NET_NS`; `linux_rootfs_a` is MediaTek read-only TV middleware.
- **HYPOTHESIS:** Android Settings Factory Data Reset likely clears Wi-Fi and `ADB ENABLE` (re-enable via `MENU + 1147` if reset is run in Phase 2); exact scan code for `TV_INPUT` / Source button (Phase 3); whether a clean backlight-only toggle exists via `/dev/mik!pwm` or CVTE HAL (Phase 4).

## Milestones & Log
- [x] Phase 0: Research & Feasibility Gate (Go/No-Go)
- [x] Phase 1: Backup/Recovery & Root Setup
- [ ] Phase 2: Debloat & Clean Launcher
- [ ] Phase 3: Clean OnePlus 12 IR Remote Profile
- [ ] Phase 4: Optional Linux/Server Experimentation (`ruri` / `chroot` headless Alpine `armv7`)
- [ ] Final Phase: Verification, Audit & Wrap-up
- 2026-12-23: Phase 0 complete; Phase 1 complete (`36/36` SHA256 backups, reboot ADB persistence, `@tv` alias, kernel/container & backlight hardware audits).
