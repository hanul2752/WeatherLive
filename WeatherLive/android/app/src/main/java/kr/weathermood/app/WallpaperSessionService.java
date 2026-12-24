package kr.weathermood.app;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

public final class WallpaperSessionService extends Service {
    private static final String CHANNEL = "wallpaper_session_quiet";
    static boolean locationActive;
    static boolean running;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable periodic =
            new Runnable() {
                @Override
                public void run() {
                    WallpaperSessionService.this.scheduled = false;
                    if (WallpaperSessionService.running
                            && Settings.get(WallpaperSessionService.this)
                                    .getBoolean("wallpaperEnabled", false)
                            && WallpaperSessionService.this.unlocked()) {
                        WeatherRepository.refresh(WallpaperSessionService.this, true);
                        WallpaperSessionService.this.schedule();
                    }
                }
            };
    private final BroadcastReceiver receiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    String action = intent.getAction();
                    if ("android.intent.action.SCREEN_OFF".equals(action)) {
                        WallpaperSessionService.this.wakePending = true;
                        WallpaperSessionService.this.pauseSchedule();
                        WeatherRepository.stopBackgroundLocation();
                    } else if (("android.intent.action.SCREEN_ON".equals(action)
                                    || "android.intent.action.USER_PRESENT".equals(action))
                            && WallpaperSessionService.this.wakePending
                            && ((PowerManager)
                                            WallpaperSessionService.this.getSystemService("power"))
                                    .isInteractive()
                            && !((KeyguardManager)
                                            WallpaperSessionService.this.getSystemService(
                                                    "keyguard"))
                                    .isKeyguardLocked()) {
                        WallpaperSessionService.this.wakePending = false;
                        WallpaperSessionService.this.pauseSchedule();
                        WallpaperSessionService.this.schedule();
                        if (recent(
                                Settings.get(WallpaperSessionService.this).getLong("weatherAt", 0L),
                                System.currentTimeMillis())) {
                            return;
                        }
                        if (WallpaperSessionService.locationActive) {
                            WeatherRepository.refresh(WallpaperSessionService.this, true);
                        } else {
                            WeatherRepository.status(
                                    WallpaperSessionService.this,
                                    "위치 권한 또는 서비스가 없어 앱을 열 때 현재 위치를 갱신합니다");
                        }
                    }
                }
            };
    private boolean receiverRegistered;
    private boolean scheduled;
    private boolean wakePending;

    /** Unlocking again within this time after a successful update does not ask again. */
    static final long UNLOCK_REFRESH_MS = 10 * 60 * 1000L;

    static boolean recent(long weatherAt, long now) {
        return now >= weatherAt && now - weatherAt < UNLOCK_REFRESH_MS;
    }

    public boolean unlocked() {
        return ((PowerManager) getSystemService("power")).isInteractive()
                && !((KeyguardManager) getSystemService("keyguard")).isKeyguardLocked();
    }

    public void schedule() {
        if (this.scheduled || !unlocked()) {
            return;
        }
        this.scheduled = true;
        long now = System.currentTimeMillis();
        long weatherAt = Settings.get(this).getLong("weatherAt", 0L);
        long delay = PowerPolicy.weatherInterval(false, false);
        if (recent(weatherAt, now)) {
            // Counted from the last update, so skipped unlocks do not push the next one back.
            delay -= now - weatherAt;
        }
        Settings.get(this).edit().putLong("nextWeatherAt", now + delay).apply();
        this.handler.postDelayed(this.periodic, delay);
    }

    public void pauseSchedule() {
        Settings.get(this).edit().putLong("nextWeatherAt", 0L).apply();
        this.handler.removeCallbacks(this.periodic);
        this.scheduled = false;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.intent.action.SCREEN_OFF");
        intentFilter.addAction("android.intent.action.SCREEN_ON");
        intentFilter.addAction("android.intent.action.USER_PRESENT");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(this.receiver, intentFilter, 4);
        } else {
            registerReceiver(this.receiver, intentFilter);
        }
        this.receiverRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int i, int i2) {
        if (!Settings.get(this).getBoolean("wallpaperEnabled", false)) {
            stopSelf();
            return 2;
        }
        // Android requires a notification while the service runs; keep it as quiet as possible:
        // lowest importance (no sound, no status-bar icon, folded at the bottom), no badge.
        NotificationManager quietManager = (NotificationManager) getSystemService("notification");
        try {
            quietManager.deleteNotificationChannel("wallpaper_session");
        } catch (RuntimeException e) {
            // Still in use by a running service: removed on a later start.
        }
        NotificationChannel quiet =
                new NotificationChannel(CHANNEL, "홈·잠금화면 효과", NotificationManager.IMPORTANCE_MIN);
        quiet.setShowBadge(false);
        quietManager.createNotificationChannel(quiet);
        Notification build =
                new Notification.Builder(this, CHANNEL)
                        .setSmallIcon(R.drawable.ic_notify)
                        .setContentTitle("날씨라이브 효과 켜짐")
                        .setContentIntent(
                                PendingIntent.getActivity(
                                        this,
                                        20,
                                        new Intent(this, (Class<?>) MainActivity.class),
                                        201326592))
                        .setOngoing(true)
                        .setPriority(Notification.PRIORITY_MIN)
                        .setVisibility(Notification.VISIBILITY_SECRET)
                        .build();
        boolean z =
                WeatherRepository.hasLocation(this)
                        && WeatherRepository.configured(Settings.get(this));
        locationActive = false;
        if (Build.VERSION.SDK_INT >= 29) {
            int i3 = Build.VERSION.SDK_INT >= 34 ? 1073741824 : 0;
            try {
                startForeground(41, build, (z ? 8 : 0) | i3);
                locationActive = z;
            } catch (IllegalStateException | SecurityException e) {
                startForeground(41, build, i3);
            }
        } else {
            startForeground(41, build);
            locationActive = z;
        }
        running = true;
        schedule();
        return 1;
    }

    @Override
    public void onTaskRemoved(Intent intent) {
        super.onTaskRemoved(intent);
    }

    @Override
    public void onDestroy() {
        running = false;
        pauseSchedule();
        locationActive = false;
        WeatherRepository.stopBackgroundLocation();
        if (this.receiverRegistered) {
            try {
                unregisterReceiver(this.receiver);
            } catch (IllegalArgumentException e) {
            }
        }
        stopForeground(1);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
