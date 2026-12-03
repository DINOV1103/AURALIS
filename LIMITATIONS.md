# AURALIS — maʼlum cheklovlar va hal qilinmagan masalalar

Bu roʻyxat ataylab ochiq yozilgan: ishlamaydigan boshqaruv elementlari ilovaga qoʻshilmagan.

## Funksiyalar
| Funksiya | Holat | Sabab / izoh |
|---|---|---|
| **Crossfade** | ❌ Qoʻshilmagan, boshqaruv yoʻq | Haqiqiy crossfade ikki parallel pleer va sessiyani almashtirishni talab qiladi (bitta ExoPlayer + MediaSession arxitekturasida halol qilib boʻlmaydi). Soxta tugma qoʻyilmadi. Gapless ijro esa ishlaydi (ExoPlayer, MP3/AAC gapless metamaʼlumoti boʻlsa). |
| ReplayGain | ⚠️ Qisman | Faqat `REPLAYGAIN_TRACK_GAIN` teglari (ID3 TXXX, Vorbis comment) oʻqiladi va **faqat pasaytiriladi** (kliplanmaslik uchun musbat qiymatlar qoʻllanmaydi). Teg boʻlmasa — hech narsa oʻzgarmaydi. |
| Spektr sinxronligi | ⚠️ Taxminiy | Spektr ijro etilayotgan PCM'dan FFT bilan hisoblanadi (mikrofon ruxsatisiz). AudioTrack bufer kechikishi ~260 ms deb olinadi — qurilmaga qarab ±50–100 ms farq qilishi mumkin. Ekvalayzer effekti spektrda aks etmaydi (tahlil effektlardan oldin). |
| Spektr formatlari | ⚠️ | Protsessor 16-bit PCM bilan ishlaydi (ExoPlayer float chiqishsiz rejimda shuni beradi). Boshqa formatda vizualizatsiya avtomatik oʻchadi, audio oʻzgarmaydi. |
| Yonidagi `.lrc` fayllar | ⚠️ | Android 10+ scoped storage boshqa ilovalarning audio boʻlmagan fayllarini oʻqishga ruxsat bermaydi. `.lrc` avtomatik topiladi: Android 8–9 da yoki papka SAF orqali tanlangan boʻlsa. Boshqa holatlarda: Qoʻshiq matni → Import. |
| Joylangan matn | ⚠️ | ID3 USLT, Vorbis `LYRICS`/`UNSYNCEDLYRICS`, MP4 `©lyr` oʻqiladi. ID3 **SYLT** (binary sinxron) qoʻllab-quvvatlanmaydi. Internetdan matn olinmaydi. |
| Bitreyt / namuna chastotasi | ⚠️ | Faqat dekoder aniq bergan qiymatlar koʻrsatiladi; VBR MP3 uchun ExoPlayer oʻrtacha bitreytni bermasligi mumkin — u holda koʻrsatilmaydi. |
| Bildirishnoma kichik ikonkasi | ℹ️ | Android bildirishnoma ikonkasi faqat bir rangli siluet boʻlishi shart. Rasmiy logo (rangli PNG) qayta chizilmasligi uchun Media3 standart musiqa ikonkasi ishlatiladi. |
| Monochrome (themed) launcher ikonkasi | ℹ️ | Xuddi shu sabab: themed icon bir rangli siluet talab qiladi; rasmiy logo oʻzgartirilmasligi kerakligi uchun qoʻshilmadi. Launcher oddiy (rangli) ikonkani koʻrsatadi. |
| Muqova (SAF fayllar) | ⚠️ | Bildirishnoma/qulf ekranidagi muqova faqat MediaStore treklari uchun (albumart URI). SAF orqali qoʻshilgan fayllarda ilova ichida koʻrinadi. |
| Vidjet tugmalari | ⚠️ | Ilova umuman ishga tushmagan boʻlsa, "Oldingi/Keyingi" tugmalari Media3 MediaButtonReceiver tomonidan eʼtiborsiz qoldirilishi mumkin; "Play" oxirgi navbatni tiklaydi. |
| Fayl ulashish | ⚠️ | MediaStore URI orqali ulashiladi; qabul qiluvchi ilova URI'ni qoʻllab-quvvatlashi kerak. |

## Texnik
- **targetSdk 35** (compileSdk 35, AGP 8.7.3, Kotlin 2.0.21). Ilova APK sifatida tarqatiladi. Google Play'ga joylash
  uchun Play'ning joriy targetSdk talabiga koʻtarish kerak boʻladi (AGP/Kotlin yangilanishi bilan birga).
- Bluetooth/simli quloqchin tugmalari va qoʻngʻiroq paytidagi audio fokus haqiqiy qurilmada tekshirilmagan (emulyatorda
  media tugmalar `adb keyevent`, audio fokus esa instrumentation testida soxta boshqa ilova fokus soʻrovi bilan tekshirildi).
- `ACTION_AUDIO_BECOMING_NOISY` (quloqchin uzilishi) himoyalangan tizim broadcast'i — avtomatik testda yuborib boʻlmaydi;
  ExoPlayer `setHandleAudioBecomingNoisy(true)` orqali yoqilgan.
- Juda katta kutubxonalar (10 000+) uchun kutubxona snapshot'i xotirada fon oqimida quriladi; qurilmada oʻlchanmagan.
- Release imzo: `AURALIS_KEYSTORE_*` Secrets oʻrnatilmaguncha CI vaqtinchalik "preview" kalit ishlatadi (SIGNING.md).
