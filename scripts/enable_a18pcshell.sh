#!/usr/bin/env bash
set -euo pipefail

# Enables all A18PcShell desktop integrations over ADB (or run on first boot as root).
ADB="${ADB:-adb}"
PKG="org.a18pc.shell"

"$ADB" shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
"$ADB" shell appops set "$PKG" WRITE_SETTINGS allow
"$ADB" shell appops set "$PKG" GET_USAGE_STATS allow
"$ADB" shell appops set "$PKG" MANAGE_EXTERNAL_STORAGE allow
"$ADB" shell cmd notification allow_listener "$PKG/$PKG.PcNotificationListenerService"
"$ADB" shell settings put secure enabled_accessibility_services "$PKG/$PKG.PcAccessibilityService"
"$ADB" shell settings put secure accessibility_enabled 1

# Enable native PC freeform windowing (minimize, maximize, close) and touchpad tap-to-click/drag
"$ADB" shell settings put global enable_freeform_support 1
"$ADB" shell settings put global enable_non_resizable_multi_window 1
"$ADB" shell settings put global force_desktop_mode_on_external_displays 1
"$ADB" shell settings put global override_desktop_mode_features 1
"$ADB" shell settings put global force_resizable_activities 1
"$ADB" shell settings put global development_settings_enabled 1
"$ADB" shell settings put system touchpad_tap_to_click 1
"$ADB" shell settings put system touchpad_tap_dragging 1

# Optional: switch bar mode via CapivaOS keys (two bars = 0/0, single bar = 1/0, classic = 1/1)
# "$ADB" shell settings put secure pc_single_bar 0
# "$ADB" shell settings put secure pc_classic_bar 0
# "$ADB" shell settings put secure pc_bar_glass 1

# Set Golden Gate / Blue Iris Android 18 Desktop as default Home & start shell
"$ADB" shell cmd package set-home-activity "$PKG/.DesktopHomeActivity" || true
"$ADB" shell am start -n "$PKG/.DesktopHomeActivity" || true
"$ADB" shell am start-foreground-service -n "$PKG/$PKG.PcOverlayService" || true
echo "A18PcShell Golden Gate Desktop, permissions, freeform, and touchpad tap-to-drag enabled."
