package com.jeiel85.luminadaily

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import kotlin.concurrent.thread
import kotlin.math.min

/** 홈 화면의 오늘의 장. 30분마다 그 시각의 빛으로 다시 찍는다. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = print(c, m, ids)
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) = print(c, m, intArrayOf(id))

    private fun print(c: Context, m: AppWidgetManager, ids: IntArray) {
        val done = goAsync()
        thread { try { ids.forEach { m.updateAppWidget(it, view(c, m.getAppWidgetOptions(it))) } } finally { done.finish() } }
    }

    private fun view(c: Context, o: Bundle): RemoteViews {
        val s = Store(c); val page = s.today(); val dm = c.resources.displayMetrics
        val v = RemoteViews(c.packageName, R.layout.widget)
        val w = (o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 300) * dm.density
        val h = (o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 150) * dm.density
        val k = min(1f, 900f / maxOf(w, h))     // RemoteViews 로 넘길 수 있는 그림 크기에 맞춘다
        try {
            val f = Press.Form((w * k).toInt(), (h * k).toInt(), dm.density * k, 0f, 0f, tiny = true)
            val b = Press.set(c, page, null, s.lang, f)
            v.setImageViewBitmap(R.id.paper, Proof.print(c, b, dm.density * k, Light.now())); b.recycle()
        } catch (e: IllegalStateException) {
            Log.w("Lumina", "위젯을 GL 로 찍지 못해 글자로 보인다", e)
            v.setViewVisibility(R.id.paper, View.GONE); v.setViewVisibility(R.id.plain, View.VISIBLE)
            v.setTextViewText(R.id.plain, page.lines(s.lang).joinToString("\n"))
        }
        v.setContentDescription(R.id.paper, page.plain(s.lang) + ". " + page.work.title[s.lang])
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        return v
    }

    companion object {
        fun refresh(c: Context) {
            val ids = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, TodayWidget::class.java))
            if (ids.isNotEmpty()) c.sendBroadcast(Intent(c, TodayWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
