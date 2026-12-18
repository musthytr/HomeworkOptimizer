package com.hoptimizer.app.ui.screens

import android.Manifest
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoptimizer.app.plan.Advisor
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.ChoicePill
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.SectionLabel
import com.hoptimizer.app.ui.StepDots
import com.hoptimizer.app.ui.TR
import com.hoptimizer.app.ui.TimeFmt
import com.hoptimizer.app.ui.TimePickDialog
import com.hoptimizer.app.ui.ToggleRow
import com.hoptimizer.app.ui.hasCalendarPermission
import com.hoptimizer.app.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle

private const val STEP_SCHOOL = 0
private const val STEP_REST = 1
private const val STEP_BED = 2
private const val STEP_STYLE = 3
private const val STEP_SUMMARY = 4

@Composable
fun QuestionsScreen(vm: AppViewModel, onNext: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasCalendarPermission(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasCalendarPermission(ctx)
        if (granted) vm.loadCalendars()
    }
    LaunchedEffect(Unit) {
        if (granted) vm.loadCalendars()
        else permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
    }

    // Daha önce cevapladıysa doğrudan özete geç.
    val firstStep = if (vm.routineAnswered) STEP_SUMMARY else STEP_SCHOOL
    var step by rememberSaveable { mutableIntStateOf(firstStep) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) {
        forward = to > step
        if (to == STEP_SUMMARY && step != STEP_SUMMARY) vm.applyRecommendation()
        step = to
    }
    val back: () -> Unit = { if (step > STEP_SCHOOL && step != firstStep) go(step - 1) else onBack() }
    BackHandler(onBack = back)

    val p = vm.study
    val timesOk = p.weekdayEnd.isAfter(p.weekdayStart) && p.weekendEnd.isAfter(p.weekendStart)
    val canPlan = granted && vm.calendarId >= 0 && p.studyDays.isNotEmpty() && timesOk

    Screen(
        title = null,
        onBack = back,
        bottom = {
            if (step < STEP_SUMMARY) BigButton("Devam", onClick = { go(step + 1) }, icon = Icons.Rounded.ArrowForward)
            else BigButton(
                when {
                    !granted -> "Önce takvim izni ver"
                    vm.calendarId < 0 -> "Bir takvim seç"
                    p.studyDays.isEmpty() -> "En az bir gün seç"
                    !timesOk -> "Saatleri düzelt"
                    else -> "Planımı hazırla"
                },
                onClick = { vm.markRoutineAnswered(); vm.buildPlan(granted); onNext() },
                enabled = canPlan, icon = Icons.Rounded.AutoAwesome, style = BtnStyle.Accent,
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (firstStep == STEP_SCHOOL) StepDots(5, step, Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally { it / 4 * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * dir } + fadeOut())
                },
                label = "wizard",
            ) { s ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    when (s) {
                        STEP_SCHOOL -> TimeQuestion(
                            icon = Icons.Rounded.School,
                            question = "Okuldan eve saat kaçta geliyorsun?",
                            hint = "Hafta içi ortalama bir gün düşün.",
                            value = p.schoolEnd,
                            quick = listOf("13:00", "14:30", "15:30", "16:30", "17:30"),
                        ) { vm.updateStudy(p.copy(schoolEnd = it)) }
                        STEP_REST -> {
                            Question(Icons.Rounded.WbSunny, "Eve gelince ne kadar dinlenmek istersin?",
                                "Yemek, mola, biraz telefon… Dinlenmeden başlamak verimi düşürür.")
                            OptionGrid(listOf(15, 30, 45, 60, 90, 120), p.restMinutes, { Advisor.durationText(it) }) {
                                vm.updateStudy(p.copy(restMinutes = it))
                            }
                        }
                        STEP_BED -> TimeQuestion(
                            icon = Icons.Rounded.Bedtime,
                            question = "Akşam kaçta yatıyorsun?",
                            hint = "Uykudan önce bir saat boş bırakacağım.",
                            value = p.bedtime,
                            quick = listOf("21:30", "22:00", "22:30", "23:00", "23:30", "00:00"),
                        ) { vm.updateStudy(p.copy(bedtime = it)) }
                        STEP_STYLE -> StyleStep(vm)
                        else -> SummaryStep(vm, granted, onAskPermission = {
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                        }, onEditRoutine = { forward = false; step = STEP_SCHOOL })
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun Question(icon: ImageVector, question: String, hint: String) {
    IconBadge(icon, Color.White, AppTheme.extra.accent, 52.dp)
    Spacer(Modifier.height(20.dp))
    Text(question, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    MutedText(hint)
    Spacer(Modifier.height(28.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimeQuestion(icon: ImageVector, question: String, hint: String, value: LocalTime, quick: List<String>, onPick: (LocalTime) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    Question(icon, question, hint)
    AppCard(onClick = { dialog = true }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.format(TimeFmt), style = MaterialTheme.typography.displayMedium.copy(fontSize = 64.sp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(14.dp), tint = AppTheme.extra.muted)
                Spacer(Modifier.width(6.dp))
                Text("Değiştirmek için dokun", style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        quick.forEach { q ->
            val t = LocalTime.parse(if (q == "00:00") "00:00" else q)
            ChoicePill(q, value == t, { onPick(t) })
        }
    }
    if (dialog) TimePickDialog(value, question, { dialog = false }) { onPick(it); dialog = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OptionGrid(options: List<Int>, selected: Int, label: (Int) -> String, onSelect: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(), maxItemsInEachRow = 3,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEach { o ->
            ChoicePill(label(o), o == selected, { onSelect(o) }, Modifier.weight(1f).height(56.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StyleStep(vm: AppViewModel) {
    val p = vm.study
    Question(Icons.Rounded.Weekend, "Nasıl çalışmayı seversin?", "Uzun ödevleri bu sürelere bölüp aralarına mola koyacağım.")
    SectionLabel("Hangi günler çalışabilirsin?")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { d ->
            val on = d in p.studyDays
            Box(
                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else AppTheme.extra.cardHigh)
                    .clickable { vm.updateStudy(p.copy(studyDays = if (on) p.studyDays - d else p.studyDays + d)) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.getDisplayName(TextStyle.SHORT, TR).take(2),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else AppTheme.extra.muted,
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel("Tek oturum en fazla")
    OptionGrid(listOf(25, 45, 60), p.maxSessionMinutes, { "$it dk" }) { vm.updateStudy(p.copy(maxSessionMinutes = it)) }
    Spacer(Modifier.height(12.dp))
    SectionLabel("Oturumlar arası mola")
    OptionGrid(listOf(5, 10, 15), p.breakMinutes, { "$it dk" }) { vm.updateStudy(p.copy(breakMinutes = it)) }
}

@Composable
private fun SummaryStep(vm: AppViewModel, granted: Boolean, onAskPermission: () -> Unit, onEditRoutine: () -> Unit) {
    val p = vm.study
    val x = AppTheme.extra
    val rec = Advisor.recommendWeekday(p)
    var editing by remember { mutableStateOf<Int?>(null) }

    Text("Önerim", style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(6.dp))
    MutedText("Günlük düzenine göre en verimli saatleri seçtim. İstersen dokunup değiştirebilirsin.")
    Spacer(Modifier.height(18.dp))

    // Büyük öneri kartı
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(x.hero).padding(22.dp)) {
        Column {
            Text("HAFTA İÇİ", style = MaterialTheme.typography.labelMedium, color = x.onHeroMuted)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroTime(p.weekdayStart.format(TimeFmt)) { editing = 0 }
                Text("  –  ", style = MaterialTheme.typography.headlineMedium, color = x.onHeroMuted)
                HeroTime(p.weekdayEnd.format(TimeFmt)) { editing = 1 }
            }
            Spacer(Modifier.height(12.dp))
            Text(rec.reason, style = MaterialTheme.typography.bodyMedium, color = x.onHeroMuted)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
            Spacer(Modifier.height(14.dp))
            Text("HAFTA SONU", style = MaterialTheme.typography.labelMedium, color = x.onHeroMuted)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroTime(p.weekendStart.format(TimeFmt), small = true) { editing = 2 }
                Text("  –  ", style = MaterialTheme.typography.titleLarge, color = x.onHeroMuted)
                HeroTime(p.weekendEnd.format(TimeFmt), small = true) { editing = 3 }
            }
        }
    }
    if (!(p.weekdayEnd.isAfter(p.weekdayStart) && p.weekendEnd.isAfter(p.weekendStart))) {
        Spacer(Modifier.height(8.dp))
        Text("Bitiş saati başlangıçtan sonra olmalı.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onEditRoutine).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp), tint = x.accent)
        Spacer(Modifier.width(6.dp))
        Text(
            "Okul ${p.schoolEnd.format(TimeFmt)} · dinlenme ${p.restMinutes} dk · yatış ${p.bedtime.format(TimeFmt)} — düzenle",
            style = MaterialTheme.typography.labelLarge, color = x.accent,
        )
    }

    Spacer(Modifier.height(16.dp))
    AppCard {
        ToggleRow(Icons.Rounded.EventBusy, "Diğer etkinliklere denk getirme", "Kurs, maç gibi etkinlik saatleri boş kalır.", p.avoidBusy) {
            vm.updateStudy(p.copy(avoidBusy = it))
        }
        Spacer(Modifier.height(8.dp))
        ToggleRow(Icons.Rounded.CalendarMonth, "Bir gün yedek bırak", "Ödevler mümkünse teslimden iki gün önce biter.", p.finishDayBefore) {
            vm.updateStudy(p.copy(finishDayBefore = it))
        }
    }

    Spacer(Modifier.height(16.dp))
    SectionLabel("Ne kadar önce hatırlatayım?")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 5, 10, 30).forEach { m ->
            ChoicePill(if (m == 0) "Hayır" else "$m dk", p.reminderMinutes == m, { vm.updateStudy(p.copy(reminderMinutes = m)) }, Modifier.weight(1f))
        }
    }

    Spacer(Modifier.height(16.dp))
    SectionLabel("Hangi takvime ekleyeyim?")
    AppCard(padding = 12.dp) {
        when {
            !granted -> {
                MutedText("Takvime yazabilmem için izin gerekiyor.", Modifier.padding(8.dp))
                BigButton("Takvim izni ver", onClick = onAskPermission, style = BtnStyle.Soft)
            }
            vm.calendars.isEmpty() -> MutedText(
                "Telefonda takvim bulunamadı. Ayarlar → Hesaplar'dan Google hesabının takvim eşitlemesini aç.",
                Modifier.padding(8.dp),
            )
            else -> CalendarList(vm)
        }
    }

    when (editing) {
        0 -> TimePickDialog(p.weekdayStart, "Hafta içi başlangıç", { editing = null }) { vm.updateStudy(p.copy(weekdayStart = it)); editing = null }
        1 -> TimePickDialog(p.weekdayEnd, "Hafta içi bitiş", { editing = null }) { vm.updateStudy(p.copy(weekdayEnd = it)); editing = null }
        2 -> TimePickDialog(p.weekendStart, "Hafta sonu başlangıç", { editing = null }) { vm.updateStudy(p.copy(weekendStart = it)); editing = null }
        3 -> TimePickDialog(p.weekendEnd, "Hafta sonu bitiş", { editing = null }) { vm.updateStudy(p.copy(weekendEnd = it)); editing = null }
    }
}

@Composable
private fun HeroTime(text: String, small: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        style = if (small) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
        color = AppTheme.extra.onHero,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
fun CalendarList(vm: AppViewModel) {
    vm.calendars.forEach { c ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { vm.selectCalendar(c.id) }.padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = vm.calendarId == c.id, onClick = { vm.selectCalendar(c.id) },
                colors = RadioButtonDefaults.colors(selectedColor = AppTheme.extra.accent),
            )
            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(c.color or 0xFF000000.toInt())))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.displayName, style = MaterialTheme.typography.bodyLarge)
                Text(
                    (if (c.isGoogle) "Google · " else "") + c.accountName,
                    style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted,
                )
            }
        }
    }
}
