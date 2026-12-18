package com.hoptimizer.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** Not sayfasından çıkarılan tek bir ödev. */
data class Homework(
    val id: String = UUID.randomUUID().toString(),
    val subject: String,
    val task: String,
    val dueDate: LocalDate?,
    val estimatedMinutes: Int,
    /** 1 = kolay, 2 = orta, 3 = zor */
    val difficulty: Int = 2,
    /** Yapay zekânın kısa önerisi (boş olabilir). */
    val note: String = "",
)

data class ReadResult(
    val homework: List<Homework>,
    /** Yapay zekânın genel değerlendirmesi (yalnızca Gemini verir). */
    val summary: String? = null,
)

/** Kullanıcının günlük düzeni ve çalışma alışkanlıkları — soru ekranında doldurulur. */
data class StudyPrefs(
    // Günlük düzen (sorular)
    val schoolEnd: LocalTime = LocalTime.of(15, 30),
    val restMinutes: Int = 45,
    val bedtime: LocalTime = LocalTime.of(23, 0),
    // Önerilen / düzenlenen çalışma aralıkları
    val weekdayStart: LocalTime = LocalTime.of(16, 15),
    val weekdayEnd: LocalTime = LocalTime.of(22, 0),
    val weekendStart: LocalTime = LocalTime.of(11, 0),
    val weekendEnd: LocalTime = LocalTime.of(17, 0),
    val studyDays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val maxSessionMinutes: Int = 45,
    val breakMinutes: Int = 10,
    val reminderMinutes: Int = 10,
    val finishDayBefore: Boolean = true,
    val avoidBusy: Boolean = true,
)

/** Takvime yazılacak tek bir çalışma bloğu. */
data class PlannedSession(
    val homeworkId: String,
    val title: String,
    val description: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val part: Int,
    val partCount: Int,
)

data class PlanResult(
    val sessions: List<PlannedSession>,
    /** Zamana sığmayan ödevler (id -> sığmayan dakika). */
    val unscheduled: Map<String, Int>,
)

data class CalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val color: Int,
    val isGoogle: Boolean,
)

/** Takvimde daha önce planlanmış bir ödev oturumu (ana ekranda gösterilir). */
data class UpcomingSession(
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
)

enum class ReaderEngine { GEMINI, GEMMA, MLKIT }
