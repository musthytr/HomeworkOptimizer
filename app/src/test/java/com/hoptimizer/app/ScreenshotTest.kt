package com.hoptimizer.app

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.screens.HomeScreen
import com.hoptimizer.app.ui.screens.PlanScreen
import com.hoptimizer.app.ui.screens.QuestionsScreen
import com.hoptimizer.app.ui.screens.ReviewScreen
import com.hoptimizer.app.ui.screens.SettingsScreen
import com.hoptimizer.app.ui.theme.HomeworkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import android.os.Looper

/** Ekranları bilgisayarda çizip PNG olarak kaydeder (build/screens). Telefon olmadan arayüzü kontrol etmek için. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun vm(): AppViewModel = AppViewModel(ApplicationProvider.getApplicationContext<Application>())

    private fun sample(vm: AppViewModel) {
        val t = LocalDate.now()
        vm.homework.addAll(listOf(
            Homework(subject = "Matematik", task = "Sayfa 45-47 türev testlerini çöz", dueDate = t.plusDays(1), estimatedMinutes = 60, difficulty = 3,
                note = "Önce örnek soruları tekrar et, sonra teste geç."),
            Homework(subject = "Fizik", task = "Deney raporunu yaz", dueDate = t.plusDays(3), estimatedMinutes = 90, difficulty = 2),
            Homework(subject = "İngilizce", task = "Unit 5 kelimelerini çalış", dueDate = null, estimatedMinutes = 20, difficulty = 1),
        ))
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent {
            HomeworkTheme(dark = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                    content()
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun homeLight() = shot("1_home_light", false) { HomeScreen(vm(), {}, {}, {}) }
    @Test fun homeDark() = shot("1_home_dark", true) { HomeScreen(vm(), {}, {}, {}) }

    @Test fun reviewDark() {
        val v = vm(); sample(v)
        shot("2_review_dark", true) { ReviewScreen(v, {}, {}) }
    }

    @Test fun questionLight() = shot("3_question_light", false) { QuestionsScreen(vm(), {}, {}) }

    @Test fun summaryDark() {
        val v = vm(); v.markRoutineAnswered(); v.applyRecommendation()
        shot("4_summary_dark", true) { QuestionsScreen(v, {}, {}) }
    }

    @Test fun planLight() {
        val v = vm(); sample(v)
        v.aiSummary = "Bu hafta yükün orta seviyede. Matematik yarın teslim ve zor; bugün ilk iş ona otur. Fizik raporunu iki güne bölmek rahatlatır."
        v.buildPlan(false)
        shadowOf(Looper.getMainLooper()).idle()
        shot("5_plan_light", false) { PlanScreen(v, {}, {}) }
    }

    @Test fun planDark() {
        val v = vm(); sample(v)
        v.buildPlan(false)
        shadowOf(Looper.getMainLooper()).idle()
        shot("5_plan_dark", true) { PlanScreen(v, {}, {}) }
    }

    @Test fun settingsDark() = shot("6_settings_dark", true) { SettingsScreen(vm(), {}) }
}
