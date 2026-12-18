package com.hoptimizer.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.CenteredBox
import com.hoptimizer.app.ui.DayFmt
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.Tag
import com.hoptimizer.app.ui.TimeFmt
import com.hoptimizer.app.ui.minutesText
import com.hoptimizer.app.ui.theme.AppTheme
import com.hoptimizer.app.ui.theme.subjectColor
import java.time.ZoneId

@Composable
fun PlanScreen(vm: AppViewModel, onSaved: () -> Unit, onBack: () -> Unit) {
    val plan = vm.plan
    val x = AppTheme.extra
    Screen(
        title = "Planın hazır",
        onBack = onBack,
        bottom = if (plan != null && !vm.planning && plan.sessions.isNotEmpty()) {
            {
                Column {
                    vm.selectedCalendar?.let {
                        Text(
                            "${plan.sessions.size} oturum → ${it.displayName}",
                            style = MaterialTheme.typography.bodySmall, color = x.muted,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Center,
                        )
                    }
                    BigButton(
                        if (vm.saving) "Ekleniyor…" else "Onayla ve takvime ekle",
                        onClick = { vm.saveToCalendar(onSaved) }, loading = vm.saving,
                        icon = Icons.Rounded.Check, style = BtnStyle.Accent,
                    )
                }
            }
        } else null,
    ) { pad ->
        if (plan == null || vm.planning) {
            Box(Modifier.fillMaxSize().padding(pad)) { CenteredBox { CircularProgressIndicator(color = x.accent) } }
            return@Screen
        }
        val items = vm.homework.filter { it.task.isNotBlank() }
        val stats = Advisor.stats(items, plan)
        val insights = Advisor.evaluate(items, plan, vm.study)
        val byDay = plan.sessions.groupBy { it.start.toLocalDate() }

        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("${stats.count}", "ödev", Modifier.weight(1f))
                    StatTile(minutesText(stats.totalMinutes), "toplam", Modifier.weight(1f))
                    StatTile("${stats.days}", "gün", Modifier.weight(1f))
                }
            }
            vm.aiSummary?.let { summary ->
                item {
                    AppCard(color = x.accentSoft) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = x.onAccentSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Yapay zekâ değerlendirmesi", style = MaterialTheme.typography.titleSmall, color = x.onAccentSoft)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (insights.isNotEmpty()) item {
                AppCard(padding = 16.dp) {
                    insights.forEachIndexed { i, ins ->
                        val (icon, color) = when (ins.kind) {
                            Advisor.Kind.GOOD -> Icons.Rounded.CheckCircle to x.success
                            Advisor.Kind.WARN -> Icons.Rounded.WarningAmber to x.warning
                            Advisor.Kind.INFO -> Icons.Rounded.Info to Color(0xFF4C7DFF)
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            IconBadge(icon, color, color.copy(alpha = 0.14f), 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ins.title, style = MaterialTheme.typography.titleSmall)
                                Text(ins.text, style = MaterialTheme.typography.bodySmall, color = x.muted)
                            }
                        }
                        if (i < insights.size - 1) Spacer(Modifier.height(14.dp))
                    }
                }
            }
            if (plan.sessions.isEmpty()) item {
                AppCard { MutedText("Seçtiğin saatlerde hiç boş yer bulamadım. Geri dönüp çalışma saatlerini genişletebilirsin.") }
            }
            byDay.forEach { (day, sessions) ->
                item(key = day.toString()) {
                    Row(Modifier.padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
                        Text(Advisor.dayName(day), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(8.dp))
                        Text(day.format(DayFmt), style = MaterialTheme.typography.bodySmall, color = x.muted,
                            modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
                items(sessions, key = { it.homeworkId + it.part + it.start }) { s ->
                    val h = vm.homeworkById(s.homeworkId)
                    val color = subjectColor(h?.subject ?: "")
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(20.dp)).background(x.card),
                    ) {
                        Column(Modifier.width(72.dp).padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.start.format(TimeFmt), style = MaterialTheme.typography.titleMedium)
                            Text(s.end.format(TimeFmt), style = MaterialTheme.typography.bodySmall, color = x.muted)
                        }
                        Box(Modifier.padding(vertical = 12.dp).width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
                        Column(Modifier.weight(1f).padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(h?.subject ?: "", style = MaterialTheme.typography.labelLarge, color = color)
                                if (s.partCount > 1) {
                                    Spacer(Modifier.width(8.dp))
                                    Tag("${s.part}/${s.partCount}", x.cardHigh, x.muted)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(h?.task ?: s.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    AppCard(modifier = modifier, padding = 16.dp) {
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted)
    }
}

@Composable
fun DoneScreen(vm: AppViewModel, onNew: () -> Unit) {
    val ctx = LocalContext.current
    val x = AppTheme.extra
    val first = vm.plan?.sessions?.firstOrNull()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.4f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "pop")
    val ok = vm.addedNow > 0

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(120.dp).scale(scale).clip(CircleShape).background(if (ok) x.accent else x.cardHigh), contentAlignment = Alignment.Center) {
            Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.WarningAmber, null, Modifier.size(64.dp),
                tint = if (ok) Color.White else x.warning)
        }
        Spacer(Modifier.height(28.dp))
        Text(if (ok) "Planın takvimde!" else "Ekleme yapılamadı",
            style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            if (ok) "${vm.addedNow} çalışma oturumu \"${vm.selectedCalendar?.displayName ?: "takvim"}\" takvimine eklendi. " +
                "Birkaç saniye içinde Google Takvim'de de görünür."
            else "Takvime yazılamadı. Ayarlardan başka bir takvim seçip tekrar dene.",
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = x.muted,
        )
        Spacer(Modifier.weight(1f))
        if (first != null && ok) {
            BigButton("Takvimde gör", icon = Icons.Rounded.CalendarMonth, onClick = {
                val millis = first.start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/$millis"))) }
            })
            Spacer(Modifier.height(10.dp))
        }
        BigButton("Ana sayfaya dön", onClick = onNew, style = BtnStyle.Soft)
    }
}
