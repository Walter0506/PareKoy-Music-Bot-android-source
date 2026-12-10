package com.parekoy.android;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import java.util.List;
import java.util.Set;

/**
 * Foreground service that keeps the bots alive while the screen is off or the app is in the
 * background. It holds a wake lock and Wi-Fi locks for as long as any bot runs.
 *
 * 1.1: it can't crash the app any more when Android refuses a step (Samsung "keeps stopping"),
 * it comes back by itself when the phone closes the app (START_STICKY, and an alarm when the app
 * is swiped away), and it brings back the servers that were running, with their songs.
 */
public class BotService extends Service {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }
    private static final String CHANNEL = "bots";
    private static final int NOTE_ID = 1;
    private static final String ACTION_START = "com.parekoy.android.START";
    private static final String ACTION_STOP_ALL = "com.parekoy.android.STOP_ALL";
    static final String ACTION_RESTORE = "com.parekoy.android.RESTORE";
    private static final String EXTRA_ID = "id";
    /** At most this many self-restores in a row without a bot staying up (no endless restart loop). */
    static final int MAX_RESTORES = 5;

    /** 0.21: Mic Talk-Through is on, so the service also says it uses the microphone. */
    private static volatile boolean micOn;
    private static volatile boolean alive;
    /** 1.1: the running service, so the microphone type changes without a new start (a start
     *  that was then stopped before it went to the foreground closed the app on Samsung). */
    private static volatile BotService instance;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private int lastStartId;
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi, wifiHigh;
    private ConnectivityManager.NetworkCallback netCb;
    /** 1.1: an active "playing" media session; phones that close idle background apps (Infinix
     *  XOS, HiOS, MIUI) treat an app with one as a music player and leave it running. */
    private android.media.session.MediaSession session;
    /** 1.1: what the last startForeground call used, for the tests. */
    static volatile int lastTypes = -1;
    static volatile boolean lastForegroundOk;

    /** Mic Talk-Through turned on or off. Safe from any thread, with or without the app on screen. */
    static void setMic(Context c, boolean on) {
        if (micOn == on) return;
        micOn = on;
        MAIN.post(() -> {
            BotService s = instance;
            if (s != null) s.goForeground();
        });
    }

    public static void startBot(Context c, String serverId) {
        Intent i = new Intent(c, BotService.class).setAction(ACTION_START).putExtra(EXTRA_ID, serverId);
        if (!startSafely(c, i)) {
            // Android refused the service (rare: the app wasn't on screen). Run the bot anyway;
            // it keeps going while the app is open.
            ServerProfile p = ServerStore.get(c, serverId);
            if (p != null) BotManager.get(c).start(p);
        }
    }

    /** 1.1: brings back the servers the phone closed (they stay on the list until stopped on purpose). */
    static void restore(Context c) {
        startSafely(c, new Intent(c, BotService.class).setAction(ACTION_RESTORE));
    }

    private static boolean startSafely(Context c, Intent i) {
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
            return true;
        } catch (Throwable e) {
            BotManager.get(c).appLog("Android didn't let the background service start: " + e);
            return false;
        }
    }

    static void refreshNotification(Context c) {
        if (!alive) return;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTE_ID, build(c));
        } catch (Throwable ignored) { } // notifications turned off, or the phone said no
    }

    static void stopService(Context c) {
        try {
            c.stopService(new Intent(c, BotService.class));
        } catch (Throwable ignored) { }
    }

    static void stopWhenIdle(Context c) {
        MAIN.post(() -> {
            BotService service = instance;
            if (service != null && service.lastStartId != 0 && BotManager.get(c).runningCount() == 0)
                service.stopSelfResult(service.lastStartId);
        });
    }

    static boolean isAlive() { return alive; }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        alive = true;
        instance = this;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW);
                ch.setDescription(getString(R.string.channel_description));
                ch.setShowBadge(false);
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.createNotificationChannel(ch);
            }
        } catch (Throwable e) {
            BotManager.get(this).appLog("Couldn't make the notification channel: " + e);
        }
        holdLocks();
        watchNetwork();
        MAIN.postDelayed(watchdog, 5000);
        try {
            session = new android.media.session.MediaSession(this, "Parekoy");
            session.setPlaybackState(new android.media.session.PlaybackState.Builder()
                    .setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 1f).setActions(0).build());
            session.setMetadata(new android.media.MediaMetadata.Builder()
                    .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, getString(R.string.app_name)).build());
            session.setActive(true);
        } catch (Throwable e) {
            session = null;
        }
    }

    private void holdLocks() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Parekoy:bots");
                wake.setReferenceCounted(false);
                wake.acquire();
            }
        } catch (Throwable e) {
            BotManager.get(this).appLog("Couldn't keep the phone awake: " + e);
        }
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) {
                wifi = wm.createWifiLock(Build.VERSION.SDK_INT >= 29 ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                        : WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Parekoy:bots");
                wifi.setReferenceCounted(false);
                wifi.acquire();
                if (Build.VERSION.SDK_INT >= 29 && Build.VERSION.SDK_INT < 34) {
                    // The low-latency lock only works while the app is on screen; this one keeps
                    // Wi-Fi awake in the background too (Android 14 and later ignore it).
                    wifiHigh = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Parekoy:bots-bg");
                    wifiHigh.setReferenceCounted(false);
                    wifiHigh.acquire();
                }
            }
        } catch (Throwable e) {
            BotManager.get(this).appLog("Couldn't keep Wi-Fi awake: " + e);
        }
    }

    /** Wi-Fi to mobile data and back: the bots reconnect right away instead of waiting. */
    private void watchNetwork() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return;
            netCb = new ConnectivityManager.NetworkCallback() {
                private Network last;
                @Override public void onAvailable(Network network) {
                    Network was = last;
                    last = network;
                    if (was != null && !was.equals(network)) BotManager.get(BotService.this).networkChanged();
                }
                @Override public void onLost(Network network) {
                    if (network.equals(last)) BotManager.get(BotService.this).appLog("The phone lost its internet connection");
                }
            };
            cm.registerDefaultNetworkCallback(netCb);
        } catch (Throwable e) {
            netCb = null;
        }
    }

    /** startForeground with the types Android allows now; never throws. */
    boolean goForeground() {
        Notification n;
        try {
            n = build(this);
        } catch (Throwable e) {
            Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
            n = nb.setSmallIcon(R.drawable.ic_note).setContentTitle(getString(R.string.app_name)).build();
        }
        boolean mic = micOn && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        int[] tries = Build.VERSION.SDK_INT < 29 ? new int[] {0}
                : mic && Build.VERSION.SDK_INT >= 30
                ? new int[] {ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK | ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                             ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK}
                : new int[] {ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK};
        Throwable err = null;
        for (int types : tries) {
            try {
                if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, types);
                else startForeground(NOTE_ID, n);
                lastTypes = types;
                lastForegroundOk = true;
                return true;
            } catch (Throwable e) {
                err = e;
            }
        }
        lastForegroundOk = false;
        BotManager.get(this).appLog("Android didn't let the bot run as a foreground service: " + err
                + ". It may stop when the app isn't on screen.");
        return false;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        lastStartId = startId;
        goForeground();
        BotManager m = BotManager.get(this);
        String action = intent != null ? intent.getAction() : null;
        try {
            if (ACTION_START.equals(action)) {
                ServerProfile p = ServerStore.get(this, intent.getStringExtra(EXTRA_ID));
                if (p != null) m.start(p);
            } else if (ACTION_STOP_ALL.equals(action)) {
                m.stopAll();
            } else if (action == null || ACTION_RESTORE.equals(action)) {
                // null: Android started the service again after closing the app (START_STICKY)
                restoreRunning(this, action == null ? "Android restarted the app" : "restore");
            }
        } catch (Throwable e) {
            m.appLog("Background service error: " + e);
        }
        if (m.runningCount() == 0) {
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    /** Starts the servers that were running when the phone closed the app. Returns how many. */
    static int restoreRunning(Context c, String why) {
        BotManager m = BotManager.get(c);
        Set<String> ids = BgStore.running(c);
        if (ids.isEmpty()) return 0;
        int tries = BgStore.restores(c);
        if (tries >= MAX_RESTORES) {
            m.appLog("Not reconnecting by itself again: it was tried " + tries + " times in a row. Press Start.");
            BgStore.clearRunning(c);
            BgStore.setRestores(c, 0);
            return 0;
        }
        int n = 0;
        for (String id : ids) {
            ServerProfile p = ServerStore.get(c, id);
            if (p == null) { BgStore.setRunning(c, id, false); continue; }
            if (m.isRunning(id)) continue;
            m.appLog("Reconnecting " + p.title() + " (" + why + "; the phone had closed Parekoy)");
            m.start(p);
            n++;
        }
        if (n > 0) BgStore.setRestores(c, tries + 1);
        return n;
    }

    /** 1.9.4: how often the watchdog alarm is moved ahead while bots play, and how far. If the
     *  phone kills the app without a word (OPPO, realme and TECNO after about an hour or when
     *  memory is short: signal 9, no onDestroy), the alarm is left behind and fires once, and the
     *  bots come back within WATCHDOG_MS instead of staying off until someone opens the app. */
    static final long WATCHDOG_REARM_MS = 4 * 60 * 1000L;
    static final long WATCHDOG_MS = 12 * 60 * 1000L;
    static volatile long lastWatchdogArm;

    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!alive) return;
            try {
                if (BotManager.get(BotService.this).runningCount() > 0) {
                    if (scheduleRestore(BotService.this, WATCHDOG_MS)) lastWatchdogArm = SystemClock.elapsedRealtime();
                    // the notification and the foreground state are put back too, in case the
                    // phone's battery manager dropped them (seen as the bot losing priority)
                    if (!lastForegroundOk) goForeground();
                }
            } catch (Throwable ignored) { }
            MAIN.postDelayed(this, WATCHDOG_REARM_MS);
        }
    };

    /** 1.9.4: bots stopped on purpose: no alarm is left to start them again. */
    static void cancelRestore(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, BotService.class).setAction(ACTION_RESTORE);
            int fl = PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = Build.VERSION.SDK_INT >= 26 ? PendingIntent.getForegroundService(c, 2, i, fl)
                    : PendingIntent.getService(c, 2, i, fl);
            if (pi != null) { am.cancel(pi); pi.cancel(); }
        } catch (Throwable ignored) { }
    }

    /** Swiped away from the recent apps: some phones then close the app; come back in a moment. */
    @Override public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (BotManager.get(this).runningCount() == 0) return;
        scheduleRestore(this, 3000);
    }

    /** An alarm that starts the service again (only where Android allows that from the
     *  background: before Android 12, or with battery optimization off). */
    static boolean scheduleRestore(Context c, long ms) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && !Phones.batteryUnrestricted(c)) return false;
            AlarmManager am = (AlarmManager) c.getSystemService(ALARM_SERVICE);
            if (am == null) return false;
            Intent i = new Intent(c, BotService.class).setAction(ACTION_RESTORE);
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = Build.VERSION.SDK_INT >= 26 ? PendingIntent.getForegroundService(c, 2, i, fl)
                    : PendingIntent.getService(c, 2, i, fl);
            // 1.9.4: also fires while the phone dozes with the screen off
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, pi);
            else am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, pi);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    @Override public void onDestroy() {
        alive = false;
        MAIN.removeCallbacks(watchdog);
        // a normal stop (Stop all, Exit, the last bot stopped): nothing to bring back
        try { if (BgStore.running(this).isEmpty()) cancelRestore(this); } catch (Throwable ignored) { }
        if (instance == this) instance = null;
        try { if (session != null) session.release(); } catch (Throwable ignored) { }
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Throwable ignored) { }
        try { if (wifi != null && wifi.isHeld()) wifi.release(); } catch (Throwable ignored) { }
        try { if (wifiHigh != null && wifiHigh.isHeld()) wifiHigh.release(); } catch (Throwable ignored) { }
        try {
            if (netCb != null) ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb);
        } catch (Throwable ignored) { }
        super.onDestroy();
    }

    private static Notification build(Context c) {
        List<String> names = BotManager.get(c).runningTitles();
        String text = names.isEmpty() ? c.getString(R.string.note_starting)
                : names.size() == 1 ? c.getString(R.string.note_one, names.get(0))
                : c.getString(R.string.note_many, names.size(), android.text.TextUtils.join(", ", names));
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), piFlags);
        PendingIntent stop = PendingIntent.getService(c, 1,
                new Intent(c, BotService.class).setAction(ACTION_STOP_ALL), piFlags);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_note)
                .setContentTitle(c.getString(R.string.app_name))
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_note),
                        c.getString(R.string.stop_all), stop).build());
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }
}
