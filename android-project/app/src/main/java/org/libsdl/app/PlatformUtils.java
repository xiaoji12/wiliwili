package org.libsdl.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Message;
import android.provider.Settings;
import android.view.Window;
import android.view.WindowManager;

public class PlatformUtils {
    public static boolean isBatterySupported() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return false;
            Intent batteryIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            return batteryIntent != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int getBatteryLevel() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return 0;

            Intent batteryIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (batteryIntent == null) {
                return 0;
            }
            int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);

            if (level >= 0 && scale > 0) {
                return (level * 100) / scale;
            }
            return 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static boolean isBatteryCharging() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return false;

            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = context.registerReceiver(null, filter);
            if (batteryStatus == null) {
                return false;
            }

            int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            return status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isEthernetConnected() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return false;

            ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager == null) return false;
            Network[] networks = connectivityManager.getAllNetworks();
            if (networks == null) return false;
            for (Network network : networks) {
                NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
                if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isWifiSupported() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return false;

            WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return wifiManager != null && wifiManager.isWifiEnabled();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isWifiConnected() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return false;

            ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager == null) return false;
            Network active = connectivityManager.getActiveNetwork();
            if (active != null) {
                NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    return true;
                }
            }
            NetworkInfo wifiInfo = connectivityManager.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            return wifiInfo != null && wifiInfo.isConnected();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int getWifiSignalStrength() {
        try {
            Context context = SDLActivity.getContext();
            if (context == null) return -100;

            WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) return -100;
            WifiInfo wifiInfo = wifiManager.getConnectionInfo();
            if (wifiInfo == null) return -100;
            return wifiInfo.getRssi();
        } catch (Throwable ignored) {
            return -100;
        }
    }

    public static void openBrowser(String url) {
        try {
            Context context = SDLActivity.getContext();
            if (context == null || url == null || url.isEmpty()) return;

            Uri webpage = Uri.parse(url);
            Intent intent = new Intent(Intent.ACTION_VIEW, webpage);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    public static float getSystemScreenBrightness(Context context) {
        try {
            if (context == null) return 0.5f;
            ContentResolver contentResolver = context.getContentResolver();
            return Settings.System.getInt(contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS, 125) * 1.0f / 255.0f;
        } catch (Throwable ignored) {
            return 0.5f;
        }
    }

    public static BorealisHandler borealisHandler = null;

    public static void setAppScreenBrightness(Activity activity, float value) {
        try {
            if (activity == null || borealisHandler == null) return;
            Message message = Message.obtain();
            message.obj = activity;
            message.arg1 = (int)(value * 255);
            message.what = 0;
            borealisHandler.sendMessage(message);
        } catch (Throwable ignored) {
        }
    }

    public static float getAppScreenBrightness(Activity activity) {
        try {
            if (activity == null) return 0.5f;
            Window window = activity.getWindow();
            if (window == null) return getSystemScreenBrightness(activity);
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp.screenBrightness < 0) return getSystemScreenBrightness(activity);
            return lp.screenBrightness;
        } catch (Throwable ignored) {
            return 0.5f;
        }
    }
}