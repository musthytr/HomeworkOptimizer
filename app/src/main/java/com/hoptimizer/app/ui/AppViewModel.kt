package com.hoptimizer.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hoptimizer.app.ai.Coach
import com.hoptimizer.app.ai.GeminiClient
import com.hoptimizer.app.ai.GeminiReader
import com.hoptimizer.app.data.CoachMemory
import com.hoptimizer.app.ai.GemmaReader
import com.hoptimizer.app.ai.ImageLoader
import com.hoptimizer.app.ai.MlKitReader
import com.hoptimizer.app.ai.ModelManager
import com.hoptimizer.app.calendar.CalendarRepo
import com.hoptimizer.app.data.CalendarInfo
import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.data.PlanResult
import com.hoptimizer.app.data.Prefs
import com.hoptimizer.app.data.ReadResult
import com.hoptimizer.app.data.ReaderEngine
import com.hoptimizer.app.data.StudyPrefs
import com.hoptimizer.app.data.UpcomingSession
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.plan.Planner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface AnalyzeState {
    data object Idle : AnalyzeState
    data class Running(val stage: String, val engine: ReaderEngine) : AnalyzeState
    data class Failed(val message: String, val engine: ReaderEngine) : AnalyzeState
    data object Done : AnalyzeState
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    val models = ModelManager(app)
    private val geminiClient = GeminiClient(prefs)
    private val gemini = GeminiReader(geminiClient)
    private val coach = Coach(geminiClient)
    val memory = CoachMemory(app)
    private val gemma = GemmaReader(app, models)
    private val mlkit = MlKitReader()
    private val calendarRepo = CalendarRepo(app)

    // --- Fotoğraf ve okuma ---
    var photo by mutableStateOf<Bitmap?>(null); private set
    var analyze by mutableStateOf<AnalyzeState>(AnalyzeState.Idle); private set
    val homework = mutableStateListOf<Homework>()
    var aiSummary by mutableStateOf<String?>(null); internal set
    private var analyzeJob: Job? = null

    // --- Okuyucular ---
    var engine by mutableStateOf(prefs.engine); private set
    var geminiKey by mutableStateOf(prefs.geminiKey); private set
    var geminiCheck by mutableStateOf<String?>(null); private set
    var geminiChecking by mutableStateOf(false); private set
    var modelReady by mutableStateOf(models.isReady()); private set
    var downloadProgress by mutableStateOf<Float?>(null); private set
    var modelMessage by mutableStateOf<String?>(null)
    var importProgress by mutableStateOf<Float?>(null); private set

    // --- Plan ve takvim ---
    var study by mutableStateOf(prefs.studyPrefs); private set
    var routineAnswered by mutableStateOf(prefs.routineAnswered); private set
    var plan by mutableStateOf<PlanResult?>(null); private set
    var planning by mutableStateOf(false); private set
    var calendars by mutableStateOf<List<CalendarInfo>>(emptyList()); private set
    var calendarId by mutableStateOf(prefs.calendarId); private set
    var saving by mutableStateOf(false); private set
    var addedNow by mutableStateOf(0); private set
    var totalAdded by mutableStateOf(prefs.addedCount); private set
    var upcoming by mutableStateOf<List<UpcomingSession>>(emptyList()); private set

    val selectedCalendar get() = calendars.firstOrNull { it.id == calendarId }

    init {
        if (prefs.lastDownloadId >= 0 && !modelReady) watchDownload(prefs.lastDownloadId)
    }

    /** Seçili okuyucu kullanılamıyorsa sıradaki uygun okuyucuya düşer. */
    fun effectiveEngine(): ReaderEngine = when {
        engine == ReaderEngine.GEMINI && geminiKey.isNotBlank() -> ReaderEngine.GEMINI
        engine == ReaderEngine.GEMMA && modelReady -> ReaderEngine.GEMMA
        engine == ReaderEngine.MLKIT -> ReaderEngine.MLKIT
        geminiKey.isNotBlank() -> ReaderEngine.GEMINI
        modelReady -> ReaderEngine.GEMMA
        else -> ReaderEngine.MLKIT
    }

    // ---------------- Okuma ----------------

    fun startAnalysis(uri: Uri) {
        analyzeJob?.cancel()
        homework.clear()
        plan = null
        aiSummary = null
        val use = effectiveEngine()
        analyze = AnalyzeState.Running("Fotoğraf hazırlanıyor…", use)
        analyzeJob = viewModelScope.launch {
            try {
                val bmp = ImageLoader.load(getApplication(), uri)
                photo = bmp
                runReader(bmp, use)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                analyze = AnalyzeState.Failed("Fotoğraf açılamadı: ${t.message}", use)
            }
        }
    }

    fun retryWith(e: ReaderEngine) {
        val bmp = photo ?: return
        analyzeJob?.cancel()
        analyze = AnalyzeState.Running("Yeniden deneniyor…", e)
        analyzeJob = viewModelScope.launch { runReader(bmp, e) }
    }

    private suspend fun runReader(bmp: Bitmap, use: ReaderEngine) {
        val today = LocalDate.now()
        try {
            val result: ReadResult = when (use) {
                ReaderEngine.GEMINI -> gemini.read(bmp, today, memory.profile(study)) { analyze = AnalyzeState.Running(it, use) }
                ReaderEngine.GEMMA -> gemma.read(bmp, today) { analyze = AnalyzeState.Running(it, use) }
                ReaderEngine.MLKIT -> {
                    analyze = AnalyzeState.Running("Metin tanınıyor…", use)
                    ReadResult(mlkit.read(bmp, today))
                }
            }
            homework.clear()
            homework.addAll(result.homework)
            aiSummary = result.summary
            analyze = AnalyzeState.Done
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (use == ReaderEngine.GEMMA) gemma.close()
            val msg = when (t) {
                is GeminiClient.GeminiException -> t.message ?: "Gemini hatası."
                is OutOfMemoryError -> "Telefonun belleği model için yetmedi. Arkadaki uygulamaları kapatıp tekrar dene."
                else -> "Okuma sırasında hata: ${t.message ?: t.javaClass.simpleName}"
            }
            analyze = AnalyzeState.Failed(msg, use)
        }
    }

    /** Hata ekranında önerilecek diğer okuyucular. */
    fun alternativesTo(e: ReaderEngine): List<ReaderEngine> = buildList {
        if (e != ReaderEngine.GEMINI && geminiKey.isNotBlank()) add(ReaderEngine.GEMINI)
        if (e != ReaderEngine.GEMMA && modelReady) add(ReaderEngine.GEMMA)
        if (e != ReaderEngine.MLKIT) add(ReaderEngine.MLKIT)
        if (e == ReaderEngine.GEMINI) add(0, ReaderEngine.GEMINI) // aynısıyla tekrar dene (ör. internet geri gelince)
    }

    fun cancelAnalysis() {
        analyzeJob?.cancel()
        analyze = AnalyzeState.Idle
    }

    fun resetFlow() {
        analyzeJob?.cancel()
        analyze = AnalyzeState.Idle
        photo = null
        homework.clear()
        plan = null
        aiSummary = null
        addedNow = 0
    }

    // ---------------- Ödev düzenleme ----------------

    fun updateHomework(h: Homework) {
        val i = homework.indexOfFirst { it.id == h.id }
        if (i >= 0) homework[i] = h
    }

    fun removeHomework(id: String) { homework.removeAll { it.id == id } }

    fun addEmptyHomework() {
        homework += Homework(subject = "", task = "", dueDate = LocalDate.now().plusDays(1), estimatedMinutes = 30)
    }

    // ---------------- Okuyucu ayarları ----------------

    fun chooseEngine(e: ReaderEngine) { engine = e; prefs.engine = e }

    fun saveGeminiKey(key: String) {
        val k = key.trim()
        geminiCheck = null
        geminiChecking = true
        viewModelScope.launch {
            try {
                val model = geminiClient.verify(k)
                prefs.geminiKey = k
                geminiKey = k
                chooseEngine(ReaderEngine.GEMINI)
                geminiCheck = "Bağlandı · $model"
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                geminiCheck = "Hata: " + (t.message ?: "anahtar doğrulanamadı")
            } finally {
                geminiChecking = false
            }
        }
    }

    fun removeGeminiKey() {
        prefs.geminiKey = ""
        prefs.geminiModel = ""
        geminiKey = ""
        geminiCheck = null
        if (engine == ReaderEngine.GEMINI) chooseEngine(if (modelReady) ReaderEngine.GEMMA else ReaderEngine.MLKIT)
    }

    fun downloadModel(token: String) {
        if (token.isBlank()) { modelMessage = "Önce Hugging Face token'ını yapıştır."; return }
        if (models.freeSpaceGb() < 4.0) {
            modelMessage = "Telefonda en az 4 GB boş alan gerekli (şu an %.1f GB).".format(models.freeSpaceGb())
            return
        }
        modelMessage = null
        val id = models.startDownload(token)
        prefs.lastDownloadId = id
        watchDownload(id)
    }

    private fun watchDownload(id: Long) {
        viewModelScope.launch {
            downloadProgress = 0f
            while (isActive) {
                val st = models.queryDownload(id)
                if (st == null) { downloadProgress = null; break }
                if (st.failed) {
                    modelMessage = st.message; downloadProgress = null; prefs.lastDownloadId = -1; break
                }
                if (!st.running) {
                    downloadProgress = null; prefs.lastDownloadId = -1
                    modelReady = models.isReady()
                    if (!modelReady) modelMessage = "İndirilen dosya eksik görünüyor. Tekrar dene."
                    break
                }
                downloadProgress = st.progress
                delay(1000)
            }
        }
    }

    fun cancelDownload() {
        models.cancelDownload(prefs.lastDownloadId)
        prefs.lastDownloadId = -1
        downloadProgress = null
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            modelMessage = null
            importProgress = 0f
            try {
                models.importFrom(uri) { importProgress = it }
                modelReady = models.isReady()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                modelMessage = t.message ?: "Dosya kopyalanamadı."
            } finally {
                importProgress = null
            }
        }
    }

    fun deleteModel() {
        gemma.close()
        models.delete()
        modelReady = false
        if (engine == ReaderEngine.GEMMA) chooseEngine(if (geminiKey.isNotBlank()) ReaderEngine.GEMINI else ReaderEngine.MLKIT)
    }

    // ---------------- Takvim ve plan ----------------

    fun loadCalendars() {
        viewModelScope.launch {
            calendars = runCatching { calendarRepo.calendars() }.getOrDefault(emptyList())
            if (calendars.none { it.id == calendarId }) calendars.firstOrNull()?.let { selectCalendar(it.id) }
        }
    }

    fun loadUpcoming() {
        viewModelScope.launch { upcoming = runCatching { calendarRepo.upcoming() }.getOrDefault(emptyList()) }
    }

    fun selectCalendar(id: Long) { calendarId = id; prefs.calendarId = id }

    fun updateStudy(p: StudyPrefs) { study = p; prefs.studyPrefs = p }

    /** Günlük düzen cevaplarından önerilen çalışma saatlerini uygular. */
    fun applyRecommendation() {
        val wd = Advisor.recommendWeekday(study)
        val we = Advisor.recommendWeekend(study)
        updateStudy(study.copy(weekdayStart = wd.start, weekdayEnd = wd.end, weekendStart = we.start, weekendEnd = we.end))
    }

    fun markRoutineAnswered() { routineAnswered = true; prefs.routineAnswered = true }

    // ---------------- İlk açılış sihirbazı ----------------

    var onboarded by mutableStateOf(prefs.onboarded); private set
    var onboardStep by mutableStateOf(prefs.onboardStep); private set
    var termsAccepted by mutableStateOf(prefs.termsAccepted); private set

    fun goOnboardStep(s: Int) { onboardStep = s; prefs.onboardStep = s }
    fun acceptTerms(v: Boolean) { termsAccepted = v; prefs.termsAccepted = v }

    fun finishOnboarding() {
        markRoutineAnswered()
        onboarded = true; prefs.onboarded = true
        goOnboardStep(0)
    }

    fun restartOnboarding() {
        onboarded = false; prefs.onboarded = false
        goOnboardStep(0)
    }

    fun buildPlan(hasCalendarPermission: Boolean) {
        val items = homework.filter { it.task.isNotBlank() }.map { it.copy(subject = it.subject.ifBlank { "Genel" }) }
        planning = true
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val busy = if (hasCalendarPermission && study.avoidBusy)
                runCatching { calendarRepo.busy(now.minusHours(1), now.plusDays(60)) }.getOrDefault(emptyList())
            else emptyList()
            plan = Planner.plan(items, study, now, busy)
            planning = false
        }
    }

    fun saveToCalendar(onDone: () -> Unit) {
        val p = plan ?: return
        val cal = calendarId.takeIf { it >= 0 } ?: return
        saving = true
        viewModelScope.launch {
            val n = runCatching { calendarRepo.insert(cal, p.sessions, study.reminderMinutes) }.getOrDefault(0)
            // Koç hafızası: onaylanan ödevleri (kullanıcının düzelttiği sürelerle) öğren.
            if (n > 0) runCatching { memory.recordHomework(homework.filter { it.task.isNotBlank() }) }
            memoryFacts = memory.facts
            addedNow = n
            totalAdded += n
            prefs.addedCount = totalAdded
            saving = false
            onDone()
        }
    }

    fun homeworkById(id: String) = homework.firstOrNull { it.id == id }

    // ---------------- Koç sohbeti ve hafıza ----------------

    val chat = mutableStateListOf<CoachMemory.ChatMsg>().apply { addAll(memory.chat) }
    var chatBusy by mutableStateOf(false); private set
    var chatStatus by mutableStateOf<String?>(null); private set
    var chatError by mutableStateOf<String?>(null); private set
    var memoryFacts by mutableStateOf(memory.facts); private set

    fun sendChat(text: String) {
        val t = text.trim()
        if (t.isEmpty() || chatBusy) return
        chatError = null
        val userMsg = CoachMemory.ChatMsg(true, t, System.currentTimeMillis())
        memory.addChat(userMsg); chat += userMsg
        chatBusy = true
        viewModelScope.launch {
            try {
                val reply = coach.ask(chat.toList(), memory.profile(study), coachContext()) { chatStatus = it }
                val learned = memory.addFacts(reply.remember)
                val aiMsg = CoachMemory.ChatMsg(false, reply.text, System.currentTimeMillis(), learned)
                memory.addChat(aiMsg); chat += aiMsg
                memoryFacts = memory.facts
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                chatError = (t as? GeminiClient.GeminiException)?.message ?: "Cevap alınamadı: ${t.message}"
            } finally {
                chatBusy = false; chatStatus = null
            }
        }
    }

    /** Koça verilecek anlık durum: elimizdeki ödevler ve takvimdeki yaklaşan oturumlar. */
    private fun coachContext(): String = buildString {
        val items = homework.filter { it.task.isNotBlank() }
        if (items.isNotEmpty()) {
            append("Şu an taradığı ödevler:\n")
            items.forEach { append("- ${it.subject}: ${it.task} (teslim: ${it.dueDate ?: "belirsiz"}, ~${it.estimatedMinutes} dk)\n") }
        }
        if (upcoming.isNotEmpty()) {
            append("Takvimdeki yaklaşan çalışma oturumları:\n")
            upcoming.take(8).forEach { append("- ${it.start.toLocalDate()} ${it.start.toLocalTime()}: ${it.title}\n") }
        }
        if (isEmpty()) append("Şu an planlanmış ödev yok.")
    }.trim()

    fun clearChat() { memory.clearChat(); chat.clear() }

    fun forgetFact(f: CoachMemory.Fact) { memory.removeFact(f); memoryFacts = memory.facts }

    fun forgetEverything() { memory.forgetAll(); chat.clear(); memoryFacts = memory.facts }

    override fun onCleared() {
        gemma.close()
    }
}
