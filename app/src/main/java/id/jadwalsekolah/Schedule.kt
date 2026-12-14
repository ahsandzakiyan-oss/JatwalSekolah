package id.jadwalsekolah

import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

enum class Kind { LESSON, REST }
enum class State { IDLE, DONE, NOW, NEXT }

/** Satu baris jadwal: pelajaran atau istirahat. Waktu disimpan dalam menit sejak 00.00. */
data class Slot(val kind: Kind, val n: Int, val start: Int, val end: Int, val name: String) {
    val startText: String get() = clock(start)
    val range: String get() = clock(start) + "–" + clock(end)
}

data class Row(val slot: Slot, val state: State, val progress: Float, val minLeft: Int)

data class Eval(
    val rows: List<Row>,
    val cur: Int,
    val next: Int,
    val lessonCount: Int,
    val first: Slot,
    val last: Slot,
)

data class Status(val before: String, val bold: String = "", val after: String = "") {
    val plain: String get() = before + bold + after
}

data class WidgetRow(val time: String, val name: String, val now: Boolean)
data class WidgetModel(val title: String, val date: String, val sub: String, val rows: List<WidgetRow>)

fun clock(m: Int): String = String.format(Locale.US, "%02d.%02d", m / 60, m % 60)

object Schedule {
    val dayFull = arrayOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
    val dayShort = arrayOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
    val months = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

    private fun t(s: String): Int {
        val p = s.split('.')
        return p[0].toInt() * 60 + p[1].toInt()
    }

    private fun lesson(n: Int, a: String, b: String, name: String) = Slot(Kind.LESSON, n, t(a), t(b), name)
    private fun rest(a: String, b: String, name: String = "Break") = Slot(Kind.REST, 0, t(a), t(b), name)

    // Pelajaran ke-1 sampai ke-9 untuk Senin sampai Kamis.
    private val subjects = mapOf(
        1 to listOf("Physical Education", "Physical Education", "Art & Crafts", "Art & Crafts", "Biology", "Biology", "Physics", "IT", "Counseling"),
        2 to listOf("Maths", "Maths", "Islamic Studies", "Islamic Studies", "Physics", "Physics", "Javanese", "Coding", "Coding"),
        3 to listOf("English", "English", "Social Sciences", "Social Sciences", "Indonesian", "Indonesian", "Maths", "Maths", "Islamic Studies"),
        4 to listOf("Indonesian", "Indonesian", "English", "English", "Civics", "Civics", "Biology", "Conversation", "Conversation"),
    )

    private fun monThu(d: Int): List<Slot> {
        val s = subjects.getValue(d)
        return listOf(
            lesson(1, "07.30", "08.10", s[0]),
            lesson(2, "08.10", "08.50", s[1]),
            lesson(3, "08.50", "09.30", s[2]),
            rest("09.30", "09.50"),
            lesson(4, "09.50", "10.30", s[3]),
            lesson(5, "10.30", "11.10", s[4]),
            lesson(6, "11.10", "11.50", s[5]),
            rest("11.50", "12.40"),
            lesson(7, "12.40", "13.20", s[6]),
            lesson(8, "13.20", "14.00", s[7]),
            lesson(9, "14.00", "14.40", s[8]),
            rest("14.40", "15.30", "Murojaah, Ashar & Pulang"),
        )
    }

    // Jumat punya jam sendiri.
    private val friday = listOf(
        lesson(1, "07.30", "08.10", "Counseling"),
        lesson(2, "08.10", "08.50", "Islamic Studies"),
        lesson(3, "08.50", "09.30", "Physics"),
        rest("09.30", "09.50"),
        lesson(4, "09.50", "10.30", "Co-curricular"),
        lesson(5, "10.30", "11.10", "Co-curricular"),
        rest("11.10", "12.40"),
        lesson(6, "12.40", "13.20", "HW"),
        lesson(7, "13.20", "14.30", "HW"),
    )

    val days: Map<Int, List<Slot>> = mapOf(
        1 to monThu(1), 2 to monThu(2), 3 to monThu(3), 4 to monThu(4), 5 to friday,
    )

    /** 0 = Minggu ... 6 = Sabtu */
    fun dayOfWeek(cal: Calendar): Int = cal.get(Calendar.DAY_OF_WEEK) - 1

    /** Senin sampai Jumat mengembalikan 1..5, akhir pekan mengembalikan 0. */
    fun todayIndex(cal: Calendar): Int {
        val d = dayOfWeek(cal)
        return if (d in 1..5) d else 0
    }

    fun minutes(cal: Calendar): Double =
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60.0

    fun evaluate(day: Int, nowMin: Double, isToday: Boolean): Eval {
        val items = days.getValue(day)
        val states = MutableList(items.size) { State.IDLE }
        val progress = FloatArray(items.size)
        val left = IntArray(items.size)
        var cur = -1
        var next = -1
        if (isToday) {
            for (i in items.indices) {
                val s = items[i]
                if (nowMin >= s.end) {
                    states[i] = State.DONE
                } else if (nowMin >= s.start) {
                    states[i] = State.NOW
                    progress[i] = ((nowMin - s.start) / (s.end - s.start)).toFloat()
                    left[i] = ceil(s.end - nowMin).toInt()
                    cur = i
                }
            }
            for (i in items.indices) {
                if (states[i] == State.IDLE && items[i].kind == Kind.LESSON) {
                    states[i] = State.NEXT
                    next = i
                    break
                }
            }
        }
        val rows = items.indices.map { Row(items[it], states[it], progress[it], left[it]) }
        val lessons = items.filter { it.kind == Kind.LESSON }
        return Eval(rows, cur, next, lessons.size, lessons.first(), lessons.last())
    }

    fun statusText(nowMin: Double, isToday: Boolean, ev: Eval): Status {
        if (!isToday) {
            return Status("", "${ev.lessonCount} pelajaran", " · ${clock(ev.first.start)}–${clock(ev.last.end)}")
        }
        val cur = if (ev.cur >= 0) ev.rows[ev.cur] else null
        val nx = if (ev.next >= 0) ev.rows[ev.next].slot else null
        return when {
            cur != null && cur.slot.kind == Kind.LESSON ->
                Status("Sekarang ", cur.slot.name, " · sisa ${cur.minLeft} menit")
            cur != null && nx != null ->
                Status("${cur.slot.name} · ", nx.name, " dimulai ${nx.startText}")
            cur != null -> Status("Pelajaran selesai · ${cur.slot.name}")
            nx != null && nowMin < ev.first.start ->
                Status("Mulai ${ev.first.startText} · pertama ", nx.name)
            else -> Status("Pelajaran hari ini selesai")
        }
    }

    /** Isi widget home screen. Subjudul sengaja tanpa hitungan menit, supaya tidak basi di antara dua pembaruan. */
    fun widgetModel(cal: Calendar): WidgetModel {
        val dow = dayOfWeek(cal)
        val nowMin = minutes(cal)
        val date = "${cal.get(Calendar.DAY_OF_MONTH)} ${months[cal.get(Calendar.MONTH)].take(3)}"

        if (dow in 1..5) {
            val ev = evaluate(dow, nowMin, true)
            if (nowMin < ev.last.end) {
                val sub = when {
                    ev.cur >= 0 && ev.rows[ev.cur].slot.kind == Kind.LESSON ->
                        "Sekarang · sampai ${clock(ev.rows[ev.cur].slot.end)}"
                    ev.cur >= 0 -> "${ev.rows[ev.cur].slot.name} · lanjut ${clock(ev.rows[ev.cur].slot.end)}"
                    else -> "Mulai ${ev.first.startText}"
                }
                val rows = ev.rows
                    .filter { it.slot.kind == Kind.LESSON && it.state != State.DONE }
                    .map { WidgetRow(it.slot.range, it.slot.name, it.state == State.NOW) }
                return WidgetModel(dayFull[dow], date, sub, rows)
            }
            // Pelajaran hari ini sudah selesai: tampilkan hari sekolah berikutnya.
            val nd = if (dow == 5) 1 else dow + 1
            val title = if (dow == 5) dayFull[1] else "Besok · " + dayFull[nd]
            return WidgetModel(title, date, "Pelajaran hari ini selesai", lessonRows(nd))
        }
        return WidgetModel(dayFull[1], date, "Akhir pekan", lessonRows(1))
    }

    private fun lessonRows(day: Int): List<WidgetRow> =
        days.getValue(day).filter { it.kind == Kind.LESSON }.map { WidgetRow(it.range, it.name, false) }

    /** Saat berikutnya widget perlu digambar ulang: awal atau akhir pelajaran, atau lewat tengah malam. */
    fun nextRefreshMillis(now: Calendar): Long {
        val dow = dayOfWeek(now)
        val nm = minutes(now)
        var best = Int.MAX_VALUE
        if (dow in 1..5) {
            for (s in days.getValue(dow)) {
                for (b in intArrayOf(s.start, s.end)) {
                    if (b > nm && b < best) best = b
                }
            }
        }
        val c = now.clone() as Calendar
        if (best != Int.MAX_VALUE) {
            c.set(Calendar.HOUR_OF_DAY, best / 60)
            c.set(Calendar.MINUTE, best % 60)
            c.set(Calendar.SECOND, 5)
        } else {
            c.add(Calendar.DAY_OF_YEAR, 1)
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 1)
            c.set(Calendar.SECOND, 0)
        }
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
}
