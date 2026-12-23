# STATE.md — aisen-tv
Active Phase: Phase 0 — Research & Feasibility Gate (stop before Phase 1)
Next: Inspect existing Termux `wadb` script and establish live ADB access to the TV to probe SoC, kernel, SELinux, partition layout, `adbd`/root status, stock IR config, and backup/recovery feasibility.
Stop When: Live TV probes + primary-source research produce a Go/No-Go verdict covering root path, backup/recovery safety, debloat/launcher feasibility, IR profile source, and whether Linux/`chroot`/Alpine is viable on 1GB/8GB.

## Setup, Target & Pins
- **Workspace:** `~/aisen-tv` (`https://github.com/cozmicat123/aisen-tv`, `main`, public)
- **Pack output:** `/sdcard/Download/pack-aisen-tv.txt` (via `./pack.sh`; excludes `KNOWLEDGE.md`)
- **KNOWLEDGE.md Index (read on demand):** `<none yet — add §1..§N if deep specs outgrow STATE.md>`
- **Host:** OnePlus 12 (`CPH2573`), unrooted YAAP, IR blaster, Termux-only, no PC; existing `wadb` script in Termux (path/contents `UNKNOWN` until Phase 0).
- **Target:** Aisen TV (India, Cloud TV UI), board `TP.SK518D.PB802`, panel `HV430FHB-F90`, Android `9.0`, firmware `20220604_082743`, upgrade image name `allupgrade518_8GB_1GB_ref75.bin`, 4-core CPU, `Mali-G31MP2`, 1GB RAM / 8GB storage (`1.28GB/8GB` free shown), Widevine `L1`, Factory Debug `ADB ENABLE: ON`.
- **External Pins / Backups:** `UNKNOWN` (no firmware dump or partition backup yet).

## Locked Plan & Invariants
- `<pending Phase 0 Go verdict>`

## Key Paths & Assets
- `wadb` (Termux): existing wireless ADB helper script (inspect in Phase 0; exact path `UNKNOWN`).

## Decisions & Dead Ends (do not retry failed paths)
| Decision | Why (with evidence) | Dead Ends Ruled Out |
| --- | --- | --- |
| `<none yet>` | `<pending Phase 0>` | `<none yet>` |

## Active Findings / Open Items (VERIFIED vs. HYPOTHESIS)
- **VERIFIED (factory/settings photos):** Board `TP.SK518D.PB802`, panel `HV430FHB-F90`, Android `9.0`, firmware `20220604_082743`, upgrade filename `allupgrade518_8GB_1GB_ref75.bin`, 1GB RAM / 8GB storage, `Mali-G31MP2`, `ADB ENABLE: ON`, `UART DEBUG: OFF`, `SW UPGRADE` present in Factory Menu.
- **HYPOTHESIS:** Root method (`adb root`, Magisk, exploit, firmware patch, or other), IR codes/app format, and `chroot`/Alpine viability are undecided until Phase 0 probes and primary-source research.

## Milestones & Log
- [ ] Phase 0: Research & Feasibility Gate (Go/No-Go)
- [ ] Phase 1: Backup/Recovery & Root Setup
- [ ] Phase 2: Debloat & Clean Launcher
- [ ] Phase 3: Clean OnePlus 12 IR Remote Profile
- [ ] Phase 4: Optional Linux/Server Experimentation (if Go in Phase 0)
- [ ] Final Phase: Verification, Audit & Wrap-up
- 2026-12-23: Workspace initialized.
