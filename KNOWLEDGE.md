# KNOWLEDGE.md — aisen-tv (Verified Technical Specs)

## §1 Hardware & OS Specs (VERIFIED 2026-12-23)
- **Retail Model / Board / Panel:** Aisen `A43FDS963` (FHD Smart TV, 2x HDMI, 2x USB, Bluetooth), board `TP.SK518D.PB802` (`ro.product.board=SK518`, model `CloudTV518`), panel `HV430FHB-F90` (43" BOE ADS/IPS LCD, not OLED).
- **SoC / CPU / GPU:** `mt5862` (4x ARM Cortex-A53 `0xd03`, running 32-bit `armv7l` / `armeabi-v7a,armeabi`), `Mali-G31MP2`.
- **Kernel:** `Linux localhost 4.9.118+ #1 SMP PREEMPT Sat Jun 4 08:45:01 CST 2022 armv7l`.
- **Android Build:** Android `9.0`, `mt5862-userdebug 9 PPR2.180905.006.A1 TVOS-04.16.031.01.12 dev-keys`, firmware `20220604_082743`, upgrade filename `allupgrade518_8GB_1GB_ref75.bin`.
- **Security / Boot / ADB:** `ro.build.type=userdebug`, `ro.debuggable=1`, `ro.secure=1`, `ro.adb.secure=0`, `persist.adb.tcp.port=5555`, `persist.service.adb.enable=1`, `ro.boot.verifiedbootstate=orange`, cmdline `SECURITY=OFF`, `tee_mode=optee`, SELinux `Enforcing`, `adb root` shell runs as `uid=0(root)` in `u:r:xu:s0`.
- **Memory & Storage:** 899 MB RAM (baseline 777 MB used excl. buffers/cache, 121 MB available), 500 MB `/dev/block/zram0` swap (101 MB used). Storage: `/data` (`mmcblk0p33`) 3.2G (1.4G free), `/cache` (`mmcblk0p29`) 870M (868M free), `/` (`mmcblk0p28`, `ro`) 1.1G, `/vendor` (`mmcblk0p30`, `ro`) 0.9G, `/vendor/tvconfig` (`mmcblk0p5`, `rw`) 27M, `/vendor/tvcertificate` (`mmcblk0p3`, `rw`) 3.8M.
- **Backlight & LED Hardware Quirk (VERIFIED):** Writing `0` to `/sys/class/backlight/backlight/brightness` (or `4` to `bl_power`) triggers `pwm_backlight_update_status` to turn off both backlight (`GPIO 201`) and panel VCC (`GPIO 7`), whereas writing `1` only re-enables `GPIO 201` (display stays dark until standby/reboot). Standard `/sys/class/gpio/gpio201/value` writes do not toggle the backlight; `Board.h` maps `PANEL_CTL=PAD_SAR2` and `INV_CTL=PAD_GPIO0_PM` via MStar `/dev/mik!gpio` / `/dev/mik!pwm`. Front LED: `/sys/class/panel_led/led_ctrl` (`0`=red, `1`=green, `2`=IR).

## §2 Partition Map & Backup Targets (`/dev/block/platform/mstar_mci.0/by-name`)
`MMCBLK0_READ_OK=1` verified via `adb root`. Keep all dumps strictly local outside git (contain burned HDCP/Widevine keys, MACs, SN).
- **Phase 1 Full Local Backup (VERIFIED 2026-12-23):** Stored at `~/aisen-tv-backups/pre-reset/` (`2.8G`, `SHA256SUMS.all.txt`, `36/36` OK, TV-vs-local SHA256 verified):
  - Core/Key/Calibration/Boot (16): `MBOOT` (`p1`, 5M), `MPOOL` (`p2`, 3M), `tvcertificate` (`p3`, 8M), `eeprom_a` (`p4`, 1M), `tvconfig` (`p5`, 32M), `misc` (`p7`, 512K), `recovery` (`p8`, 32M), `boot` (`p9`, 32M), `optee` (`p10`, 6M), `armfw` (`p11`, 64K), `RTPM` (`p12`, 256K), `dtb` (`p13`, 1M), `frc` (`p14`, 1M), `vbmeta_a` (`p19`, 1M), `factorydata` (`p27`, 8M), `factory_a` (`p32`, 5M).
  - Additional/Support (12): `linux_rootfs_a` (`p15`, 87M, MediaTek read-only squashfs TV middleware), `basic_a` (`p16`, 1M), `3rd_a` (`p17`, 25M), `3rd_rw` (`p18`, 153M), `ciplus` (`p20`, 1M), `dvbsdb_a` (`p21`, 1M), `cha` (`p22`, 1M), `chb` (`p23`, 1M), `upgrade` (`p24`, 1M), `schedpvr` (`p25`, 1M), `odm_a` (`p26`, 1M), `tvservice` (`p31`, 143M).
  - Full OS Images (2): `system` (`p28`, 1.25G), `vendor` (`p30`, 1.05G).
  - Raw eMMC Boot & GPT (3): `mmcblk0boot0` (4M), `mmcblk0boot1` (4M), `mmcblk0_head_1m.img` (1M).
  - Logical FS Tarballs (3): `fs/tvconfig.tar.gz` (507 entries), `fs/tvcertificate.tar.gz` (11 entries), `fs/factory.tar.gz` (5 entries).
- **Intentionally Skipped / Hardware-Sealed:** `cache` (`p29`, 921M), `userdata` (`p33`, 3.51G), and hardware-sealed `mmcblk0rpmb` (512K, unreadable via `dd`).

## §3 Packages & RAM Baseline (VERIFIED 2026-12-23, Phase 2 Complete)
- **Replacement Launcher:** `org.cosinus.launchertv/.Launcher` (`alescdb/LauncherTV` v2.0.2, pure Java, `2.04 MB` APK, upstream SHA256 verified, default HOME across reboot, `107.3 MB` RSS vs `160.7 MB` CloudWalker launcher).
- **Installed Native App Suite (`armeabi-v7a`, `/data` `272M`/`3.2G`, `9%`):** `org.smarttube.stable` (`32.99s`), `org.courville.nova` (`v6.6.16`), `me.zhanghai.android.files` (`v1.7.5`). TV browser skipped (`com.android.webview` is Chrome `66.0.3359.158`).
- **Reversibly Disabled (`pm disable-user --user 0`, 19 packages):** `tv.cloudwalker.cwnxt.launcher.com`, `tv.cloudwalker.market`, `tv.cloudwalker.cloudwalkeruniverse`, `tv.cloudwalker.search`, `tv.cloudwalker.updater`, `tv.cloudwalker.apiservice`, `com.cvte.ad.spider`, `com.stark.store`, `fusion.android.tv.demo`, `com.mediatek.bootvideo`, `com.cvte.tv.pictorial`, `com.mstar.android.media.tests`, `com.android.browser`, `com.cvte.tv.steward` (`TvAssistant`), `com.cvte.tv.burn`, `com.cvte.tv.remotedebug`, `com.cvte.tv.systemupgrade`, `com.google.android.leanbacklauncher.partnercustomizer`, `com.android.providers.calendar`.
- **DO NOT DISABLE (Core TV / Input / Settings / Factory / Boot):** `com.cvte.tv.setting`, `com.cvte.tv.api.impl`, `com.cvte.tv.globalui`, `com.cvte.tvservice`, `com.cvte.tv.ucservice`, `com.cvte.settings`, `com.cvte.fac.menu`, `com.cvte.factory.service`, `com.cvte.tv.media`, `com.mediatek.tvinput`, `com.mediatek.tvinputservice.arbitratorservice`, `com.android.providers.tv`, `com.android.systemui`, `com.android.packageinstaller`, `com.android.webview`, `com.android.inputmethod.latin`, `com.example.user.myapplication` (`FallbackHome`, `mPriority=-1000`).
- **Before/After RAM & Storage Baseline (899 MB RAM + 500 MB `zram0`):**
  - Pre-reset stock: `729 MB` used / `169 MB` avail, `zram0` `64 MB`, `/data` `1.8G` (`56%`).
  - Post-reset stock: `783 MB` used / `115 MB` avail, `zram0` `60 MB`, `/data` `92M` (`3%`).
  - Post-debloat reboot: `725 MB` used / `173 MB` avail (`+58 MB` vs post-reset stock), `zram0` `51 MB` (`-9 MB`), `/data` `96M` (`3%`, `272M` / `9%` after app suite).

## §4 IR Protocol & Keymaps (VERIFIED from `/vendor/tvconfig/config/ir_config.ini`)
- **Receiver:** `/dev/input/event0` (`MStar Smart TV IR Receiver`, Bus `0018`, Vendor `3697`, Product `0001`), keylayout `/vendor/usr/keylayout/Vendor_3697_Product_0001.kl`, sysfs `/sys/devices/ir/`.
- **Protocol:** `0x01` (`IR_PRO_NEC`, standard 38 kHz NEC).
- **Primary User Remote (`KIR_IR1`, `MIR_IR1`, `PIR_IR1_POWER_1`), Header `0x4040`:**
  - Power/Nav: `POWER=0x000a`, `UP=0x000b`, `DOWN=0x000e`, `LEFT=0x0010`, `RIGHT=0x0011`, `ENTER=0x000d`, `BACK=0x0040`, `HOME=0x001a`, `MENU=0x0042`, `INFO=0x0018`, `IR_MOUSE=0x0000`
  - Vol/Ch: `VOLUMEUP=0x0015`, `VOLUMEDOWN=0x001c`, `MUTE=0x000f`, `CHANNELUP=0x001f`, `CHANNELDOWN=0x001e`, `CHANNEL_LIST=0x001d`
  - Digits: `0=0x0045`, `1=0x0001`..`9=0x0009`
  - Media/Extras: `MEDIA=0x0043`, `PLAY=0x0013`, `PAUSE=0x001b`, `STOP=0x0014`, `PREVIOUS=0x0053`, `NEXT=0x005b`, `REWIND=0x0057`, `FASTFORWARD=0x0054`, `AUDIO=0x0016`, `CAMERA=0x0047`, `ZOOM=0x0019`
  - Custom/Quick keys (verify Source/Input mapping in Phase 3): `USER_DEF_FUNCTION4=0x0041`, `QUICK_START1=0x005c`, `QUICK_START2=0x0046`, `QUICK_START3=0x0012`, `QUICK_START4=0x005d`, `QUICK_START6=0x005f`, `QUICK_START8=0x005e`, `QUICK_START9=0x0049`, `QUICK_START10=0x000c` / `0x0044`.
- **Factory Remote (`KIR_IRFAC`, `MIR_IRFAC`, `PIR_IRFAC_POWER_1`), Header `0x8890`:**
  - Useful safe codes: `POWER=0x0001`, `FACAPI_CVTE_MENU_SHOW=0x0018`, `MENU=0x0046`, `BACK=0x004a`, `HOME=0x0059`, `EPG=0x004d`, `SUBTITLE=0x000c`, `RED=0x001d`, `GREEN=0x001e`, `YELLOW=0x001f`, `BLUE=0x001c`.
  - **NEVER expose in daily remote:** `FACAPI_CVTE_RESET_F1=0x0008`, `FACAPI_CVTE_AGING=0x000b`, `CVT_FAC_AUTO_ADJUST=0x0054`.

## §5 Kernel & Linux Container Features (VERIFIED 2026-12-23)
- **Architecture:** 32-bit `armv7l` (`armeabi-v7a`) -> `APatch` / `KernelPatch` is a hard **No-Go** (requires `aarch64` kernel).
- **`/proc/config.gz` Present:** `CONFIG_NAMESPACES`, `CONFIG_UTS_NS`, `CONFIG_IPC_NS`, `CONFIG_POSIX_MQUEUE`, `CONFIG_CGROUPS`, `CONFIG_CGROUP_FREEZER`, `CONFIG_CGROUP_CPUACCT`, `CONFIG_SECCOMP`, `CONFIG_SECCOMP_FILTER`, `CONFIG_DEVTMPFS`, `CONFIG_TMPFS`, `CONFIG_BRIDGE`, `CONFIG_NETFILTER_XT_MATCH_CONNTRACK`, `CONFIG_NETFILTER_XT_MATCH_STATE`, `CONFIG_BPF_SYSCALL`, `CONFIG_ZRAM`, `CONFIG_BLK_DEV_LOOP`, `CONFIG_EXT4_FS`, `CONFIG_FUSE_FS`, `CONFIG_SQUASHFS`, `CONFIG_MODULES`, `CONFIG_MODULE_UNLOAD`, `CONFIG_MODVERSIONS`, `CONFIG_KALLSYMS`.
- **Runtime Namespaces (`/proc/self/ns/`):** `mnt`, `uts`, `ipc`, `cgroup` ONLY. **Missing:** `PID_NS`, `NET_NS`, `USER_NS`, `SYSVIPC`, `VETH`, `OVERLAY_FS`, `MEMCG` -> `Droidspaces` and `LXC` are **No-Go**.
- **Modules:** 21 vendor `.ko` modules loaded from `/vendor/lib/modules` (`utpa2k`, `mik`, `dtv_driver`, `mali_kbase`, `8723du`, etc.); `CONFIG_MODVERSIONS=y` makes custom `.ko` injection impractical without exact vendor headers/`Module.symvers`, and LKMs cannot add missing core namespaces.
- **Built-in Tools & Filesystems:** `/system/bin/chroot`, `/system/bin/mount`, `/system/bin/losetup`, `/system/bin/busybox` (`v1.19.2`); `ext2/3/4`, `squashfs`, `vfat`, `ntfs`, `cifs`, `fuse`, `tmpfs`, `cgroup`, `cgroup2`.
- **Phase 4 Target:** Minimal headless Alpine Linux `armv7` minirootfs using static `armv7`/`armhf` `ruri` (recommended: supports default chroot mode, `--set-flag no_pid_ns`, and clean `ruri -U` unmount) or plain `/system/bin/chroot` fallback.

## §6 Root & Wireless ADB Workflow (VERIFIED 2026-12-23)
- **`wadb` Alias:** `@tv` bound to `CloudTV518` (`wadb alias tv peer`). `wadb` parses the target alias as `args[0]`, so invoke `wadb @tv <adb-args...>` or `WADB_WAIT=15 wadb @tv ...` (never place `--wait` before `@tv`).
- **Root Elevation:** After boot, `adbd` starts as `uid=2000(shell)`. Run `wadb @tv root` (restarts `adbd` as `uid=0(root)` in `u:r:xu:s0`), wait ~2s, then run `wadb @tv shell ...`.
- **Reboot Persistence:** `adb reboot` shuts down Android and parks the board in Standby (red LED). Waking with Power preserves `persist.service.adb.enable=1` and `persist.adb.tcp.port=5555` without re-entering `MENU + 1147` (a full Android Settings Factory Data Reset will likely clear Wi-Fi/ADB and require re-enabling once).
