<div align="center">

# Homework Optimizer

**El yazısı ödev notlarını fotoğrafla, yapay zekâ okusun, sana göre bir çalışma planı çıkarsın ve Google Takvim'ine eklesin.**

Android · Kotlin · Jetpack Compose · Gemini · Açık kaynak

[Özellikler](#özellikler) · [Ekran görüntüleri](#ekran-görüntüleri) · [Kurulum](#kurulum) · [Derleme](#kaynaktan-derleme) · [Gizlilik](#gizlilik) · [English](#english)

</div>

---

## Ne yapar?

1. Defterindeki ödev notlarının **fotoğrafını çekersin**.
2. Yapay zekâ **el yazını okur**, her ödevi ders, görev, teslim tarihi, tahmini süre ve zorluk olarak çıkarır.
3. Listeyi **kontrol edip düzeltirsin**.
4. Uygulama okuldan kaçta geldiğini, ne kadar dinlendiğini, kaçta yattığını bilir ve **ne zaman başlaman gerektiğini önerir**.
5. Ödevleri teslim tarihine ve zorluğa göre takvimindeki **boş saatlere yerleştirir**.
6. Onayladığında oturumlar hatırlatıcılarıyla birlikte **Google Takvim'e eklenir**.

## Özellikler

| | |
|---|---|
| 📷 **El yazısı okuma** | Gemini (varsayılan), telefonda çalışan Gemma 3n veya hızlı ML Kit metin tanıma |
| 🧠 **Değerlendirme** | Her ödev için süre ve zorluk tahmini, kısa ipucu, genel özet ve uyarılar |
| ⏰ **Rutine göre öneri** | Okul çıkışı + dinlenme + yatış saatine göre "şu saatte başla" önerisi |
| 🗓️ **Akıllı planlayıcı** | Teslimi en yakın olan önce, zor olan önce; takvimdeki dolu saatlerden kaçınır, oturumları molalarla böler |
| ✅ **Google Takvim** | Telefonun takvim hesabına yazar; Google hesabıyla senkronlanınca Google Takvim'de görünür |
| 💬 **Yapay zekâ koçu** | Çalışma önerisi sorabileceğin sohbet; kullandıkça seni tanır (yalnızca cihazda saklanır, istediğin an silinir) |
| 🧭 **Kurulum sihirbazı** | İlk açılışta rutin soruları, kullanım koşulları ve API anahtarı için pencere içinde pencere (PiP) rehberi |
| 🎨 **Modern arayüz** | Material 3, açık/koyu tema, MuseoModerno başlıklar |

## Ekran görüntüleri

<p align="center">
  <img src="docs/screenshots/home.png" width="260" alt="Ana ekran">
  &nbsp;
  <img src="docs/screenshots/coach.png" width="260" alt="Yapay zekâ koçu">
  &nbsp;
  <img src="docs/screenshots/settings.png" width="260" alt="Ayarlar">
</p>
<p align="center"><sub>Ana ekran · Kendini tanıyan ödev koçu · Okuma motoru seçimi</sub></p>

## Kurulum

### Hazır APK
[Releases](../../releases) sayfasından en son `HomeworkOptimizer.apk` dosyasını indirip telefonuna kur (Android 9+, arm64).

### Gemini API anahtarı (ücretsiz)
Uygulama ilk açılışta seni adım adım yönlendirir. Elle yapmak istersen:

1. [Google AI Studio → API keys](https://aistudio.google.com/apikey) sayfasına git.
2. **Create API key** ile bir anahtar oluştur ve kopyala.
3. Uygulamaya dön: anahtar panodan otomatik algılanır, ya da **Ayarlar → Gemini** kısmına yapıştır.

> Gemini API'yi kullanmak için Google'ın koşulları gereği 18 yaşından büyük olmalısın. Ücretsiz katmanda Google, gönderilen içeriği ürünlerini geliştirmek için kullanabilir. Bunu istemiyorsan **Gemma (cihaz içi)** veya **ML Kit** motorunu seç.

### Cihaz içi okuma (isteğe bağlı)
Ayarlar → **Gemma 3n**: Hugging Face'te Gemma lisansını kabul edip bir okuma token'ı ile modeli (~3 GB) indirebilir ya da elindeki `.task` dosyasını içe aktarabilirsin. Bu modda fotoğraf hiçbir yere gönderilmez.

## Kaynaktan derleme

Gereksinimler: **JDK 17+** (21 ile test edildi), **Android SDK 36**.

```powershell
git clone <bu-depo>
cd HOptimizer
.\gradlew.bat assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Testler:

```powershell
.\gradlew.bat testDebugUnitTest
```

### Proje yapısı

```
app/src/main/java/com/hoptimizer/app/
├── ai/          Gemini istemcisi, okuyucular (Gemini / Gemma / ML Kit), koç, sonuç ayrıştırıcı
├── calendar/    CalendarContract üzerinden takvim okuma/yazma
├── data/        Modeller, ayarlar, koç hafızası
├── plan/        Planlayıcı ve öneri/değerlendirme mantığı
└── ui/          Compose ekranları, tema, bileşenler
```

## Gizlilik

- **Açık kaynak:** Kodun tamamı bu depodadır.
- **Verilerin cihazda kalır:** Ödevler, rutinin, koç hafızası ve API anahtarın yalnızca telefonunda saklanır.
- **Google dışında hiçbir sunucuya gönderilmez:** Gemini motoru seçiliyse fotoğraf ve sohbet yalnızca Google'ın Gemini API'sine gider. Gemma veya ML Kit seçiliyse hiçbir şey cihazdan çıkmaz. Analitik, reklam ya da izleme yoktur.
- Takvim erişimi yalnızca boş saatleri bulmak ve oturumları eklemek için kullanılır.

## Yasal uyarı

Bu uygulama **bireysel, ticari amacı olmayan** bir projedir. Google veya başka bir şirketle bağlantılı değildir, onlar tarafından desteklenmez. "Google", "Gemini", "Gemma" ve "Google Takvim" Google LLC'nin ticari markalarıdır. Yapay zekâ hata yapabilir; planı onaylamadan önce kontrol et.

## Lisans

[MIT](LICENSE). Üçüncü taraf bileşenler kendi lisanslarına tabidir: MuseoModerno yazı tipi (SIL OFL 1.1), MediaPipe (Apache 2.0), ML Kit (Google APIs ToS), Gemma (Gemma Terms of Use).

---

## English

**Homework Optimizer** is an open-source Android app that reads your handwritten homework notes with AI, estimates time and difficulty, recommends when to start based on your daily routine, schedules study sessions into free slots and adds them to Google Calendar after you confirm. It also includes an AI study coach that learns your habits over time (stored on-device only).

- Readers: Gemini API (default), on-device Gemma 3n via MediaPipe, or ML Kit text recognition
- Build: `.\gradlew.bat assembleDebug` (JDK 17+, Android SDK 36)
- Privacy: no analytics, no own servers; data only goes to Google's Gemini API when that engine is selected
- Not affiliated with Google. Personal, non-commercial project. MIT licensed. The UI is in Turkish.
