package com.hoptimizer.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.ai.GeminiReader
import com.hoptimizer.app.ai.ModelManager
import com.hoptimizer.app.data.ReaderEngine
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.SectionLabel
import com.hoptimizer.app.ui.hasCalendarPermission
import com.hoptimizer.app.ui.theme.AppTheme

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onTerms: () -> Unit = {}, onRestartSetup: () -> Unit = {}) {
    val ctx = LocalContext.current
    val x = AppTheme.extra
    var granted by remember { mutableStateOf(hasCalendarPermission(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasCalendarPermission(ctx)
        if (granted) vm.loadCalendars()
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }
    LaunchedEffect(Unit) { if (granted) vm.loadCalendars() }
    fun open(url: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }

    Screen(title = "Ayarlar", onBack = onBack) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            SectionLabel("El yazısını kim okusun?")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EngineOption(
                    vm, ReaderEngine.GEMINI, "Google Gemini", "En doğru ve hızlı · değerlendirme yapar · internet gerekir",
                    status = if (vm.geminiKey.isNotBlank()) "Bağlı" else "Anahtar gerekli", recommended = true,
                )
                EngineOption(
                    vm, ReaderEngine.GEMMA, "Gemma 3n", "Tamamen telefonda · gizli · 30–60 sn",
                    status = if (vm.modelReady) "Kurulu · ${vm.models.sizeGb()}" else "Kurulu değil",
                )
                EngineOption(vm, ReaderEngine.MLKIT, "Hızlı okuyucu", "Birkaç saniye · el yazısında zayıf", status = "Hazır")
            }

            AnimatedVisibility(vm.engine == ReaderEngine.GEMINI) {
                Column { Spacer(Modifier.height(14.dp)); GeminiCard(vm, ::open) }
            }
            AnimatedVisibility(vm.engine == ReaderEngine.GEMMA) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    if (vm.modelReady) AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = x.success)
                            Spacer(Modifier.width(10.dp))
                            Text("Model hazır, internetsiz çalışır.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text("Sil", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = vm::deleteModel).padding(8.dp))
                        }
                    } else GemmaSetupCard(vm, ::open) { filePicker.launch(arrayOf("*/*")) }
                }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("Takvim")
            AppCard(padding = 12.dp) {
                MutedText("Google hesabının takvimini seç; eklenen oturumlar Google Takvim'e kendiliğinden eşitlenir.", Modifier.padding(8.dp))
                when {
                    !granted -> BigButton("Takvim izni ver", style = BtnStyle.Soft, onClick = {
                        permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    })
                    vm.calendars.isEmpty() -> MutedText("Telefonda takvim bulunamadı.", Modifier.padding(8.dp))
                    else -> CalendarList(vm)
                }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("Koçun seni nasıl tanıyor?")
            MemoryCard(vm)

            Spacer(Modifier.height(10.dp))
            SectionLabel("Hakkında")
            AppCard {
                PledgeList()
                Spacer(Modifier.height(16.dp))
                BigButton("Kullanım koşulları", onClick = onTerms, style = BtnStyle.Soft)
                Spacer(Modifier.height(8.dp))
                BigButton("Kurulum sihirbazını yeniden başlat", onClick = onRestartSetup, style = BtnStyle.Soft)
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(bottom = 28.dp)) {
                Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp), tint = x.muted)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Gemma ve hızlı okuyucuda fotoğraflar telefondan çıkmaz. Gemini seçiliyse fotoğraf yalnızca okunmak için Google'a gönderilir.",
                    style = MaterialTheme.typography.bodySmall, color = x.muted,
                )
            }
        }
    }
}

@Composable
private fun EngineOption(vm: AppViewModel, e: ReaderEngine, title: String, text: String, status: String, recommended: Boolean = false) {
    val x = AppTheme.extra
    val selected = vm.engine == e
    val border by animateColorAsState(if (selected) x.accent else x.card, label = "border")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(x.card)
            .border(2.dp, border, RoundedCornerShape(22.dp))
            .clickable { vm.chooseEngine(e) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(engineIcon(e), if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
            if (selected) x.accent else x.cardHigh, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (recommended) {
                    Spacer(Modifier.width(8.dp))
                    Text("Önerilen", style = MaterialTheme.typography.labelSmall, color = x.onAccentSoft,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(x.accentSoft).padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = x.muted)
            Text(status, style = MaterialTheme.typography.labelMedium, color = if (selected) x.accent else x.muted)
        }
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (selected) x.accent else x.cardHigh),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White)) }
    }
}

@Composable
private fun GeminiCard(vm: AppViewModel, open: (String) -> Unit) {
    val x = AppTheme.extra
    var key by rememberSaveable { mutableStateOf("") }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Key, MaterialTheme.colorScheme.onSurface, x.cardHigh, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Gemini API anahtarı", style = MaterialTheme.typography.titleSmall)
                Text(if (vm.geminiKey.isNotBlank()) "Kayıtlı · ••••${vm.geminiKey.takeLast(4)}" else "Ücretsiz alınır, 1 dakika sürer",
                    style = MaterialTheme.typography.bodySmall, color = x.muted)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (vm.geminiKey.isBlank()) {
            SetupStep(1, "Google AI Studio'yu aç", "Google hesabınla giriş yap, \"Create API key\"e bas ve anahtarı kopyala.") {
                LinkText("aistudio.google.com/apikey") { open(GeminiReader.KEY_PAGE) }
            }
            SetupStep(2, "Anahtarı buraya yapıştır", null) {
                InputBox(key, { key = it }, "AIza…")
                Spacer(Modifier.height(10.dp))
                BigButton("Bağlan", onClick = { vm.saveGeminiKey(key) }, enabled = key.isNotBlank(), loading = vm.geminiChecking)
            }
        } else {
            BigButton("Anahtarı kaldır", onClick = vm::removeGeminiKey, style = BtnStyle.Soft)
        }
        vm.geminiCheck?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = if (it.startsWith("Hata")) MaterialTheme.colorScheme.error else x.success)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Shield, null, Modifier.size(14.dp), tint = x.muted)
            Spacer(Modifier.width(6.dp))
            Text("Anahtarın sadece bu telefonda saklanır.", style = MaterialTheme.typography.bodySmall, color = x.muted)
        }
    }
}

@Composable
private fun GemmaSetupCard(vm: AppViewModel, open: (String) -> Unit, onPickFile: () -> Unit) {
    val x = AppTheme.extra
    var token by rememberSaveable { mutableStateOf("") }
    AppCard {
        Text("Gemma 3n'i kur", style = MaterialTheme.typography.titleMedium)
        MutedText("Yaklaşık 3 GB, bir kez iner. Wi-Fi önerilir.")
        Spacer(Modifier.height(14.dp))
        val dl = vm.downloadProgress
        val imp = vm.importProgress
        when {
            dl != null -> {
                Text("İndiriliyor… %${(dl * 100).toInt()}", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { dl }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = x.accent, trackColor = x.cardHigh)
                Spacer(Modifier.height(8.dp))
                MutedText("Uygulamadan çıksan da indirme devam eder.")
                Spacer(Modifier.height(10.dp))
                BigButton("İptal et", onClick = vm::cancelDownload, style = BtnStyle.Soft)
            }
            imp != null -> {
                Text("Dosya kopyalanıyor… %${(imp * 100).toInt()}", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { imp }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = x.accent, trackColor = x.cardHigh)
            }
            else -> {
                SetupStep(1, "Gemma lisansını kabul et", "Hugging Face'te giriş yap, model sayfasında lisansı onayla.") {
                    LinkText("Model sayfasını aç") { open(ModelManager.MODEL_PAGE) }
                }
                SetupStep(2, "Okuma token'ı oluştur", "\"Read\" yetkili bir token oluşturup kopyala.") {
                    LinkText("Token sayfasını aç") { open(ModelManager.TOKEN_PAGE) }
                }
                SetupStep(3, "Token'ı yapıştır ve indir", null) {
                    InputBox(token, { token = it }, "hf_…")
                    Spacer(Modifier.height(10.dp))
                    BigButton("Modeli indir", onClick = { vm.downloadModel(token) }, icon = Icons.Rounded.Download, enabled = token.isNotBlank())
                }
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onPickFile).padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp), tint = x.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Dosyayı zaten indirdim, telefondan seç", style = MaterialTheme.typography.labelLarge, color = x.accent)
                }
            }
        }
        vm.modelMessage?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SetupStep(n: Int, title: String, text: String?, content: @Composable () -> Unit) {
    val x = AppTheme.extra
    Row(Modifier.padding(bottom = 14.dp)) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(x.cardHigh), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = x.muted)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
    val x = AppTheme.extra
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = x.accent)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(15.dp), tint = x.accent)
    }
}

@Composable
private fun InputBox(value: String, onChange: (String) -> Unit, placeholder: String) {
    val x = AppTheme.extra
    val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.cardHigh).padding(horizontal = 14.dp, vertical = 14.dp)) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true, textStyle = style,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            cursorBrush = SolidColor(x.accent), modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box { if (value.isEmpty()) Text(placeholder, style = style.copy(color = x.muted)); inner() }
            },
        )
    }
}

@Composable
private fun MemoryCard(vm: AppViewModel) {
    val x = AppTheme.extra
    var confirm by remember { mutableStateOf(false) }
    val stats = remember(vm.memoryFacts) { vm.memory.subjectStats() }
    AppCard {
        Text(
            "Uygulamayı kullandıkça koçun seni tanır: sohbetlerden öğrendikleri ve onayladığın ödevlerin süreleri burada tutulur. " +
                "Hepsi bu telefonda saklanır; Gemini'ye istek gönderilirken seni tanıması için eklenir.",
            style = MaterialTheme.typography.bodySmall, color = x.muted,
        )
        Spacer(Modifier.height(14.dp))
        if (vm.memoryFacts.isEmpty()) {
            Text("Henüz bir şey öğrenmedi. Koçla konuştukça burası dolacak.", style = MaterialTheme.typography.bodyMedium)
        } else {
            vm.memoryFacts.asReversed().forEach { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(x.accent))
                    Spacer(Modifier.width(10.dp))
                    Text(f.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).clickable { vm.forgetFact(f) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, "Unut", Modifier.size(16.dp), tint = x.muted) }
                }
            }
        }
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Ödev geçmişi", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            stats.take(6).forEach { s ->
                Text("${s.subject}: ${s.count} ödev · ortalama ${s.avgMinutes} dk",
                    style = MaterialTheme.typography.bodySmall, color = x.muted)
            }
        }
        if (vm.memoryFacts.isNotEmpty() || stats.isNotEmpty() || vm.chat.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            BigButton("Her şeyi unut", onClick = { confirm = true }, style = BtnStyle.Soft)
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Koç her şeyi unutsun mu?") },
        text = { Text("Öğrendikleri, ödev geçmişin ve sohbetler kalıcı olarak silinir. Geri alınamaz.") },
        confirmButton = { TextButton(onClick = { vm.forgetEverything(); confirm = false }) { Text("Unut", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Vazgeç") } },
    )
}