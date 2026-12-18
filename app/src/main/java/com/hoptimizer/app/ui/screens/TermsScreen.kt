package com.hoptimizer.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hoptimizer.app.ui.AppCard
import com.hoptimizer.app.ui.IconBadge
import com.hoptimizer.app.ui.Screen
import com.hoptimizer.app.ui.theme.AppTheme

/** Kısa söz: sihirbazda ve Ayarlar → Hakkında'da gösterilen üç temel madde. */
data class Pledge(val icon: ImageVector, val title: String, val text: String)

val Pledges = listOf(
    Pledge(
        Icons.Rounded.Code, "Tamamen açık kaynak",
        "Uygulamanın bütün kodu herkesin inceleyebileceği şekilde açıktır.",
    ),
    Pledge(
        Icons.Rounded.Lock, "Verilerin cihazında kalır",
        "Notların, planın ve ayarların telefonunda saklanır. Gemini'yi seçersen fotoğraf yalnızca okunmak için Google'a gönderilir; Google dışında hiçbir sunucuya asla gönderilmez.",
    ),
    Pledge(
        Icons.Rounded.VolunteerActivism, "Bireysel, ticari olmayan proje",
        "Bu uygulama Google veya başka bir şirkete ait değildir. Tamamen bireysel bir projedir, reklam yoktur, para kazanma amacı yoktur.",
    ),
)

@Composable
fun PledgeList() {
    Pledges.forEachIndexed { i, p ->
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(p.icon, MaterialTheme.colorScheme.onSurface, AppTheme.extra.cardHigh, 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleSmall)
                Text(p.text, style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted)
            }
        }
        if (i < Pledges.size - 1) Spacer(Modifier.height(16.dp))
    }
}

private val TermsSections = listOf(
    "1. Proje hakkında" to
        "Homework Optimizer bireysel olarak geliştirilmiş, açık kaynaklı ve ticari amacı olmayan bir uygulamadır. " +
        "Google LLC, Samsung veya başka herhangi bir şirketle bağlantısı yoktur; bu şirketler tarafından desteklenmez ya da onaylanmaz. " +
        "Google, Gemini, Gemma ve Google Takvim, Google LLC'nin markalarıdır.",
    "2. Verilerin nerede kalır?" to
        "Not fotoğrafların, bulunan ödevler, çalışma planın, günlük düzen cevapların ve API anahtarın yalnızca bu telefonda saklanır. " +
        "Uygulamanın kendine ait bir sunucusu yoktur; reklam, analiz veya takip aracı içermez. " +
        "Ödev koçu, sohbetlerden öğrendiklerini ve onayladığın ödevlerin sürelerini de yalnızca bu telefonda saklar; " +
        "bunları Ayarlar → Koçun seni nasıl tanıyor bölümünden görebilir, tek tek ya da tamamen silebilirsin.",
    "3. Google Gemini kullanırsan" to
        "Okuyucu olarak Gemini'yi seçersen not fotoğrafın yalnızca okunması için Google'ın Gemini API'sine gönderilir. Koçla sohbet ettiğinde " +
        "mesajların ve koçun seni tanıması için hafızasındaki bilgiler de Gemini'ye gönderilir. Bu durumda " +
        "Google'ın Gemini API kullanım koşulları ve gizlilik politikası geçerlidir. Ücretsiz kullanımda Google gönderilen içeriği " +
        "hizmetlerini geliştirmek için kullanabilir; bu yüzden kişisel veya hassas bilgi içeren sayfaları fotoğraflama. " +
        "Google'ın koşullarına göre Gemini API'yi kullanmak için 18 yaşını doldurmuş olmak gerekir; daha küçüksen anahtarı bir ebeveyninin alması gerekir. " +
        "Fotoğraflarının telefondan hiç çıkmamasını istersen Gemma veya Hızlı okuyucu seçeneğini kullanabilirsin.",
    "4. Gemma modeli" to
        "Gemma'yı kurarsan model dosyası bir kez Hugging Face'ten indirilir. Bu sırada sadece indirme yapılır; fotoğrafların veya ödevlerin gönderilmez. " +
        "Gemma, Google'ın Gemma kullanım koşullarına tabidir.",
    "5. Takvim izni" to
        "Uygulama takvimine yalnızca sen izin verirsen erişir. Takvimi sadece iki iş için kullanır: planladığın oturumları eklemek " +
        "ve mevcut etkinliklerinle çakışmayı önlemek için dolu saatleri okumak. Hiçbir etkinliği silmez veya değiştirmez.",
    "6. Sorumluluk" to
        "Yapay zekâ el yazısını yanlış okuyabilir, süreleri veya tarihleri hatalı tahmin edebilir. Takvime eklemeden önce her şeyi kontrol etmek " +
        "senin sorumluluğundadır. Uygulama \"olduğu gibi\" sunulur; herhangi bir garanti verilmez ve kaçırılan bir ödevden geliştirici sorumlu tutulamaz.",
    "7. Değişiklikler" to
        "Bu koşullar uygulamanın yeni sürümlerinde güncellenebilir. Uygulamayı kullanmaya devam etmen güncel koşulları kabul ettiğin anlamına gelir.",
)

@Composable
fun TermsScreen(onBack: () -> Unit) {
    Screen(title = "Kullanım koşulları", onBack = onBack) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            AppCard { PledgeList() }
            Spacer(Modifier.height(16.dp))
            TermsSections.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = AppTheme.extra.muted)
                Spacer(Modifier.height(18.dp))
            }
            Text("Son güncelleme: Aralık 2026", style = MaterialTheme.typography.bodySmall, color = AppTheme.extra.muted)
            Spacer(Modifier.height(28.dp))
        }
    }
}
