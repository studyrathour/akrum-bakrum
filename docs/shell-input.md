# Desktop input and system controls

## USB mouse and app launches

The boot mouse and PS/2 mouse appeared in Android InputReader on a clean QEMU
boot using the rebuilt ISO as the system disk and its kernel and initrd passed
through `-kernel` / `-initrd` (the debug boot arguments, 4 GiB RAM, TCG).
This bypasses GRUB. `sys.boot_completed` reached 1. The system-installed
`A18PcShell.apk` matched the signed prebuilt SHA-256:
`a83e8f68e42a40bde995cb0c8926adc379f4d74438668bc0d3ef5a2ef05cc85b`.
The ISO's initrd and EROFS system image matched the build outputs byte for byte.

Previously the kernel published `/dev/input/event*` on devtmpfs before
Android could apply group `input` to a new mouse. EventHub logged `Permission
denied` and never registered either reconnected mouse. The new initramfs
mounts a separate tmpfs at `/dev/input`. Android's ueventd creates the nodes
there with the existing `root:input` 0660 policy. The fresh VM recognized
both boot devices and accepted motion from a hotplugged second USB mouse
twice (Android device IDs 7 and 8). No permission changes were made in that VM.

The boot mouse opened Start in the fresh VM. System UI then stopped
responding and its dialog intercepted the next click. Android also reported
timeouts for system, Google Play and Google Play services during first boot.
The clean-boot run therefore verifies mouse delivery and Start only. App
launch and slider tests below used the already-running VM. Neither guest
had hardware acceleration. Physical PC behavior remains unverified.

![Start opened with the boot mouse](screenshots/fresh-start.png)

To repeat against the headless test VM after boot and ADB authorization:

```sh
python3 scripts/check_mouse.py --serial 127.0.0.1:5555 --monitor /home/antigravity/android18-pc/work/qemu/monitor.sock
```

In the earlier running VM, after restoring the missing mouse registrations
and installing the same APK, QEMU HID clicks (Android device 8) opened
Settings, collapsed and restored the bars, returned Home, opened Quick
Settings, and changed the sliders. `dumpsys audio` showed speaker media
volume 5 → 8 → 5, and `settings get system screen_brightness` showed
255 → 156. Brightness was restored to 255. The guest has no physical
backlight. During development Android also reported Clock, Files and Wi-Fi
Settings as resumed after mouse input. Android can resume fullscreen tasks.
The down arrow hides the desktop bars so app controls at the edges are accessible;
the bottom-center tab restores them.

![Android Settings opened from the taskbar](screenshots/mouse-settings.png)
![Desktop bars collapsed](screenshots/collapsed-bars.png)

## Control Center

![Quick Settings, Wi-Fi and Bluetooth panels in QEMU](screenshots/live-controls.png)

The guest reports Ethernet, no battery, Wi-Fi off and Bluetooth off.
The panels read system state; Android Settings handles network selection,
pairing, privacy controls, power saving and other restricted actions. When
Android does not expose Night Light the brightness row links to Display
settings. No physical Bluetooth pairing or Wi-Fi association was tested.
The desktop uses installed apps and omits the fixed weather reading.

![Shortcuts on the guest](screenshots/installed-shortcuts.png)

## Earlier shell timing run

The following timings and screenshots predate the current Control Center
and input changes. They describe the software-rendering bottleneck.

Use the standard two-bar layout, default taskbar scale and pins, Golden
Gate wallpaper, 1280×720 at 160 dpi. Begin with Home in front and no panel
open. Run `adb shell input tap X Y` for each row, waiting for the panel
to appear before the next tap. Check that only the named panel is visible.
On softpipe, `adb shell dumpsys activity top` also lists the panel view.

| X | Y | Expected result | Observed wall time |
|---:|---:|---|---:|
|337|689|StartMenuView|21.77 s|
|392|689|UniversalSearchView|41.42 s|
|1184|16|NotificationsPanelView|41.28 s|
|1220|15|ControlCenterView|29.51 s|
|600|400|Desktop, no panel|13.66 s|

![QEMU captures in test order](screenshots/shell-input.png)

`adb shell input mouse tap 887 689` launched `com.android.settings/.Settings`
according to ActivityTaskManager. `adb shell input keyevent KEYCODE_HOME`
returned to DesktopHomeActivity.

## Interpreting the measurements

Each time is a single observation from starting the host ADB command to a
change of more than 14,000 pixels by over 30 grayscale levels in the QEMU
monitor's `screendump`. It includes ADB, emulation, display and sampling time.
The old Notifications window covered the whole display for input despite
its 346×360 visual bounds. After the fix, direct switching and outside
dismissal worked. Display latency remains severe.

The host had no KVM or render device. QEMU used four TCG vCPUs, 6 GiB RAM,
virtio-vga and Mesa softpipe. SurfaceFlinger reported client composition
and repeated `NOT_VALIDATED` presentation errors. The old shell's
`gfxinfo` median of 3.7 seconds per frame cannot be compared with these
tap times. The revised softpipe Home uses software canvas rendering and
does not produce the same HWUI frame statistics.

In host Chromium at the same dimensions the HTML reference toggled Start
in 33–50 ms after the first sample, measured from a scripted click through
two animation frames. This is a different workload and timing method.
