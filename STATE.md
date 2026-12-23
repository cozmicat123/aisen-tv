# STATE.md — aisen-tv
Active Phase: Phase 1 — Backup/Recovery & Root Setup
Next: Register a local `wadb` alias for the TV, verify whether `ADB ENABLE` persists across a reboot, and pull local (non-repo) SHA256-verified backups of critical partitions and `/vendor/tvconfig` + `/vendor/tvcertificate`.
Stop When: Critical partition and config backups are verified locally (with SHA256 manifest, excluded from git), reboot/ADB persistence behavior is verified, and `adb root` access workflow via `wadb` is documented.

## Setup, Target & Pins
- **Workspace:** `~/aisen-tv` (`https://github.com/cozmicat123/aisen-tv`, `main`, public)
- **Pack output:** `/sdcard/Download/pack-aisen-tv.txt` (via `./pack.sh`; excludes `KNOWLEDGE.md`)
- **KNOWLEDGE.md Index (read on demand):** `§1 Hardware & OS Specs`, `§2 Partition Map & Backup Targets`, `§3 Packages & RAM Baseline`, `§4 IR Protocol & Keymaps`, `§5 Kernel & chroot Features`
- **Host:** OnePlus 12 (`CPH2573`), unrooted YAAP, IR blaster, Termux-only, no PC; `$PREFIX/bin/wadb` (1174-line Python 3 self-healing wireless ADB manager, config at `~/.config/wadb/state.json`).
- **Target:** Aisen TV (India, Cloud TV UI), board `TP.SK518D.PB802` (`SK518`), SoC `mt5862` (4x Cortex-A53 `armv7l`, `Mali-G31MP2`), panel `HV430FHB-F90`, Android `9.0` (`PPR2.180905.006.A1`, `userdebug`), Linux `4.9.118+`, firmware `20220604_082743`, upgrade image `allupgrade518_8GB_1GB_ref75.bin`, 899 MB RAM (+500 MB `zram0`), 8 GB eMMC (1.4 GB free `/data`, 868 MB free `/cache`), Widevine `L1`.
- **External Pins / Backups:** Pending Phase 1 local backup pull (never commit dumps, SN, MACs, burned keys, or LAN IPs).

## Locked Plan & Invariants
- **Root:** Native `adb root` (`uid=0`, `u:r:xu:s0`) — no `boot`/`recovery` flashing.
- **Safety:** Reversible user-space changes only (`pm disable-user` / `pm uninstall --user 0`); keep `/system` and `/vendor` read-only unless a verified USB firmware recovery fallback exists. Never touch core CVTE/MediaTek TV HAL, input, settings, or factory menu packages.
- **Factory Menu:** `MENU + 1147` (keep `UART DEBUG`, `SAVE LOGCAT`, `BLUETOOTH DEBUG` OFF; avoid `SHIPPING INIT`, `BOARD INIT`, `SW UPGRADE`).
- **Debloat / Launcher:** Install and test replacement launcher before disabling `tv.cloudwalker.cwnxt.launcher.com`.
- **IR Profile:** Build from verified `/vendor/tvconfig/config/ir_config.ini` (NEC `0x01`, header `0x4040`; optional safe factory-menu key from `0x8890`, excluding reset keys).
- **Linux/`chroot`:** Conditional Go for minimal headless `armv7` Alpine `chroot` after Phase 2 debloat.

## Key Paths & Assets
- `$PREFIX/bin/wadb` & `~/.config/wadb/state.json`: local Termux wireless ADB tool & device aliases.
- `/vendor/tvconfig/config/ir_config.ini` & `/vendor/usr/keylayout/Vendor_3697_Product_0001.kl`: stock TV IR tables.
- `/dev/block/by-name/`: eMMC partition symlinks (`MMCBLK0_READ_OK=1`).

## Decisions & Dead Ends (do not retry failed paths)
| Decision | Why (with evidence) | Dead Ends Ruled Out |
| --- | --- | --- |
| Use native `adb root` | `userdebug`, `ro.debuggable=1`, `ro.adb.secure=0`; `adb root` grants `uid=0` (`u:r:xu:s0`) with minimal risk | GhostLock / Sesame (`CVE-2026-43499`: needs Android 12+, `arm64-v8a`, GKI 5.10-6.12); direct Magisk `dd` of `boot`/`recovery` (deferred: bootloop risk without verified USB `.bin` recovery) |
| Reversible userspace debloat | `/system` and `/vendor` are `ro`; CloudWalker launcher uses 173 MB RSS | Direct `/system`/`/vendor` APK deletion |
| NEC `0x4040` IR profile | Verified in `/vendor/tvconfig/config/ir_config.ini` | Guessing generic TV IR databases |
| Conditional Go for Alpine `chroot` | Kernel 4.9.118+ has `NAMESPACES`, `CGROUPS`, `SECCOMP`, `LOOP`, `EXT4`, `SQUASHFS`, `ZRAM`, `chroot` | Docker / heavy server workloads on 899 MB RAM |

## Active Findings / Open Items (VERIFIED vs. HYPOTHESIS)
- **VERIFIED:** `adb root` works over TCP `5555`; `MMCBLK0_READ_OK=1`; `verifiedbootstate=orange`; `SECURITY=OFF`; SELinux `Enforcing` (`u:r:xu:s0`); full IR keymap extracted; `tv.cloudwalker.cwnxt.launcher.com` uses 173 MB RSS; `wadb` supports aliases and TCP `5555`.
- **HYPOTHESIS:** Whether `ADB ENABLE` / `persist.service.adb.enable=1` survives cold reboot and standby (test in Phase 1); exact scan code for `TV_INPUT` / Source button (verify in Phase 3).

## Milestones & Log
- [x] Phase 0: Research & Feasibility Gate (Go/No-Go)
- [ ] Phase 1: Backup/Recovery & Root Setup
- [ ] Phase 2: Debloat & Clean Launcher
- [ ] Phase 3: Clean OnePlus 12 IR Remote Profile
- [ ] Phase 4: Optional Linux/Server Experimentation (Conditional Go: headless Alpine `armv7`)
- [ ] Final Phase: Verification, Audit & Wrap-up
- 2026-12-23: Workspace initialized; Phase 0 probes completed and Go/No-Go verdict locked.
