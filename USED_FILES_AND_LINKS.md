# Used Files & Links Manifest

Complete inventory of **every file** and **every upstream link/source** used to build the **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`) PC OS (`akrum-bakrum`)**.

---

## 1. Upstream Sources & Reference Links

| Resource | Link / Identifier | Status | Purpose |
| :--- | :--- | :--- | :--- |
| **CapivaOS PC Vendor UI (source repo)** | https://github.com/mateusseiboth/android_vendor_pc_ui | Referenced | Source overlays/flags & `PcWallpapers` for LineageOS 24 (Android 17) PC port (cannot be compiled from source without full AOSP tree) |
| **CapivaOS build post** | https://www.reddit.com/r/Android/comments/1y5f3fc/ | Referenced | Documents CapivaOS repositories (`android_device_pc_x86_64`, `android_vendor_pc_ui`, `frameworks_base`, `Launcher3`, `Pc*` apps) |
| **CapivaOS base ISO** | Local `downloads/lineageos-pc-latest.iso` (`2.7 GiB`, not in Git) | **Used** | Provides Linux `7.2.15-lineage-pc` kernel, `initrd.img`, `pc-init`, GRUB BIOS+UEFI bootloader, `/vendor`, BPF compat files, and prebuilt `Pc*` APKs |
| **Google Android 18 Beta 2 x86_64 SDK image** | Local `downloads/x86_64-ps16k-38.0-beta2_r02.zip` (`2.5 GiB`, not in Git) | **Used** | Provides official `x86_64` Android 18 Beta 2 (`DP21.261204.009`, `DEV`, SDK 37.2) `system`, `system_ext`, and `product` partitions |
| **Google Terminal 16 (`x86_64`, API 36)** | https://www.apkmirror.com/apk/google-inc/terminal-5/terminal-16-release/terminal-16-3-android-apk-download/ | **Blocked (not bundled)** | Intended `com.android.virtualization.terminal` APK (expected SHA-256 `347202a7bd49fb42b870f1b8dd36fdd3963940e14159d82642271dbfdad7fea9`); APKMirror returns Cloudflare HTTP 403 |
| **Google Terminal 17** | https://www.apkmirror.com/apk/google-inc/terminal-5/terminal-17-release/ | **Not used** | `arm64-v8a` only — incompatible with `x86_64` PC build |
| **Pixel 7 Pro (`cheetah`) ARM64 GSI** | https://canon-filetolink-go.vercel.app/dl/17c49817b98cbb9989557fb1 | **Not used** | Original ARM64 GSI link; cannot execute natively on `x86_64` PC hardware |

---

## 2. Build Scripts & Helpers (in this repo)

| File | Purpose |
| :--- | :--- |
| [scripts/build_hybrid.sh](scripts/build_hybrid.sh) | Assembles the hybrid Android 18 Beta 2 + CapivaOS EROFS rootfs image (`mkfs.erofs -zlz4 -C65536 -b4096`) |
| [scripts/build_iso.sh](scripts/build_iso.sh) | Stages CapivaOS boot structure, writes GRUB menu (`grub.cfg` + `loopback.cfg`), and masters the hybrid BIOS+UEFI ISO with `xorriso` |
| [scripts/lpunpack_py.py](scripts/lpunpack_py.py) | Pure-Python unpacker for Android dynamic `super.img` partitions |
| [scripts/patch_initrc.py](scripts/patch_initrc.py) | Automated patcher for `system/etc/init/hw/init.rc` |
| [src/bpf/a18pc_bpf_alias.c](src/bpf/a18pc_bpf_alias.c) | C source for the static `x86_64` eBPF pin/map compatibility shim bridging CapivaOS kernel BPF with Android 18 `com.google.android.tethering.apex` |
| [bin/a18pc-bpf-alias](bin/a18pc-bpf-alias) | Compiled static `x86_64` binary installed at `/vendor/bin/a18pc-bpf-alias` (`789,808` bytes, SHA-256 `83af5b7b0685c9f50aeaa3dc040f18356267f35dfd99627afbba08f01bf4c350`) |

---

## 3. Init Scripts & `build.prop` Snapshots + Unified Diffs

| Snapshot File | Unified Diff vs Upstream | Target Path in Hybrid Rootfs | What Was Changed |
| :--- | :--- | :--- | :--- |
| [configs/init/init.a18pc.rc](configs/init/init.a18pc.rc) | *(new file)* | `system/vendor/etc/init/init.a18pc.rc` | Opt-in `androidboot.softpipe=1`, `androidboot.nobootanim=1` (VM `ro.hw_timeout_multiplier=10`, blurs off), `androidboot.nodexopt=1`, and `androidboot.pc.adb=1` |
| [configs/init/hw/init.rc](configs/init/hw/init.rc) | [configs/patches/init.rc.patch](configs/patches/init.rc.patch) | `system/etc/init/hw/init.rc` | `/linkerconfig` bootstrap, `wait /dev/loop-control 45`, `/dev/boringssl/selftest` |
| [configs/init/netbpfload.rc](configs/init/netbpfload.rc) | [configs/patches/netbpfload.rc.patch](configs/patches/netbpfload.rc.patch) | `system/etc/init/netbpfload.rc` | Bind-mounts CapivaOS BPF compat files from `/vendor/bpf_compat/` during `load-bpf-programs` and runs `a18pc-bpf-alias` |
| [configs/init/surfaceflinger.rc](configs/init/surfaceflinger.rc) | [configs/patches/surfaceflinger.rc.patch](configs/patches/surfaceflinger.rc.patch) | `system/etc/init/surfaceflinger.rc` | Sets `LP_NUM_THREADS=0` and `LP_NATIVE_VECTOR_WIDTH=128` for `llvmpipe` stability |
| [configs/init/hw/init.pc.rc](configs/init/hw/init.pc.rc) | [configs/patches/init.pc.rc.patch](configs/patches/init.pc.rc.patch) | `system/vendor/etc/init/hw/init.pc.rc` | Vendor init updates + explicit `seclabel` annotations |
| [configs/init/lights-pc.rc](configs/init/lights-pc.rc) | [configs/patches/lights-pc.rc.patch](configs/patches/lights-pc.rc.patch) | `system/vendor/etc/init/lights-pc.rc` | Explicit `seclabel u:r:hal_light_default:s0` |
| [configs/init/pc-usb-modeswitch.rc](configs/init/pc-usb-modeswitch.rc) | [configs/patches/pc-usb-modeswitch.rc.patch](configs/patches/pc-usb-modeswitch.rc.patch) | `system/vendor/etc/init/pc-usb-modeswitch.rc` | Explicit `seclabel u:r:su:s0` |
| [configs/build_prop/system.build.prop](configs/build_prop/system.build.prop) | [configs/patches/system.build.prop.patch](configs/patches/system.build.prop.patch) | `system/build.prop` | `dalvik.vm.dex2oat64.enabled=true`, commented `ro.dalvik.vm.isa.arm=x86`, `ro.build.version.release_or_preview_display=18` |
| [configs/build_prop/product.build.prop](configs/build_prop/product.build.prop) | [configs/patches/product.build.prop.patch](configs/patches/product.build.prop.patch) | `system/product/etc/build.prop` | `ro.build.characteristics=desktop`, `ro.build.version.release_or_preview_display=18`, desktop overrides |
| [configs/build_prop/vendor.build.prop](configs/build_prop/vendor.build.prop) | [configs/patches/vendor.build.prop.patch](configs/patches/vendor.build.prop.patch) | `system/vendor/build.prop` | Pure 64-bit `x86_64,arm64-v8a`, empty `abilist32` |
| [configs/build_prop/vendor.odm.build.prop](configs/build_prop/vendor.odm.build.prop) | [configs/patches/vendor.odm.build.prop.patch](configs/patches/vendor.odm.build.prop.patch) | `system/vendor/odm/etc/build.prop` | Pure 64-bit `x86_64,arm64-v8a`, empty `abilist32` |

---

## 4. Privileged Permissions XMLs

| File | Target Path in Hybrid Rootfs | Purpose |
| :--- | :--- | :--- |
| [configs/permissions/privapp-permissions-pctaskmanager.xml](configs/permissions/privapp-permissions-pctaskmanager.xml) | `system/system_ext/etc/permissions/` | Grants `FORCE_STOP_PACKAGES`, `CHANGE_COMPONENT_ENABLED_STATE`, `DUMP` to `org.lineageos.pctaskmanager` |
| [configs/permissions/pctaskmanager-readproc.xml](configs/permissions/pctaskmanager-readproc.xml) | `system/system_ext/etc/permissions/` | Grants `readproc` GID via `READ_PROCESSES` permission |
| [configs/permissions/privapp-permissions-pcinstaller.xml](configs/permissions/privapp-permissions-pcinstaller.xml) | `system/system_ext/etc/permissions/` | Grants `REBOOT` and `DUMP` (bootloop fix under `ro.control_privapp_permissions=enforce`) to `org.lineageos.pcinstaller` |

---

## 5. Native Android 18 PC Overlays (Source & Compiled)

| Source Directory / Script | Compiled APK | Target Package | Purpose |
| :--- | :--- | :--- | :--- |
| [overlays/A18PcFrameworkOverlay/](overlays/A18PcFrameworkOverlay/) | [prebuilt/overlays/A18PcFrameworkOverlay.apk](prebuilt/overlays/A18PcFrameworkOverlay.apk) (`e9ff67707ff173aa399c4d9b8f0a65593f1394da38f5788700191364f361f2ca`) | `android` | Desktop mode support, internal display desktop hosting, `32dp` status bar, `40dp` header, **3-button taskbar** (`config_navBarInteractionMode=0`) |
| [overlays/A18PcSystemUIOverlay/](overlays/A18PcSystemUIOverlay/) | [prebuilt/overlays/A18PcSystemUIOverlay.apk](prebuilt/overlays/A18PcSystemUIOverlay.apk) (`62b0d630982742548c5b602533bf8df21259161c74c2f0b77db5a9b4b12fc16e`) | `com.android.systemui` | Desktop status bar, split-shade Control Center, large-screen shade header, tap-to-expand, blurred wallpaper disabled |
| [overlays/build_overlays.sh](overlays/build_overlays.sh) | *(build script)* | — | Compiles and signs both static RRO APKs with `aapt2`, `zipalign`, and `apksigner` (generates a local keystore at runtime) |

---

## 6. Prebuilt CapivaOS APKs Included

| File | Target Path in Hybrid Rootfs | SHA-256 | Notes |
| :--- | :--- | :--- | :--- |
| [prebuilt/apks/PcDesktopSettingsOverlay.apk](prebuilt/apks/PcDesktopSettingsOverlay.apk) | `system/product/overlay/` | `1646cb26e1b4495dce18cdfbb6be89767f39972fdc58741122c38c007344abf9` | `config_defaultDisplayIsConnected=true`, `config_hide_swipe_security_option=true` |
| [prebuilt/apks/PcDesktopSettingsProviderOverlay.apk](prebuilt/apks/PcDesktopSettingsProviderOverlay.apk) | `system/product/overlay/` | `bf0a09753009d69703cc8925b90f8c02bed648dface5ca05c27d1933b0182c37` | Desktop `SettingsProvider` defaults |
| [prebuilt/apks/PcTaskManager.apk](prebuilt/apks/PcTaskManager.apk) | `system/system_ext/priv-app/PcTaskManager/` | `ff4bd025c509ed118298df881e797211c1967bcb902eadde172882734a7b2304` | CapivaOS PC Task Manager (`org.lineageos.pctaskmanager`) |
| [prebuilt/apks/PcInstaller.apk](prebuilt/apks/PcInstaller.apk) | `system/system_ext/priv-app/PcInstaller/` | `6f10d8a22eac4778f4424adca89aa8a53fd487cd61a1395cd1df4a40aaba58df` | CapivaOS PC Installer (`org.lineageos.pcinstaller`) — note: differs from mounted upstream CapivaOS copy (`19233a58616b34b9c72cf71e22ab8d394fca2aeb07efdb5f8dac42130fabf579`) |
| [prebuilt/apks/PcWallpapers.apk](prebuilt/apks/PcWallpapers.apk) | `system/product/app/PcWallpapers/` | `1c878b27533e6ef80083c05a7a4325afa30f674e5409f10025891cab5861b8a2` | 20 MB CapivaOS wallpaper pack (`org.lineageos.pc.wallpapers`) |

*Intentionally excluded CapivaOS APKs:* `PcTerminal.apk` (per request), `PcLogin.apk`, `PcLoginFrameworkOverlay.apk`, `PcDesktopFrameworkOverlay.apk` (forced gesture pill `navBarInteractionMode=2`), `PcDesktopSystemUIOverlay.apk` (conflicted with Android 18 SystemUI), `PcDesktopLauncherOverlay.apk` (targets `com.android.launcher3`).

---

## 7. Verification Screenshots, Logs & Checksums

| File | Description |
| :--- | :--- |
| [docs/screenshots/home.png](docs/screenshots/home.png) | Clean Android 18 PC desktop home screen with taskbar |
| [docs/screenshots/home_statusbar.png](docs/screenshots/home_statusbar.png) | Desktop home screen showing top status bar (`10:43`, Ethernet, battery) |
| [docs/screenshots/control_center.png](docs/screenshots/control_center.png) | Live Material 3 Expressive split-shade Control Center + Notifications (`DEV DP21.261204.009`) |
| [logs/qemu_final.log](logs/qemu_final.log) | Base hybrid boot serial log (`sys.boot_completed=1`, 0 crashes) |
| [logs/qemu_cc.log](logs/qemu_cc.log) | Control Center test serial log (after removing Android 17 SystemUI overlay) |
| [logs/qemu_ss.log](logs/qemu_ss.log) | Earlier screenshot boot serial log |
| [logs/qemu_v2.log](logs/qemu_v2.log) | Latest QEMU serial log with native Android 18 PC overlays (`A18PcFrameworkOverlay` + `A18PcSystemUIOverlay`) |
| [releases/android18-beta2-pc-x86_64.iso.sha256](releases/android18-beta2-pc-x86_64.iso.sha256) | SHA-256 of the built `3.8 GiB` ISO (`18b6be53a081ec96eee943e3c11de148ff933bad582abad3a230dd310d4cc24a`) |

---

## 8. Files Not Pushed to Git (Hard Limits / Security Hygiene)

| Local Path | Size | Reason Excluded |
| :--- | :--- | :--- |
| `out/android18-beta2-pc-x86_64.iso` | `3.8 GiB` | Exceeds GitHub's 100 MB Git file limit (`uploads.github.com` returned HTTP 401 in this VM proxy) |
| `work/iso_release_parts/*.part00`, `*.part01` | `2.0G`, `1.9G` | Exceeds GitHub's 100 MB Git file limit |
| `work/hybrid_system.img` | `3.7 GiB` | Exceeds GitHub's 100 MB Git file limit |
| `downloads/lineageos-pc-latest.iso` | `2.7 GiB` | Upstream base image (too large for Git) |
| `downloads/x86_64-ps16k-38.0-beta2_r02.zip` | `2.5 GiB` | Upstream Google SDK image (too large for Git) |
| `work/a18pc_overlays/overlay.jks` | `2.6 KB` | Signing keystore excluded from Git (`overlays/build_overlays.sh` generates a local keystore automatically) |
| `work/qemu_boot1..31.log`, `work/qemu_adb.log` | ~40 MB | Verbose intermediate debug logs |
