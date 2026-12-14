package id.jadwalsekolah

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var picked: Int? = null
    private var lastToday = -1

    private lateinit var dateTv: TextView
    private lateinit var dayTv: TextView
    private lateinit var statusTv: TextView
    private lateinit var noteTv: TextView
    private lateinit var listBox: LinearLayout
    private val tabs = ArrayList<TextView>()

    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 20_000)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun col(id: Int): Int = getColor(id)

    private fun text(size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(40))
        }

        dateTv = text(13f, col(R.color.mute))
        dayTv = text(36f, col(R.color.ink), true).apply { letterSpacing = -0.02f }
        statusTv = text(15f, col(R.color.mute)).apply { setPadding(0, dp(10), 0, 0) }
        root.addView(dateTv)
        root.addView(dayTv)
        root.addView(statusTv)

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(22), 0, dp(14))
        }
        for (d in 1..5) {
            val tv = TextView(this).apply {
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, dp(9), 0, dp(9))
                setOnClickListener {
                    picked = d
                    render()
                }
            }
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(dp(3), 0, dp(3), 0)
            tabRow.addView(tv, lp)
            tabs.add(tv)
        }
        root.addView(tabRow, LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(3), 0, -dp(3), 0) })

        noteTv = text(13f, col(R.color.mute)).apply { setPadding(0, 0, 0, dp(10)) }
        root.addView(noteTv)

        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(col(R.color.card))
                setStroke(dp(1), col(R.color.line))
            }
            clipToOutline = true
        }
        root.addView(listBox)

        val foot = text(12f, col(R.color.mute)).apply {
            setPadding(dp(4), dp(14), 0, 0)
            this.text = "Jadwal otomatis mengikuti tanggal dan jam di perangkat."
        }
        root.addView(foot)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(col(R.color.bg))
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun render() {
        val now = Calendar.getInstance()
        val t = Schedule.todayIndex(now)
        if (t != lastToday) {
            lastToday = t
            picked = null // ganti hari: kembali otomatis ke hari ini
        }
        val day = picked ?: (if (t != 0) t else 1)
        val isToday = t != 0 && day == t
        val nm = Schedule.minutes(now)

        dateTv.text = "Hari ini · " + Schedule.dayFull[Schedule.dayOfWeek(now)] + ", " +
            now.get(Calendar.DAY_OF_MONTH) + " " + Schedule.months[now.get(Calendar.MONTH)]
        dayTv.text = Schedule.dayFull[day]

        for (i in tabs.indices) styleTab(tabs[i], i + 1, day, t)

        when {
            t == 0 -> {
                noteTv.visibility = View.VISIBLE
                noteTv.text = "Hari ini akhir pekan. Menampilkan jadwal ${Schedule.dayFull[day]}."
            }
            !isToday -> {
                noteTv.visibility = View.VISIBLE
                noteTv.text = "Bukan jadwal hari ini. Ketuk ${Schedule.dayShort[t]} untuk kembali."
            }
            else -> noteTv.visibility = View.GONE
        }

        val ev = Schedule.evaluate(day, nm, isToday)
        statusTv.text = styled(Schedule.statusText(nm, isToday, ev))

        listBox.removeAllViews()
        for ((i, r) in ev.rows.withIndex()) {
            if (i > 0) {
                listBox.addView(View(this).apply { setBackgroundColor(col(R.color.line)) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
            listBox.addView(rowView(r))
        }
    }

    private fun styled(s: Status): CharSequence {
        val b = SpannableStringBuilder(s.plain)
        if (s.bold.isNotEmpty()) {
            val st = s.before.length
            val en = st + s.bold.length
            b.setSpan(StyleSpan(Typeface.BOLD), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            b.setSpan(ForegroundColorSpan(col(R.color.accent)), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return b
    }

    private fun styleTab(tv: TextView, d: Int, selected: Int, today: Int) {
        val sel = d == selected
        tv.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            if (sel) {
                setColor(col(R.color.accent))
            } else {
                setColor(Color.TRANSPARENT)
                setStroke(dp(1), col(R.color.line))
            }
        }
        tv.setTextColor(if (sel) col(R.color.on_accent) else col(R.color.mute))
        val label = Schedule.dayShort[d]
        val sb = SpannableStringBuilder(label + "\n●")
        val dotColor = when {
            d != today -> Color.TRANSPARENT
            sel -> col(R.color.on_accent)
            else -> col(R.color.accent)
        }
        sb.setSpan(RelativeSizeSpan(0.5f), label.length + 1, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(dotColor), label.length + 1, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        tv.text = sb
    }

    private fun rowView(r: Row): View {
        val frame = FrameLayout(this)
        val slot = r.slot

        if (r.state == State.NOW) frame.setBackgroundColor(col(R.color.accent_soft))
        if (r.state == State.DONE) frame.alpha = 0.45f

        if (slot.kind == Kind.REST) {
            val tv = text(14f, col(R.color.mute))
            val sb = SpannableStringBuilder(slot.name + "   " + slot.range)
            sb.setSpan(AbsoluteSizeSpan(13, true), slot.name.length, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            tv.text = sb
            tv.setPadding(dp(50), dp(10), dp(16), dp(10))
            frame.addView(tv)
        } else {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            val n = text(13f, col(R.color.mute)).apply { this.text = slot.n.toString() }
            row.addView(n, LinearLayout.LayoutParams(dp(34), -2))

            val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val name = text(16f, col(R.color.ink)).apply {
                this.text = slot.name
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val time = text(13f, col(R.color.mute)).apply {
                this.text = slot.range
                setPadding(0, dp(2), 0, 0)
            }
            mid.addView(name)
            mid.addView(time)
            row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))

            if (r.state == State.NOW || r.state == State.NEXT) {
                val now = r.state == State.NOW
                val pill = text(12f, if (now) col(R.color.on_accent) else col(R.color.accent), true).apply {
                    this.text = if (now) "Sekarang" else "Berikutnya"
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(20).toFloat()
                        if (now) setColor(col(R.color.accent)) else {
                            setColor(Color.TRANSPARENT)
                            setStroke(dp(1), col(R.color.accent))
                        }
                    }
                }
                row.addView(pill)
            }
            frame.addView(row)
        }

        if (r.state == State.NOW) {
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 1f
            }
            val fill = View(this).apply { setBackgroundColor(col(R.color.accent)) }
            bar.addView(fill, LinearLayout.LayoutParams(0, -1, r.progress.coerceIn(0f, 1f)))
            frame.addView(bar, FrameLayout.LayoutParams(-1, dp(3), Gravity.BOTTOM))
        }
        return frame
    }
}
