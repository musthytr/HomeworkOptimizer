package com.hoptimizer.app.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gemma 3n modelinin (yaklaşık 3 GB) telefona indirilmesi ve yerinin yönetimi.
 * Model bir kez iner, sonra her şey internetsiz çalışır.
 */
class ModelManager(private val context: Context) {

    companion object {
        const val MODEL_FILE = "gemma-3n-E2B-it-int4.task"
        const val MODEL_PAGE = "https://huggingface.co/google/gemma-3n-E2B-it-litert-preview"
        const val TOKEN_PAGE = "https://huggingface.co/settings/tokens"
        private const val MODEL_URL = "$MODEL_PAGE/resolve/main/$MODEL_FILE"
        /** Yarım inmiş dosyaları ayırt etmek için alt sınır. */
        private const val MIN_VALID_BYTES = 1_000_000_000L
    }

    private val dir: File get() = File(context.getExternalFilesDir(null), "models").apply { mkdirs() }
    val modelFile: File get() = File(dir, MODEL_FILE)

    fun isReady(): Boolean = modelFile.exists() && modelFile.length() > MIN_VALID_BYTES

    fun sizeGb(): String = "%.1f GB".format(modelFile.length() / 1_073_741_824.0)

    /** Hugging Face'ten indirmeyi başlatır. Telefonun indirme yöneticisi arka planda da devam eder. */
    fun startDownload(hfToken: String): Long {
        val dm = context.getSystemService(DownloadManager::class.java)
        modelFile.delete()
        val req = DownloadManager.Request(Uri.parse(MODEL_URL))
            .addRequestHeader("Authorization", "Bearer ${hfToken.trim()}")
            .setTitle("Homework Optimizer — yapay zekâ modeli")
            .setDescription("Gemma 3n (yaklaşık 3 GB), bir kez indirilir")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, null, "models/$MODEL_FILE")
            .setAllowedOverMetered(true)
        return dm.enqueue(req)
    }

    data class DownloadState(val running: Boolean, val progress: Float, val failed: Boolean, val message: String?)

    fun queryDownload(id: Long): DownloadState? {
        if (id < 0) return null
        val dm = context.getSystemService(DownloadManager::class.java)
        dm.query(DownloadManager.Query().setFilterById(id)).use { c ->
            if (!c.moveToFirst()) return null
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val p = if (total > 0) done.toFloat() / total else 0f
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadState(false, 1f, false, null)
                DownloadManager.STATUS_FAILED -> DownloadState(
                    false, p, true,
                    when (reason) {
                        401, 403 -> "Erişim reddedildi. Hugging Face'te Gemma lisansını kabul ettiğinden ve token'ın doğru olduğundan emin ol."
                        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Telefonda yeterli boş alan yok (en az 4 GB gerekli)."
                        else -> "İndirme başarısız oldu (kod $reason). İnternetini kontrol edip tekrar dene."
                    }
                )
                else -> DownloadState(true, p, false, null)
            }
        }
    }

    fun cancelDownload(id: Long) {
        if (id >= 0) context.getSystemService(DownloadManager::class.java).remove(id)
    }

    /** Bilgisayardan telefona kopyalanmış .task dosyasını uygulamanın klasörüne alır. */
    suspend fun importFrom(uri: Uri, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val total = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        val tmp = File(dir, "$MODEL_FILE.part")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(1 shl 20)
                var copied = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    copied += n
                    if (total > 0) onProgress(copied.toFloat() / total)
                }
            }
        }
        if (tmp.length() < MIN_VALID_BYTES) {
            tmp.delete()
            error("Bu dosya model gibi görünmüyor (çok küçük). \"$MODEL_FILE\" dosyasını seçmelisin.")
        }
        modelFile.delete()
        tmp.renameTo(modelFile)
    }

    fun delete() {
        modelFile.delete()
    }

    fun freeSpaceGb(): Double =
        (context.getExternalFilesDir(null) ?: Environment.getDataDirectory()).usableSpace / 1_073_741_824.0
}
