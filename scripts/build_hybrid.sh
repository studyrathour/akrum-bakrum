#!/usr/bin/env bash
set -euo pipefail

BASE="/home/antigravity/android18-pc"
MNT="$BASE/work/mnt"
ROOT="$BASE/work/hybrid_root"
OUT_IMG="$BASE/work/hybrid_system.img"

echo "[1/6] Preparing clean hybrid_root..."
sudo rm -rf "$ROOT"
sudo mkdir -p "$ROOT"

echo "[2/6] Copying Android 18 Beta 2 x86_64 system (preserving UIDs/GIDs/caps/SELinux xattrs)..."
sudo rsync -aHAX --numeric-ids --exclude='lost+found' "$MNT/a18_sys/" "$ROOT/"

echo "[3/6] Merging Android 18 system_ext and product + CapivaOS PC vendor..."
sudo rm -rf "$ROOT/system_ext" "$ROOT/product" "$ROOT/vendor"
sudo rm -rf "$ROOT/system/system_ext" "$ROOT/system/product" "$ROOT/system/vendor"
sudo mkdir -p "$ROOT/system/system_ext" "$ROOT/system/product" "$ROOT/system/vendor"
sudo rsync -aHAX --numeric-ids --exclude='lost+found' "$MNT/a18_ext/" "$ROOT/system/system_ext/"
sudo rsync -aHAX --numeric-ids --exclude='lost+found' "$MNT/a18_prod/" "$ROOT/system/product/"
sudo rsync -aHAX --numeric-ids --exclude='lost+found' "$MNT/cap/system/vendor/" "$ROOT/system/vendor/"

# Create CapivaOS monolithic root symlinks
sudo ln -sfn /system/system_ext "$ROOT/system_ext"
sudo ln -sfn /system/product "$ROOT/product"
sudo ln -sfn /system/vendor "$ROOT/vendor"
sudo chown -h 0:0 "$ROOT/system_ext" "$ROOT/product" "$ROOT/vendor"
sudo python3 - "$ROOT" << 'PY'
import os, sys
root = sys.argv[1]
labels = {
    os.path.join(root, "system_ext"): b"u:object_r:system_file:s0\0",
    os.path.join(root, "product"): b"u:object_r:system_file:s0\0",
    os.path.join(root, "vendor"): b"u:object_r:vendor_file:s0\0",
}
for path, val in labels.items():
    os.setxattr(path, b"security.selinux", val, follow_symlinks=False)
PY

echo "[4/6] Patching vendor/product/system_ext props, VINTF, and PC permissions..."
# 4a. Patch vendor/build.prop for pure 64-bit Android 18 (x86_64 + arm64-v8a berberis)
VPROP="$ROOT/system/vendor/build.prop"
sudo python3 - "$VPROP" << 'PY'
import sys
p = sys.argv[1]
txt = open(p, "r").read()
repls = [
    ("ro.zygote=zygote64_32", "ro.zygote=zygote64"),
    ("ro.vendor.product.cpu.abilist=x86_64,x86", "ro.vendor.product.cpu.abilist=x86_64,arm64-v8a"),
    ("ro.vendor.product.cpu.abilist32=x86", "ro.vendor.product.cpu.abilist32="),
    ("ro.vendor.product.cpu.abilist64=x86_64", "ro.vendor.product.cpu.abilist64=x86_64,arm64-v8a"),
    ("ro.bionic.2nd_arch=x86", "ro.bionic.2nd_arch="),
    ("dalvik.vm.isa.x86.variant=x86_64", "#dalvik.vm.isa.x86.variant=x86_64"),
    ("dalvik.vm.isa.x86.features=default", "#dalvik.vm.isa.x86.features=default"),
]
for a, b in repls:
    txt = txt.replace(a, b)
txt += "\n# Hybrid Android 18 PC overrides\nro.product.build.16k_page.enabled=false\n"
open(p, "w").write(txt)
PY

# 4b. Patch system/build.prop & product/etc/build.prop for Android 18 Beta 2 PC branding & 4 KB pages
SPROP="$ROOT/system/build.prop"
sudo python3 - "$SPROP" << 'PY'
import sys
p = sys.argv[1]
txt = open(p, "r").read()
txt = txt.replace("ro.build.version.release_or_preview_display=DEV",
                  "ro.build.version.release_or_preview_display=18 Beta 2")
txt = txt.replace("ro.build.display.id=generic_system_google-userdebug DEV DP21.261204.009 17239458 dev-keys",
                  "ro.build.display.id=Android 18 Beta 2 PC (DP21.261204.009)")
open(p, "w").write(txt)
PY
PPROP="$ROOT/system/product/etc/build.prop"
sudo python3 - "$PPROP" << 'PY'
import sys
p = sys.argv[1]
txt = open(p, "r").read()
repls = [
    ("ro.build.characteristics=emulator", "ro.build.characteristics=desktop"),
    ("ro.product.page_size=16384", "ro.product.page_size=4096"),
    ("ro.build.version.release_or_preview_display=DEV", "ro.build.version.release_or_preview_display=18 Beta 2"),
    ("ro.build.display.id=sdk_gphone16k_x86_64-userdebug DEV DP21.261204.009 17239458 dev-keys", "ro.build.display.id=Android 18 Beta 2 PC (DP21.261204.009)"),
    ("remote_provisioning.tee.rkp_only=1", "#remote_provisioning.tee.rkp_only=1"),
    ("remote_provisioning.strongbox.rkp_only=1", "#remote_provisioning.strongbox.rkp_only=1"),
]
for a, b in repls:
    txt = txt.replace(a, b)
txt += """
# Hybrid Android 18 PC desktop overrides
persist.settings.large_screen_opt.enabled=true
ro.surface_flinger.pacesetter_prefers_internal=true
ro.surface_flinger.set_touch_timer_ms=0
ro.surface_flinger.supports_background_blur=1
ro.audio.ihaladaptervendorextension_enabled=false
ro.pm.ignore_32bit_abi_preference=true
ro.sf.lcd_density=160
qemu.hw.mainkeys=1
"""
open(p, "w").write(txt)
PY

# 4c. Copy CapivaOS PC desktop feature permissions + akrum-bakrum android.hardware.type.pc into product
for f in pc-desktop-gms.xml android.software.freeform_window_management.xml; do
    if [ -f "$MNT/cap/system/product/etc/permissions/$f" ]; then
        sudo cp -a "$MNT/cap/system/product/etc/permissions/$f" "$ROOT/system/product/etc/permissions/$f"
    fi
done
CHROME_VENDOR_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/vendor/custom/apps/ChromeDesktop"
for perm_xml in android.hardware.type.pc.xml privapp-permissions-chromiumdesktop.xml privapp-permissions-chromedesktop.xml; do
    if [ -f "$CHROME_VENDOR_DIR/$perm_xml" ]; then
        sudo cp -f "$CHROME_VENDOR_DIR/$perm_xml" "$ROOT/system/product/etc/permissions/$perm_xml"
        sudo chmod 0644 "$ROOT/system/product/etc/permissions/$perm_xml"
        sudo chown 0:0 "$ROOT/system/product/etc/permissions/$perm_xml"
    fi
done
# Preinstall Chromium Desktop x64 (org.chromium.chrome, extensions) alongside Google Chrome (com.android.chrome)
CHROMIUM_APK="$BASE/work/chromium_desktop/ChromiumDesktop.apk"
if [ -f "$CHROMIUM_APK" ]; then
    sudo mkdir -p "$ROOT/system/product/priv-app/ChromiumDesktop"
    sudo cp -f "$CHROMIUM_APK" "$ROOT/system/product/priv-app/ChromiumDesktop/ChromiumDesktop.apk"
    sudo chmod 0644 "$ROOT/system/product/priv-app/ChromiumDesktop/ChromiumDesktop.apk"
    sudo chown -R 0:0 "$ROOT/system/product/priv-app/ChromiumDesktop"
fi

# 4d. Merge CapivaOS codec2 pc HAL into framework compatibility_matrix.device.xml
FCM="$ROOT/system/etc/vintf/compatibility_matrix.device.xml"
sudo python3 - "$FCM" << 'PY'
import sys
p = sys.argv[1]
txt = open(p, "r").read()
c2_xml = """    <hal format="aidl" optional="true">
        <name>android.hardware.media.c2</name>
        <version>1</version>
        <interface>
            <name>IComponentStore</name>
            <instance>pc</instance>
        </interface>
    </hal>
</compatibility-matrix>"""
if "android.hardware.media.c2" not in txt:
    txt = txt.replace("</compatibility-matrix>", c2_xml)
    open(p, "w").write(txt)
PY

# 4e. Install independent akrum-bakrum overlays, A18PcShell, bootanimation, prebuilts, perms & patches
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

sudo rm -rf "$ROOT/system/system_ext/priv-app/PcTaskManager" \
            "$ROOT/system/product/app/BlueTaskManager" \
            "$ROOT/system/system_ext/etc/permissions/privapp-permissions-pctaskmanager.xml" \
            "$ROOT/system/system_ext/etc/permissions/pctaskmanager-readproc.xml"

sudo mkdir -p "$ROOT/system/product/overlay" \
              "$ROOT/system/product/app/PcWallpapers" \
              "$ROOT/system/product/media" \
              "$ROOT/system/product/etc/default-permissions" \
              "$ROOT/system/system_ext/priv-app/A18PcShell" \
              "$ROOT/system/system_ext/etc/permissions"

# Independent Phase 1 RROs (replaces legacy PcDesktopSettingsOverlay & PcDesktopSettingsProviderOverlay)
for rro in "$REPO_ROOT/prebuilt/overlays/"*.apk; do
    if [ -f "$rro" ]; then
        sudo cp -f "$rro" "$ROOT/system/product/overlay/"
    fi
done
sudo chmod 0644 "$ROOT/system/product/overlay/"*.apk
sudo chown 0:0 "$ROOT/system/product/overlay/"*.apk

# Custom independent VeeraOS bootanimation.zip (uncompressed ZIP_STORED)
if [ -f "$REPO_ROOT/prebuilt/media/bootanimation.zip" ]; then
    sudo cp -f "$REPO_ROOT/prebuilt/media/bootanimation.zip" "$ROOT/system/product/media/bootanimation.zip"
    sudo chmod 0644 "$ROOT/system/product/media/bootanimation.zip"
    sudo chown 0:0 "$ROOT/system/product/media/bootanimation.zip"
fi

# System apps (A18PcShell + wallpapers; excludes both Task Manager apps and legacy PcInstaller)
for pair in \
    "A18PcShell.apk:$ROOT/system/system_ext/priv-app/A18PcShell/A18PcShell.apk" \
    "PcWallpapers.apk:$ROOT/system/product/app/PcWallpapers/PcWallpapers.apk"; do
    src="$REPO_ROOT/prebuilt/apks/${pair%%:*}"
    dst="${pair#*:}"
    if [ -f "$src" ]; then
        sudo cp -f "$src" "$dst"
        sudo chmod 0644 "$dst"
        sudo chown 0:0 "$dst"
    fi
done

# Preinstalled Blue Desktop M3 Expressive app suite (Files, Diagnostics, Text Editor)
for pair in \
    "Blue-Files.apk:$ROOT/system/product/app/BlueFiles/BlueFiles.apk" \
    "Blue-Diagnostics.apk:$ROOT/system/product/app/BlueDiagnostics/BlueDiagnostics.apk" \
    "Blue-Text-Editor.apk:$ROOT/system/product/app/BlueTextEditor/BlueTextEditor.apk"; do
    src="$REPO_ROOT/prebuilt/apks/${pair%%:*}"
    dst="${pair#*:}"
    if [ -f "$src" ]; then
        sudo mkdir -p "$(dirname "$dst")"
        sudo cp -f "$src" "$dst"
        sudo chmod 0644 "$dst"
        sudo chown -R 0:0 "$(dirname "$dst")"
    fi
done

for perm in "$REPO_ROOT/configs/permissions/privapp-permissions-"*.xml; do
    if [ -f "$perm" ]; then
        sudo cp -f "$perm" "$ROOT/system/system_ext/etc/permissions/"
    fi
done
if [ -f "$REPO_ROOT/configs/permissions/default-permissions-pc-ui.xml" ]; then
    sudo cp -f "$REPO_ROOT/configs/permissions/default-permissions-pc-ui.xml" \
        "$ROOT/system/product/etc/default-permissions/"
    sudo chmod 0644 "$ROOT/system/product/etc/default-permissions/default-permissions-pc-ui.xml"
    sudo chown 0:0 "$ROOT/system/product/etc/default-permissions/default-permissions-pc-ui.xml"
fi
sudo chmod 0644 "$ROOT/system/system_ext/etc/permissions/"*.xml
sudo chown 0:0 "$ROOT/system/system_ext/etc/permissions/"*.xml

if [ -d "$BASE/work/bpf_compat" ]; then
    sudo rm -rf "$ROOT/system/vendor/bpf_compat"
    sudo cp -a "$BASE/work/bpf_compat" "$ROOT/system/vendor/bpf_compat"
    sudo chown -R 0:0 "$ROOT/system/vendor/bpf_compat"
    sudo chmod 0755 "$ROOT/system/vendor/bpf_compat/netbpfload"
fi

# Android 18 Beta 2 userdebug BpfLoader-rs panics if these three test .bpf objects are missing
for bpf_rel in bpfRingbufProg.bpf kernelWakelockDurationTest.bpf memevents/bpfMemEventsTest.bpf; do
    if [ ! -f "$ROOT/system/etc/bpf/$bpf_rel" ] && [ -f "$MNT/cap/system/etc/bpf/$bpf_rel" ]; then
        sudo cp -a "$MNT/cap/system/etc/bpf/$bpf_rel" "$ROOT/system/etc/bpf/$bpf_rel"
        sudo chown 0:0 "$ROOT/system/etc/bpf/$bpf_rel"
        sudo chmod 0644 "$ROOT/system/etc/bpf/$bpf_rel"
    fi
done

if [ -f "$REPO_ROOT/bin/a18pc-bpf-alias" ]; then
    sudo cp -f "$REPO_ROOT/bin/a18pc-bpf-alias" "$ROOT/system/vendor/bin/a18pc-bpf-alias"
    sudo chmod 0755 "$ROOT/system/vendor/bin/a18pc-bpf-alias"
    sudo chown 0:0 "$ROOT/system/vendor/bin/a18pc-bpf-alias"
fi

if [ -f "$REPO_ROOT/bin/a18pc-mode-daemon" ]; then
    sudo cp -f "$REPO_ROOT/bin/a18pc-mode-daemon" "$ROOT/system/vendor/bin/a18pc-mode-daemon"
    sudo chmod 0755 "$ROOT/system/vendor/bin/a18pc-mode-daemon"
    sudo chown 0:0 "$ROOT/system/vendor/bin/a18pc-mode-daemon"
fi

if [ -f "$REPO_ROOT/bin/a18pc-installer" ]; then
    sudo cp -f "$REPO_ROOT/bin/a18pc-installer" "$ROOT/system/vendor/bin/a18pc-installer"
    sudo chmod 0755 "$ROOT/system/vendor/bin/a18pc-installer"
    sudo chown 0:0 "$ROOT/system/vendor/bin/a18pc-installer"
fi

if [ -d "$REPO_ROOT/prebuilt/installer" ]; then
    sudo mkdir -p "$ROOT/system/vendor/a18pc-installer/grub_theme"
    sudo cp -f "$REPO_ROOT/prebuilt/installer/"* "$ROOT/system/vendor/a18pc-installer/"
    if [ -d "$REPO_ROOT/configs/grub_theme" ]; then
        sudo cp -rf "$REPO_ROOT/configs/grub_theme/." "$ROOT/system/vendor/a18pc-installer/grub_theme/"
    fi
    sudo chown -R 0:0 "$ROOT/system/vendor/a18pc-installer"
    sudo chmod -R a+rX "$ROOT/system/vendor/a18pc-installer"
fi

# Remove crash-looping emulator-only MultiDisplayProvider.apk
sudo find "$ROOT" -iname "MultiDisplayProvider*" -exec rm -rf {} +

# 4f. Install verified init scripts and build.prop snapshots
for pair in \
    "init/hw/init.rc:$ROOT/system/etc/init/hw/init.rc" \
    "init/netbpfload.rc:$ROOT/system/etc/init/netbpfload.rc" \
    "init/surfaceflinger.rc:$ROOT/system/etc/init/surfaceflinger.rc" \
    "init/hw/init.pc.rc:$ROOT/system/vendor/etc/init/hw/init.pc.rc" \
    "init/lights-pc.rc:$ROOT/system/vendor/etc/init/lights-pc.rc" \
    "init/pc-usb-modeswitch.rc:$ROOT/system/vendor/etc/init/pc-usb-modeswitch.rc" \
    "init/init.a18pc.rc:$ROOT/system/vendor/etc/init/init.a18pc.rc" \
    "build_prop/system.build.prop:$ROOT/system/build.prop" \
    "build_prop/product.build.prop:$ROOT/system/product/etc/build.prop" \
    "build_prop/vendor.build.prop:$ROOT/system/vendor/build.prop" \
    "build_prop/vendor.odm.build.prop:$ROOT/system/vendor/odm/etc/build.prop"; do
    src="$REPO_ROOT/configs/${pair%%:*}"
    dst="${pair#*:}"
    if [ -f "$src" ] && [ -d "$(dirname "$dst")" ]; then
        sudo cp -f "$src" "$dst"
        sudo chmod 0644 "$dst"
        sudo chown 0:0 "$dst"
    fi
done

echo "[5/6] Labeling added files and configuring permissive init (SELinux)..."
# Verify precompiled_sepolicy mismatch triggers runtime secilc on Android 18 init
sudo ls -la "$ROOT/system/bin/secilc" "$ROOT/system/vendor/etc/selinux/plat_sepolicy_vers.txt"

# Assign security.selinux xattrs to newly created files/dirs (cp -f leaves them unlabeled)
sudo python3 - "$ROOT" << 'PY'
import glob, os, sys
root = sys.argv[1]
def set_ctx(path, ctx, recursive=False):
    val = (ctx + "\0").encode("ascii")
    if not os.path.lexists(path):
        return
    os.setxattr(path, b"security.selinux", val, follow_symlinks=False)
    if recursive and os.path.isdir(path) and not os.path.islink(path):
        for dp, dns, fns in os.walk(path):
            for name in dns + fns:
                os.setxattr(os.path.join(dp, name), b"security.selinux", val, follow_symlinks=False)

for pat in [
    "system/product/overlay/*.apk",
    "system/product/media/bootanimation.zip",
    "system/product/app/PcWallpapers",
    "system/product/app/BlueFiles",
    "system/product/app/BlueDiagnostics",
    "system/product/app/BlueTextEditor",
    "system/product/priv-app/ChromiumDesktop",
    "system/product/etc/permissions/*.xml",
    "system/system_ext/priv-app/A18PcShell",
    "system/system_ext/etc/permissions/*.xml",
    "system/product/etc/default-permissions/*.xml",
]:
    for p in glob.glob(os.path.join(root, pat)):
        set_ctx(p, "u:object_r:system_file:s0", recursive=True)

set_ctx(os.path.join(root, "system/vendor/etc/init/init.a18pc.rc"), "u:object_r:vendor_configs_file:s0")
set_ctx(os.path.join(root, "system/vendor/bin/a18pc-bpf-alias"), "u:object_r:vendor_file:s0")
set_ctx(os.path.join(root, "system/vendor/bin/a18pc-mode-daemon"), "u:object_r:vendor_file:s0")
set_ctx(os.path.join(root, "system/vendor/bin/a18pc-installer"), "u:object_r:vendor_file:s0")
set_ctx(os.path.join(root, "system/vendor/a18pc-installer"), "u:object_r:vendor_file:s0", recursive=True)

# Google Android 18 Beta 2 (DP21.261204.009) system/bin/init compiles out androidboot.selinux=permissive
# and unconditionally calls security_setenforce(1) at 0x11c35e..0x11c372:
#   e8 cd d2 1a 00   call security_getenforce@plt
#   83 f8 01         cmp  $0x1, %eax
#   74 22            je   +0x22
#   bf 01 00 00 00   mov  $0x1, %edi
#   e8 ce d2 1a 00   call security_setenforce@plt
# Flip the two immediates 0x01 -> 0x00 so Android 18's own init keeps permissive mode (no CapivaOS init).
init_path = os.path.join(root, "system/bin/init")
orig = bytes.fromhex("e8cdd21a0083f8017422bf01000000e8ced21a00")
patched = bytes.fromhex("e8cdd21a0083f8007422bf00000000e8ced21a00")
data = bytearray(open(init_path, "rb").read())
off = 0x11c35e
if data[off:off+len(orig)] == orig:
    data[off:off+len(orig)] = patched
    open(init_path, "wb").write(data)
    set_ctx(init_path, "u:object_r:init_exec:s0")
    print(f"Patched {init_path} SelinuxSetEnforcement -> permissive at 0x{off:x}")
elif data[off:off+len(patched)] == patched:
    print(f"{init_path} already patched permissive at 0x{off:x}")
else:
    raise SystemExit(f"ERROR: Unexpected bytes in {init_path} at 0x{off:x}: {data[off:off+len(orig)].hex()}")
PY

sudo ls -Zd "$ROOT/system_ext" "$ROOT/product" "$ROOT/vendor" \
    "$ROOT/system/system_ext/priv-app/A18PcShell/A18PcShell.apk" \
    "$ROOT/system/product/overlay/A18PcSettingsOverlay.apk" \
    "$ROOT/system/vendor/etc/init/init.a18pc.rc" \
    "$ROOT/system/bin/init"

echo "[6/6] Building EROFS hybrid system.img (lz4hc, 64KB pcluster, 4KB blocks)..."
sudo rm -f "$OUT_IMG"
sudo mkfs.erofs -zlz4 -C65536 -b4096 -L "/" "$OUT_IMG" "$ROOT"
sudo chown antigravity:antigravity "$OUT_IMG"
ls -lh "$OUT_IMG"
file "$OUT_IMG"
echo "HYBRID_BUILD_OK"
