<p align="center">
  <img src="docs/screenshots/veeraos_banner.jpg" alt="VeeraOS — Android 18 Beta 2 x86_64 PC Port" width="100%" />
</p>

# VeeraOS — Android 18 Beta 2 (`x86_64`) PC OS Port

Bootable **Android 18 Beta 2 (`DP21.261204.009`, `x86_64`)** desktop OS for PCs (BIOS & UEFI) combining Google's `x86_64` userspace with an independent Phase 1 boot & UX layer: standalone GRUB2 bootloader & theme, custom BusyBox initramfs (`a18pc-initrd.img`), custom `bootanimation.zip`, 5 self-built static RRO overlays, **Dual OS Mode** (Stock Pixel OS ↔ Customized VeeraOS Desktop), dark slate-teal Control Center with live subpages, standalone GPT Installer + A/B slots + version-checked SourceForge OTA & Add-ons, and an opt-in **consent-gated Cloud Log Recorder** (Next.js 15.5.31 on Vercel).

> **Note:** Read **[docs/VEERAOS_CONTEXT_FOR_BOT.md](docs/VEERAOS_CONTEXT_FOR_BOT.md)** for the full technical context, dependency breakdown, and honest FAQ.

---

## Downloads & Live Links

| Resource | Link |
| :--- | :--- |
| **SourceForge Project & Files** | https://sourceforge.net/projects/veeraos/files/ |
| **VeeraOS v9 ISO (`Android 18/`, `4.0G`)** | https://sourceforge.net/projects/veeraos/files/Android%2018/android18-beta2-pc-x86_64.iso/download |
| **SHA-256 Checksum** | https://sourceforge.net/projects/veeraos/files/Android%2018/android18-beta2-pc-x86_64.iso.sha256/download |
| **OTA Manifest (`OTA/`)** | https://sourceforge.net/projects/veeraos/files/OTA/ota-manifest.json/download |
| **Add-ons Manifest (`Addons/`)** | https://sourceforge.net/projects/veeraos/files/Addons/addons-manifest.json/download |
| **Live Cloud Log Recorder (Vercel)** | https://veeraos-logrecorder.vercel.app |

Expected SHA-256 ([releases/android18-beta2-pc-x86_64.iso.sha256](releases/android18-beta2-pc-x86_64.iso.sha256)):
```text
3087940ed3a50dd9b096fd73f9c52283c7db56c7712b9815895273e87d86f08a  android18-beta2-pc-x86_64.iso
```

---

## Screenshots

### Latest Desktop, Control Center & Settings (v6–v8)

| Desktop & Status Pill (`v8_desktop.png`) | Dark Control Center (`v6_cc_open.png`) | VeeraOS Settings & Gemini Shake (`v7_settings_end.png`) |
| :---: | :---: | :---: |
| ![VeeraOS v8 Desktop](docs/screenshots/v8_desktop.png) | ![VeeraOS Dark Control Center](docs/screenshots/v6_cc_open.png) | ![VeeraOS Settings](docs/screenshots/v7_settings_end.png) |

### Boot, Dual Mode, Installer & Beta Notice

| GRUB2 Boot Menu (`veeraos_grub_menu.png`) | Dual Mode Chooser (`m3e_mode_chooser.png`) | Installer & Disk Manager (`installer_ui.png`) |
| :---: | :---: | :---: |
| ![VeeraOS GRUB Menu](docs/screenshots/veeraos_grub_menu.png) | ![Dual Mode Chooser](docs/screenshots/m3e_mode_chooser.png) | ![Installer GUI](docs/screenshots/installer_ui.png) |

| First-Boot Beta Notice (`veeraos_beta_notice_final.png`) | Modern App Library (`gg_modern_library.png`) | Top-Right Status Pill Zoom (`v8_status_crop.png`) |
| :---: | :---: | :---: |
| ![Beta Notice](docs/screenshots/veeraos_beta_notice_final.png) | ![Modern App Library](docs/screenshots/gg_modern_library.png) | ![Status Pill Crop](docs/screenshots/v8_status_crop.png) |

---

## Key Features (v9)

- **Dual OS Mode (switch anytime):** **Stock Mode (Google Pixel OS)** ↔ **Customized Mode (VeeraOS Desktop)** via `bin/a18pc-mode-daemon` with readiness-checked `SystemUI` restarts and hardened command validation (`set -f`, whitelist, no `..` traversal or unexpected flags).
- **Desktop Shell (`A18PcShell.apk` / `org.a18pc.shell`):**
  - 3 desktop bar modes (`Standard Android`, `Single Bar`, `Dock` w/ auto-hide) and 3 launcher styles (`Start menu`, `Classic Launchpad`, `Modern library`).
  - Snap-to-grid (`96dp`) persistent desktop shortcuts, scalloped Clock+Date widget, and instant navy gradient fallback on boot.
  - Dark slate-teal Control Center (`#142428` / `#1E3439` / `#1C6872`) obeying Dark Theme, sun brightness slider, live `Ethernet / Connected`, balanced 2×2 wide + 4×2 compact grid, and live subpages (`Internet`, `Bluetooth`, `Sound`, `Modes`, `Cast`, `Power`, `Edit tiles`).
  - Distinct top-right status pill icons: **Ethernet (`<->`) / Wi-Fi / Wi-Fi Off** + live **Speaker / Muted** volume icon + battery badge when present.
  - Distinct **teal sliders** dock icon for `DesktopSettingsActivity` (`46dp` top / `88dp` bottom clearance padding, `android:hardwareAccelerated="false"` for crisp `softpipe` rendering).
  - **Cursor shake to Gemini** with `Sensitivity` (`Low / Medium / High`) and `Action` (`Floating card / Android Assist`), plus graceful hover fallback.
  - Keyboard shortcuts (`Super`, `Ctrl+Esc`, `Alt+Tab`, `Meta+D`, `Meta+L`, `Meta+I`).
- **Standalone Installer, A/B Slots & SourceForge OTA / Add-ons (`bin/a18pc-installer` + `InstallerActivity`):**
  - GPT UEFI + BIOS installer with real copy progress and SHA-256 verification.
  - A/B slot update & rollback (`slot_a` / `slot_b`).
  - Version-checked **OTA** and **Add-ons** scanning both local paths and SourceForge manifests (`NEW`, `UPDATE_AVAILABLE`, `UP_TO_DATE`, `OLDER_VERSION`), blocking accidental downgrades unless `force` is passed.
- **Privacy-First Cloud Log Recorder (`web/veeraos-logrecorder/`, Next.js 15.5.31):**
  - Opt-in only (`log_consent=0` by default). Nothing leaves the device until the user explicitly agrees via toggle or the **Agree & Send** confirmation dialog.
  - Deployed live at https://veeraos-logrecorder.vercel.app (`GET /api/health`, `GET/POST /api/logs`, `GET/DELETE /api/logs/[id]`).

---

## Support the Project — Build VPS Needed

Right now, VeeraOS repackages the `system.img` without a full AOSP build machine. To move to **Phase 2 (full native AOSP source builds, platform-signed `A18PcShell`, native `InsetsSourceProvider` bars, icon shape overlays, and an independent kernel)**, we are looking for community/sponsor support to provide a build server:

- **RAM:** `128 GB`
- **CPU:** `96 cores`
- **Storage:** `1 TB` SSD/NVMe

---

## Repository Layout

- `src/a18pcshell/` — `A18PcShell.apk` desktop shell, Control Center, Settings, Mode Chooser, Beta Notice & Installer UI.
- `bin/` — `a18pc-installer` (GPT installer, A/B slots, version-checked OTA/Add-ons, consent-gated log push) & `a18pc-mode-daemon`.
- `overlays/` — 5 self-built static RRO overlays (`A18PcFrameworkOverlay`, `A18PcSystemUIOverlay`, `A18PcLauncherOverlay`, `A18PcSettingsOverlay`, `A18PcSettingsProviderOverlay`) + custom bar overlays.
- `src/initramfs/` & `prebuilt/boot/` — Custom BusyBox initramfs (`a18pc-initrd.img`) with isolated `/dev/input` hotplug fix.
- `configs/` — GRUB2 theme, `init.a18pc.rc`, build props, permissions XMLs.
- `releases/` — `ota-manifest.json`, `addons-manifest.json`, and latest `.sha256`.
- `web/veeraos-logrecorder/` — Next.js 15.5.31 Log Recorder dashboard & API deployed on Vercel.
- `scripts/` — `build_hybrid.sh`, `build_iso.sh`, `qemu_test.sh`, `check_mouse.py`.
- `docs/` — Screenshots and [VEERAOS_CONTEXT_FOR_BOT.md](docs/VEERAOS_CONTEXT_FOR_BOT.md).

---

## Known Limitations (Current Phase 1)

- **Android 17 / SDK 37 strings:** Google's Beta 2 (`DP21.261204.009`) keeps `release=17` and `sdk=37` internally; *About PC* displays `18 Beta 2`.
- **`MONITOR_INPUT` signature mismatch:** `com.android.systemui` is signed with Google's platform key, so global cursor shake needs full AOSP (`certificate: "platform"`); hover fallback is used for now.
- **`ACCESSIBILITY_OVERLAY` bars:** Native `InsetsSourceProvider` top bar/dock integration requires rebuilding SystemUI/WindowManager from AOSP.
- **Icon shape overlays:** `com.android.theme.icon.*` overlays require full AOSP overlay builds.
- **Vercel Log Recorder storage:** Currently uses ephemeral `/tmp` + memory cache; durable Redis/Postgres storage is planned.
- **Touchpad hardware:** Physical laptop I2C multitouch tap-to-drag remains untested across diverse hardware (QEMU USB mouse coldboot & hotplug are verified).

---

## Credits

- **Google / AOSP** — Android 18 Beta 2 (`DP21.261204.009`) `x86_64` userspace & Material 3 Expressive design system.
- **LineageOS / PC Android community** — Base `Linux 7.2.15-lineage-pc` kernel & hardware layer (Phase 1).
- **mateusseiboth (`android_vendor_pc_ui`)** — Desktop PC UI & Control Center design inspiration.
- **GNU GRUB2 & BusyBox** — Bootloader & initramfs tooling.
- **QEMU & OVMF** — Virtualization & UEFI verification harness.
- **SourceForge** — ISO, OTA, and Add-ons mirror hosting.
- **Next.js & Vercel** — Cloud Log Recorder framework and hosting.
- All testers and contributors sending QA reports and feedback!
