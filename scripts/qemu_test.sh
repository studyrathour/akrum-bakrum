#!/usr/bin/env bash
set -euo pipefail

# Boots the independent Android 18 Beta 2 PC ISO in QEMU TCG (softpipe)
# with serial console logging, QMP/HMP monitor socket for screendump & mouse tests,
# and ADB forwarded on localhost:5555.

ISO="${1:-/home/antigravity/android18-pc/out/android18-beta2-pc-x86_64.iso}"
WORK="${WORK:-/home/antigravity/android18-pc/work/qemu}"
mkdir -p "$WORK"

if [ ! -f "$ISO" ]; then
  echo "ERROR: Missing ISO: $ISO" >&2
  exit 1
fi

SERIAL_LOG="$WORK/serial.log"
MON_SOCK="$WORK/monitor.sock"
PID_FILE="$WORK/qemu.pid"
rm -f "$SERIAL_LOG" "$MON_SOCK" "$PID_FILE"

ACCEL="-accel tcg,thread=multi"
CPU="-cpu max"
if [ -e /dev/kvm ] && [ -r /dev/kvm ] && [ -w /dev/kvm ]; then
  ACCEL="-enable-kvm"
  CPU="-cpu host"
fi

echo "Starting QEMU ($ACCEL $CPU) with $ISO ..."
qemu-system-x86_64 \
  $ACCEL $CPU \
  -smp 4 \
  -m 6144 \
  -machine q35 \
  -device virtio-vga,xres=1280,yres=720 \
  -device qemu-xhci \
  -device usb-kbd \
  -device usb-mouse,id=pcmouse \
  -netdev user,id=net0,hostfwd=tcp:127.0.0.1:5555-:5555 \
  -device virtio-net-pci,netdev=net0 \
  -cdrom "$ISO" \
  -boot order=d \
  -display none \
  -serial "file:$SERIAL_LOG" \
  -monitor "unix:$MON_SOCK,server,nowait" \
  -pidfile "$PID_FILE" \
  -daemonize

echo "QEMU started (PID $(cat "$PID_FILE")). Serial: $SERIAL_LOG  Monitor: $MON_SOCK"
