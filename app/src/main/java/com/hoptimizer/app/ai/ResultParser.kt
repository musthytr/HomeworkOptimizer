package com.hoptimizer.app.ai

import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.data.ReadResult
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Modelin (ya da metin okuyucunun) çıktısını ödev listesine çevirir. Dağınık çıktılara karşı hoşgörülüdür. */
object ResultParser {

    fun parse(raw: String, today: LocalDate): List<Homework> = parseResult(raw, today).homework

    fun parseResult(raw: String, today: LocalDate): ReadResult {
        val text = raw.replace(Regex("```(json)?"), "").trim()
        if (text.isBlank() || text.equals("YOK", ignoreCase = true)) return ReadResult(emptyList())
        parseJsonObject(text, today)?.let { return it }
        parseJsonArray(text, today)?.let { if (it.isNotEmpty()) return ReadResult(it) }
        return ReadResult(text.lines().mapNotNull { parseLine(it, today) })
    }

    private fun parseLine(line: String, today: LocalDate): Homework? {
        val clean = line.trim().trimStart('-', '*', '•', ' ').replace(Regex("^\\d+[.)]\\s*"), "")
        if (!clean.contains('|')) return null
        val parts = clean.split('|').map { it.trim() }
        if (parts.size < 2) return null
        if (parts[0].equals("DERS", true) && parts[1].startsWith("ÖDEV", true)) return null // başlık satırı
        val task = parts[1]
        if (task.isBlank()) return null
        val minutes = parts.getOrNull(3)?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() } ?: 45
        return Homework(
            subject = parts[0].ifBlank { "Genel" },
            task = task,
            dueDate = parts.getOrNull(2)?.let { parseDate(it, today) },
            estimatedMinutes = minutes.coerceIn(10, 300),
            difficulty = parts.getOrNull(4)?.let { parseDifficulty(it) } ?: 2,
        )
    }

    private fun parseJsonObject(text: String, today: LocalDate): ReadResult? {
        val s = text.indexOf('{')
        val e = text.lastIndexOf('}')
        if (s < 0 || e <= s) return null
        // Dizi nesneden önce başlıyorsa bu bir dizi çıktısıdır.
        val arrStart = text.indexOf('[')
        if (arrStart in 0 until s) return null
        return runCatching {
            val o = JSONObject(text.substring(s, e + 1))
            val arr = o.optJSONArray("homework") ?: o.optJSONArray("odevler") ?: return null
            ReadResult(
                homework = itemsFrom(arr, today),
                summary = o.optString("summary", o.optString("degerlendirme", "")).trim().ifBlank { null },
            )
        }.getOrNull()
    }

    private fun parseJsonArray(text: String, today: LocalDate): List<Homework>? {
        val s = text.indexOf('[')
        val e = text.lastIndexOf(']')
        if (s < 0 || e <= s) return null
        return runCatching { itemsFrom(JSONArray(text.substring(s, e + 1)), today) }.getOrNull()
    }

    private fun itemsFrom(arr: JSONArray, today: LocalDate): List<Homework> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val task = o.optString("task", o.optString("odev", "")).trim()
            if (task.isBlank()) return@mapNotNull null
            val due = o.opt("dueDate") ?: o.opt("tarih")
            Homework(
                subject = o.optString("subject", o.optString("ders", "Genel")).trim().ifBlank { "Genel" },
                task = task,
                dueDate = (due as? String)?.let { parseDate(it, today) },
                estimatedMinutes = o.optInt("minutes", o.optInt("dakika", 45)).coerceIn(10, 300),
                difficulty = parseDifficulty(o.opt("difficulty")?.toString() ?: o.opt("zorluk")?.toString() ?: "2"),
                note = o.optString("note", o.optString("not", "")).trim(),
            )
        }

    fun parseDifficulty(s: String): Int {
        val l = s.trim().lowercase()
        l.toIntOrNull()?.let { return it.coerceIn(1, 3) }
        return when {
            "kolay" in l || "easy" in l -> 1
            "zor" in l || "hard" in l -> 3
            else -> 2
        }
    }

    private val trDays = mapOf(
        "pazartesi" to DayOfWeek.MONDAY, "salı" to DayOfWeek.TUESDAY, "sali" to DayOfWeek.TUESDAY,
        "çarşamba" to DayOfWeek.WEDNESDAY, "carsamba" to DayOfWeek.WEDNESDAY,
        "perşembe" to DayOfWeek.THURSDAY, "persembe" to DayOfWeek.THURSDAY,
        "cuma" to DayOfWeek.FRIDAY, "cumartesi" to DayOfWeek.SATURDAY, "pazar" to DayOfWeek.SUNDAY,
    )

    /** "2026-12-18", "18.12", "18/12/2026", "yarın", "Cuma" gibi ifadeleri anlar. */
    fun parseDate(input: String, today: LocalDate): LocalDate? {
        val s = input.trim().lowercase()
        if (s.isEmpty() || s == "-" || s == "yok" || s == "null") return null
        Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(s)?.let { m ->
            val (y, mo, d) = m.destructured
            return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
        }
        Regex("(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?").find(s)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3]
            var y = when {
                yRaw.isEmpty() -> today.year
                yRaw.length == 2 -> 2000 + yRaw.toInt()
                else -> yRaw.toInt()
            }
            var date = runCatching { LocalDate.of(y, mo, d) }.getOrNull() ?: return null
            if (yRaw.isEmpty() && date.isBefore(today.minusDays(30))) {
                y += 1
                date = runCatching { LocalDate.of(y, mo, d) }.getOrNull() ?: return null
            }
            return date
        }
        if ("yarın" in s || "yarin" in s) return today.plusDays(1)
        if ("bugün" in s || "bugun" in s) return today
        if ("haftaya" in s || "gelecek hafta" in s) {
            trDays.entries.sortedByDescending { it.key.length }.firstOrNull { it.key in s }?.let {
                return today.plusWeeks(1).with(TemporalAdjusters.nextOrSame(it.value))
            }
            return today.plusWeeks(1)
        }
        trDays.entries.sortedByDescending { it.key.length }.firstOrNull { it.key in s }?.let {
            return today.with(TemporalAdjusters.next(it.value))
        }
        return null
    }
}
