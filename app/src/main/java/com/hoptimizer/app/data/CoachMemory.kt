package com.hoptimizer.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Koçun hafızası: öğrenci hakkında öğrendikleri, onaylanan ödevlerin geçmişi ve sohbet.
 * Tamamen telefonda, uygulamanın özel klasöründe saklanır. Uygulamayı ne kadar kullanırsan
 * o kadar dolar ve Gemini'ye gönderilen isteklerde öğrenciyi tanımak için kullanılır.
 */
class CoachMemory(context: Context) {

    data class Fact(val text: String, val at: Long)
    data class Record(val subject: String, val minutes: Int, val difficulty: Int, val date: String)
    data class ChatMsg(val fromUser: Boolean, val text: String, val at: Long, val learned: List<String> = emptyList())

    private val file = File(context.filesDir, "coach_memory.json")

    var facts: List<Fact> = emptyList(); private set
    var records: List<Record> = emptyList(); private set
    var chat: List<ChatMsg> = emptyList(); private set

    companion object {
        const val MAX_FACTS = 40
        const val MAX_RECORDS = 200
        const val MAX_CHAT = 60
    }

    init { load() }

    // ---------- Öğrenilen bilgiler ----------

    /** Yeni bilgileri ekler (tekrarları atlar). Eklenenleri döner. */
    fun addFacts(newFacts: List<String>): List<String> {
        val existing = facts.map { norm(it.text) }.toMutableSet()
        val added = newFacts.map { it.trim().trimEnd('.') }
            .filter { it.length in 4..160 && existing.add(norm(it)) }
        if (added.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        facts = (facts + added.map { Fact(it, now) }).takeLast(MAX_FACTS)
        save()
        return added
    }

    fun removeFact(f: Fact) { facts = facts - f; save() }

    // ---------- Ödev geçmişi ----------

    fun recordHomework(list: List<Homework>) {
        val today = LocalDate.now().toString()
        records = (records + list.map { Record(it.subject.trim(), it.estimatedMinutes, it.difficulty, today) }).takeLast(MAX_RECORDS)
        save()
    }

    // ---------- Sohbet ----------

    fun addChat(m: ChatMsg) { chat = (chat + m).takeLast(MAX_CHAT); save() }
    fun clearChat() { chat = emptyList(); save() }

    fun forgetAll() {
        facts = emptyList(); records = emptyList(); chat = emptyList()
        save()
    }

    /** Gemini'ye verilecek kısa öğrenci profili. */
    fun profile(p: StudyPrefs): String = buildString {
        append("- Günlük düzen: okuldan ${p.schoolEnd} civarı geliyor, ${p.restMinutes} dk dinleniyor, ${p.bedtime} civarı yatıyor. ")
        append("Hafta içi ${p.weekdayStart}–${p.weekdayEnd} arası çalışıyor; tek oturum en fazla ${p.maxSessionMinutes} dk.\n")
        if (facts.isNotEmpty()) {
            append("- Öğrendiklerin:\n")
            facts.takeLast(25).forEach { append("  • ").append(it.text).append('\n') }
        }
        val stats = subjectStats()
        if (stats.isNotEmpty()) {
            append("- Ödev geçmişi (onayladığı süreler):\n")
            stats.take(8).forEach { s ->
                append("  • ${s.subject}: ${s.count} ödev, ortalama ${s.avgMinutes} dk, ${diffWord(s.avgDifficulty)}\n")
            }
        }
    }.trim()

    data class SubjectStat(val subject: String, val count: Int, val avgMinutes: Int, val avgDifficulty: Double)

    fun subjectStats(): List<SubjectStat> = records
        .groupBy { it.subject.lowercase().replaceFirstChar { c -> c.uppercase() } }
        .map { (s, r) -> SubjectStat(s, r.size, r.map { it.minutes }.average().toInt(), r.map { it.difficulty }.average()) }
        .sortedByDescending { it.count }

    private fun diffWord(d: Double) = when {
        d >= 2.5 -> "genelde zor"
        d <= 1.5 -> "genelde kolay"
        else -> "orta zorlukta"
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    // ---------- Dosya ----------

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val o = JSONObject(file.readText())
            facts = o.optJSONArray("facts").objs { Fact(it.getString("t"), it.optLong("at")) }
            records = o.optJSONArray("records").objs {
                Record(it.getString("s"), it.getInt("m"), it.optInt("d", 2), it.optString("date"))
            }
            chat = o.optJSONArray("chat").objs { m ->
                ChatMsg(m.getBoolean("u"), m.getString("t"), m.optLong("at"),
                    m.optJSONArray("l")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList())
            }
        }
    }

    private fun save() {
        val o = JSONObject()
            .put("facts", JSONArray().apply { facts.forEach { put(JSONObject().put("t", it.text).put("at", it.at)) } })
            .put("records", JSONArray().apply {
                records.forEach { put(JSONObject().put("s", it.subject).put("m", it.minutes).put("d", it.difficulty).put("date", it.date)) }
            })
            .put("chat", JSONArray().apply {
                chat.forEach { put(JSONObject().put("u", it.fromUser).put("t", it.text).put("at", it.at).put("l", JSONArray(it.learned))) }
            })
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(file)
    }

    private fun <T> JSONArray?.objs(map: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { i -> optJSONObject(i)?.let { runCatching { map(it) }.getOrNull() } }
}
