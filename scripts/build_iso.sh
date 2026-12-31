#!/usr/bin/env bash
set -euo pipefail

# Standalone Phase 1 ISO builder for Android 18 Beta 2 PC (akrum-bakrum).
# Uses grub-mkrescue + custom GRUB2 theme + independent BusyBox initramfs (zero CapivaOS GRUB/pc-init/capybara splash).

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BASE="${BASE:-/home/antigravity/android18-pc}"
STAGE="$BASE/work/iso_stage"
HYBRID_IMG="$BASE/work/hybrid_system.img"
KERNEL_SRC="${KERNEL_SRC:-$BASE/work/capivaos_iso/lineage/kernel}"
INITRD_SRC="${INITRD_SRC:-$REPO_ROOT/prebuilt/boot/a18pc-initrd.img}"
OUT_ISO="$BASE/out/android18-beta2-pc-x86_64.iso"

if [ ! -f "$HYBRID_IMG" ]; then
  echo "ERROR: Missing $HYBRID_IMG (run scripts/build_hybrid.sh first)" >&2
  exit 1
fi
if [ ! -f "$KERNEL_SRC" ]; then
  echo "ERROR: Missing kernel at $KERNEL_SRC" >&2
  exit 1
fi
if [ ! -f "$INITRD_SRC" ]; then
  echo "Building independent initramfs..."
  bash "$REPO_ROOT/src/initramfs/build_initramfs.sh" "$INITRD_SRC"
fi

echo "[1/3] Staging independent /a18pc ISO layout..."
rm -rf "$STAGE"
mkdir -p "$STAGE/a18pc" "$STAGE/boot/grub/themes/a18pc" "$STAGE/boot/grub/fonts"

cp -f "$KERNEL_SRC" "$STAGE/a18pc/kernel"
cp -f "$INITRD_SRC" "$STAGE/a18pc/initrd.img"
cp -f "$HYBRID_IMG" "$STAGE/a18pc/system.img"

# Install custom independent GRUB2 theme (zero CapivaOS/LineageOS branding)
if [ ! -f "$REPO_ROOT/configs/grub_theme/theme.txt" ]; then
  python3 "$REPO_ROOT/scripts/generate_branding_assets.py"
fi
cp -a "$REPO_ROOT/configs/grub_theme/." "$STAGE/boot/grub/themes/a18pc/"

# Optional unicode font for GRUB gfxterm if present on host
if [ -f /usr/share/grub/unicode.pf2 ]; then
  cp -f /usr/share/grub/unicode.pf2 "$STAGE/boot/grub/fonts/unicode.pf2"
fi

echo "[2/3] Writing standalone GRUB2 configuration..."
cat << 'GRUB' > "$STAGE/boot/grub/grub.cfg"
set timeout=5
set default=0

insmod all_video
insmod gfxmenu
insmod gfxterm
insmod png
set gfxmode=1280x720,1024x768,auto
set gfxpayload=keep

if [ -f /boot/grub/fonts/unicode.pf2 ]; then
    loadfont /boot/grub/fonts/unicode.pf2
fi
if [ -f /boot/grub/themes/a18pc/menu.pf2 ]; then
    loadfont /boot/grub/themes/a18pc/menu.pf2
fi
if [ -f /boot/grub/themes/a18pc/small.pf2 ]; then
    loadfont /boot/grub/themes/a18pc/small.pf2
fi

terminal_output gfxterm

if [ -f /boot/grub/themes/a18pc/theme.txt ]; then
    set theme=/boot/grub/themes/a18pc/theme.txt
    export theme
fi

menuentry "VeeraOS (Desktop)" --class android18 {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 quiet
    initrd /a18pc/initrd.img
}

menuentry "Install VeeraOS to Disk" --class disk {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 a18pc.install=1 androidboot.softpipe=1 androidboot.nobootanim=1 androidboot.nodexopt=1 androidboot.pc.adb=1
    initrd /a18pc/initrd.img
}

menuentry "VeeraOS (VM / Safe Graphics)" --class android18 {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 androidboot.softpipe=1 androidboot.nobootanim=1 androidboot.nodexopt=1 androidboot.pc.adb=1
    initrd /a18pc/initrd.img
}

menuentry "VeeraOS (Debug + Serial)" --class settings {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 console=ttyS0,115200 8250.nr_uarts=4 loglevel=7 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 androidboot.softpipe=1 androidboot.nobootanim=1 androidboot.nodexopt=1 androidboot.pc.adb=1
    initrd /a18pc/initrd.img
}

menuentry "VeeraOS (Persistent USB)" --class disk {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 a18pc.persist=1 quiet
    initrd /a18pc/initrd.img
}

menuentry "VeeraOS (nomodeset)" --class android {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on a18pc.src=a18pc a18pc.live=1 nomodeset
    initrd /a18pc/initrd.img
}

menuentry "VeeraOS Recovery Shell" --class recovery {
    linux /a18pc/kernel androidboot.hardware=pc androidboot.selinux=permissive enforcing=0 console=tty0 console=ttyS0,115200 a18pc.src=a18pc a18pc.shell=1
    initrd /a18pc/initrd.img
}
GRUB

cp -f "$STAGE/boot/grub/grub.cfg" "$STAGE/boot/grub/loopback.cfg"
sed -i "/^    linux /s|$| iso-scan/filename=\${iso_path}|" "$STAGE/boot/grub/loopback.cfg"

echo "[3/3] Mastering independent hybrid BIOS+UEFI ISO via grub-mkrescue..."
mkdir -p "$(dirname "$OUT_ISO")"
rm -f "$OUT_ISO"
grub-mkrescue -o "$OUT_ISO" "$STAGE" -- -volid 'A18PC_BETA2'

ls -lh "$OUT_ISO"
sha256sum "$OUT_ISO" > "${OUT_ISO}.sha256"
cat "${OUT_ISO}.sha256"
echo "ISO_BUILD_OK"
