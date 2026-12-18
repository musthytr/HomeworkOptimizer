package com.hoptimizer.app.ai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hoptimizer.app.data.Homework
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Hızlı yedek: Google ML Kit metin tanıma (telefonda, birkaç saniye).
 * El yazısında Gemma kadar iyi değildir; sonuçlar onay ekranında düzeltilebilir.
 */
class MlKitReader {

    private val subjects = listOf(
        "matematik", "mat", "geometri", "türkçe", "turkce", "edebiyat", "fizik", "kimya", "biyoloji",
        "tarih", "coğrafya", "cografya", "ingilizce", "almanca", "fen", "sosyal", "din", "felsefe",
        "müzik", "resim", "beden", "bilişim", "inkılap", "kuran",
    )

    suspend fun read(bitmap: Bitmap, today: LocalDate): List<Homework> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val result = suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        recognizer.close()

        val lines = result.textBlocks.flatMap { it.lines }.map { it.text.trim() }.filter { it.length > 2 }
        val items = mutableListOf<Homework>()
        var currentSubject = "Genel"
        for (line in lines) {
            val lower = line.lowercase()
            val subj = subjects.firstOrNull { lower.startsWith(it) }
            val rest = if (subj != null) {
                currentSubject = line.substringBefore(':').substringBefore('-').trim()
                    .split(" ").first().replaceFirstChar { it.uppercase() }
                line.substringAfter(':', line.substringAfter('-', "")).trim()
            } else line
            if (rest.isBlank()) continue
            items += Homework(
                subject = currentSubject,
                task = rest,
                dueDate = ResultParser.parseDate(rest, today),
                estimatedMinutes = 30,
            )
        }
        return items
    }
}
