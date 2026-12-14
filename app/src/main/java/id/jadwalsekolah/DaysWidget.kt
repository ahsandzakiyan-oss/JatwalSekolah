package id.jadwalsekolah

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

/** Mata pelajaran per hari, tanpa jam dan istirahat. Jam pelajaran ganda (mis. Maths, Maths) ditulis sekali. */
object DaySubjects {
    val shortNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri")
    val fullNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

    private val raw = listOf(
        listOf("Physical Education", "Physical Education", "Art & Crafts", "Art & Crafts", "Biology", "Biology", "Physics", "IT", "Counseling"),
        listOf("Maths", "Maths", "Islamic Studies", "Islamic Studies", "Physics", "Physics", "Javanese", "Coding", "Coding"),
        listOf("English", "English", "Social Sciences", "Social Sciences", "Indonesian", "Indonesian", "Maths", "Maths", "Islamic Studies"),
        listOf("Indonesian", "Indonesian", "English", "English", "Civics", "Civics", "Biology", "Conversation", "Conversation"),
        listOf("Counseling", "Islamic Studies", "Physics", "Co-curricular", "Co-curricular", "HW", "HW"),
    )

    /** [day]: 0 = Senin … 4 = Jumat. */
    fun forDay(day: Int): List<String> = raw[day].fold(mutableListOf<String>()) { acc, s ->
        if (acc.lastOrNull() != s) acc.add(s)
        acc
    }

    /** Hari ini (0–4); Sabtu dan Minggu menampilkan Senin. */
    fun today(): Int = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        else -> 0
    }
}

/**
 * Widget jadwal per hari: nama hari dalam bahasa Inggris (Mon–Fri).
 * Ketuk hari untuk melihat pelajarannya. Setiap hari baru kembali ke hari ini.
 * Tanpa latar belakang; hanya putih (yang dipilih) dan abu-abu.
 */
class DaysWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val e = prefs(context).edit()
        ids.forEach { e.remove("day_$it").remove("date_$it") }
        e.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PICK) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val day = intent.getIntExtra(EXTRA_DAY, 0)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                prefs(context).edit().putInt("day_$id", day).putInt("date_$id", todayKey()).apply()
                render(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
        // Tanggal atau jam berubah: kembali ke hari ini.
        if (intent.action in RESET_ACTIONS) refreshAll(context)
    }

    companion object {
        private const val ACTION_PICK = "id.jadwalsekolah.DAYS_PICK"
        private const val EXTRA_DAY = "day"
        private val RESET_ACTIONS = setOf(
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED,
        )
        private val GRAY = Color.parseColor("#A3A3A3")
        private val DAY_IDS = intArrayOf(R.id.day0, R.id.day1, R.id.day2, R.id.day3, R.id.day4)
        private val SUBJECT_IDS = intArrayOf(
            R.id.subject0, R.id.subject1, R.id.subject2, R.id.subject3,
            R.id.subject4, R.id.subject5, R.id.subject6, R.id.subject7,
        )

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("days_widget", Context.MODE_PRIVATE)

        private fun todayKey(): Int {
            val c = Calendar.getInstance()
            return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
        }

        fun refreshAll(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx)
            manager.getAppWidgetIds(ComponentName(ctx, DaysWidget::class.java)).forEach { render(ctx, manager, it) }
        }

        /** Hari yang dipilih; pilihan dari hari sebelumnya diabaikan supaya pagi ini langsung tampil jadwal hari ini. */
        private fun selectedDay(ctx: Context, id: Int): Int {
            val p = prefs(ctx)
            return if (p.getInt("date_$id", -1) == todayKey()) p.getInt("day_$id", DaySubjects.today()).coerceIn(0, 4)
            else DaySubjects.today()
        }

        fun render(ctx: Context, manager: AppWidgetManager, id: Int) {
            val day = selectedDay(ctx, id)
            val views = RemoteViews(ctx.packageName, R.layout.widget_days)
            views.setTextViewText(R.id.day_title, DaySubjects.fullNames[day])

            DAY_IDS.forEachIndexed { i, viewId ->
                val label = DaySubjects.shortNames[i]
                if (i == day) {
                    val s = SpannableString(label).apply { setSpan(StyleSpan(Typeface.BOLD), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                    views.setTextViewText(viewId, s)
                    views.setTextColor(viewId, Color.WHITE)
                } else {
                    views.setTextViewText(viewId, label)
                    views.setTextColor(viewId, GRAY)
                }
                views.setContentDescription(viewId, DaySubjects.fullNames[i])
                views.setOnClickPendingIntent(viewId, pickIntent(ctx, id, i))
            }

            val subjects = DaySubjects.forDay(day)
            SUBJECT_IDS.forEachIndexed { i, viewId ->
                val s = subjects.getOrNull(i)
                if (s == null) {
                    views.setViewVisibility(viewId, View.GONE)
                } else {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, s)
                }
            }
            manager.updateAppWidget(id, views)
        }

        private fun pickIntent(ctx: Context, widgetId: Int, day: Int): PendingIntent = PendingIntent.getBroadcast(
            ctx,
            widgetId * 10 + day,
            Intent(ctx, DaysWidget::class.java)
                .setAction(ACTION_PICK)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .putExtra(EXTRA_DAY, day),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
