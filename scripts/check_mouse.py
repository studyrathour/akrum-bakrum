#!/usr/bin/env python3
"""Attach a second QEMU mouse and verify Android receives events from it.

Run only against the headless test guest. The primary mouse is left connected.
Requires an authorized adb connection and the HMP socket from qemu_test.sh.
"""
import argparse
import re
import socket
import subprocess
import time


def shell(serial, command):
    return subprocess.check_output(
        ["adb", "-s", serial, "shell", command], text=True, timeout=45
    )


def mice(serial):
    output = shell(serial, "dumpsys -t 30 input")
    if "MousePointerControllers:" not in output:
        raise RuntimeError("Android input service is not ready")
    return set(re.findall(r"Device (\d+): QEMU QEMU USB Mouse", output))


def monitor(sock, command=None):
    if command:
        sock.sendall((command + "\n").encode())
    data = b""
    while not data.endswith(b"(qemu) "):
        block = sock.recv(16384)
        if not block:
            raise RuntimeError("QEMU monitor disconnected")
        data += block
    response = data.split(b"\r\n", 1)[-1].decode(errors="replace")
    if "Error" in response or "unknown command" in response:
        raise RuntimeError(response)
    return response


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", default="127.0.0.1:5555")
    parser.add_argument("--monitor", default="/home/antigravity/android18-pc/work/qemu/monitor.sock")
    args = parser.parse_args()
    before = mice(args.serial)
    if not before:
        raise RuntimeError("Boot mouse missing from Android InputReader")
    print("Boot mouse:", sorted(before))
    with socket.socket(socket.AF_UNIX) as sock:
        sock.settimeout(15)
        sock.connect(args.monitor)
        monitor(sock)
        original = re.search(r"\* Mouse #(\d+):", monitor(sock, "info mice"))
        if not original:
            raise RuntimeError("Cannot identify the active QEMU mouse")
        monitor(sock, "device_add usb-mouse,id=hotplug_test")
        try:
            deadline = time.monotonic() + 45
            while time.monotonic() < deadline:
                added = mice(args.serial) - before
                if added:
                    break
                time.sleep(1)
            else:
                raise RuntimeError("USB hotplug missed by InputReader; inspect EventHub logcat")
            devices = monitor(sock, "info mice")
            newest = max(map(int, re.findall(r"Mouse #(\d+): QEMU HID Mouse", devices)))
            monitor(sock, f"mouse_set {newest}")
            monitor(sock, "mouse_move 12 8")
            monitor(sock, "mouse_move -12 -8")
            deadline = time.monotonic() + 30
            while time.monotonic() < deadline:
                events = shell(args.serial, "dumpsys -t 25 input | grep 'source=MOUSE'")
                if any(f"MotionEvent(deviceId={number}," in events for number in added):
                    print("New mouse delivered motion:", sorted(added))
                    return
                time.sleep(1)
            raise RuntimeError("Mouse registered but did not deliver motion")
        finally:
            monitor(sock, f"mouse_set {original.group(1)}")
            monitor(sock, "device_del hotplug_test")


if __name__ == "__main__":
    main()
