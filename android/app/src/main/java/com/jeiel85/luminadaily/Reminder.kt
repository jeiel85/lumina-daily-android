package com.jeiel85.luminadaily

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** 하루 한 번 오늘의 장을 알린다. 정확한 알람 권한 없이 그 시각 무렵에 울린다. */
class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == RING) show(c)
        set(c)          // 재부팅·업데이트·시간대 변경 뒤에도 다시 건다
        TodayWidget.refresh(c)
    }

    companion object {
        private const val RING = "com.jeiel85.luminadaily.RING"
        private const val CHANNEL = "today"

        fun next(now: LocalDateTime, at: Int): LocalDateTime {
            val t = now.toLocalDate().atTime(LocalTime.of(at / 60, at % 60))
            return if (t.isAfter(now)) t else t.plusDays(1)
        }

        fun set(c: Context) {
            val alarms = c.getSystemService(AlarmManager::class.java)
            val ring = PendingIntent.getBroadcast(c, 1, Intent(c, Reminder::class.java).setAction(RING), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val at = Store(c).remindAt
            if (at < 0) return alarms.cancel(ring)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(LocalDateTime.now(), at).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), ring)
        }

        fun allowed(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        private fun show(c: Context) {
            if (!allowed(c)) return
            val s = Store(c); val page = s.today(); val w = WORDS.getValue(s.lang)
            if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, w.widget, NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_stat_notification).setContentTitle(page.work.title[s.lang])
                .setContentText(page.plain(s.lang)).setStyle(NotificationCompat.BigTextStyle().bigText(page.plain(s.lang)))
                .setContentIntent(open).setAutoCancel(true).build()
            try { NotificationManagerCompat.from(c).notify(1, n) } catch (_: SecurityException) { /* 확인과 표시 사이에 권한이 꺼졌다. 보일 수 없으니 넘어간다 */ }
        }
    }
}
