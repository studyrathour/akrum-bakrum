package org.a18pc.shell;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.provider.Settings;

/** Read the active Android user and hardware, never desktop preview values. */
final class SystemState {
    private SystemState() {}

    static String connection(Context context) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (caps == null) return "Offline";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "VPN";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Mobile data";
        return "Connected";
    }

    static String wifi(Context ctx) {
        WifiManager wm = ctx.getApplicationContext().getSystemService(WifiManager.class);
        if (wm == null) return "Unavailable";
        switch (wm.getWifiState()) {
            case WifiManager.WIFI_STATE_ENABLED:
                if (!"Wi-Fi".equals(connection(ctx))) return "On";
                WifiInfo info = wm.getConnectionInfo();
                String ssid = info == null ? null : info.getSSID();
                if (ssid == null || ssid.isEmpty() || WifiManager.UNKNOWN_SSID.equals(ssid)) return "Connected";
                return ssid.replaceAll("^\"|\"$", "");
            case WifiManager.WIFI_STATE_ENABLING: return "Turning on…";
            case WifiManager.WIFI_STATE_DISABLING: return "Turning off…";
            case WifiManager.WIFI_STATE_DISABLED: return "Off";
            default: return "Unavailable";
        }
    }

    static BluetoothAdapter adapter(Context ctx) {
        BluetoothManager manager = ctx.getSystemService(BluetoothManager.class);
        return manager == null ? null : manager.getAdapter();
    }

    static String bluetooth(Context ctx) {
        BluetoothAdapter adapter = adapter(ctx);
        if (adapter == null) return "Unavailable";
        try {
            switch (adapter.getState()) {
                case BluetoothAdapter.STATE_TURNING_ON: return "Turning on…";
                case BluetoothAdapter.STATE_TURNING_OFF: return "Turning off…";
                case BluetoothAdapter.STATE_ON:
                    if (adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
                            || adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED)
                        return "Audio connected";
                    return "On";
                default: return "Off";
            }
        } catch (SecurityException denied) { return "Permission needed"; }
    }

    static boolean supports(Context ctx, String action) {
        return new Intent(action).resolveActivity(ctx.getPackageManager()) != null;
    }

    static void settings(Context ctx, String action) {
        if (!supports(ctx, action)) {
            android.widget.Toast.makeText(ctx, "Setting unavailable on this device", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        PcOverlayService.launchApp(ctx, new Intent(action));
    }

    static boolean hasNightLight(Context ctx) {
        return supports(ctx, "android.settings.NIGHT_DISPLAY_SETTINGS");
    }
}
