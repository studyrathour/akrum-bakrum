# Used Files & Links Manifest

Complete inventory of files and upstream links used to build the **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`) PC OS (`akrum-bakrum`)**.

---

## 1. Upstream Sources & Reference Links

| Resource | Link / Identifier | Status | Purpose |
| :--- | :--- | :--- | :--- |
| **Golden Gate Android 18 Desktop UI design** | https://golden-gate-android18-sj.plumpskylark16.chatgpt.site/ | **Cloned** | Exact self-contained HTML saved at [docs/golden_gate_desktop_ui.html](docs/golden_gate_desktop_ui.html); real `Google Sans` TTF fonts and `Blue iris` / `Golden Gate` wallpapers extracted into `A18PcShell` and `A18PcFrameworkOverlay` |
| **CapivaOS PC Vendor UI (source repo)** | https://github.com/mateusseiboth/android_vendor_pc_ui | Referenced | Design/overlay reference for LineageOS 24 (Android 17) PC port (cannot compile directly without full AOSP tree) |
| **CapivaOS build post** | https://www.reddit.com/r/Android/comments/1y5f3fc/ | Referenced | Documents CapivaOS repositories |
| **CapivaOS base ISO** | Local `downloads/lineageos-pc-latest.iso` (`2.7 GiB`, not in Git) | **Phase 2 dependency** | Supplies `Linux 7.2.15-lineage-pc` kernel, `/vendor`, BPF compat files, 3 test `.bpf` objects, `PcTaskManager.apk`, and `PcWallpapers.apk` (GRUB, `pc-init`, capybara splash, `PcInstaller.apk`, and CapivaOS RROs are replaced/excluded in Phase 1) |
| **Google Android 18 Beta 2 x86_64 SDK image** | Local `downloads/x86_64-ps16k-38.0-beta2_r02.zip` (`2.5 GiB`, not in Git) | **Used** | Official `x86_64` Android 18 Beta 2 (`DP21.261204.009`, `DEV`, SDK 37.2) `system`, `system_ext`, and `product` partitions |
| **Google Terminal 16 (`x86_64`, API 36)** | https://www.apkmirror.com/apk/google-inc/terminal-5/terminal-16-release/terminal-16-3-android-apk-download/ | **Blocked** | APKMirror returns Cloudflare HTTP 403 |
| **Google Terminal 17** | https://www.apkmirror.com/apk/google-inc/terminal-5/terminal-17-release/ | **Not used** | `arm64-v8a` only |
| **Pixel 7 Pro (`cheetah`) ARM64 GSI** | https://canon-filetolink-go.vercel.app/dl/17c49817b98cbb9989557fb1 | **Not used** | ARM64 only — incompatible with `x86_64` PC |

---

## 2. Build Scripts, Initramfs & Branding Assets

| File | SHA-256 / Notes | Purpose |
| :--- | :--- | :--- |
| [scripts/build_hybrid.sh](scripts/build_hybrid.sh) | *(updated)* | Builds hybrid EROFS rootfs, removes `MultiDisplayProvider.apk` & `PcInstaller.apk`, adds 3 test `.bpf` objects, sets `security.selinux` xattrs on symlinks & copied files, patches `system/bin/init` at `0x11c35e` (permissive `0`) |
| [scripts/build_iso.sh](scripts/build_iso.sh) | — | Masters standalone BIOS+UEFI GRUB2 ISO with custom theme, `a18pc-initrd.img`, `enforcing=0`, and `androidboot.nodexopt=1` (Debug entry 2) |
| [scripts/qemu_test.sh](scripts/qemu_test.sh) | `-device usb-mouse` | Launches QEMU TCG/KVM with `virtio-vga 1280×720`, serial log, HMP monitor socket, and ADB port `5555` |
| [scripts/enable_a18pcshell.sh](scripts/enable_a18pcshell.sh) | *(legacy helper)* | Manual ADB fallback; no longer needed on fresh ISO boot because `init.a18pc.rc` auto-provisions everything |
| [scripts/generate_branding_assets.py](scripts/generate_branding_assets.py) | — | Generates custom GRUB2 theme assets and uncompressed `bootanimation.zip` |
| [scripts/lpunpack_py.py](scripts/lpunpack_py.py) | — | Pure-Python unpacker for Android dynamic `super.img` |
| [scripts/patch_initrc.py](scripts/patch_initrc.py) | — | Compatibility patcher for `system/etc/init/hw/init.rc` |
| [src/initramfs/init](src/initramfs/init) | — | Independent BusyBox initramfs script (creates `/dev/{block,socket,pts}`, mounts `tmpfs` on `/mnt/newroot/{debug_ramdisk,second_stage_resources,mnt}`, runs `switch_root`) |
| [prebuilt/boot/a18pc-initrd.img](prebuilt/boot/a18pc-initrd.img) | `4354a94ac3603ddb4b76dfb8127b126840794c9c0b9f07a44d57a145d4d3e42e` | Compiled standalone initramfs (no `pc-init` or capybara splash) |
| [prebuilt/media/bootanimation.zip](prebuilt/media/bootanimation.zip) | `9ea367b0ce230cb5d787d78e38e110b9502d280678c461208363b205fe680fe7` | Custom uncompressed boot animation |
| [src/bpf/a18pc_bpf_alias.c](src/bpf/a18pc_bpf_alias.c) / [bin/a18pc-bpf-alias](bin/a18pc-bpf-alias) | `83af5b7b0685c9f50aeaa3dc040f18356267f35dfd99627afbba08f01bf4c350` | Static `x86_64` eBPF pin/map compatibility shim |

---

## 3. Init Scripts, `build.prop` & Permissions

| File | Target Path in Hybrid Rootfs | Notes |
| :--- | :--- | :--- |
| [configs/init/init.a18pc.rc](configs/init/init.a18pc.rc) | `system/vendor/etc/init/init.a18pc.rc` | `softpipe`, `nobootanim`, `nodexopt`, `pc.adb`, freeform globals, touchpad tap-to-click/drag, `A18PcShell` appops, plus serialized post-boot `pm disable-user nexuslauncher`, `set-home-activity`, `allow_listener`, `enabled_accessibility_services`, `accessibility_enabled=1`, `start-foreground-service`, and `HOME` launch |
| [configs/init/hw/init.rc](configs/init/hw/init.rc) | `system/etc/init/hw/init.rc` | Diff: [configs/patches/init.rc.patch](configs/patches/init.rc.patch) |
| [configs/init/netbpfload.rc](configs/init/netbpfload.rc) | `system/etc/init/netbpfload.rc` | Diff: [configs/patches/netbpfload.rc.patch](configs/patches/netbpfload.rc.patch) |
| [configs/init/surfaceflinger.rc](configs/init/surfaceflinger.rc) | `system/etc/init/surfaceflinger.rc` | Diff: [configs/patches/surfaceflinger.rc.patch](configs/patches/surfaceflinger.rc.patch) |
| [configs/init/hw/init.pc.rc](configs/init/hw/init.pc.rc) | `system/vendor/etc/init/hw/init.pc.rc` | Diff: [configs/patches/init.pc.rc.patch](configs/patches/init.pc.rc.patch) |
| [configs/init/lights-pc.rc](configs/init/lights-pc.rc) | `system/vendor/etc/init/lights-pc.rc` | Diff: [configs/patches/lights-pc.rc.patch](configs/patches/lights-pc.rc.patch) |
| [configs/init/pc-usb-modeswitch.rc](configs/init/pc-usb-modeswitch.rc) | `system/vendor/etc/init/pc-usb-modeswitch.rc` | Diff: [configs/patches/pc-usb-modeswitch.rc.patch](configs/patches/pc-usb-modeswitch.rc.patch) |
| [configs/build_prop/system.build.prop](configs/build_prop/system.build.prop) | `system/build.prop` | `ro.build.version.release_or_preview_display=18 Beta 2` (keeps `release=17` / `sdk=37`) |
| [configs/build_prop/product.build.prop](configs/build_prop/product.build.prop) | `system/product/etc/build.prop` | `ro.build.characteristics=desktop`, `ro.surface_flinger.supports_background_blur=1`, `qemu.hw.mainkeys=1`, `ro.sf.lcd_density=160`, `ro.build.display.id=Android 18 Beta 2 PC (DP21.261204.009)` |
| [configs/build_prop/vendor.build.prop](configs/build_prop/vendor.build.prop) | `system/vendor/build.prop` | Pure 64-bit `x86_64,arm64-v8a` |
| [configs/build_prop/vendor.odm.build.prop](configs/build_prop/vendor.odm.build.prop) | `system/vendor/odm/etc/build.prop` | Pure 64-bit `x86_64,arm64-v8a` |
| [configs/permissions/privapp-permissions-a18pcshell.xml](configs/permissions/privapp-permissions-a18pcshell.xml) | `system/system_ext/etc/permissions/` | Privileged allowlist for `org.a18pc.shell` |
| [configs/permissions/default-permissions-pc-ui.xml](configs/permissions/default-permissions-pc-ui.xml) | `system/product/etc/default-permissions/` | Default runtime grants for `A18PcShell` |
| [configs/permissions/privapp-permissions-pctaskmanager.xml](configs/permissions/privapp-permissions-pctaskmanager.xml) | `system/system_ext/etc/permissions/` | Allowlist for `org.lineageos.pctaskmanager` |
| [configs/permissions/pctaskmanager-readproc.xml](configs/permissions/pctaskmanager-readproc.xml) | `system/system_ext/etc/permissions/` | `readproc` GID for `PcTaskManager` |

---

## 4. Independent Phase 1 Static RRO Overlays & Desktop Shell

| Source | Compiled Artifact | SHA-256 | Target / Role |
| :--- | :--- | :--- | :--- |
| [overlays/A18PcFrameworkOverlay/](overlays/A18PcFrameworkOverlay/) | [prebuilt/overlays/A18PcFrameworkOverlay.apk](prebuilt/overlays/A18PcFrameworkOverlay.apk) | `7b8924d1b9dde01bfb4ab48fbbe5650fbe4aa62124bd30bbd1d7b05488a584a6` | `android` — `status_bar_height_*=0dp`, `config_showNavigationBar=false`, `config_defaultNightMode=2`, native `default_wallpaper.jpg` (`Blue iris`), `42dp` freeform headers, Blue iris shade colors, `30dp`/`24dp`/`20dp` radii, Slate battery paths |
| [overlays/A18PcLauncherOverlay/](overlays/A18PcLauncherOverlay/) | [prebuilt/overlays/A18PcLauncherOverlay.apk](prebuilt/overlays/A18PcLauncherOverlay.apk) | `a98f624f13dc12796bf5db90e61a2cfe0719472377a0f692fc9b6ea50fbef859` | `com.google.android.apps.nexuslauncher` — `desktop_form_factor=false`, `reduce_workspace_blur_usage=true` (`NexusLauncher` disabled on boot) |
| [overlays/A18PcSettingsOverlay/](overlays/A18PcSettingsOverlay/) | [prebuilt/overlays/A18PcSettingsOverlay.apk](prebuilt/overlays/A18PcSettingsOverlay.apk) | `7266ce46a71a2f01dc986c7fcca147648955617d4302f37b4c1a1d2e58cdab1b` | `com.android.settings` — `About PC` string override |
| [overlays/A18PcSettingsProviderOverlay/](overlays/A18PcSettingsProviderOverlay/) | [prebuilt/overlays/A18PcSettingsProviderOverlay.apk](prebuilt/overlays/A18PcSettingsProviderOverlay.apk) | `e52fbbacd775a9607a91b4ec387956fc6d27c9d006e8d2e05597cbe24f378a9a` | `com.android.providers.settings` — desktop defaults |
| [overlays/A18PcSystemUIOverlay/](overlays/A18PcSystemUIOverlay/) | [prebuilt/overlays/A18PcSystemUIOverlay.apk](prebuilt/overlays/A18PcSystemUIOverlay.apk) | `04fcaab012f9aff12c27a60d711cd4f0bd3af35ffb65c75a6b7f7f6bb55efe5c` | `com.android.systemui` — `status_bar_height=0dp`, transparent `status_bar_clock_color`, `42dp` decor caption, `33dp` buttons & QS radius, `19dp` task radius, Blue iris decor/shade fallback colors |
| [src/a18pcshell/](src/a18pcshell/) | [prebuilt/apks/A18PcShell.apk](prebuilt/apks/A18PcShell.apk) | `fc7ac2ddbf62e9ee305220bf47a83feea6e07cc331de9203cc9bc3ce8fa94ca8` | `org.a18pc.shell` (`789K`) — Full clone of Golden Gate Android 18 Desktop: translucent gradient Standard top bar, `0dp`-top Single Bar, Dock w/ dynamic active app title (`PcAccessibilityService.activeAppLabel()`), 3 Launchers (blank empty mini-folder slots), Quick Settings + Edit/Sound/Wi-Fi/BT, Notifications, Universal Search, `DesktopHomeActivity`, `DesktopSettingsActivity` |
| [docs/golden_gate_desktop_ui.html](docs/golden_gate_desktop_ui.html) | *(downloaded reference)* | `ba6012c497657b891df2dd31ebcc0df30fbd2ec211e6c648bf0bf7667930ced4` | Exact downloaded self-contained HTML from `https://golden-gate-android18-sj.plumpskylark16.chatgpt.site/` (`1.71 MB`) |

Additional bundled utilities: `PcTaskManager.apk` (`ff4bd025...`) and `PcWallpapers.apk` (`1c878b27...`).
Excluded APKs: `PcInstaller.apk` (capybara "Install LineageOS" icon), `PcTerminal.apk`, `PcLogin*.apk`, `MultiDisplayProvider.apk`, and CapivaOS RROs (`PcDesktop*Overlay.apk`).

---

## 5. Fresh-ISO Verification Screenshots, ISO Checksum & Exclusions

All `gg_*.png` and `iso_*.png` screenshots below were captured straight out of the freshly built `android18-beta2-pc-x86_64.iso` (`cfe9bcc0...`) in QEMU TCG `softpipe` with zero manual `adb install`:

| File | Description |
| :--- | :--- |
| [docs/screenshots/gg_standard.png](docs/screenshots/gg_standard.png) | Standard Android mode (`35dp` translucent gradient top bar, zero ghost clock, `Blue iris` native wallpaper) |
| [docs/screenshots/gg_single_bar.png](docs/screenshots/gg_single_bar.png) | Single Bar mode (zero top status bar; tray & stacked clock in bottom bar) |
| [docs/screenshots/gg_dock.png](docs/screenshots/gg_dock.png) | Dock mode (`36dp` top menu bar + centered floating `62dp` pill dock) |
| [docs/screenshots/iso_freeform_about_pc.png](docs/screenshots/iso_freeform_about_pc.png) | Native `42dp` freeform `About PC` window (`—`, `□`, `×`) over Dock mode (top menu bar dynamically switched `Desktop` → `Settings`) |
| [docs/screenshots/gg_start_menu.png](docs/screenshots/gg_start_menu.png) | Start Menu Category view (no duplicated icons in mini-folders) |
| [docs/screenshots/gg_classic_launchpad.png](docs/screenshots/gg_classic_launchpad.png) | Classic Launchpad full-screen grid |
| [docs/screenshots/gg_modern_library.png](docs/screenshots/gg_modern_library.png) | Modern library with sticky category filter chips |
| [docs/screenshots/gg_quick_settings.png](docs/screenshots/gg_quick_settings.png) | Quick Settings (`346dp`, `33dp` radius; brightness slider drag verified `102 → 255`) |
| [docs/screenshots/gg_notifications.png](docs/screenshots/gg_notifications.png) | Notifications panel over Golden Gate sunset wallpaper (live system alerts) |
| [docs/screenshots/gg_settings_desktop.png](docs/screenshots/gg_settings_desktop.png) | `Desktop & taskbar` Settings with 6 live wallpaper-backed previews |
| [docs/screenshots/gg_search.png](docs/screenshots/gg_search.png) | Universal Search (`625dp`) over freeform `About PC` (`Blue iris`) |
| [docs/screenshots/gg_golden_gate_home.png](docs/screenshots/gg_golden_gate_home.png) | Golden Gate sunset theme & wallpaper home screen |
| [docs/screenshots/gg_golden_gate_search.png](docs/screenshots/gg_golden_gate_search.png) | Universal Search with Golden Gate rose/plum palette |
| [docs/screenshots/real_grub_menu.png](docs/screenshots/real_grub_menu.png) | Standalone GRUB2 boot menu (zero CapivaOS branding) |
| [docs/screenshots/a18pcshell_design_preview.png](docs/screenshots/a18pcshell_design_preview.png) | Earlier HTML design mockup (**not** a live QEMU capture) |
| [releases/android18-beta2-pc-x86_64.iso.sha256](releases/android18-beta2-pc-x86_64.iso.sha256) | `cfe9bcc0fbe78828b4fc0910bca5d1630462cb8cc0318296391bab77f804d995` (`3.8 GiB`) |

Excluded from Git: `*.iso`, `*.img`, `downloads/*`, `overlay.jks`, `.build/`, `overlays/out/`.
