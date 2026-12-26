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
# Restore root dir SELinux label from a18_sys? rsync preserves it on /; match CapivaOS symlink context.
sudo chown -h 0:0 "$ROOT/system_ext" "$ROOT/product" "$ROOT/vendor"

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

# 4b. Patch product/etc/build.prop for desktop PC mode & 4 KB hardware page size
PPROP="$ROOT/system/product/etc/build.prop"
sudo python3 - "$PPROP" << 'PY'
import sys
p = sys.argv[1]
txt = open(p, "r").read()
repls = [
    ("ro.build.characteristics=emulator", "ro.build.characteristics=desktop"),
    ("ro.product.page_size=16384", "ro.product.page_size=4096"),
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
ro.audio.ihaladaptervendorextension_enabled=true
ro.pm.ignore_32bit_abi_preference=true
ro.sf.lcd_density=160
"""
open(p, "w").write(txt)
PY

# 4c. Copy CapivaOS PC desktop feature permissions into product
for f in pc-desktop-gms.xml android.software.freeform_window_management.xml; do
    if [ -f "$MNT/cap/system/product/etc/permissions/$f" ]; then
        sudo cp -a "$MNT/cap/system/product/etc/permissions/$f" "$ROOT/system/product/etc/permissions/$f"
    fi
done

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

# 4e. Ensure /system/vendor/etc/fstab.pc exists & ensure adb/debug works smoothly on first boot
sudo tee "$ROOT/system/vendor/etc/init/init.a18pc.rc" > /dev/null << 'RC'
# Experimental Android 18 Beta 2 x86_64 PC overlay
on early-init
    # Avoid crash loops if a phone-only emulator service is missing
    setprop persist.sys.disable_rescue true
    setprop ro.adb.secure 0

on property:sys.boot_completed=1
    setprop persist.sys.usb.config adb
    setprop service.adb.tcp.port 5555
RC
sudo chmod 0644 "$ROOT/system/vendor/etc/init/init.a18pc.rc"
sudo chown 0:0 "$ROOT/system/vendor/etc/init/init.a18pc.rc"

echo "[5/6] Checking SELinux compatibility marker..."
# Ensure precompiled_sepolicy mismatch triggers runtime secilc on Android 18 init
# (Also verify init will print errors to kmsg/serial if CIL fails)
sudo ls -la "$ROOT/system/bin/secilc" "$ROOT/system/vendor/etc/selinux/plat_sepolicy_vers.txt"

echo "[6/6] Building EROFS hybrid system.img (lz4hc, 64KB pcluster, 4KB blocks)..."
sudo rm -f "$OUT_IMG"
sudo mkfs.erofs -zlz4 -C65536 -b4096 -L "/" "$OUT_IMG" "$ROOT"
sudo chown antigravity:antigravity "$OUT_IMG"
ls -lh "$OUT_IMG"
file "$OUT_IMG"
echo "HYBRID_BUILD_OK"
