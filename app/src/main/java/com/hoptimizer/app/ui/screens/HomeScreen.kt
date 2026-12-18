package com.hoptimizer.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.data.ReaderEngine
import com.hoptimizer.app.data.UpcomingSession
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.DayFmt
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.RoundIconButton
import com.hoptimizer.app.ui.SectionLabel
import com.hoptimizer.app.ui.TimeFmt
import com.hoptimizer.app.ui.theme.AppTheme
import com.hoptimizer.app.ui.theme.subjectColor
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun HomeScreen(vm: AppViewModel, onCamera: () -> Unit, onGallery: () -> Unit, onSettings: () -> Unit, onChat: () -> Unit = {}) {
    val x = AppTheme.extra
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        else -> "İyi akşamlar"
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(LocalDate.now().format(DayFmt), style = MaterialTheme.typography.labelLarge, color = x.muted, modifier = Modifier.weight(1f))
            RoundIconButton(Icons.Rounded.Settings, "Ayarlar", onSettings)
        }
        Spacer(Modifier.height(6.dp))
        Text(greeting, style = MaterialTheme.typography.titleMedium, color = x.muted)
        Text("Ödevlerini\nplanlayalım.", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(22.dp))

        HeroCard(onCamera, onGallery)

        Spacer(Modifier.height(14.dp))
        AppCard(onClick = onChat, padding = 18.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Forum, Color.White, x.accent, 46.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Koçuna sor", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (vm.memoryFacts.isEmpty()) "Nereden başlamalı, nasıl çalışmalı? Konuştukça seni tanır."
                        else "Seni tanıyor: ${vm.memoryFacts.size} şey öğrendi",
                        style = MaterialTheme.typography.bodySmall, color = x.muted,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = x.muted)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val eng = vm.effectiveEngine()
            MiniStatus(
                modifier = Modifier.weight(1f),
                icon = when (eng) {
                    ReaderEngine.GEMINI -> Icons.Rounded.CloudQueue
                    ReaderEngine.GEMMA -> Icons.Rounded.Memory
                    ReaderEngine.MLKIT -> Icons.Rounded.TextFields
                },
                title = when (eng) {
                    ReaderEngine.GEMINI -> "Gemini"
                    ReaderEngine.GEMMA -> "Gemma 3n"
                    ReaderEngine.MLKIT -> "Hızlı okuyucu"
                },
                subtitle = when {
                    vm.downloadProgress != null -> "Model iniyor %${((vm.downloadProgress ?: 0f) * 100).toInt()}"
                    eng == ReaderEngine.MLKIT -> "Yapay zekâyı aç"
                    else -> "Okuyucu hazır"
                },
                ok = eng != ReaderEngine.MLKIT,
                onClick = onSettings,
            )
            val cal = vm.selectedCalendar
            MiniStatus(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.CalendarMonth,
                title = cal?.displayName?.substringBefore('@') ?: "Takvim",
                subtitle = if (cal != null) "Bağlı" else "Henüz seçilmedi",
                ok = cal != null,
                onClick = onSettings,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Yaklaşan oturumlar")
        if (vm.upcoming.isEmpty()) {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.EventNote, x.muted, x.cardHigh, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Henüz plan yok", style = MaterialTheme.typography.titleSmall)
                        MutedText("İlk sayfanı tarayınca planın burada görünecek.")
                    }
                }
            }
        } else {
            AppCard(padding = 8.dp) {
                vm.upcoming.take(5).forEachIndexed { i, s ->
                    UpcomingRow(s)
                    if (i < minOf(vm.upcoming.size, 5) - 1)
                        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(x.cardHigh))
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun HeroCard(onCamera: () -> Unit, onGallery: () -> Unit) {
    val x = AppTheme.extra
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(x.hero)) {
        // Sağ üstte soyut "not kâğıdı" çizgileri
        Canvas(Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 22.dp).size(96.dp, 72.dp)) {
            val r = CornerRadius(6.dp.toPx())
            val h = 9.dp.toPx()
            drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(size.width * 0.15f, 0f), Size(size.width * 0.85f, h), r)
            drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(size.width * 0.35f, h * 2.2f), Size(size.width * 0.65f, h), r)
            drawRoundRect(x.accent, Offset(size.width * 0.55f, h * 4.4f), Size(size.width * 0.45f, h), r)
            drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(size.width * 0.25f, h * 6.6f), Size(size.width * 0.75f, h), r)
        }
        Column(Modifier.padding(24.dp)) {
            IconBadge(Icons.Rounded.AutoAwesome, Color.White, x.accent, 44.dp)
            Spacer(Modifier.height(48.dp))
            Text("Not sayfanı tara", style = MaterialTheme.typography.headlineSmall, color = x.onHero)
            Spacer(Modifier.height(6.dp))
            Text(
                "El yazından ödevleri bulur, değerlendirir ve sana özel bir çalışma planı kurar.",
                style = MaterialTheme.typography.bodyMedium, color = x.onHeroMuted,
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroButton("Fotoğraf çek", Icons.Rounded.CameraAlt, x.accent, Color.White, Modifier.weight(1.15f), onCamera)
                HeroButton("Galeri", Icons.Rounded.PhotoLibrary, Color.White.copy(alpha = 0.12f), Color.White, Modifier.weight(1f), onGallery)
            }
        }
    }
}

@Composable
private fun HeroButton(text: String, icon: ImageVector, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(54.dp).clip(RoundedCornerShape(18.dp)).background(bg).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
private fun MiniStatus(modifier: Modifier, icon: ImageVector, title: String, subtitle: String, ok: Boolean, onClick: () -> Unit) {
    val x = AppTheme.extra
    AppCard(modifier = modifier, onClick = onClick, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, MaterialTheme.colorScheme.onSurface, x.cardHigh, 36.dp)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (ok) x.success else x.warning))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = x.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UpcomingRow(s: UpcomingSession) {
    val x = AppTheme.extra
    val subject = s.title.substringBefore(':').trim()
    val color = subjectColor(subject)
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(64.dp)) {
            Text(Advisor.dayName(s.start.toLocalDate()), style = MaterialTheme.typography.labelMedium, color = x.muted, maxLines = 1)
            Text(s.start.format(TimeFmt), style = MaterialTheme.typography.titleMedium)
        }
        Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(subject, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            Text(s.title.substringAfter(':', s.title).trim(), style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
