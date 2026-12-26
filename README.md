# akrum-bakrum — Android 18 Beta 2 x86_64 PC OS Port

Experimental bootable **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`)** live ISO combining Google's official `x86_64` Android 18 Beta 2 userspace (`system`, `system_ext`, `product`) with CapivaOS's PC boot/kernel/hardware base (`Linux 7.2.15-lineage-pc`, `pc-init`, GRUB BIOS+UEFI, `/vendor`).

> **Note:** This port uses the official `x86_64` Android 18 Beta 2 system image rather than ARM64 Pixel GSIs (`cheetah`), which cannot execute natively on x86_64 PCs.

## Screenshots (captured live in QEMU TCG `softpipe`)

| Desktop Home Screen + Taskbar | Desktop Status Bar + Home | Split-Shade Control Center |
| :---: | :---: | :---: |
| ![Home screen](docs/screenshots/home.png) | ![Home with status bar](docs/screenshots/home_statusbar.png) | ![Control Center](docs/screenshots/control_center.png) |

## Bootable ISO Release

GitHub enforces a 100 MB limit on Git repository files and a 2 GiB cap on individual Release assets. The `3.8 GiB` (`4,018,558,976` bytes) ISO is uploaded under **Releases → `v0.1-beta2`** as two split parts:

- `android18-beta2-pc-x86_64.iso.part00`
- `android18-beta2-pc-x86_64.iso.part01`
- `android18-beta2-pc-x86_64.iso.sha256`

### Reassemble & verify

```bash
cat android18-beta2-pc-x86_64.iso.part00 android18-beta2-pc-x86_64.iso.part01 > android18-beta2-pc-x86_64.iso
sha256sum -c android18-beta2-pc-x86_64.iso.sha256
```

Expected SHA-256:
```
18b6be53a081ec96eee943e3c11de148ff933bad582abad3a230dd310d4cc24a  android18-beta2-pc-x86_64.iso
```

## What's Inside

See **[USED_FILES_AND_LINKS.md](USED_FILES_AND_LINKS.md)** for the complete file-by-file inventory, SHA-256 checksums, and every upstream URL used in building this OS.

- `scripts/build_hybrid.sh` — builds the hybrid Android 18 + CapivaOS EROFS rootfs image
- `scripts/build_iso.sh` — masters the hybrid BIOS+UEFI bootable ISO with `xorriso` and GRUB menu (including `VM / Safe Graphics - softpipe` and ADB options)
- `scripts/lpunpack_py.py` — Python Android dynamic super partition unpacker
- `scripts/patch_initrc.py` — `init.rc` compatibility patcher
- `src/bpf/a18pc_bpf_alias.c` & `bin/a18pc-bpf-alias` — static `x86_64` BPF pin aliaser source and compiled binary bridging CapivaOS kernel eBPF maps with Android 18 `com.google.android.tethering.apex`
- `overlays/A18PcFrameworkOverlay/` — native Android 18 static RRO overlay enabling desktop mode, internal display desktop hosting, `32dp` status bar, `40dp` window header, and **3-button desktop taskbar** (`config_navBarInteractionMode=0`)
- `overlays/A18PcSystemUIOverlay/` — native Android 18 static RRO overlay enabling desktop status bar, tap-to-expand shade, split-shade Control Center, large-screen shade header, and disabling wallpaper blur
- `overlays/build_overlays.sh` — compiles and signs both RRO APKs using `aapt2`, `zipalign`, and `apksigner`
- `configs/init/` — `init.a18pc.rc` plus modified `netbpfload.rc`, `surfaceflinger.rc`, `hw/init.rc`, `hw/init.pc.rc`, `lights-pc.rc`, and `pc-usb-modeswitch.rc`
- `configs/build_prop/` — modified `system.build.prop`, `product.build.prop`, `vendor.build.prop`, and `vendor.odm.build.prop`
- `configs/patches/` — unified diffs for all 10 modified init scripts and `build.prop` files against upstream sources
- `configs/permissions/` — privileged permission allowlists for CapivaOS `PcTaskManager` (`org.lineageos.pctaskmanager`) and `PcInstaller` (`org.lineageos.pcinstaller`)
- `prebuilt/overlays/` — compiled `A18PcFrameworkOverlay.apk` and `A18PcSystemUIOverlay.apk`
- `prebuilt/apks/` — CapivaOS prebuilt `PcDesktopSettingsOverlay.apk`, `PcDesktopSettingsProviderOverlay.apk`, `PcTaskManager.apk`, `PcInstaller.apk`, and `PcWallpapers.apk`
- `logs/` — key QEMU serial verification logs (`qemu_final.log`, `qemu_cc.log`, `qemu_ss.log`, `qemu_v2.log`)
- `releases/android18-beta2-pc-x86_64.iso.sha256` — checksum of the published ISO

## Key Features Integrated

- Android 18 Beta 2 (`DP21.261204.009`, `DEV`, SDK 37.2, `ro.build.version.release_or_preview_display=18`)
- Pure 64-bit `x86_64,arm64-v8a` runtime with ARM64 translation base
- Native Android 18 desktop mode, **3-button taskbar**, desktop status bar, and **split-shade Control Center**
- Pre-installed `PcTaskManager`, `PcInstaller` (with `android.permission.DUMP` allowlist fix), and `PcWallpapers`
- Compatible CapivaOS `PcDesktopSettingsOverlay` and `PcDesktopSettingsProviderOverlay`
- Android 18 `EasterEgg` retained intact
- CapivaOS `PcTerminal` intentionally excluded

## Known Caveats

- `com.android.emulator.multidisplay` (`MultiDisplayProvider.apk` from Google's emulator system image) still exists in this ISO build and crash-loops in non-emulator environments; it should be removed in the next ISO rebuild.
- `ro.build.version.release` remains `17` while `ro.build.version.release_or_preview_display` is `18`.
- Google's signed `Terminal 16 (x86_64)` (`com.android.virtualization.terminal`) is not bundled because APKMirror gates direct downloads behind Cloudflare.
- In CPU-only QEMU TCG (`softpipe`) without KVM/GPU acceleration, UI animations are slow and `SystemUI` can intermittently trigger slow-CPU ANR dialogs; real PC hardware or KVM+GPU virtualization is untested.
- Signing keystore (`overlay.jks`) is intentionally excluded from Git; `overlays/build_overlays.sh` generates a local keystore at build time.
