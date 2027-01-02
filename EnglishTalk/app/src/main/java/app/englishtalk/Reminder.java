package app.englishtalk;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/** 공부를 안 한 날에 알려 주는 알림. 시각과 판단 기준은 Study 에 있습니다. */
public class Reminder extends BroadcastReceiver {
    // ① 원칙
    private static final String ACTION_REMIND = "app.englishtalk.REMIND";
    private static final String CHANNEL = "study";
    private static final String KEY_LAST_STUDIED = "lastStudied";

    // ② 기본 동작
    static void markStudied(Context context) {
        prefs(context).edit().putString(KEY_LAST_STUDIED, LocalDate.now().toString()).apply();
        manager(context).cancelAll(); // 이미 떠 있는 알림은 지움
    }

    /** 다음 알림 하나만 예약. 여러 번 불러도 겹치지 않음 */
    static void schedule(Context context) {
        Intent intent = new Intent(context, Reminder.class).setAction(ACTION_REMIND);
        PendingIntent pending = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = Study.nextReminder(ZonedDateTime.now()).toInstant().toEpochMilli();
        context.getSystemService(AlarmManager.class)
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (ACTION_REMIND.equals(intent.getAction())
                && Study.needsReminder(prefs(context).getString(KEY_LAST_STUDIED, ""), LocalDate.now())) {
            show(context);
        }
        // ③ 예외: 재부팅·업데이트·시간 변경 때도 여기로 와서 다시 예약함
        schedule(context);
    }

    private static void show(Context context) {
        manager(context).createNotificationChannel(new NotificationChannel(
                CHANNEL, "공부 알림", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        manager(context).notify(1, new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("오늘 영어 아직이에요")
                .setContentText("한 문장만 말해 볼까요?")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }

    private static NotificationManager manager(Context context) {
        return context.getSystemService(NotificationManager.class);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("study", Context.MODE_PRIVATE);
    }
}
