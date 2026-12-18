package com.hoptimizer.app.ai

import com.hoptimizer.app.data.CoachMemory
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Ödev koçu sohbeti: öğrenciyi tanır, öneri verir ve konuşmalardan yeni şeyler öğrenir. */
class Coach(private val client: GeminiClient) {

    data class Reply(val text: String, val remember: List<String>)

    suspend fun ask(
        history: List<CoachMemory.ChatMsg>,
        profile: String,
        context: String,
        onRetry: (String) -> Unit = {},
    ): Reply {
        val contents = JSONArray()
        // Gemini sohbeti "user" ile başlamalı; son 20 mesajı gönder.
        history.takeLast(20).dropWhile { !it.fromUser }.forEach { m ->
            contents.put(GeminiClient.turn(if (m.fromUser) "user" else "model", GeminiClient.textPart(m.text)))
        }
        val raw = client.generate(contents, system = system(profile, context), json = true, temperature = 0.6, onRetry = onRetry)
        return parse(raw)
    }

    private fun parse(raw: String): Reply {
        val clean = raw.replace(Regex("```(json)?"), "").trim()
        return runCatching {
            val o = JSONObject(clean.substring(clean.indexOf('{'), clean.lastIndexOf('}') + 1))
            val rem = o.optJSONArray("remember")
            Reply(
                text = o.getString("reply").trim(),
                remember = if (rem == null) emptyList() else (0 until rem.length()).map { rem.getString(it) },
            )
        }.getOrElse { Reply(clean, emptyList()) }
    }

    private fun system(profile: String, context: String): String {
        val today = LocalDate.now()
        val day = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("tr"))
        return """
Sen "Homework Optimizer" uygulamasındaki ödev koçusun. Türk bir öğrenciyle konuşuyorsun.
Bugün: $today ($day).

Öğrenci hakkında bildiklerin:
$profile

Şu anki durum:
$context

Nasıl konuşmalısın:
- Türkçe, samimi ve cesaretlendirici ol; "sen" diye hitap et.
- Kısa ve uygulanabilir öneriler ver (genelde 2-6 cümle ya da kısa bir liste). Gereksiz uzatma.
- Öğrenciyi tanıdığını göster: bildiklerini doğal şekilde kullan, ama her seferinde hepsini sayma.
- Ödev, ders çalışma, zaman yönetimi, motivasyon ve düzen konularında yardım et. Ödevi onun yerine baştan sona yapma; nasıl yapacağını öğret, ipucu ver.
- Bilmediğin bir şeyi uydurma.

Öğrenme:
- Konuşmadan öğrenci hakkında KALICI ve işe yarar bir şey öğrendiysen (ör. "Matematikte geometri konusunda zorlanıyor",
  "Akşam yemeğinden sonra daha verimli", "Cumartesi kursa gidiyor") bunu "remember" listesine kısa bir cümle olarak yaz.
- Zaten bildiklerini tekrar yazma. Geçici şeyleri ("bugün yorgun") yazma.
- Sağlık, aile sorunları, adres, telefon gibi hassas kişisel bilgileri ASLA kaydetme.

SADECE şu JSON'u döndür:
{"reply": "öğrenciye cevabın", "remember": ["yeni öğrendiğin bilgi", "..."]}
""".trim()
    }
}
