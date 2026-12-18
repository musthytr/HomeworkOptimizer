package com.hoptimizer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.data.Homework
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.DatePickDialog
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.RoundIconButton
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.minutesText
import com.hoptimizer.app.ui.relativeDue
import com.hoptimizer.app.ui.theme.AppTheme
import com.hoptimizer.app.ui.theme.subjectColor

@Composable
fun ReviewScreen(vm: AppViewModel, onNext: () -> Unit, onBack: () -> Unit) {
    var showPhoto by remember { mutableStateOf(false) }
    val valid = vm.homework.any { it.task.isNotBlank() }

    Screen(
        title = "Bulunan ödevler",
        onBack = onBack,
        actions = { if (vm.photo != null) RoundIconButton(Icons.Rounded.Image, "Fotoğrafı göster", { showPhoto = !showPhoto }) },
        bottom = {
            Box(Modifier.imePadding()) {
                BigButton(
                    if (valid) "Doğru, devam et" else "En az bir ödev ekle",
                    onClick = onNext, enabled = valid, icon = Icons.Rounded.ArrowForward,
                )
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AnimatedVisibility(showPhoto) {
                    vm.photo?.let {
                        Image(
                            it.asImageBitmap(), "Not sayfası",
                            Modifier.fillMaxWidth().height(280.dp).padding(bottom = 12.dp).clip(RoundedCornerShape(24.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                MutedText(
                    if (vm.homework.isEmpty()) "Sayfada ödev bulamadım."
                    else "${vm.homework.size} ödev buldum. Yanlış okunan bir yer varsa üzerine dokunup düzelt."
                )
            }
            if (vm.homework.isEmpty()) item {
                AppCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.SearchOff, null, Modifier.size(44.dp), tint = AppTheme.extra.muted)
                        Spacer(Modifier.height(10.dp))
                        Text("Fotoğraf net değilse yeniden çekebilir ya da ödevleri elle ekleyebilirsin.",
                            textAlign = TextAlign.Center, color = AppTheme.extra.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(vm.homework, key = { it.id }) { h ->
                HomeworkCard(h, onChange = vm::updateHomework, onDelete = { vm.removeHomework(h.id) })
            }
            item {
                BigButton("Ödev ekle", onClick = vm::addEmptyHomework, icon = Icons.Rounded.Add, style = BtnStyle.Soft)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HomeworkCard(h: Homework, onChange: (Homework) -> Unit, onDelete: () -> Unit) {
    val x = AppTheme.extra
    val cs = MaterialTheme.colorScheme
    var pickDate by remember { mutableStateOf(false) }
    val color = subjectColor(h.subject)

    AppCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
            Spacer(Modifier.width(10.dp))
            PlainField(
                value = h.subject, onChange = { onChange(h.copy(subject = it)) }, placeholder = "Ders",
                style = MaterialTheme.typography.titleMedium.copy(color = color), modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(x.cardHigh).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Sil", Modifier.size(18.dp), tint = x.muted) }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(x.cardHigh).padding(14.dp)) {
            PlainField(
                value = h.task, onChange = { onChange(h.copy(task = it)) }, placeholder = "Ne yapılacak?",
                style = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface), singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (h.note.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lightbulb, null, Modifier.size(16.dp).padding(top = 2.dp), tint = x.warning)
                Spacer(Modifier.width(6.dp))
                Text(h.note, style = MaterialTheme.typography.bodySmall, color = x.muted)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallChip(relativeDue(h.dueDate), Icons.Rounded.CalendarToday) { pickDate = true }
            Spacer(Modifier.weight(1f))
            StepBtn(Icons.Rounded.Remove) { onChange(h.copy(estimatedMinutes = (h.estimatedMinutes - 15).coerceAtLeast(15))) }
            Text(minutesText(h.estimatedMinutes), style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(72.dp), textAlign = TextAlign.Center)
            StepBtn(Icons.Rounded.Add) { onChange(h.copy(estimatedMinutes = (h.estimatedMinutes + 15).coerceAtMost(480))) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Kolay", 2 to "Orta", 3 to "Zor").forEach { (lvl, label) ->
                val sel = h.difficulty == lvl
                val c = when (lvl) { 1 -> x.success; 2 -> x.warning; else -> x.accent }
                Box(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (sel) c.copy(alpha = 0.18f) else x.cardHigh)
                        .clickable { onChange(h.copy(difficulty = lvl)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (sel) c else x.muted)
                }
            }
        }
    }
    if (pickDate) DatePickDialog(h.dueDate, onDismiss = { pickDate = false }) {
        onChange(h.copy(dueDate = it)); pickDate = false
    }
}

@Composable
private fun PlainField(
    value: String, onChange: (String) -> Unit, placeholder: String, style: TextStyle,
    modifier: Modifier = Modifier, singleLine: Boolean = true,
) {
    BasicTextField(
        value = value, onValueChange = onChange, textStyle = style, singleLine = singleLine, maxLines = if (singleLine) 1 else 4,
        cursorBrush = SolidColor(AppTheme.extra.accent), modifier = modifier,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = AppTheme.extra.muted))
                inner()
            }
        },
    )
}

@Composable
private fun SmallChip(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(AppTheme.extra.cardHigh).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun StepBtn(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(AppTheme.extra.cardHigh).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface) }
}
