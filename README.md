# akrum-bakrum — Android 18 Beta 2 x86_64 PC OS Port

Experimental bootable **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`)** live ISO combining Google's official `x86_64` Android 18 Beta 2 userspace (`system`, `system_ext`, `product`) with an independent Phase 1 PC boot/UX stack: standalone GRUB2 theme, custom BusyBox initramfs (`a18pc-initrd.img`), custom `bootanimation.zip`, 5 self-built static RROs (collapsing the stock `StatusBar` to `0dp`, hiding the stock `Taskbar`/`NavigationBar`, embedding `Blue iris` as the native `default_wallpaper`, enabling dark mode, and styling `42dp` freeform window headers & `33dp` QS corners), `init.a18pc.rc` auto-provisioning, and `A18PcShell.apk` (`org.a18pc.shell`).

> **Phase 1 vs Phase 2 & AOSP Scope:** Bootloader, initramfs, boot animation, overlays, `About PC` branding, `default_wallpaper`, and desktop shell UX are independent of CapivaOS (CapivaOS `PcInstaller.apk` / capybara splash are removed). Recompiling `SystemUIGoogle.apk` / `services.jar` / `frameworks/base` directly requires Google's proprietary Android 18 AOSP source tree; Phase 2 (replacing the CapivaOS `Linux 7.2.15-lineage-pc` kernel and `/vendor` tree) remains future work.
> **Note:** Uses Google's official `x86_64` Android 18 Beta 2 system image rather than ARM64 Pixel GSIs (`cheetah`), which cannot execute natively on x86_64 PCs.

## Fresh-ISO Verified Golden Gate Desktop UI (QEMU TCG `softpipe`, zero manual `adb install`)

Cloned from `https://golden-gate-android18-sj.plumpskylark16.chatgpt.site/` (exact downloaded HTML saved at [docs/golden_gate_desktop_ui.html](docs/golden_gate_desktop_ui.html)), extracting real `Google Sans` TTF fonts (`400`/`500`/`600`) and both wallpapers (`Blue iris` and `Golden Gate`) into `A18PcShell.apk` + native `DesktopHomeActivity` and `A18PcFrameworkOverlay`.

| Mode 1 · Standard Android (`Blue iris`) | Mode 2 · Single Bar (`0dp` top bar) | Mode 3 · Dock + Dynamic Menu Bar |
| :---: | :---: | :---: |
| ![Standard Android](docs/screenshots/gg_standard.png) | ![Single Bar](docs/screenshots/gg_single_bar.png) | ![Dock mode](docs/screenshots/gg_dock.png) |

| Freeform `About PC` (`42dp` header, dynamic `Settings` title) | Start Menu (Category view, no icon duplicates) | Classic Launchpad (Full-screen) |
| :---: | :---: | :---: |
| ![Freeform About PC](docs/screenshots/iso_freeform_about_pc.png) | ![Start Menu](docs/screenshots/gg_start_menu.png) | ![Classic Launchpad](docs/screenshots/gg_classic_launchpad.png) |

| Modern Library (Sticky filter chips) | Quick Settings (`346dp`, `33dp` radius) | Notifications Panel (live system alerts) |
| :---: | :---: | :---: |
| ![Modern Library](docs/screenshots/gg_modern_library.png) | ![Quick Settings](docs/screenshots/gg_quick_settings.png) | ![Notifications](docs/screenshots/gg_notifications.png) |

| Desktop & taskbar Settings | Golden Gate Theme + Wallpaper | Universal Search (`#spot`) |
| :---: | :---: | :---: |
| ![Desktop & taskbar](docs/screenshots/gg_settings_desktop.png) | ![Golden Gate Home](docs/screenshots/gg_golden_gate_home.png) | ![Universal Search](docs/screenshots/gg_golden_gate_search.png) |

| Universal Search over Freeform `About PC` | Standalone GRUB2 Boot Menu |
| :---: | :---: |
| ![Search over Freeform](docs/screenshots/gg_search.png) | ![GRUB2 Menu](docs/screenshots/real_grub_menu.png) |

## Bootable ISO

Latest locally built and verified ISO: `android18-beta2-pc-x86_64.iso` (`3.8 GiB`)

Expected SHA-256 ([releases/android18-beta2-pc-x86_64.iso.sha256](releases/android18-beta2-pc-x86_64.iso.sha256)):
```
cfe9bcc0fbe78828b4fc0910bca5d1630462cb8cc0318296391bab77f804d995  android18-beta2-pc-x86_64.iso
```

*(Boot in QEMU TCG/KVM via `./scripts/qemu_test.sh`, which uses `-device usb-mouse`, `virtio-vga 1280×720`, serial logging, monitor socket, and ADB forwarded on `127.0.0.1:5555`.)*

## What's Inside

See **[USED_FILES_AND_LINKS.md](USED_FILES_AND_LINKS.md)** for the full file-by-file inventory, SHA-256 checksums, and upstream URLs.

- `scripts/build_hybrid.sh` — builds the hybrid Android 18 + PC EROFS rootfs image, removes `MultiDisplayProvider.apk` and `PcInstaller.apk`, copies 3 required userdebug test `.bpf` objects, labels added symlinks/files with `security.selinux`, patches `system/bin/init` at `0x11c35e` so `SelinuxSetEnforcement()` stays permissive (`0`), and installs all 5 self-built RROs and `A18PcShell.apk`.
- `scripts/build_iso.sh` — masters the standalone BIOS+UEFI GRUB2 ISO with custom theme (`configs/grub_theme/`), custom initramfs (`prebuilt/boot/a18pc-initrd.img`), `enforcing=0` on all entries, and `androidboot.nodexopt=1` on Debug entry 2.
- `src/initramfs/init` & `prebuilt/boot/a18pc-initrd.img` — custom BusyBox initramfs (no `pc-init` or capybara splash); prepares `/dev/{block,socket,pts}` and `/mnt/newroot/{debug_ramdisk,second_stage_resources,mnt}` before `switch_root`.
- `prebuilt/media/bootanimation.zip` & `scripts/generate_branding_assets.py` — custom uncompressed boot animation and GRUB theme generator.
- `overlays/build_overlays.sh` — builds and signs 5 independent static RROs (all `[x]` enabled out of the box):
  - `A18PcFrameworkOverlay` (`android`): `status_bar_height_{default,portrait,landscape}=0dp`, `config_showNavigationBar=false`, `config_defaultNightMode=2` (Dark default), native `default_wallpaper.jpg` (`Blue iris` across `nodpi`, `sw600dp-nodpi`, `sw720dp-nodpi`), `42dp` freeform header height, `30dp`/`24dp`/`20dp` radii, desktop mode hosting, Slate battery paths, Blue iris shade colors.
  - `A18PcSystemUIOverlay` (`com.android.systemui`): `status_bar_height=0dp`, transparent `status_bar_clock_color=#00000000`, `42dp` freeform decor caption, `33dp` window control buttons & QS corner radius, `19dp` dragged task radius, Blue iris decor/shade fallback colors.
  - `A18PcLauncherOverlay` (`com.google.android.apps.nexuslauncher`): `desktop_form_factor=false` and `reduce_workspace_blur_usage=true` (kept as fallback; `NexusLauncher` is disabled on boot).
  - `A18PcSettingsOverlay` (`com.android.settings`): renames *About phone* to **`About PC`**.
  - `A18PcSettingsProviderOverlay` (`com.android.providers.settings`): desktop SettingsProvider defaults.
- `src/a18pcshell/` & `src/a18pcshell/build_a18pcshell.sh` — privileged desktop shell (`A18PcShell.apk`, `org.a18pc.shell`):
  - Renders via `WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY` (above stock windows and visible over `Settings`).
  - **3 Desktop Modes**: `Standard Android` (`35dp` translucent gradient top bar + `62dp` bottom taskbar), `Single Bar` (`0dp` top bar; tray & stacked clock integrated inside bottom `62dp` bar), `Dock` (`36dp` top menu bar with dynamic active-app title from `PcAccessibilityService` + centered floating `62dp` pill dock & auto-hide option).
  - **3 App Launchers**: `Start menu` (Category / Grid / List views; blank empty slots in mini 2×2 folder thumbnails), `Classic Launchpad` (full-screen paged grid), `Modern library` (sticky category filter chips).
  - **Quick Settings (`346dp`, `33dp` radius)**: Wi-Fi/Bluetooth wide pills, split-track vertical-thumb Brightness & Volume sliders, 12 tiles + Edit/Sound/Wi-Fi/BT sub-pages & Power menu.
  - **Notifications popup (`346dp`, `33dp` radius)**, **Universal Search (`625dp`)**, **Native `DesktopHomeActivity`** (scalloped analog clock + weather badge + shortcuts), and **`DesktopSettingsActivity`** (`Desktop & taskbar` w/ 6 live wallpaper-backed previews + `Wallpaper & style` switching `Blue iris` / `Golden Gate`).
  - **Freeform launcher** (`PcOverlayService.launchFreeform()`): cascading bounds + `setLaunchWindowingMode(5)`.
- `configs/init/init.a18pc.rc` — on `sys.boot_completed=1`, enables freeform globals (`enable_freeform_support=1`, `enable_non_resizable_multi_window=1`, `force_desktop_mode_on_external_displays=1`, `override_desktop_mode_features=1`, `force_resizable_activities=1`), touchpad flags (`touchpad_tap_to_click=1`, `touchpad_tap_dragging=1`), `A18PcShell` appops, then sequentially disables `com.google.android.apps.nexuslauncher`, sets `org.a18pc.shell/.DesktopHomeActivity` as `HOME`, enables `PcNotificationListenerService` & `PcAccessibilityService`, starts `PcOverlayService`, and launches `HOME`.

## Verification Results (Fresh ISO Boot — `cfe9bcc0...`)

- **Out-of-the-box boot & SELinux:** Fresh ISO booted straight to `sys.boot_completed=1` (`Debug: Serial Console + ADB` entry) in `Permissive` mode with zero manual `adb install` or setup commands.
- **Native RRO verification:** All 5 `org.a18pc.overlay.*` packages reported `[x]` enabled. `cmd overlay lookup` confirmed `status_bar_height=0.0dip`, `status_bar_height_default=0.0dip`, `status_bar_height_landscape=0.0dip`, `desktop_view_default_header_height=42.0dip`, `freeform_decor_caption_height=42.0dip`, and `qs_corner_radius=33.0dip`.
- **Zero stock StatusBar / Taskbar leak:** `dumpsys window windows` reported `Window{599aa62 u0 StatusBar}` at `(0,0)(fillx0)` across all 4 rotations and zero `Taskbar` / `NavigationBar` windows.
- **Crash audit:** Zero `com.android.systemui`, `org.a18pc.shell`, `com.android.settings`, or `NexusLauncher` crashes (1 unrelated background `GoogleTTS.apk` `SIGSEGV` occurred in `SynthThread` / `AndroidComposerImpl.readBuffered`).
- **Home & Launcher auto-provisioning:** `pm list packages -d` confirmed `com.google.android.apps.nexuslauncher` disabled automatically; `HOME` resolved to `org.a18pc.shell/.DesktopHomeActivity`; `enabled_accessibility_services` and `accessibility_enabled=1` active automatically.
- **All 3 modes & dynamic menu bar verified live:** `Standard Android` (`gg_standard.png`), `Single Bar` (`gg_single_bar.png` — zero top bar), `Dock` (`gg_dock.png` — `Desktop` updates dynamically to `Settings` in `iso_freeform_about_pc.png`).
- **Native freeform (`Desk`):** `am start --windowingMode 5 -a android.settings.DEVICE_INFO_SETTINGS` launched `Task #12 com.android.settings` inside `Task #10 name=Desk` (`mode=freeform`, `mBounds=Rect(179, 75 - 1100, 593)`) with `42dp` caption (`About PC ⌄`, `—`, `□`, `×`).
- **Brightness slider drag:** Dragging the Quick Settings brightness slider updated `screen_brightness` from `102` → `255`.
- **Themes & panels:** Verified `Start menu` (no duplicate mini-folder icons), `Classic Launchpad`, `Modern library`, `Quick Settings`, `Notifications`, `Desktop & taskbar`, `Universal Search`, and `Golden Gate` sunset theme/wallpaper live.
- **Mouse / Touchpad:** `scripts/qemu_test.sh` uses `-device usb-mouse` (`BTN_MOUSE` verified previously on `/dev/input/event5`). `touchpad_tap_to_click=1` and `touchpad_tap_dragging=1` are set on boot.

## Known Caveats

- **Minor UI polish item:** In `NotificationsPanelView`, the floating `Clear all` pill overlaps the bottom-right corner of the second notification card when scrolled at the top (`gg_notifications.png`).
- **Unrelated background `GoogleTTS` crash:** One `SIGSEGV` occurred inside `GoogleTTS.apk` (`AndroidComposerImpl.readBuffered`, `SynthThread`) during first-boot background startup; it does not affect the desktop shell, window manager, or SystemUI.
- **Touchpad hardware testing:** Automated `uinput` multitouch testing (`tp_test.c`) previously hit `EventHub` permission races on hot-created `/dev/input/event6`, so physical laptop I2C multitouch tap-to-drag remains untested on real hardware.
- **API compatibility props:** `ro.build.version.release=17`, `sdk=37`, `sdk_full=37.2`, `codename=DEV`, and `preview_sdk=3802` are preserved; *About PC* displays `18 Beta 2` and `Android 18 Beta 2 PC (DP21.261204.009)` via `ro.build.version.release_or_preview_display` and `ro.build.display.id`.
- **Software rendering:** Under CPU-only QEMU TCG `softpipe`, first-boot GMS verification and `HWUI` frame rendering take several seconds per frame. Real PC hardware / KVM GPU passthrough is untested.
- **Google `Terminal 16` (`x86_64`)** is not bundled (APKMirror blocks direct downloads with Cloudflare HTTP 403).
- **Signing keystore (`overlay.jks`)** is excluded from Git and generated locally by `overlays/build_overlays.sh`.
