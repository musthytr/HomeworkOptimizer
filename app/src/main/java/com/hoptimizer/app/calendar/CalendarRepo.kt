package com.hoptimizer.app.calendar

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.provider.CalendarContract.Reminders
import com.hoptimizer.app.data.CalendarInfo
import com.hoptimizer.app.data.PlannedSession
import com.hoptimizer.app.data.UpcomingSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Telefondaki takvim sağlayıcısı üzerinden çalışır. Google hesabının takvimine yazılan
 * etkinlikleri Android kendisi Google Takvim'e eşitler — ayrı bir giriş veya API anahtarı gerekmez.
 */
class CalendarRepo(private val context: Context) {
    companion object {
        /** Etkinlik açıklamasına eklenen imza: uygulamanın eklediği etkinlikleri tanımak için. */
        const val SIGNATURE = "Homework Optimizer ile planlandı."
    }

    private val cr get() = context.contentResolver
    private val zone: ZoneId = ZoneId.systemDefault()

    suspend fun calendars(): List<CalendarInfo> = withContext(Dispatchers.IO) {
        val proj = arrayOf(
            Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME,
            Calendars.CALENDAR_COLOR, Calendars.ACCOUNT_TYPE, Calendars.CALENDAR_ACCESS_LEVEL,
        )
        val out = mutableListOf<CalendarInfo>()
        cr.query(Calendars.CONTENT_URI, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getInt(5) < Calendars.CAL_ACCESS_CONTRIBUTOR) continue
                out += CalendarInfo(
                    id = c.getLong(0),
                    displayName = c.getString(1) ?: "Takvim",
                    accountName = c.getString(2) ?: "",
                    color = c.getInt(3),
                    isGoogle = c.getString(4) == "com.google",
                )
            }
        }
        // Google takvimleri, özellikle hesabın ana takvimi önce gelsin.
        out.sortedWith(compareByDescending<CalendarInfo> { it.isGoogle }
            .thenByDescending { it.displayName == it.accountName })
    }

    /** Var olan etkinliklerin dolu zaman aralıkları — plan bunlarla çakışmasın diye. */
    suspend fun busy(from: LocalDateTime, to: LocalDateTime): List<Pair<LocalDateTime, LocalDateTime>> =
        withContext(Dispatchers.IO) {
            val proj = arrayOf(Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.AVAILABILITY)
            val out = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()
            Instances.query(cr, proj, from.toMillis(), to.toMillis())?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(2) == 1) continue // tüm gün etkinlikleri (doğum günü vb.) saatleri kapatmasın
                    if (c.getInt(3) == Events.AVAILABILITY_FREE) continue
                    out += c.getLong(0).toLdt() to c.getLong(1).toLdt()
                }
            }
            out
        }

    /** Bu uygulamanın daha önce eklediği, önümüzdeki günlerdeki ödev oturumları. */
    suspend fun upcoming(days: Long = 7): List<UpcomingSession> = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val proj = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.DESCRIPTION)
        val out = mutableListOf<UpcomingSession>()
        Instances.query(cr, proj, now.toMillis(), now.plusDays(days).toMillis())?.use { c ->
            while (c.moveToNext()) {
                val title = c.getString(0) ?: continue
                val desc = c.getString(3) ?: ""
                if (!desc.contains(SIGNATURE)) continue
                val end = c.getLong(2).toLdt()
                if (end.isBefore(now)) continue
                out += UpcomingSession(title.removePrefix("Ödev · "), c.getLong(1).toLdt(), end)
            }
        }
        out.sortedBy { it.start }
    }

    /** Planlanan oturumları takvime yazar; eklenen etkinlik sayısını döner. */
    suspend fun insert(calendarId: Long, sessions: List<PlannedSession>, reminderMinutes: Int): Int =
        withContext(Dispatchers.IO) {
            var count = 0
            for (s in sessions) {
                val values = ContentValues().apply {
                    put(Events.CALENDAR_ID, calendarId)
                    put(Events.TITLE, s.title)
                    put(Events.DESCRIPTION, s.description)
                    put(Events.DTSTART, s.start.toMillis())
                    put(Events.DTEND, s.end.toMillis())
                    put(Events.EVENT_TIMEZONE, zone.id)
                    put(Events.HAS_ALARM, if (reminderMinutes > 0) 1 else 0)
                    put(Events.AVAILABILITY, Events.AVAILABILITY_BUSY)
                }
                val uri = cr.insert(Events.CONTENT_URI, values) ?: continue
                val eventId = uri.lastPathSegment?.toLongOrNull() ?: continue
                if (reminderMinutes > 0) {
                    cr.insert(Reminders.CONTENT_URI, ContentValues().apply {
                        put(Reminders.EVENT_ID, eventId)
                        put(Reminders.MINUTES, reminderMinutes)
                        put(Reminders.METHOD, Reminders.METHOD_ALERT)
                    })
                }
                count++
            }
            count
        }

    private fun LocalDateTime.toMillis() = atZone(zone).toInstant().toEpochMilli()
    private fun Long.toLdt() = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(this), zone)
}
