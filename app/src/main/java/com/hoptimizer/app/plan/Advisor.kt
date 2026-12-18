package com.hoptimizer.app.plan

import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.data.PlanResult
import com.hoptimizer.app.data.StudyPrefs
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Öğrencinin günlük düzenine göre "kaçta başlamalısın" önerisi ve plan değerlendirmesi. */
object Advisor {

    private val tr = Locale.forLanguageTag("tr")

    data class Window(val start: LocalTime, val end: LocalTime, val reason: String)

    enum class Kind { GOOD, WARN, INFO }
    data class Insight(val kind: Kind, val title: String, val text: String)

    data class Stats(val count: Int, val totalMinutes: Int, val days: Int)

    /** Okul çıkışı + dinlenme → başlangıç; yatma saatinden 1 saat önce → bitiş. */
    fun recommendWeekday(p: StudyPrefs): Window {
        val start = roundUp15(p.schoolEnd.plusMinutes(p.restMinutes.toLong()))
        // Gece yarısından sonra yatanlar için bile çalışmayı 23:00'te bitir.
        val bedSafe = if (p.bedtime.hour < 6) LocalTime.of(0, 0) else p.bedtime
        var end = if (bedSafe == LocalTime.MIDNIGHT) LocalTime.of(23, 0) else bedSafe.minusMinutes(60)
        if (end.isAfter(LocalTime.of(23, 0))) end = LocalTime.of(23, 0)
        val tooShort = !end.isAfter(start.plusMinutes(59))
        if (tooShort) end = minOf(start.plusMinutes(90), LocalTime.of(23, 30))
        val reason = buildString {
            append("Okuldan ${p.schoolEnd.hhmm()}'de geliyorsun; ${p.restMinutes} dk dinlenip ${start.hhmm()}'de başlamak en verimlisi. ")
            if (tooShort) append("Yatma saatine kadar vakit dar; en az 1,5 saatlik bir aralık bıraktım.")
            else append("${p.bedtime.hhmm()}'de yattığın için en geç ${end.hhmm()}'de bitirmelisin; uykudan önce bir saat boş kalsın.")
        }
        return Window(start, end, reason)
    }

    fun recommendWeekend(p: StudyPrefs): Window {
        val end = minOf(recommendWeekday(p).end, LocalTime.of(20, 0))
        return Window(LocalTime.of(11, 0), end, "Hafta sonu güne dinlenerek başla; öğleden sonrayı ödeve ayır, akşamı boş bırak.")
    }

    fun stats(homework: List<Homework>, plan: PlanResult): Stats = Stats(
        count = homework.size,
        totalMinutes = homework.sumOf { it.estimatedMinutes },
        days = plan.sessions.map { it.start.toLocalDate() }.distinct().size,
    )

    fun evaluate(homework: List<Homework>, plan: PlanResult, p: StudyPrefs, today: LocalDate = LocalDate.now()): List<Insight> {
        val out = mutableListOf<Insight>()
        val byId = homework.associateBy { it.id }

        // 1) Acil olanlar
        homework.filter { it.dueDate != null && !it.dueDate.isAfter(today.plusDays(1)) }.forEach { h ->
            val whenText = if (h.dueDate == today) "bugün" else "yarın"
            out += Insight(Kind.WARN, "${h.subject} $whenText teslim", "\"${h.task}\" ilk iş olarak bitmeli; planın en başına koydum.")
        }

        // 2) Sığmayanlar
        plan.unscheduled.forEach { (id, min) ->
            val h = byId[id] ?: return@forEach
            out += Insight(Kind.WARN, "${h.subject} tam sığmadı",
                "${min} dakikası seçtiğin saatlere sığmadı. Çalışma saatlerini uzatmayı ya da hafta sonunu açmayı düşün.")
        }

        // 3) En yoğun gün
        val perDay = plan.sessions.groupBy { it.start.toLocalDate() }
            .mapValues { (_, s) -> s.sumOf { Duration.between(it.start, it.end).toMinutes() }.toInt() }
        perDay.maxByOrNull { it.value }?.let { (day, min) ->
            if (min >= 150) {
                out += Insight(Kind.WARN, "${dayName(day, today)} yoğun: ${durationText(min)}",
                    "O gün kısa molaları atlama. Mümkünse bir önceki güne biraz iş kaydır.")
            } else if (perDay.size > 1) {
                out += Insight(Kind.GOOD, "Yük dengeli dağıldı",
                    "Hiçbir gün ${durationText(min)}'dan fazla çalışmıyorsun.")
            }
        }

        // 4) Zor ödevler
        val hard = homework.filter { it.difficulty >= 3 }
        if (hard.isNotEmpty()) {
            out += Insight(Kind.INFO, "Zor ödevler önde",
                "${hard.joinToString { it.subject }} zor görünüyor; aynı gün içinde bunları önce planladım, zihnin tazeyken.")
        }

        // 5) Geç saat uyarısı
        val late = plan.sessions.any { it.end.toLocalTime().isAfter(p.bedtime.minusMinutes(30)) && p.bedtime.hour >= 6 }
        if (late) out += Insight(Kind.WARN, "Yatmaya yakın oturum var", "Bazı oturumlar yatma saatine çok yakın. Uykun bölünmesin.")

        // 6) Her şey yolunda
        if (plan.unscheduled.isEmpty() && plan.sessions.isNotEmpty() && out.none { it.kind == Kind.WARN }) {
            out += Insight(Kind.GOOD, "Her şey zamanında bitiyor",
                if (p.finishDayBefore) "Tüm ödevler tesliminden önce bitiyor, üstelik bir gün de yedek var."
                else "Tüm ödevler tesliminden önce bitiyor.")
        }
        return out
    }

    fun dayName(d: LocalDate, today: LocalDate = LocalDate.now()): String = when (d) {
        today -> "Bugün"
        today.plusDays(1) -> "Yarın"
        else -> d.dayOfWeek.getDisplayName(TextStyle.FULL, tr).replaceFirstChar { it.uppercase() }
    }

    fun durationText(m: Int): String = when {
        m < 60 -> "$m dk"
        m % 60 == 0 -> "${m / 60} sa"
        else -> "${m / 60} sa ${m % 60} dk"
    }

    private fun LocalTime.hhmm() = "%02d:%02d".format(hour, minute)

    private fun roundUp15(t: LocalTime): LocalTime {
        val rem = t.minute % 15
        val r = if (rem == 0) t.withSecond(0).withNano(0) else t.withSecond(0).withNano(0).plusMinutes((15 - rem).toLong())
        return if (r.isBefore(t.minusHours(1))) LocalTime.of(23, 45) else r // gece yarısı taşması
    }
}
