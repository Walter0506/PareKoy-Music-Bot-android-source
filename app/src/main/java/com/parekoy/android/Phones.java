package com.parekoy.android;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.Locale;

/**
 * 1.1: phone makers that close background apps to save battery, the settings that stop it, and
 * safe ways to open those settings (a settings screen a phone doesn't have used to close the app).
 */
final class Phones {
    private Phones() { }

    enum Maker { TRANSSION, XIAOMI, OPPO, VIVO, SAMSUNG, HUAWEI, OTHER }

    static Maker maker() {
        String m = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
        if (m.contains("infinix") || m.contains("tecno") || m.contains("itel") || m.contains("transsion")) return Maker.TRANSSION;
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) return Maker.XIAOMI;
        if (m.contains("oppo") || m.contains("realme") || m.contains("oneplus")) return Maker.OPPO;
        if (m.contains("vivo") || m.contains("iqoo")) return Maker.VIVO;
        if (m.contains("samsung")) return Maker.SAMSUNG;
        if (m.contains("huawei") || m.contains("honor")) return Maker.HUAWEI;
        return Maker.OTHER;
    }

    /** Battery optimization is off for Parekoy ("Unrestricted" / "Don't optimize"). */
    static boolean batteryUnrestricted(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Throwable e) {
            return false;
        }
    }

    /** The tips for this phone, in plain words, for the Background running screen. */
    static String tips(Context c) {
        StringBuilder b = new StringBuilder();
        b.append(c.getString(R.string.bg_intro)).append("\n\n");
        b.append(c.getString(batteryUnrestricted(c) ? R.string.bg_battery_done : R.string.bg_battery_todo)).append("\n\n");
        int phone;
        switch (maker()) {
            case TRANSSION: phone = R.string.bg_transsion; break;
            case XIAOMI: phone = R.string.bg_xiaomi; break;
            case OPPO: phone = R.string.bg_oppo; break;
            case VIVO: phone = R.string.bg_vivo; break;
            case SAMSUNG: phone = R.string.bg_samsung; break;
            case HUAWEI: phone = R.string.bg_huawei; break;
            default: phone = R.string.bg_other; break;
        }
        b.append(c.getString(R.string.bg_your_phone, Build.MANUFACTURER, Build.MODEL)).append('\n');
        b.append(c.getString(phone)).append("\n\n");
        b.append(c.getString(R.string.bg_all_phones));
        return b.toString();
    }

    /** Asks Android to stop battery optimization for Parekoy; falls back to the battery list,
     *  then the app's info page. */
    static void askBattery(Activity a) {
        if (start(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + a.getPackageName())))) return;
        if (start(a, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return;
        openAppInfo(a);
    }

    /** The app's info page (Battery, Auto-start/App launch, Notifications are all there). */
    static void openAppInfo(Activity a) {
        if (start(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + a.getPackageName())))) return;
        start(a, new Intent(Settings.ACTION_SETTINGS));
    }

    /** The phone maker's own auto-start / background screen, when this phone has one; else the app's info page. */
    static void openAutoStart(Activity a) {
        String[][] screens;
        switch (maker()) {
            case TRANSSION: screens = new String[][] {
                    {"com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"},
                    {"com.transsion.phonemanager", "com.itel.autobootmanager.activity.AutoBootMgrActivity"}};
                break;
            case XIAOMI: screens = new String[][] {
                    {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"}};
                break;
            case OPPO: screens = new String[][] {
                    {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                    {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                    {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"}};
                break;
            case VIVO: screens = new String[][] {
                    {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                    {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"}};
                break;
            case HUAWEI: screens = new String[][] {
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"}};
                break;
            default: screens = new String[0][];
        }
        for (String[] s : screens) {
            if (start(a, new Intent().setComponent(new ComponentName(s[0], s[1])))) return;
        }
        openAppInfo(a);
    }

    static boolean hasAutoStartScreen() {
        Maker m = maker();
        return m == Maker.TRANSSION || m == Maker.XIAOMI || m == Maker.OPPO || m == Maker.VIVO || m == Maker.HUAWEI;
    }

    /** startActivity that never closes the app (a screen this phone doesn't have, or one it won't open for us). */
    static boolean start(Activity a, Intent i) {
        try {
            a.startActivity(i);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
