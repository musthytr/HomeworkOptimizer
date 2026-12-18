package com.hoptimizer.app.ai

import android.util.Log
import com.hoptimizer.app.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Google Gemini API bağlantısı: model seçimi, yoğunlukta tekrar deneme ve model değiştirme.
 * Hem not okuma hem de koç sohbeti bunu kullanır.
 */
class GeminiClient(private val prefs: Prefs) {

    class GeminiException(message: String) : Exception(message)

    companion object {
        const val KEY_PAGE = "https://aistudio.google.com/apikey"
        private const val BASE = "https://generativelanguage.googleapis.com/v1beta"
        /** Varsayılan model. Hesapta yoksa en iyi Flash modeli otomatik seçilir. */
        const val PREFERRED_MODEL = "models/gemini-3.5-flash-lite"
        private const val TAG = "HOptimizer"

        fun textPart(text: String): JSONObject = JSONObject().put("text", text)
        fun imagePart(jpegBase64: String): JSONObject =
            JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", jpegBase64))
        fun turn(role: String, vararg parts: JSONObject): JSONObject =
            JSONObject().put("role", role).put("parts", JSONArray().apply { parts.forEach { put(it) } })
    }

    /**
     * Gemini'den cevap alır. Anlık yoğunlukta (5xx/429) aynı modelle 3 kez bekleyerek dener,
     * olmazsa başka bir Flash modeline geçip bir tur daha dener.
     */
    suspend fun generate(
        contents: JSONArray,
        system: String? = null,
        json: Boolean = false,
        temperature: Double = 0.3,
        onRetry: (String) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        val key = prefs.geminiKey
        if (key.isBlank()) throw GeminiException("Gemini API anahtarı girilmemiş. Ayarlar'dan ekleyebilirsin.")
        val body = JSONObject().put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", temperature).apply {
                if (json) put("responseMimeType", "application/json")
            })
        if (system != null) body.put("system_instruction", JSONObject().put("parts", JSONArray().put(textPart(system))))
        val payload = body.toString()

        val tried = mutableSetOf<String>()
        var model = resolveModel(key)
        var lastError: HttpError? = null
        for (round in 0 until 2) {
            tried += model
            var gone = false
            for (attempt in 0 until 3) {
                try {
                    return@withContext extractText(request("POST", "$BASE/$model:generateContent", key, payload))
                } catch (e: HttpError) {
                    Log.w(TAG, "Gemini ${e.code} ($model, deneme ${attempt + 1}): ${e.body.take(500)}")
                    lastError = e
                    if (e.code == 404) { gone = true; break }
                    if (e.code < 500 && e.code != 429) throw e.toUser()
                    if (attempt < 2) {
                        onRetry("Gemini yoğun, tekrar deneniyor… (${attempt + 2}/3)")
                        delay(2000L * (attempt + 1))
                    }
                }
            }
            if (round == 0) {
                if (gone) prefs.geminiModel = ""
                val alt = pickModel(listModels(key).filter { it !in tried }) ?: break
                Log.w(TAG, "Gemini: $model yerine $alt deneniyor")
                onRetry("Başka bir Gemini modeli deneniyor…")
                model = alt
            }
        }
        throw (lastError?.toUser() ?: GeminiException("Gemini şu an cevap vermiyor. Biraz sonra tekrar dene."))
    }

    /** Anahtarı doğrular ve kullanılacak modeli seçer (Ayarlar / sihirbaz). */
    suspend fun verify(key: String): String = withContext(Dispatchers.IO) {
        prefs.geminiModel = ""
        val names = listModels(key.trim())
        val chosen = names.firstOrNull { it == PREFERRED_MODEL } ?: pickModel(names)
            ?: throw GeminiException("Bu anahtarla kullanılabilen bir Gemini modeli bulunamadı.")
        chosen.removePrefix("models/")
    }

    private fun extractText(body: String): String {
        val cand = JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)
            ?: throw GeminiException("Gemini cevap vermedi. Tekrar dene.")
        val parts = cand.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
    }

    private fun listModels(key: String): List<String> {
        val body = try {
            request("GET", "$BASE/models?pageSize=200", key, null)
        } catch (e: HttpError) {
            throw e.toUser()
        }
        val models = JSONObject(body).optJSONArray("models") ?: JSONArray()
        return (0 until models.length()).mapNotNull { i ->
            val m = models.getJSONObject(i)
            val methods = m.optJSONArray("supportedGenerationMethods")
            val ok = methods != null && (0 until methods.length()).any { methods.getString(it) == "generateContent" }
            if (ok) m.getString("name") else null
        }
    }

    private fun resolveModel(key: String): String {
        prefs.geminiModel.takeIf { it.isNotBlank() }?.let { return it }
        val names = listModels(key)
        val chosen = names.firstOrNull { it == PREFERRED_MODEL } ?: pickModel(names)
            ?: throw GeminiException("Bu anahtarla kullanılabilen bir Gemini modeli bulunamadı.")
        prefs.geminiModel = chosen
        return chosen
    }

    private class HttpError(val code: Int, val body: String) : IOException("HTTP $code")

    private fun HttpError.toUser(): GeminiException = GeminiException(
        when {
            code == 400 && "API_KEY" in body -> "API anahtarı geçersiz. Ayarlar'dan kontrol et."
            code == 401 || code == 403 -> "Bu API anahtarının Gemini'ye erişim izni yok."
            code == 429 -> "Gemini'nin ücretsiz kotası şu an dolu. Biraz sonra tekrar dene."
            code >= 500 -> "Gemini şu an çok yoğun ($code). Birkaç kez denedim olmadı; biraz sonra tekrar dene."
            else -> "Gemini hatası ($code): ${googleMessage()}"
        }
    )

    private fun HttpError.googleMessage(): String =
        runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrDefault("").take(160)

    private fun request(method: String, url: String, key: String, body: String?): String {
        val offline = "İnternet bağlantısı yok. Bağlanınca tekrar dene ya da telefondaki okuyucuyu kullan."
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 90_000
                setRequestProperty("x-goog-api-key", key)
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(body.toByteArray()) }
                }
            }
            try {
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) throw HttpError(code, text)
                return text
            } finally {
                conn.disconnect()
            }
        } catch (e: UnknownHostException) {
            throw GeminiException(offline)
        } catch (e: SocketTimeoutException) {
            throw GeminiException("Gemini zamanında cevap vermedi. İnternetini kontrol edip tekrar dene.")
        }
    }
}

/** En uygun modeli seçer: önce "flash-latest" takma adı, sonra en yeni kararlı Flash sürümü. */
internal fun pickModel(names: List<String>): String? {
    names.firstOrNull { it == "models/gemini-flash-latest" }?.let { return it }
    val bad = listOf("lite", "image", "tts", "live", "audio", "embedding", "exp", "thinking", "learnlm", "8b", "native")
    fun version(n: String) = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(n)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
    val flash = names.filter { n -> "gemini" in n && "flash" in n && bad.none { it in n } }
    val stable = flash.filter { "preview" !in it }
    return (stable.ifEmpty { flash })
        .sortedWith(compareByDescending<String> { version(it) }.thenBy { it.length })
        .firstOrNull()
        ?: names.filter { "gemini" in it && bad.none { b -> b in it } }.maxByOrNull { version(it) }
        ?: names.firstOrNull { "gemini" in it && "flash" in it }
}
