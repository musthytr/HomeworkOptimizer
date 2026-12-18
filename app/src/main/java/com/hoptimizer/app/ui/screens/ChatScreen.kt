package com.hoptimizer.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.data.CoachMemory
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.RoundIconButton
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.theme.AppTheme

private val Suggestions = listOf(
    "Bugün nereden başlamalıyım?",
    "Matematiğe nasıl daha verimli çalışırım?",
    "Ertelemeyi nasıl bırakırım?",
    "Sınav haftası için plan önerir misin?",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(vm: AppViewModel, onBack: () -> Unit, onSettings: () -> Unit) {
    val x = AppTheme.extra
    var input by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val hasKey = vm.geminiKey.isNotBlank()

    // Yeni mesajda en alta kay
    LaunchedEffect(vm.chat.size, vm.chatBusy) {
        val count = vm.chat.size + (if (vm.chatBusy) 1 else 0) + 1
        if (count > 0) list.animateScrollToItem(count - 1)
    }

    fun send(text: String) { vm.sendChat(text); input = "" }

    Screen(
        title = "Ödev koçun",
        onBack = onBack,
        actions = {
            if (vm.chat.isNotEmpty()) RoundIconButton(Icons.Rounded.DeleteSweep, "Sohbeti temizle", { confirmClear = true })
        },
        bottom = if (hasKey) {
            {
                Row(
                    Modifier.fillMaxWidth().imePadding(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                    Box(
                        Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(24.dp)).background(x.card)
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                    ) {
                        BasicTextField(
                            value = input, onValueChange = { input = it }, textStyle = style, maxLines = 5,
                            cursorBrush = SolidColor(x.accent), modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send(input) }),
                            decorationBox = { inner -> Box { if (input.isEmpty()) Text("Koçuna bir şey sor…", style = style.copy(color = x.muted)); inner() } },
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val canSend = input.isNotBlank() && !vm.chatBusy
                    Box(
                        Modifier.size(54.dp).clip(CircleShape).background(if (canSend) x.accent else x.cardHigh)
                            .clickable(enabled = canSend) { send(input) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Rounded.Send, "Gönder", tint = if (canSend) Color.White else x.muted) }
                }
            }
        } else null,
    ) { pad ->
        if (!hasKey) {
            Column(Modifier.fillMaxSize().padding(pad).padding(20.dp)) {
                AppCard {
                    IconBadge(Icons.Rounded.Key, Color.White, x.accent, 48.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("Koç için Gemini gerekli", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    MutedText("Ödev koçu Google Gemini ile çalışır. Ayarlar'dan ücretsiz anahtarını bağla, sonra istediğini sor.")
                    Spacer(Modifier.height(16.dp))
                    BigButton("Ayarlar'a git", onClick = onSettings)
                }
            }
            return@Screen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Intro(vm.memoryFacts.size)
                if (vm.chat.isEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Suggestions.forEach { s ->
                            Text(
                                s, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(x.card)
                                    .clickable { send(s) }.padding(horizontal = 14.dp, vertical = 11.dp),
                            )
                        }
                    }
                }
            }
            itemsIndexed(vm.chat, key = { i, m -> "${m.at}-$i" }) { _, m -> Bubble(m) }
            if (vm.chatBusy) item { Typing(vm.chatStatus) }
            vm.chatError?.let { err ->
                item {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Sohbet silinsin mi?") },
        text = { Text("Mesajlar silinir. Koçun senin hakkında öğrendikleri kalır; onları Ayarlar'dan yönetebilirsin.") },
        confirmButton = { TextButton(onClick = { vm.clearChat(); confirmClear = false }) { Text("Sil") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Vazgeç") } },
    )
}

@Composable
private fun Intro(factCount: Int) {
    val x = AppTheme.extra
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(x.hero).padding(20.dp)) {
        Column {
            IconBadge(Icons.Rounded.AutoAwesome, Color.White, x.accent, 44.dp)
            Spacer(Modifier.height(14.dp))
            Text("Ne merak ediyorsun?", style = MaterialTheme.typography.headlineSmall, color = x.onHero)
            Spacer(Modifier.height(4.dp))
            Text(
                if (factCount == 0) "Ödevlerin, çalışma düzenin, motivasyonun… Konuştukça seni tanıyacağım."
                else "Seni tanımaya başladım: $factCount şey öğrendim. Konuştukça daha iyi öneriler vereceğim.",
                style = MaterialTheme.typography.bodyMedium, color = x.onHeroMuted,
            )
        }
    }
}

@Composable
private fun Bubble(m: CoachMemory.ChatMsg) {
    val x = AppTheme.extra
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start) {
        Box(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(
                    topStart = 22.dp, topEnd = 22.dp,
                    bottomStart = if (m.fromUser) 22.dp else 6.dp, bottomEnd = if (m.fromUser) 6.dp else 22.dp,
                ))
                .background(if (m.fromUser) cs.primary else x.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(m.text, style = MaterialTheme.typography.bodyLarge, color = if (m.fromUser) cs.onPrimary else cs.onSurface)
        }
        if (m.learned.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(x.accentSoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.Psychology, null, Modifier.size(16.dp), tint = x.onAccentSoft)
                Spacer(Modifier.width(6.dp))
                Text("Aklımda tutacağım: " + m.learned.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = x.onAccentSoft)
            }
        }
    }
}

@Composable
private fun Typing(status: String?) {
    val x = AppTheme.extra
    val t = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(x.card).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(x.muted))
            if (i < 2) Spacer(Modifier.width(5.dp))
        }
        if (status != null) {
            Spacer(Modifier.width(10.dp))
            Text(status, style = MaterialTheme.typography.bodySmall, color = x.muted)
        }
    }
}
