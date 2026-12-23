# KNOWLEDGE.md — aisen-tv (Verified Technical Specs)

## §1 Hardware & OS Specs (VERIFIED 2026-12-23)
- **Board / Model:** `TP.SK518D.PB802` (`ro.product.board=SK518`, model `CloudTV518`, panel `HV430FHB-F90`).
- **SoC / CPU / GPU:** `mt5862` (4x ARM Cortex-A53 `0xd03`, running 32-bit `armv7l` / `armeabi-v7a,armeabi`), `Mali-G31MP2`.
- **Kernel:** `Linux localhost 4.9.118+ #1 SMP PREEMPT Sat Jun 4 08:45:01 CST 2022 armv7l`.
- **Android Build:** Android `9.0`, `mt5862-userdebug 9 PPR2.180905.006.A1 TVOS-04.16.031.01.12 dev-keys`, firmware `20220604_082743`, upgrade filename `allupgrade518_8GB_1GB_ref75.bin`.
- **Security / Boot / ADB:** `ro.build.type=userdebug`, `ro.debuggable=1`, `ro.secure=1`, `ro.adb.secure=0`, `persist.adb.tcp.port=5555`, `persist.service.adb.enable=1`, `ro.boot.verifiedbootstate=orange`, cmdline `SECURITY=OFF`, `tee_mode=optee`, SELinux `Enforcing`, `adb root` shell runs as `uid=0(root)` in `u:r:xu:s0`.
- **Memory & Storage:** 899 MB RAM (baseline 777 MB used excl. buffers/cache, 121 MB available), 500 MB `/dev/block/zram0` swap (101 MB used). Storage: `/data` (`mmcblk0p33`) 3.2G (1.4G free), `/cache` (`mmcblk0p29`) 870M (868M free), `/` (`mmcblk0p28`, `ro`) 1.1G, `/vendor` (`mmcblk0p30`, `ro`) 0.9G, `/vendor/tvconfig` (`mmcblk0p5`, `rw`) 27M, `/vendor/tvcertificate` (`mmcblk0p3`, `rw`) 3.8M.

## §2 Partition Map & Backup Targets (`/dev/block/platform/mstar_mci.0/by-name`)
`MMCBLK0_READ_OK=1` verified via `adb root`. Keep all dumps strictly local (contain burned HDCP/Widevine keys, MACs, SN).
- **Phase 1 Priority Small Backup Set (~136 MB total):**
  - `MBOOT` (`mmcblk0p1`, 5120 KB), `MPOOL` (`mmcblk0p2`, 3072 KB)
  - `tvcertificate` (`mmcblk0p3`, 8192 KB), `eeprom_a` (`mmcblk0p4`, 1024 KB), `tvconfig` (`mmcblk0p5`, 32768 KB)
  - `misc` (`mmcblk0p7`, 512 KB), `recovery` (`mmcblk0p8`, 32768 KB), `boot` (`mmcblk0p9`, 32768 KB)
  - `optee` (`mmcblk0p10`, 6144 KB), `armfw` (`mmcblk0p11`, 64 KB), `RTPM` (`mmcblk0p12`, 256 KB), `dtb` (`mmcblk0p13`, 1024 KB), `frc` (`mmcblk0p14`, 1024 KB)
  - `vbmeta_a` (`mmcblk0p19`, 1024 KB), `factorydata` (`mmcblk0p27`, 8192 KB), `factory_a` (`mmcblk0p32`, 5120 KB)
  - Plus `mmcblk0boot0` (4096 KB) and `mmcblk0boot1` (4096 KB) if readable.
- **Large / Optional Partitions (skip full dump unless needed):** `system` (`mmcblk0p28`, 1.25 GB), `vendor` (`mmcblk0p30`, 1.05 GB), `tvservice` (`mmcblk0p31`, 143 MB), `linux_rootfs_a` (`mmcblk0p15`, 87 MB), `3rd_a` (`mmcblk0p17`, 25 MB), `3rd_rw` (`mmcblk0p18`, 153 MB), `cache` (`mmcblk0p29`, 921 MB), `userdata` (`mmcblk0p33`, 3.51 GB).

## §3 Packages & RAM Baseline (Phase 2 Input)
- **Active HOME launcher:** `tv.cloudwalker.cwnxt.launcher.com` (`/vendor/app/cw_launcher/cw_launcher.apk`), top RSS consumer at **173,404 KB (~173 MB)**.
- **Candidate Bloat / Ads / Stores (verify & disable reversibly in Phase 2):**
  - CloudWalker: `tv.cloudwalker.cwnxt.launcher.com` (only AFTER replacement launcher works), `tv.cloudwalker.market`, `tv.cloudwalker.cloudwalkeruniverse`, `tv.cloudwalker.search`, `tv.cloudwalker.updater`, `tv.cloudwalker.apiservice`, `tv.cloudwalker.channels`
  - OEM / Ad / Demo: `com.cvte.ad.spider` (`SpiderAd`), `com.stark.store`, `fusion.android.tv.demo` (`RetailDisplay`), `com.mediatek.bootvideo`, `com.cvte.tv.pictorial`, `com.mstar.android.media.tests`
  - Preinstalled/User Streaming (confirm with owner before removing): `in.startv.hotstar`, `in.startv.hotstartvonly`, `com.zee5.aosp`, `com.sonyliv`, `com.amazon.amazonvideo.livingroom`, `com.july.ndtv`, `com.google.android.youtube.tv`, `gaia.app.user`, `com.seraphic.openinet.cvte`
  - Owner Apps to Preserve: `org.smarttube.stable`, `git.artdeell.mjlaunch.debug`, `com.aefyr.sai`, `com.yablio.sendfilestotv`, `com.gannicus.android.filemanager`
- **DO NOT DISABLE (Core TV / Input / Settings / Factory):** `com.cvte.tv.setting`, `com.cvte.tv.api.impl`, `com.cvte.tv.globalui`, `com.cvte.tvservice`, `com.cvte.tv.ucservice`, `com.cvte.settings`, `com.cvte.fac.menu`, `com.cvte.factory.service`, `com.cvte.tv.media`, `com.mediatek.tvinput`, `com.mediatek.tvinputservice.arbitratorservice`, `com.android.providers.tv`, `com.android.systemui`, `com.android.packageinstaller`, `com.android.webview`, `com.android.inputmethod.latin`.
- **Investigate in Phase 2 before touching:** `com.example.user.myapplication` (`/system/app/direc-tboot/direc-tboot.apk`, 56 MB RSS), `com.cvte.tv.burn` (52 MB RSS), `com.cvte.tv.steward`, `com.cvte.tv.remotedebug`, `com.cvte.tv.systemupgrade`.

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

## §5 Kernel & `chroot` Features (VERIFIED)
- `/proc/config.gz` flags: `CONFIG_NAMESPACES=y`, `CONFIG_CGROUPS=y`, `CONFIG_SECCOMP=y`, `CONFIG_ZRAM=y`, `CONFIG_BLK_DEV_LOOP=y`, `CONFIG_EXT4_FS=y`, `CONFIG_FUSE_FS=y`, `CONFIG_SQUASHFS=y`.
- Filesystems: `ext2/3/4`, `squashfs`, `vfat`, `ntfs`, `cifs`, `fuse`, `tmpfs`, `cgroup`, `cgroup2`.
- Built-in binaries: `/system/bin/chroot`, `/system/bin/mount`, `/system/bin/losetup`, `/system/bin/busybox` (`v1.19.2`).
- Target distro if Phase 4 runs: minimal headless Alpine Linux `armv7` minirootfs (prefer ext4 image on USB or `/data/local/alpine` with tight RAM budget after debloat).
