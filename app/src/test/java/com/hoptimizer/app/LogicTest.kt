package com.hoptimizer.app

import com.hoptimizer.app.ai.ResultParser
import com.hoptimizer.app.ai.pickModel
import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.data.StudyPrefs
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.plan.Planner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class LogicTest {
    private val today = LocalDate.of(2026, 12, 15) // Salı

    @Test fun parsesPipeLines() {
        val raw = """
            DERS | ÖDEV | TESLİM TARİHİ | TAHMİNİ DAKİKA | ZORLUK
            Matematik | Sayfa 45-47 testleri çöz | 2026-12-18 | 60 | ZOR
            - Fizik | Deney raporu yaz | Cuma | 90 | ORTA
            İngilizce | Unit 5 kelimeler | - | 20 | KOLAY
        """.trimIndent()
        val list = ResultParser.parse(raw, today)
        assertEquals(3, list.size)
        assertEquals("Matematik", list[0].subject)
        assertEquals(3, list[0].difficulty)
        assertEquals(LocalDate.of(2026, 12, 18), list[0].dueDate)
        assertEquals(LocalDate.of(2026, 12, 18), list[1].dueDate) // Cuma
        assertEquals(null, list[2].dueDate)
        assertEquals(1, list[2].difficulty)
    }

    @Test fun parsesGeminiJson() {
        val raw = """```json
            {"homework":[
              {"subject":"Kimya","task":"Mol problemleri","dueDate":"2026-12-17","minutes":50,"difficulty":3,"note":"Formülleri önce tekrar et."},
              {"subject":"Tarih","task":"Özet çıkar","dueDate":null,"minutes":30,"difficulty":1,"note":""}
            ],"summary":"Kimya zor, önce ona başla."}
        ```"""
        val r = ResultParser.parseResult(raw, today)
        assertEquals(2, r.homework.size)
        assertEquals("Kimya zor, önce ona başla.", r.summary)
        assertEquals(LocalDate.of(2026, 12, 17), r.homework[0].dueDate)
        assertEquals(null, r.homework[1].dueDate)
        assertEquals("Formülleri önce tekrar et.", r.homework[0].note)
    }

    @Test fun parsesDates() {
        assertEquals(today.plusDays(1), ResultParser.parseDate("yarın", today))
        assertEquals(LocalDate.of(2026, 12, 21), ResultParser.parseDate("Pazartesi", today))
        assertEquals(LocalDate.of(2026, 12, 19), ResultParser.parseDate("Cumartesi", today))
        assertEquals(LocalDate.of(2026, 12, 22), ResultParser.parseDate("haftaya salı", today))
        assertEquals(LocalDate.of(2027, 1, 5), ResultParser.parseDate("5.1", today))
        assertEquals(LocalDate.of(2026, 12, 20), ResultParser.parseDate("20/12/2026", today))
        assertTrue(ResultParser.parse("YOK", today).isEmpty())
    }

    @Test fun picksBestGeminiModel() {
        assertEquals("models/gemini-flash-latest",
            pickModel(listOf("models/gemini-2.5-pro", "models/gemini-flash-latest", "models/gemini-2.5-flash")))
        assertEquals("models/gemini-3.0-flash",
            pickModel(listOf("models/gemini-2.5-flash", "models/gemini-3.0-flash", "models/gemini-3.0-flash-lite",
                "models/gemini-3.1-flash-preview", "models/gemini-2.5-flash-image")))
        assertEquals("models/gemini-3.1-flash-preview", pickModel(listOf("models/gemini-3.1-flash-preview", "models/text-embedding-004")))
    }

    @Test fun recommendsStartTime() {
        val w = Advisor.recommendWeekday(StudyPrefs(schoolEnd = LocalTime.of(15, 40), restMinutes = 45, bedtime = LocalTime.of(23, 0)))
        assertEquals(LocalTime.of(16, 30), w.start) // 16:25 → 16:30
        assertEquals(LocalTime.of(22, 0), w.end)
        val late = Advisor.recommendWeekday(StudyPrefs(schoolEnd = LocalTime.of(17, 30), restMinutes = 60, bedtime = LocalTime.of(0, 30)))
        assertEquals(LocalTime.of(18, 30), late.start)
        assertEquals(LocalTime.of(23, 0), late.end)
    }

    @Test fun plansWithinWindowAndBeforeDue() {
        val prefs = StudyPrefs(weekdayStart = LocalTime.of(17, 0), weekdayEnd = LocalTime.of(20, 0), maxSessionMinutes = 60, breakMinutes = 10)
        val hw = listOf(
            Homework(subject = "Mat", task = "Test", dueDate = today.plusDays(3), estimatedMinutes = 150),
            Homework(subject = "Fiz", task = "Rapor", dueDate = today.plusDays(1), estimatedMinutes = 45),
        )
        val now = LocalDateTime.of(today, LocalTime.of(9, 0))
        val busy = listOf(today.atTime(18, 0) to today.atTime(19, 0)) // bugün 18-19 dolu
        val r = Planner.plan(hw, prefs, now, busy)
        assertTrue(r.unscheduled.toString(), r.unscheduled.isEmpty())
        val total = r.sessions.groupBy { it.homeworkId }.mapValues { (_, s) -> s.sumOf { Duration.between(it.start, it.end).toMinutes() } }
        assertEquals(150L, total[hw[0].id])
        assertEquals(45L, total[hw[1].id])
        r.sessions.forEach { s ->
            assertTrue("pencere dışı: $s", !s.start.toLocalTime().isBefore(LocalTime.of(17, 0)) && !s.end.toLocalTime().isAfter(LocalTime.of(20, 0)))
            assertTrue("busy çakışması: $s", !(s.start.isBefore(today.atTime(19, 0)) && s.end.isAfter(today.atTime(18, 0))))
            assertTrue(Duration.between(s.start, s.end).toMinutes() <= 60)
        }
        // oturumlar çakışmasın
        r.sessions.sortedBy { it.start }.zipWithNext().forEach { (a, b) -> assertTrue("çakışma $a $b", !b.start.isBefore(a.end)) }
        assertTrue(r.sessions.filter { it.homeworkId == hw[1].id }.all { it.start.toLocalDate() == today })
        assertTrue(r.sessions.filter { it.homeworkId == hw[0].id }.all { !it.start.toLocalDate().isAfter(today.plusDays(1)) })

        val insights = Advisor.evaluate(hw, r, prefs, today)
        assertTrue(insights.any { it.title.startsWith("Fiz yarın teslim") })
    }

    @Test fun hardHomeworkFirstSameDay() {
        val prefs = StudyPrefs(weekdayStart = LocalTime.of(17, 0), weekdayEnd = LocalTime.of(21, 0))
        val easy = Homework(subject = "A", task = "kolay", dueDate = today.plusDays(2), estimatedMinutes = 30, difficulty = 1)
        val hard = Homework(subject = "B", task = "zor", dueDate = today.plusDays(2), estimatedMinutes = 30, difficulty = 3)
        val r = Planner.plan(listOf(easy, hard), prefs.copy(finishDayBefore = false), LocalDateTime.of(today, LocalTime.of(9, 0)), emptyList())
        assertEquals(hard.id, r.sessions.first().homeworkId)
    }
}
