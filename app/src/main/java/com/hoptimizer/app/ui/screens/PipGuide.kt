package com.hoptimizer.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoptimizer.app.ui.theme.Coral
import kotlinx.coroutines.delay

private data class GuideStep(val icon: ImageVector, val title: String, val text: String)

private val Steps = listOf(
    GuideStep(Icons.Rounded.Login, "Giriş yap", "Google hesabınla oturum aç"),
    GuideStep(Icons.Rounded.AddCircle, "\"Create API key\"", "Mavi düğmeye bas, proje sorarsa onayla"),
    GuideStep(Icons.Rounded.ContentCopy, "Anahtarı kopyala", "AIza ile başlayan anahtarın yanındaki kopyala simgesi"),
    GuideStep(Icons.Rounded.OpenInFull, "Uygulamaya dön", "Bu pencereye dokunup büyüt, anahtar kendiliğinden yapışır"),
)

/** Pencere içinde pencere modunda, tarayıcının üstünde duran küçük rehber. Adımlar kendiliğinden döner. */
@Composable
fun PipGuide() {
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(4500); i = (i + 1) % Steps.size }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0E1116)).padding(10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Steps.indices.forEach { k ->
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (k <= i) Coral else Color.White.copy(alpha = 0.18f)))
                }
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = i,
                transitionSpec = { (slideInVertically { it / 3 } + fadeIn()) togetherWith (slideOutVertically { -it / 3 } + fadeOut()) },
                label = "pip",
            ) { k ->
                val s = Steps[k]
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(Coral), contentAlignment = Alignment.Center) {
                            Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("${k + 1}/${Steps.size}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(s.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(s.text, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, lineHeight = 13.sp)
                }
            }
        }
    }
}
