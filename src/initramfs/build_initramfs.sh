#!/usr/bin/env bash
set -euo pipefail

# Builds an independent BusyBox-based initramfs (zero pc-init, zero capybara splash).
# Optionally passes --modules-from <dir> to bundle kernel modules from a kernel build.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
OUT_IMG="${1:-$REPO_ROOT/prebuilt/boot/a18pc-initrd.img}"
MODULES_DIR="${2:-}"

BUSYBOX="$(command -v busybox)"
if [ -z "$BUSYBOX" ]; then
  echo "ERROR: busybox not found (install busybox-static)" >&2
  exit 1
fi

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT

mkdir -p "$STAGE"/{bin,sbin,etc,proc,sys,dev,run,mnt/src,mnt/newroot,lib/modules}
cp "$BUSYBOX" "$STAGE/bin/busybox"
chmod 0755 "$STAGE/bin/busybox"
for applets in sh mount umount mkdir mknod mdev cat sleep losetup dd switch_root ln ls grep sed awk cp mv rm; do
  ln -sf busybox "$STAGE/bin/$applets"
done
ln -sf ../bin/busybox "$STAGE/sbin/modprobe"
ln -sf ../bin/busybox "$STAGE/sbin/insmod"

cp "$SCRIPT_DIR/init" "$STAGE/init"
chmod 0755 "$STAGE/init"

if [ -n "$MODULES_DIR" ] && [ -d "$MODULES_DIR" ]; then
  cp -a "$MODULES_DIR/." "$STAGE/lib/modules/"
fi

mkdir -p "$(dirname "$OUT_IMG")"
(cd "$STAGE" && find . -print0 | cpio --null -ov --format=newc 2>/dev/null | gzip -9 > "$OUT_IMG")
ls -lh "$OUT_IMG"
echo "INITRAMFS_BUILD_OK"
