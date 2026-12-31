# Used Files & Links Manifest

Complete inventory of files and upstream links used to build the **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`) PC OS (`akrum-bakrum`)**.

---

## 1. Upstream Sources & Reference Links

| Resource | Link / Identifier | Status | Purpose |
| :--- | :--- | :--- | :--- |
| **Golden Gate Android 18 Desktop UI design** | https://golden-gate-android18-sj.plumpskylark16.chatgpt.site/ | **Cloned** | Exact self-contained HTML saved at [docs/golden_gate_desktop_ui.html](docs/golden_gate_desktop_ui.html); `Google Sans` TTF fonts and `Blue iris` / `Golden Gate` wallpapers extracted |
| **CapivaOS PC Vendor UI (source repo)** | https://github.com/mateusseiboth/android_vendor_pc_ui | Referenced | Design/overlay reference (Phase 2 kernel/vendor remains future work) |
| **CapivaOS base ISO** | Local `downloads/lineageos-pc-latest.iso` (`2.7 GiB`, also on Google Drive) | **Phase 2 dependency** | Supplies `Linux 7.2.15-lineage-pc` kernel, `/vendor`, BPF compat files, 3 test `.bpf` objects, `PcTaskManager.apk`, and `PcWallpapers.apk` |
| **Google Android 18 Beta 2 x86_64 SDK image** | Local `downloads/x86_64-playstore-ps16k-38.0-beta2_r02.zip` (`2.5 GiB`, also on Google Drive) | **Used** | Official `x86_64` Android 18 Beta 2 (`DP21.261204.009`, `DEV`, SDK 37.2) `system`, `system_ext`, and `product` partitions |
| **Google Terminal 16 (`x86_64`, API 36)** | https://www.apkmirror.com/apk/google-inc/terminal-5/terminal-16-release/terminal-16-3-android-apk-download/ | **Blocked** | APKMirror returns Cloudflare HTTP 403 |
| **Orbit GRUB2 Theme & Boot Animation** | https://drive.google.com/drive/folders/13MnUvxI45tIF5GQIlksOTGwmjxwPEb7K | **Used** | `Android-18-Orbit-GRUB2.zip` (`2e5804e7…`, `Orbit-1280x720` installed to `configs/grub_theme/`) and `bootanimation.zip` (`4d5892b0…`, `ZIP_STORED`) |

---

## 2. Build Scripts, Initramfs & Branding Assets

| File | SHA-256 / Notes | Purpose |
| :--- | :--- | :--- |
| [scripts/build_hybrid.sh](scripts/build_hybrid.sh) | *(restored from `ba8d927`)* | Builds hybrid EROFS rootfs with `A18PcShell.apk`, 5 static RROs, 3 test `.bpf` objects, `security.selinux` xattrs, and permissive `system/bin/init` patch (`0x11c35e`) |
| [scripts/build_iso.sh](scripts/build_iso.sh) | `gfxmenu` + Orbit `.pf2` fonts + `--class` icons | Masters standalone BIOS+UEFI GRUB2 ISO with `Orbit-1280x720` theme, `a18pc-initrd.img`, `enforcing=0`, and `androidboot.nodexopt=1` |
| [configs/grub_theme/](configs/grub_theme/) | `Orbit-1280x720` + `Credits.txt` / `Apache-2.0.txt` | Independent Android 18 Orbit GRUB2 theme (`menu.pf2`, `small.pf2`, `orbit.png`, entry icons) |
| [scripts/qemu_test.sh](scripts/qemu_test.sh) | `-device usb-mouse,id=pcmouse` | Launches QEMU TCG/KVM with `virtio-vga 1280×720`, serial log, monitor socket, and ADB port `5555` |
| [scripts/check_mouse.py](scripts/check_mouse.py) | *(verified live)* | Hotplugs a second QEMU USB mouse via HMP and verifies `InputReader` registers it and delivers `source=MOUSE` events |
| [src/initramfs/init](src/initramfs/init) | — | Custom BusyBox initramfs; isolates `/dev/input` on its own `tmpfs` to prevent `devtmpfs`/`ueventd` mouse `Permission denied` races |
| [prebuilt/boot/a18pc-initrd.img](prebuilt/boot/a18pc-initrd.img) | `e90c5f0e9f953144b06c422e418eabeef5cf33990334a5890a7a02e9cb55451f` | Compiled standalone initramfs with `/dev/input` `tmpfs` |
| [prebuilt/media/bootanimation.zip](prebuilt/media/bootanimation.zip) | `4d5892b0a86bd41eef566826ec509a575e20e89ab3d52b98dd244ccb05a3fe04` | Uncompressed (`ZIP_STORED`) `1920×1080 @ 30fps` Orbit boot animation (`part0`: 207 frames, `part1`: 27 frames) |
| [src/bpf/a18pc_bpf_alias.c](src/bpf/a18pc_bpf_alias.c) / [bin/a18pc-bpf-alias](bin/a18pc-bpf-alias) | `83af5b7b0685c9f50aeaa3dc040f18356267f35dfd99627afbba08f01bf4c350` | Static `x86_64` eBPF pin/map compatibility shim |

---

## 3. Init Scripts, `build.prop` & Permissions

| File | Target Path in Hybrid Rootfs | Notes |
| :--- | :--- | :--- |
| [configs/init/init.a18pc.rc](configs/init/init.a18pc.rc) | `system/vendor/etc/init/init.a18pc.rc` | Disables `NexusLauncher`, sets `DesktopHomeActivity` as `HOME`, enables `PcNotificationListenerService`, `PcAccessibilityService`, `PcOverlayService`, freeform globals, touchpad flags, and `A18PcShell` appops |
| [configs/build_prop/system.build.prop](configs/build_prop/system.build.prop) | `system/build.prop` | `ro.build.version.release_or_preview_display=18 Beta 2` |
| [configs/build_prop/product.build.prop](configs/build_prop/product.build.prop) | `system/product/etc/build.prop` | `ro.build.characteristics=desktop`, `ro.surface_flinger.supports_background_blur=1`, `qemu.hw.mainkeys=1`, `ro.sf.lcd_density=160` |
| [configs/permissions/privapp-permissions-a18pcshell.xml](configs/permissions/privapp-permissions-a18pcshell.xml) | `system/system_ext/etc/permissions/` | Privileged allowlist for `org.a18pc.shell` (includes `REAL_GET_TASKS`) |
| [configs/permissions/default-permissions-pc-ui.xml](configs/permissions/default-permissions-pc-ui.xml) | `system/product/etc/default-permissions/` | Default runtime grants for `org.a18pc.shell` (`POST_NOTIFICATIONS`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `NEARBY_WIFI_DEVICES`, `READ_MEDIA_*`) |

---

## 4. Static RRO Overlays & Desktop Shell

| Source | Compiled Artifact | SHA-256 | Target / Role |
| :--- | :--- | :--- | :--- |
| [overlays/A18PcFrameworkOverlay/](overlays/A18PcFrameworkOverlay/) | [prebuilt/overlays/A18PcFrameworkOverlay.apk](prebuilt/overlays/A18PcFrameworkOverlay.apk) | `5cab6d4a7eb928c9deacd483c3edd814a77e81cbb32490e9be6707fa3a692612` | `android` — `platlogo.xml` overridden with Android 18's hidden `platlogo_d.xml` (`android 18 ///// platlogo ///// coming soon`), `config_showNavigationBar=true`, `config_navBarInteractionMode=2`, `default_wallpaper.jpg`, `42dp` headers |
| [overlays/A18PcLauncherOverlay/](overlays/A18PcLauncherOverlay/) | [prebuilt/overlays/A18PcLauncherOverlay.apk](prebuilt/overlays/A18PcLauncherOverlay.apk) | `a98f624f13dc12796bf5db90e61a2cfe0719472377a0f692fc9b6ea50fbef859` | `com.google.android.apps.nexuslauncher` — `desktop_form_factor=false`, `reduce_workspace_blur_usage=true` |
| [overlays/A18PcSettingsOverlay/](overlays/A18PcSettingsOverlay/) | [prebuilt/overlays/A18PcSettingsOverlay.apk](prebuilt/overlays/A18PcSettingsOverlay.apk) | `7266ce46a71a2f01dc986c7fcca147648955617d4302f37b4c1a1d2e58cdab1b` | `com.android.settings` — `About PC` string override |
| [overlays/A18PcSettingsProviderOverlay/](overlays/A18PcSettingsProviderOverlay/) | [prebuilt/overlays/A18PcSettingsProviderOverlay.apk](prebuilt/overlays/A18PcSettingsProviderOverlay.apk) | `e52fbbacd775a9607a91b4ec387956fc6d27c9d006e8d2e05597cbe24f378a9a` | `com.android.providers.settings` — desktop defaults |
| [overlays/A18PcSystemUIOverlay/](overlays/A18PcSystemUIOverlay/) | [prebuilt/overlays/A18PcSystemUIOverlay.apk](prebuilt/overlays/A18PcSystemUIOverlay.apk) | `04fcaab012f9aff12c27a60d711cd4f0bd3af35ffb65c75a6b7f7f6bb55efe5c` | `com.android.systemui` — base PC colors/caption/radii (status bar kept intact for Stock Mode) |
| [overlays/A18PcCustomBarsFrameworkOverlay/](overlays/A18PcCustomBarsFrameworkOverlay/) | [prebuilt/overlays/A18PcCustomBarsFrameworkOverlay.apk](prebuilt/overlays/A18PcCustomBarsFrameworkOverlay.apk) | `af3e432c01e9f70ad7c673bb8ea7ef20d906a80e178ea5c32062869eb318b11c` | `android` (`isStatic="false"`, priority `600`) — collapses status bar & hides navbar only in Customized Mode |
| [overlays/A18PcCustomBarsSystemUIOverlay/](overlays/A18PcCustomBarsSystemUIOverlay/) | [prebuilt/overlays/A18PcCustomBarsSystemUIOverlay.apk](prebuilt/overlays/A18PcCustomBarsSystemUIOverlay.apk) | `6f9a37ed23b26f8c3c62415a41927ef8b57374086feba02f324ab27e2791621a` | `com.android.systemui` (`isStatic="false"`, priority `600`) — collapses SystemUI status bar & hides clock only in Customized Mode |
| [bin/a18pc-mode-daemon](bin/a18pc-mode-daemon) | `/system/vendor/bin/a18pc-mode-daemon` | — | Root mode-switcher daemon toggling `Stock Mode` (Pixel OS + always-on taskbar) ↔ `Customized Mode`, with clean `killall com.android.systemui` reload |
| [src/a18pcshell/](src/a18pcshell/) | [prebuilt/apks/A18PcShell.apk](prebuilt/apks/A18PcShell.apk) | `fee6630919fe2641390c38b7fe1b5fc0f6dfe49f83dbe939f649f1558a88b52f` | `org.a18pc.shell` — Golden Gate desktop shell, CapivaOS 17 Control Center & all subpages, plus `ModeChooserActivity` |

---

## 5. Verified Screenshots & ISO Checksum

| File | Description |
| :--- | :--- |
| [docs/screenshots/orbit_grub_menu.png](docs/screenshots/orbit_grub_menu.png) | Fresh ISO `26b2a6f8…` live **Orbit-1280x720 GRUB2** boot menu in QEMU (`gfxmenu`, Orbit `.pf2` fonts, `--class` icons, scrollbar) |
| [docs/screenshots/orbit_bootanim_part0.png](docs/screenshots/orbit_bootanim_part0.png) | Mid-frame preview from `bootanimation.zip` `part0` (interlocking glowing green/blue rings, 207 frames) |
| [docs/screenshots/orbit_bootanim_part1.png](docs/screenshots/orbit_bootanim_part1.png) | Mid-frame preview from `bootanimation.zip` `part1` (Android robot head + `Android 18` wordmark + 4 dots, 27 frames) |
| [docs/screenshots/android18_easter_egg.png](docs/screenshots/android18_easter_egg.png) | ISO `7dde5a1c…` live `PlatLogoActivity` showing Android 18's hidden `android 18 ///// platlogo ///// coming soon` neon-lime badge |
| [docs/screenshots/mode_stock_always_taskbar.png](docs/screenshots/mode_stock_always_taskbar.png) | Live **Stock Mode** with **always-active Pixel Desktop taskbar** (`isTransientTaskbar=false`, `mIsStashed=false`, `FLAG_IN_APP`) |
| [docs/screenshots/mode_v2_chooser_boot.png](docs/screenshots/mode_v2_chooser_boot.png) | ISO `47e8fb58…` boot-time `Choose OS Mode` screen — **Gesture selected by default** and **zero ghost clock / tray icons** |
| [docs/screenshots/mode_v2_stock_taskbar.png](docs/screenshots/mode_v2_stock_taskbar.png) | ISO `47e8fb58…` live **Stock Mode** — two-pane Pixel Settings, native status bar, desktop handle, and **Gesture pill bar** |
| [docs/screenshots/mode_stock_pixel.png](docs/screenshots/mode_stock_pixel.png) | ISO `ea6818f2…` **Stock Mode** Pixel Launcher with `3-button` navigation selected |
| [docs/screenshots/mode_custom_desktop.png](docs/screenshots/mode_custom_desktop.png) | ISO `ea6818f2…` live round-trip back to **Customized Mode** |
| [docs/screenshots/capiva_final_side_by_side.png](docs/screenshots/capiva_final_side_by_side.png) | ISO `0a44b6a2…` side-by-side comparison: official CapivaOS 17 `04-quick-settings.png` (left) vs live Control Center (right) |
| [docs/screenshots/capiva_final_main.png](docs/screenshots/capiva_final_main.png) | ISO `0a44b6a2…` live desktop with exact 1:1 CapivaOS Control Center |
| [docs/screenshots/capiva_final_wifi.png](docs/screenshots/capiva_final_wifi.png) | ISO `0a44b6a2…` `Internet` / Wi-Fi subpage |
| [docs/screenshots/capiva_final_sound.png](docs/screenshots/capiva_final_sound.png) | ISO `0a44b6a2…` compact 5-stream `Sound` subpage cleanly above the `62dp` bottom taskbar |
| [docs/screenshots/capiva_final_edit_tiles.png](docs/screenshots/capiva_final_edit_tiles.png) | ISO `0a44b6a2…` `Edit tiles` subpage showing all 6 active tiles, `↑`/`↓` arrows, and M3 pill switches |
| [docs/screenshots/capiva_final_edit_reordered.png](docs/screenshots/capiva_final_edit_reordered.png) | ISO `0a44b6a2…` `Edit tiles` after toggling `Auto-rotate` OFF |
| [docs/screenshots/capiva_v2_bt.png](docs/screenshots/capiva_v2_bt.png) | ISO `754d1c24…` `Bluetooth` subpage |
| [docs/screenshots/capiva_v2_modes.png](docs/screenshots/capiva_v2_modes.png) | ISO `754d1c24…` `Modes` (DND) subpage |
| [docs/screenshots/capiva_v2_cast.png](docs/screenshots/capiva_v2_cast.png) | ISO `754d1c24…` `Cast` subpage |
| [docs/screenshots/capiva_v2_power.png](docs/screenshots/capiva_v2_power.png) | ISO `754d1c24…` `Power` 2×2 subpage |
| [docs/screenshots/v3_bar_zoom.png](docs/screenshots/v3_bar_zoom.png) | 2× zoomed taskbar showing `|` divider, `20dp × 4dp` active blue pill, and `6dp × 4dp` white dot |
| [docs/screenshots/v3_cal_and_ds.png](docs/screenshots/v3_cal_and_ds.png) | Centered `760dp` `Desktop & taskbar` layout |
| [docs/shell-input.md](docs/shell-input.md) | OpenCode `/dev/input` `tmpfs` hotplug investigation and `softpipe` input timing measurements |
| [releases/android18-beta2-pc-x86_64.iso.sha256](releases/android18-beta2-pc-x86_64.iso.sha256) | `26b2a6f8454686ca6010406fb518f57128bcc77334a5bd1e0fd3c251e26af097` (`3.8 GiB`) |

Excluded from Git: `*.iso`, `*.img` (except `prebuilt/boot/a18pc-initrd.img`), `downloads/*`, `overlay.jks`, `.build/`, `overlays/out/`.
