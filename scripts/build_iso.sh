#!/usr/bin/env bash
set -euo pipefail

BASE="/home/antigravity/android18-pc"
ORIG_ISO="$BASE/downloads/lineageos-pc-latest.iso"
STAGE="$BASE/work/iso_stage"
HYBRID_IMG="$BASE/work/hybrid_system.img"
OUT_ISO="$BASE/out/android18-beta2-pc-x86_64.iso"

echo "[1/3] Staging CapivaOS boot structure..."
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp -a "$BASE/work/capivaos_iso/." "$STAGE/"

echo "[2/3] Installing hybrid Android 18 Beta 2 system.img and updating GRUB menu..."
cp -f "$HYBRID_IMG" "$STAGE/lineage/system.img"

cat << 'GRUB' > "$STAGE/boot/grub/grub.cfg"
set timeout=5
set default=0

menuentry "Android 18 Beta 2 PC (Experimental - Desktop)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 quiet
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (Debug: serial console + verbose)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=7 8250.nr_uarts=4 console=ttyS0,115200 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 androidboot.pc.adb=1
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (Persistent USB)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.persist=1 pc.ksu=0 quiet
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (VM / Safe Graphics - softpipe)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 androidboot.softpipe=1 androidboot.nobootanim=1 quiet
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (Safe Graphics / nomodeset)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 nomodeset
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (NVIDIA - disable nouveau)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 nouveau.modeset=0 quiet
    initrd /lineage/initrd.img
}

menuentry "Android 18 Beta 2 PC (ADB over network: TCP 5555)" {
    linux /lineage/kernel androidboot.hardware=pc androidboot.selinux=permissive firmware_class.path=/vendor/firmware console=tty0 loglevel=4 printk.devkmsg=on pc.src=lineage pc.live=1 pc.id=live pc.ksu=0 androidboot.pc.adb=1
    initrd /lineage/initrd.img
}

menuentry "Secure Boot: help (ajuda)" {
    cat /lineage/SECURE_BOOT.txt
}
GRUB

cp -f "$STAGE/boot/grub/grub.cfg" "$STAGE/boot/grub/loopback.cfg"
sed -i "s|initrd /lineage/initrd.img|initrd /lineage/initrd.img|" "$STAGE/boot/grub/loopback.cfg"
sed -i "/^    linux /s|$| iso-scan/filename=\${iso_path}|" "$STAGE/boot/grub/loopback.cfg"

echo "[3/3] Mastering hybrid BIOS+UEFI ISO with xorriso..."
rm -f "$OUT_ISO"
xorriso -as mkisofs \
    -o "$OUT_ISO" \
    -V 'LINEAGE_PC' \
    --grub2-mbr --interval:local_fs:0s-15s:zero_mbrpt,zero_gpt:"$ORIG_ISO" \
    --protective-msdos-label \
    -partition_cyl_align off \
    -partition_offset 0 \
    -efi-boot-part --efi-boot-image \
    -c '/boot.catalog' \
    -b '/boot/grub/i386-pc/eltorito.img' \
    -no-emul-boot \
    -boot-load-size 4 \
    -boot-info-table \
    --grub2-boot-info \
    -eltorito-alt-boot \
    -e '/efi.img' \
    -no-emul-boot \
    -boot-load-size 10240 \
    "$STAGE"

ls -lh "$OUT_ISO"
sha256sum "$OUT_ISO" > "${OUT_ISO}.sha256"
cat "${OUT_ISO}.sha256"
echo "ISO_BUILD_OK"
