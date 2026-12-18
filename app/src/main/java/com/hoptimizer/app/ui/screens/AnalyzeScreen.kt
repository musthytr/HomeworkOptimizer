package com.hoptimizer.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.data.ReaderEngine
import com.hoptimizer.app.ui.AnalyzeState
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.AppViewModel
import com.hoptimizer.app.ui.BigButton
import com.hoptimizer.app.ui.BtnStyle
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.MutedText
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.Tag
import com.hoptimizer.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

fun engineName(e: ReaderEngine) = when (e) {
    ReaderEngine.GEMINI -> "Google Gemini"
    ReaderEngine.GEMMA -> "Gemma 3n · telefonda"
    ReaderEngine.MLKIT -> "Hızlı okuyucu"
}

fun engineIcon(e: ReaderEngine): ImageVector = when (e) {
    ReaderEngine.GEMINI -> Icons.Rounded.CloudQueue
    ReaderEngine.GEMMA -> Icons.Rounded.Memory
    ReaderEngine.MLKIT -> Icons.Rounded.TextFields
}

@Composable
fun AnalyzeScreen(vm: AppViewModel, onDone: () -> Unit, onBack: () -> Unit) {
    val state = vm.analyze
    val x = AppTheme.extra
    LaunchedEffect(state) { if (state is AnalyzeState.Done) onDone() }

    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(state is AnalyzeState.Running) {
        seconds = 0
        while (vm.analyze is AnalyzeState.Running) { delay(1000); seconds++ }
    }

    Screen(title = "Sayfa okunuyor", onBack = { vm.cancelAnalysis(); onBack() }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            ScanningPhoto(vm, scanning = state is AnalyzeState.Running, modifier = Modifier.weight(1f))
            Spacer(Modifier.height(16.dp))
            when (state) {
                is AnalyzeState.Running -> AppCard {
                    Tag(engineName(state.engine), x.accentSoft, x.onAccentSoft, engineIcon(state.engine))
                    Spacer(Modifier.height(14.dp))
                    Text(state.stage, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    MutedText(
                        when (state.engine) {
                            ReaderEngine.GEMINI -> "Genelde 5–15 saniye sürer · $seconds sn"
                            ReaderEngine.GEMMA -> "Telefonunda 30–60 saniye sürebilir · $seconds sn"
                            ReaderEngine.MLKIT -> "Birkaç saniye sürer"
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = x.accent, trackColor = x.cardHigh,
                    )
                }
                is AnalyzeState.Failed -> AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.ErrorOutline, MaterialTheme.colorScheme.error, x.cardHigh, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Okuyamadım", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    vm.alternativesTo(state.engine).forEachIndexed { i, e ->
                        BigButton(
                            if (e == state.engine) "Tekrar dene" else "${engineName(e)} ile dene",
                            onClick = { vm.retryWith(e) },
                            icon = if (e == state.engine) Icons.Rounded.Refresh else engineIcon(e),
                            style = if (i == 0) BtnStyle.Primary else BtnStyle.Soft,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    BigButton("Geri dön", onClick = onBack, style = BtnStyle.Soft)
                }
                else -> {}
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ScanningPhoto(vm: AppViewModel, scanning: Boolean, modifier: Modifier) {
    val bmp = vm.photo
    val accent = AppTheme.extra.accent
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AppTheme.extra.cardHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) Image(bmp.asImageBitmap(), "Not sayfası", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (scanning) {
            val t = rememberInfiniteTransition(label = "scan")
            val y by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "y")
            val h = maxHeight
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            Box(
                Modifier.align(Alignment.TopStart).offset(y = (h - 90.dp) * y).fillMaxWidth().height(90.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.35f), Color.Transparent)))
            )
            Box(Modifier.align(Alignment.TopStart).offset(y = (h - 90.dp) * y + 44.dp).fillMaxWidth().height(2.dp).background(accent))
        }
    }
}
