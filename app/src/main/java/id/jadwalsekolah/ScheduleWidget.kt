package id.jadwalsekolah

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            manager.updateAppWidget(id, build(context, maxRowsFor(manager, id)))
        }
        scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle,
    ) {
        manager.updateAppWidget(id, build(context, maxRowsFor(manager, id)))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> refreshAll(context)
        }
    }

    override fun onDisabled(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(refreshIntent(context))
    }

    private fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java))
        if (ids.isNotEmpty()) onUpdate(context, manager, ids)
    }

    /** Jumlah baris pelajaran yang muat, menurut tinggi widget saat ini. */
    private fun maxRowsFor(manager: AppWidgetManager, id: Int): Int {
        val minH = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        if (minH <= 0) return 4
        return ((minH - 90) / 28).coerceIn(2, 5)
    }

    private fun build(context: Context, maxRows: Int): RemoteViews {
        val model = Schedule.widgetModel(Calendar.getInstance())
        val views = RemoteViews(context.packageName, R.layout.widget_schedule)
        views.setTextViewText(R.id.title, model.title)
        views.setTextViewText(R.id.date, model.date)
        views.setTextViewText(R.id.sub, model.sub)

        val rowIds = intArrayOf(R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)
        val timeIds = intArrayOf(R.id.time1, R.id.time2, R.id.time3, R.id.time4, R.id.time5)
        val subjIds = intArrayOf(R.id.subj1, R.id.subj2, R.id.subj3, R.id.subj4, R.id.subj5)

        for (i in 0 until 5) {
            val r = model.rows.getOrNull(i)
            if (r == null || i >= maxRows) {
                views.setViewVisibility(rowIds[i], View.GONE)
                continue
            }
            views.setViewVisibility(rowIds[i], View.VISIBLE)
            views.setTextViewText(timeIds[i], r.time)
            if (r.now) {
                val bold = SpannableString(r.name)
                bold.setSpan(StyleSpan(Typeface.BOLD), 0, bold.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                views.setTextViewText(subjIds[i], bold)
                tint(views, timeIds[i], ACCENT_LIGHT, ACCENT_DARK)
                tint(views, subjIds[i], ACCENT_LIGHT, ACCENT_DARK)
            } else {
                views.setTextViewText(subjIds[i], r.name)
            }
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.root, open)
        return views
    }

    /** Warna sorotan yang ikut mode gelap (Android 12 ke atas); di bawahnya memakai warna terang. */
    private fun tint(views: RemoteViews, viewId: Int, light: Int, dark: Int) {
        if (Build.VERSION.SDK_INT >= 31) {
            views.setColorInt(viewId, "setTextColor", light, dark)
        } else {
            views.setTextColor(viewId, light)
        }
    }

    private fun refreshIntent(context: Context): PendingIntent {
        val intent = Intent(context, ScheduleWidget::class.java).setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun scheduleNext(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = Schedule.nextRefreshMillis(Calendar.getInstance())
        am.setAndAllowWhileIdle(AlarmManager.RTC, at, refreshIntent(context))
    }

    companion object {
        const val ACTION_REFRESH = "id.jadwalsekolah.REFRESH"
        private val ACCENT_LIGHT = Color.parseColor("#2C5AA0")
        private val ACCENT_DARK = Color.parseColor("#7EA5E8")
    }
}
