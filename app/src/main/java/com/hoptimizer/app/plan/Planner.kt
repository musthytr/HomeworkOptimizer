package com.hoptimizer.app.plan

import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.data.PlanResult
import com.hoptimizer.app.data.PlannedSession
import com.hoptimizer.app.data.StudyPrefs
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Ödevleri, öğrencinin seçtiği saat aralıklarına yerleştirir.
 * Teslim tarihi en yakın olan ödev önce planlanır; uzun ödevler oturumlara bölünür;
 * takvimdeki mevcut etkinliklerle çakışma olmaz.
 */
object Planner {

    private const val MIN_CHUNK = 20
    private const val NO_DUE_DAYS = 7L

    private class Slot(var start: LocalDateTime, val end: LocalDateTime) {
        val minutes get() = Duration.between(start, end).toMinutes()
    }

    fun latestStudyDay(h: Homework, today: LocalDate, prefs: StudyPrefs): LocalDate {
        val due = h.dueDate ?: return today.plusDays(NO_DUE_DAYS)
        // Ödev teslim günü sabah verilir: en geç bir gün önce bitmeli. "Yedek gün" açıksa iki gün önce.
        val buffer = if (prefs.finishDayBefore) 2L else 1L
        val target = due.minusDays(buffer)
        return when {
            !target.isBefore(today) -> target
            !due.minusDays(1).isBefore(today) -> due.minusDays(1)
            else -> today
        }
    }

    fun plan(
        homework: List<Homework>,
        prefs: StudyPrefs,
        now: LocalDateTime,
        busy: List<Pair<LocalDateTime, LocalDateTime>>,
    ): PlanResult {
        val today = now.toLocalDate()
        // Teslimi yakın olan önce; aynı gün içinde zor olan önce (zihin tazeyken).
        val ordered = homework.sortedWith(compareBy({ latestStudyDay(it, today, prefs) }, { -it.difficulty }, { -it.estimatedMinutes }))
        val lastDay = ordered.maxOfOrNull { latestStudyDay(it, today, prefs) } ?: today

        // Her gün için boş zaman aralıklarını çıkar.
        val slots = mutableMapOf<LocalDate, MutableList<Slot>>()
        var d = today
        while (!d.isAfter(lastDay)) {
            if (d.dayOfWeek in prefs.studyDays) {
                val weekend = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
                var s = d.atTime(if (weekend) prefs.weekendStart else prefs.weekdayStart)
                val e = d.atTime(if (weekend) prefs.weekendEnd else prefs.weekdayEnd)
                if (d == today) s = maxOf(s, roundUp(now.plusMinutes(10)))
                if (s.isBefore(e)) {
                    var free = listOf(Slot(s, e))
                    if (prefs.avoidBusy) for ((bs, be) in busy) free = subtract(free, bs, be)
                    slots[d] = free.filter { it.minutes >= 15 }.toMutableList()
                }
            }
            d = d.plusDays(1)
        }

        val sessions = mutableListOf<PlannedSession>()
        val unscheduled = mutableMapOf<String, Int>()
        val fmt = DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr"))

        for (h in ordered) {
            var remaining = h.estimatedMinutes
            val pieces = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()
            val latest = latestStudyDay(h, today, prefs)
            var day = today
            while (remaining > 0 && !day.isAfter(latest)) {
                val daySlots = slots[day]
                if (daySlots != null) {
                    for (slot in daySlots) {
                        // Aynı boş aralığa, mola vererek birden fazla oturum sığabilir.
                        while (remaining > 0) {
                            val chunk = minOf(remaining.toLong(), prefs.maxSessionMinutes.toLong(), slot.minutes)
                            if (chunk <= 0 || chunk < minOf(remaining, MIN_CHUNK)) break
                            val st = slot.start
                            val en = st.plusMinutes(chunk)
                            pieces += st to en
                            remaining -= chunk.toInt()
                            slot.start = minOf(en.plusMinutes(prefs.breakMinutes.toLong()), slot.end)
                        }
                        if (remaining <= 0) break
                    }
                    daySlots.removeAll { it.minutes < 15 }
                }
                day = day.plusDays(1)
            }
            if (remaining > 0) unscheduled[h.id] = remaining
            val dueText = h.dueDate?.let { "Teslim: ${it.format(fmt)}" } ?: "Teslim tarihi belirtilmemiş"
            pieces.forEachIndexed { i, (st, en) ->
                val partText = if (pieces.size > 1) " (${i + 1}/${pieces.size})" else ""
                sessions += PlannedSession(
                    homeworkId = h.id,
                    title = "Ödev · ${h.subject}: ${h.task}$partText",
                    description = buildString {
                        append(h.task).append('\n').append(dueText)
                        if (h.note.isNotBlank()) append("\nİpucu: ").append(h.note)
                        append("\n\nHomework Optimizer ile planlandı.")
                    },
                    start = st,
                    end = en,
                    part = i + 1,
                    partCount = pieces.size,
                )
            }
        }
        return PlanResult(sessions.sortedBy { it.start }, unscheduled)
    }

    private fun roundUp(t: LocalDateTime): LocalDateTime {
        val base = t.withSecond(0).withNano(0)
        val rem = base.minute % 15
        return if (rem == 0) base else base.plusMinutes((15 - rem).toLong())
    }

    private fun subtract(free: List<Slot>, bs: LocalDateTime, be: LocalDateTime): List<Slot> =
        free.flatMap { s ->
            if (!be.isAfter(s.start) || !bs.isBefore(s.end)) listOf(s)
            else buildList {
                if (bs.isAfter(s.start)) add(Slot(s.start, bs))
                if (be.isBefore(s.end)) add(Slot(be, s.end))
            }
        }
}
