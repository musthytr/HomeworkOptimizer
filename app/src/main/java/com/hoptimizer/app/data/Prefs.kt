package com.hoptimizer.app.data

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalTime

/** Küçük ayarlar telefonda, SharedPreferences içinde tutulur. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("hoptimizer", Context.MODE_PRIVATE)

    var calendarId: Long
        get() = sp.getLong("calendarId", -1L)
        set(v) = sp.edit().putLong("calendarId", v).apply()

    var engine: ReaderEngine
        get() = runCatching { ReaderEngine.valueOf(sp.getString("engine", ReaderEngine.GEMINI.name)!!) }
            .getOrDefault(ReaderEngine.GEMINI)
        set(v) = sp.edit().putString("engine", v.name).apply()

    var geminiKey: String
        get() = sp.getString("geminiKey", "") ?: ""
        set(v) = sp.edit().putString("geminiKey", v.trim()).apply()

    /** Hesabın erişebildiği en uygun Gemini modeli (otomatik bulunur, önbellek). */
    var geminiModel: String
        get() = sp.getString("geminiModel2", "") ?: ""
        set(v) = sp.edit().putString("geminiModel2", v).apply()

    /** İlk açılış sihirbazı tamamlandı mı? */
    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    /** Sihirbazın kaldığı adım (pencere içinde pencereden dönüşte kaldığı yerden devam etmek için). */
    var onboardStep: Int
        get() = sp.getInt("onboardStep", 0)
        set(v) = sp.edit().putInt("onboardStep", v).apply()

    var termsAccepted: Boolean
        get() = sp.getBoolean("termsAccepted", false)
        set(v) = sp.edit().putBoolean("termsAccepted", v).apply()

    /** Kullanıcı günlük düzen sorularını en az bir kez cevapladı mı? */
    var routineAnswered: Boolean
        get() = sp.getBoolean("routineAnswered", false)
        set(v) = sp.edit().putBoolean("routineAnswered", v).apply()

    var addedCount: Int
        get() = sp.getInt("addedCount", 0)
        set(v) = sp.edit().putInt("addedCount", v).apply()

    var lastDownloadId: Long
        get() = sp.getLong("downloadId", -1L)
        set(v) = sp.edit().putLong("downloadId", v).apply()

    var studyPrefs: StudyPrefs
        get() {
            val d = StudyPrefs()
            fun t(key: String, def: LocalTime) = sp.getString(key, null)?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: def
            return StudyPrefs(
                schoolEnd = t("school", d.schoolEnd),
                restMinutes = sp.getInt("rest", d.restMinutes),
                bedtime = t("bed", d.bedtime),
                weekdayStart = t("wdS", d.weekdayStart),
                weekdayEnd = t("wdE", d.weekdayEnd),
                weekendStart = t("weS", d.weekendStart),
                weekendEnd = t("weE", d.weekendEnd),
                studyDays = sp.getString("days", null)
                    ?.split(",")?.filter { it.isNotBlank() }
                    ?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }?.toSet()
                    ?: d.studyDays,
                maxSessionMinutes = sp.getInt("maxSession", d.maxSessionMinutes),
                breakMinutes = sp.getInt("break", d.breakMinutes),
                reminderMinutes = sp.getInt("reminder", d.reminderMinutes),
                finishDayBefore = sp.getBoolean("dayBefore", d.finishDayBefore),
                avoidBusy = sp.getBoolean("avoidBusy", d.avoidBusy),
            )
        }
        set(p) {
            sp.edit()
                .putString("school", p.schoolEnd.toString())
                .putInt("rest", p.restMinutes)
                .putString("bed", p.bedtime.toString())
                .putString("wdS", p.weekdayStart.toString())
                .putString("wdE", p.weekdayEnd.toString())
                .putString("weS", p.weekendStart.toString())
                .putString("weE", p.weekendEnd.toString())
                .putString("days", p.studyDays.joinToString(",") { it.name })
                .putInt("maxSession", p.maxSessionMinutes)
                .putInt("break", p.breakMinutes)
                .putInt("reminder", p.reminderMinutes)
                .putBoolean("dayBefore", p.finishDayBefore)
                .putBoolean("avoidBusy", p.avoidBusy)
                .apply()
        }
}
