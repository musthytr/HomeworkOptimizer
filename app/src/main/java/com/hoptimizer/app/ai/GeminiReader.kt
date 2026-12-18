package com.hoptimizer.app.ai

import android.graphics.Bitmap
import android.util.Base64
import com.hoptimizer.app.data.ReadResult
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Not sayfasını Gemini ile okur ve değerlendirir. Öğrencinin profili (koç hafızası) gönderilirse
 * süre tahminlerini ona göre kişiselleştirir.
 */
class GeminiReader(private val client: GeminiClient) {

    companion object {
        const val KEY_PAGE = GeminiClient.KEY_PAGE
    }

    suspend fun read(bitmap: Bitmap, today: LocalDate, profile: String?, onStage: (String) -> Unit): ReadResult {
        onStage("Fotoğraf hazırlanıyor…")
        val image = encode(bitmap)
        onStage("Gemini sayfayı okuyor…")
        val contents = JSONArray().put(GeminiClient.turn("user", GeminiClient.textPart(prompt(today, profile)), GeminiClient.imagePart(image)))
        val raw = client.generate(contents, json = true, temperature = 0.2, onRetry = onStage)
        onStage("Ödevler değerlendiriliyor…")
        return ResultParser.parseResult(raw, today)
    }

    private fun encode(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun prompt(today: LocalDate, profile: String?): String {
        val day = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("tr"))
        val about = if (profile.isNullOrBlank()) "" else """

Bu öğrenciyi tanıyorsun:
$profile
Süre ve zorluk tahminlerini bu bilgilere göre kişiselleştir (ör. zorlandığı derslere daha fazla süre ver).
"""
        return """
Sen Türk bir öğrencinin ödev koçusun. Fotoğrafta öğrencinin el yazısıyla aldığı ödev notları var.
Bugün: $today ($day).$about

Görevin:
1) Sayfadaki her ödevi bul.
2) Her ödev için gerçekçi bir süre tahmin et ve zorluğunu değerlendir.
3) Öğrenciye kısa, samimi, işe yarar bir genel değerlendirme yaz.

SADECE şu JSON'u döndür:
{
  "homework": [
    {
      "subject": "Ders adı (ör. Matematik). Belli değilse Genel",
      "task": "Ne yapılacağı, kısa ve net (ör. Sayfa 45-47 testlerini çöz)",
      "dueDate": "YYYY-MM-DD ya da null",
      "minutes": 15 ile 240 arası tam sayı,
      "difficulty": 1 (kolay), 2 (orta) ya da 3 (zor),
      "note": "Bu ödev için tek cümlelik ipucu"
    }
  ],
  "summary": "2-3 cümle: iş yükü nasıl, önce hangisine başlamalı, nelere dikkat etmeli"
}

Kurallar:
- "yarın", "Cuma", "haftaya Salı" gibi ifadeleri bugüne göre gerçek tarihe çevir. Tarih yazmıyorsa null.
- Ödev olmayan notları, başlıkları ve karalamaları alma.
- Okunamayan kelimeleri tahmin etmeye çalış; uydurma ödev ekleme.
- Hiç ödev yoksa "homework" boş liste olsun.
""".trim()
    }
}
