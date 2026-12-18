package com.hoptimizer.app.ui.screens

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.StepDots
import com.hoptimizer.app.ui.TimeFmt
import com.hoptimizer.app.ui.hasCalendarPermission
import com.hoptimizer.app.ui.theme.AppTheme

private const val S_WELCOME = 0
private const val S_TERMS = 1
private const val S_SCHOOL = 2
private const val S_REST = 3
private const val S_BED = 4
private const val S_STYLE = 5
private const val S_RECOMMEND = 6
private const val S_AI = 7
private const val S_CALENDAR = 8
private const val S_DONE = 9

/** Gemini API anahtarına benzeyen metin. */
private val KeyRegex = Regex("AIza[0-9A-Za-z_\\-]{30,}")

fun readKeyFromClipboard(ctx: Context): String? = runCatching {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    val text = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: return null
    KeyRegex.find(text)?.value
}.getOrNull()

@Composable
fun OnboardingScreen(
    vm: AppViewModel,
    clipTick: Int,
    onGuidedKey: () -> Unit,
    onTerms: () -> Unit,
    onFinish: () -> Unit,
) {
    val step = vm.onboardStep
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) {
        forward = to > step
        if (to == S_RECOMMEND && step == S_STYLE) vm.applyRecommendation()
        vm.goOnboardStep(to)
    }
    BackHandler(enabled = step > S_WELCOME) { go(step - 1) }

    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasCalendarPermission(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasCalendarPermission(ctx)
        if (granted) vm.loadCalendars()
    }
    LaunchedEffect(granted) { if (granted) vm.loadCalendars() }

    Screen(
        title = null,
        onBack = if (step > S_WELCOME) ({ go(step - 1) }) else null,
        actions = {
            if (step in S_SCHOOL..S_CALENDAR) StepDots(S_CALENDAR - S_SCHOOL + 1, step - S_SCHOOL,
                Modifier.width(140.dp).padding(end = 8.dp))
        },
        bottom = {
            when (step) {
                S_WELCOME -> BigButton("Hadi başlayalım", onClick = { go(S_TERMS) }, icon = Icons.Rounded.ArrowForward, style = BtnStyle.Accent)
                S_TERMS -> BigButton("Kabul ediyorum, devam", onClick = { go(S_SCHOOL) }, enabled = vm.termsAccepted, icon = Icons.Rounded.ArrowForward)
                S_AI -> Column {
                    if (vm.geminiKey.isNotBlank()) BigButton("Devam", onClick = { go(S_CALENDAR) }, icon = Icons.Rounded.ArrowForward)
                    else BigButton("Şimdilik geç", onClick = { go(S_CALENDAR) }, style = BtnStyle.Soft)
                }
                S_CALENDAR -> BigButton(if (granted && vm.calendarId >= 0) "Devam" else "Şimdilik geç",
                    onClick = { go(S_DONE) }, icon = Icons.Rounded.ArrowForward,
                    style = if (granted && vm.calendarId >= 0) BtnStyle.Primary else BtnStyle.Soft)
                S_DONE -> BigButton("Uygulamaya başla", onClick = { vm.finishOnboarding(); onFinish() },
                    icon = Icons.Rounded.AutoAwesome, style = BtnStyle.Accent)
                else -> BigButton("Devam", onClick = { go(step + 1) }, icon = Icons.Rounded.ArrowForward)
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (forward) 1 else -1
                (slideInHorizontally { it / 4 * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * dir } + fadeOut())
            },
            modifier = Modifier.padding(pad),
            label = "onboarding",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
                val p = vm.study
                when (s) {
                    S_WELCOME -> Welcome()
                    S_TERMS -> TermsStep(vm, onTerms)
                    S_SCHOOL -> TimeQuestion(
                        Icons.Rounded.School, "Okuldan eve saat kaçta geliyorsun?",
                        "Planını buna göre kuracağım. Hafta içi ortalama bir gün düşün.",
                        p.schoolEnd, listOf("13:00", "14:30", "15:30", "16:30", "17:30"),
                    ) { vm.updateStudy(p.copy(schoolEnd = it)) }
                    S_REST -> {
                        Question(Icons.Rounded.WbSunny, "Eve gelince ne kadar dinlenmek istersin?",
                            "Yemek, mola, biraz telefon… Dinlenmeden başlamak verimi düşürür.")
                        OptionGrid(listOf(15, 30, 45, 60, 90, 120), p.restMinutes, { Advisor.durationText(it) }) {
                            vm.updateStudy(p.copy(restMinutes = it))
                        }
                    }
                    S_BED -> TimeQuestion(
                        Icons.Rounded.Bedtime, "Akşam kaçta yatıyorsun?", "Uykudan önce bir saat boş bırakacağım.",
                        p.bedtime, listOf("21:30", "22:00", "22:30", "23:00", "23:30", "00:00"),
                    ) { vm.updateStudy(p.copy(bedtime = it)) }
                    S_STYLE -> StyleStep(vm)
                    S_RECOMMEND -> RecommendStep(vm)
                    S_AI -> AiStep(vm, clipTick, onGuidedKey)
                    S_CALENDAR -> CalendarStep(vm, granted) {
                        permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    }
                    else -> DoneStep(vm, granted)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Welcome() {
    val x = AppTheme.extra
    Spacer(Modifier.height(8.dp))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(x.hero).padding(24.dp)) {
        Column {
            IconBadge(Icons.Rounded.AutoAwesome, Color.White, x.accent, 52.dp)
            Spacer(Modifier.height(40.dp))
            Text("Hoş geldin!", style = MaterialTheme.typography.displaySmall, color = x.onHero)
            Spacer(Modifier.height(8.dp))
            Text("Hadi planlamanı birlikte ayarlayalım. Birkaç soru soracağım, bir dakika sürer.",
                style = MaterialTheme.typography.bodyLarge, color = x.onHeroMuted)
        }
    }
    Spacer(Modifier.height(20.dp))
    Feature(Icons.Rounded.EditNote, "Notunun fotoğrafını çek", "El yazındaki ödevleri bulur, süresini ve zorluğunu değerlendirir.")
    Feature(Icons.Rounded.School, "Düzenine göre planlar", "Okuldan geliş ve yatma saatine göre ne zaman başlaman gerektiğini önerir.")
    Feature(Icons.Rounded.EventAvailable, "Takvimine ekler", "Onayladığın plan Google Takvim'ine hatırlatmalarıyla düşer.")
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        IconBadge(icon, MaterialTheme.colorScheme.onSurface, AppTheme.extra.card, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted)
        }
    }
}

@Composable
private fun TermsStep(vm: AppViewModel, onTerms: () -> Unit) {
    val x = AppTheme.extra
    Text("Başlamadan önce", style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(6.dp))
    MutedText("Bu uygulama hakkında bilmen gereken üç şey:")
    Spacer(Modifier.height(18.dp))
    AppCard { PledgeList() }
    Spacer(Modifier.height(14.dp))
    Text(
        "Kullanım koşullarının tamamını oku",
        style = MaterialTheme.typography.labelLarge, color = x.accent,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onTerms).padding(vertical = 8.dp, horizontal = 4.dp),
    )
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(x.card)
            .clickable { vm.acceptTerms(!vm.termsAccepted) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = vm.termsAccepted, onCheckedChange = { vm.acceptTerms(it) },
            colors = CheckboxDefaults.colors(checkedColor = x.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text("Kullanım koşullarını okudum ve kabul ediyorum.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RecommendStep(vm: AppViewModel) {
    val x = AppTheme.extra
    val p = vm.study
    val rec = Advisor.recommendWeekday(p)
    Question(Icons.Rounded.AutoAwesome, "Önerim hazır", "Cevaplarına göre en verimli çalışma saatlerin bunlar. Sonra istediğin zaman değiştirebilirsin.")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(x.hero).padding(22.dp)) {
        Column {
            Text("HAFTA İÇİ", style = MaterialTheme.typography.labelMedium, color = x.onHeroMuted)
            Text("${p.weekdayStart.format(TimeFmt)} – ${p.weekdayEnd.format(TimeFmt)}",
                style = MaterialTheme.typography.displaySmall, color = x.onHero)
            Spacer(Modifier.height(10.dp))
            Text(rec.reason, style = MaterialTheme.typography.bodyMedium, color = x.onHeroMuted)
            Spacer(Modifier.height(16.dp))
            Text("HAFTA SONU", style = MaterialTheme.typography.labelMedium, color = x.onHeroMuted)
            Text("${p.weekendStart.format(TimeFmt)} – ${p.weekendEnd.format(TimeFmt)}",
                style = MaterialTheme.typography.headlineSmall, color = x.onHero)
        }
    }
}

@Composable
private fun AiStep(vm: AppViewModel, clipTick: Int, onGuidedKey: () -> Unit) {
    val x = AppTheme.extra
    val ctx = LocalContext.current
    var key by rememberSaveable { mutableStateOf("") }
    var fromClipboard by remember { mutableStateOf(false) }

    // Tarayıcıdan dönünce panoda anahtar varsa otomatik yapıştır ve bağlan.
    LaunchedEffect(clipTick) {
        if (vm.geminiKey.isNotBlank() || vm.geminiChecking) return@LaunchedEffect
        val found = readKeyFromClipboard(ctx) ?: return@LaunchedEffect
        if (found != key || vm.geminiCheck?.startsWith("Hata") != true) {
            key = found
            fromClipboard = true
            vm.saveGeminiKey(found)
        }
    }

    Question(Icons.Rounded.CloudQueue, "Yapay zekâyı bağlayalım",
        "El yazını okuyup ödevlerini değerlendirmesi için ücretsiz bir Google Gemini anahtarı alacağız.")

    if (vm.geminiKey.isNotBlank()) {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = x.success, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Gemini bağlandı", style = MaterialTheme.typography.titleMedium)
                    Text(vm.geminiCheck ?: "Anahtar kayıtlı", style = MaterialTheme.typography.bodySmall, color = x.muted)
                }
            }
        }
        return
    }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.PictureInPicture, Color.White, x.accent, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Rehberle anahtar al", style = MaterialTheme.typography.titleMedium)
                Text("Tarayıcı açılır, bu uygulama köşede küçük bir pencerede neye basacağını adım adım gösterir.",
                    style = MaterialTheme.typography.bodySmall, color = x.muted)
            }
        }
        Spacer(Modifier.height(14.dp))
        GuideLine(1, "Google hesabınla giriş yap")
        GuideLine(2, "\"Create API key\" düğmesine bas")
        GuideLine(3, "Çıkan anahtarı kopyala")
        GuideLine(4, "Uygulamaya dön; anahtar kendiliğinden yapışır")
        Spacer(Modifier.height(14.dp))
        BigButton("Rehberi başlat", onClick = onGuidedKey, icon = Icons.Rounded.PictureInPicture, style = BtnStyle.Accent)
    }

    Spacer(Modifier.height(14.dp))
    AppCard {
        Text("Anahtarın zaten var mı?", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(10.dp))
        val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.cardHigh).padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = key, onValueChange = { key = it; fromClipboard = false }, singleLine = true, textStyle = style,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                cursorBrush = SolidColor(x.accent), modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                decorationBox = { inner -> Box { if (key.isEmpty()) Text("AIza…", style = style.copy(color = x.muted)); inner() } },
            )
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable {
                    readKeyFromClipboard(ctx)?.let { key = it; fromClipboard = true }
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.ContentPaste, "Yapıştır", tint = x.muted, modifier = Modifier.size(20.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        BigButton("Bağlan", onClick = { vm.saveGeminiKey(key) }, enabled = key.isNotBlank(), loading = vm.geminiChecking)
        if (fromClipboard && vm.geminiChecking) {
            Spacer(Modifier.height(8.dp))
            Text("Panodaki anahtarı buldum, bağlanıyorum…", style = MaterialTheme.typography.bodySmall, color = x.success)
        }
        vm.geminiCheck?.takeIf { it.startsWith("Hata") }?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
    Spacer(Modifier.height(12.dp))
    MutedText("Google'ın koşullarına göre Gemini API için 18 yaşını doldurmuş olmak gerekir. İstersen bu adımı geçip telefonda çalışan okuyucuyu kullanabilirsin.")
}

@Composable
private fun GuideLine(n: Int, text: String) {
    val x = AppTheme.extra
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(x.cardHigh), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CalendarStep(vm: AppViewModel, granted: Boolean, onAsk: () -> Unit) {
    Question(Icons.Rounded.CalendarMonth, "Takvimine bağlanalım",
        "Planını Google Takvim'ine ekleyebilmem için izin ver ve Google hesabının takvimini seç.")
    AppCard(padding = 12.dp) {
        if (!granted) {
            MutedText("Takvimini sadece plan eklemek ve dolu saatlerini görmek için kullanırım. Hiçbir etkinliği silmem.", Modifier.padding(8.dp))
            Spacer(Modifier.height(4.dp))
            BigButton("Takvim izni ver", onClick = onAsk, icon = Icons.Rounded.CalendarMonth)
        } else if (vm.calendars.isEmpty()) {
            MutedText("Telefonda takvim bulunamadı. Ayarlar → Hesaplar'dan Google hesabının takvim eşitlemesini aç.", Modifier.padding(8.dp))
        } else CalendarList(vm)
    }
}

@Composable
private fun DoneStep(vm: AppViewModel, granted: Boolean) {
    val x = AppTheme.extra
    val p = vm.study
    Question(Icons.Rounded.CheckCircle, "Hazırsın!", "Artık bir not sayfasının fotoğrafını çekmen yeterli.")
    AppCard {
        DoneRow("Çalışma saatlerin", "Hafta içi ${p.weekdayStart.format(TimeFmt)}–${p.weekdayEnd.format(TimeFmt)}", true)
        DoneRow("Okuyucu", if (vm.geminiKey.isNotBlank()) "Google Gemini" else "Hızlı okuyucu (Ayarlar'dan değiştirebilirsin)", vm.geminiKey.isNotBlank())
        DoneRow("Takvim", vm.selectedCalendar?.displayName ?: "Bağlanmadı (ilk planda sorarım)", granted && vm.calendarId >= 0)
    }
    Spacer(Modifier.height(12.dp))
    Text("Tüm verilerin bu telefonda kalır.", style = MaterialTheme.typography.bodySmall, color = x.muted)
}

@Composable
private fun DoneRow(title: String, value: String, ok: Boolean) {
    val x = AppTheme.extra
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(if (ok) x.success else x.warning))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelMedium, color = x.muted)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
