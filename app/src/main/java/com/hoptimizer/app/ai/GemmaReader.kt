package com.hoptimizer.app.ai

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.genai.llminference.GraphOptions
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.hoptimizer.app.data.ReadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * El yazısı not sayfasını tamamen telefonda, Gemma 3n ile okur.
 * Fotoğraf hiçbir yere gönderilmez.
 */
class GemmaReader(private val context: Context, private val models: ModelManager) {

    private var engine: LlmInference? = null
    private val lock = Mutex()

    private fun ensureEngine(): LlmInference {
        engine?.let { return it }
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(models.modelFile.absolutePath)
            .setMaxTokens(2048)
            .setMaxNumImages(1)
            .setPreferredBackend(LlmInference.Backend.CPU)
            .build()
        return LlmInference.createFromOptions(context, options).also { engine = it }
    }

    suspend fun read(bitmap: Bitmap, today: LocalDate, onStage: (String) -> Unit): ReadResult =
        withContext(Dispatchers.Default) {
            lock.withLock {
                onStage("Model hazırlanıyor…")
                val llm = ensureEngine()
                val session = LlmInferenceSession.createFromOptions(
                    llm,
                    LlmInferenceSession.LlmInferenceSessionOptions.builder()
                        .setTopK(20)
                        .setTopP(0.9f)
                        .setTemperature(0.1f)
                        .setGraphOptions(GraphOptions.builder().setEnableVisionModality(true).build())
                        .build()
                )
                try {
                    onStage("El yazısı okunuyor…")
                    session.addQueryChunk(buildPrompt(today))
                    session.addImage(BitmapImageBuilder(bitmap).build())
                    val raw = session.generateResponse()
                    onStage("Ödevler ayıklanıyor…")
                    ResultParser.parseResult(raw, today)
                } finally {
                    session.close()
                }
            }
        }

    fun close() {
        engine?.close()
        engine = null
    }

    private fun buildPrompt(today: LocalDate): String {
        val tr = Locale.forLanguageTag("tr")
        val dayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, tr)
        return """
Sen bir öğrencinin ödev asistanısın. Fotoğraftaki el yazısı not sayfasında yazan ödevleri bul.
Bugünün tarihi: $today ($dayName).

Her ödev için TAM OLARAK bir satır yaz, bu biçimde:
DERS | ÖDEV | TESLİM TARİHİ | TAHMİNİ DAKİKA | ZORLUK

Kurallar:
- ZORLUK: KOLAY, ORTA ya da ZOR.
- DERS: dersin adı (ör. Matematik, Fizik, İngilizce). Belli değilse "Genel".
- ÖDEV: ne yapılacağı, kısa ve net (ör. "Sayfa 45-47 testleri çöz").
- TESLİM TARİHİ: YYYY-AA-GG biçiminde. "yarın", "Cuma", "haftaya" gibi ifadeleri bugünün tarihine göre gerçek tarihe çevir. Tarih yoksa "-" yaz.
- TAHMİNİ DAKİKA: bir öğrencinin bu işi kaç dakikada bitireceği (15 ile 240 arası bir sayı).
- Ödev olmayan notları, başlıkları ve çizimleri atla.
- Sadece satırları yaz; açıklama, başlık veya başka metin ekleme.
- Sayfada hiç ödev yoksa sadece YOK yaz.
""".trim()
    }
}
