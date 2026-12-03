<p align="center"><img src="auralis_icon_512.png" width="220" alt="AURALIS"></p>

# AURALIS — More Than Music. Feel Every Beat.

Premium, **toʻliq oflayn** Android musiqa pleeri. Qurilmadagi haqiqiy audio fayllarni avtomatik topadi va ijro etadi.
Reklama, akkaunt, obuna va internet ruxsati yoʻq.

**Platforma:** Android 8.0+ (API 26) · Kotlin · Jetpack Compose · AndroidX Media3/ExoPlayer · Room · DataStore · Glance  
**Tillar:** Oʻzbekcha (standart), English, Русский

## Yuklab olish
- Oxirgi APK: **Releases → `latest`** (`AURALIS-1.0.0.apk`). Telefonda oching → "Nomaʼlum manbalar"ga ruxsat → oʻrnatish.
- Android Studio loyihasi ZIP: oʻsha Release'dagi `AURALIS-1.0.0-android-studio-project.zip`.
- Emulator skrinshotlari va test hisobotlari: `ci-smoke`, `ci-unit`, `ci-instrumented`, `ci-lint`, `ci-build` branch'lari.

## Asosiy imkoniyatlar
- **Musiqa kashfiyoti:** MediaStore (ichki xotira, Music, Download, SD karta, boshqa ilovalar yuklagan audio) + SAF orqali tanlangan papkalar; avtomatik/qoʻlda skanerlash, oʻzgarishlarni kuzatish, dublikat va oʻchirilgan fayllarni aniqlash, papka filtrlari.
- **Ijro:** Media3 `MediaSessionService` — fon, qulf ekrani, bildirishnoma, Bluetooth/simli tugmalar, audio fokus, quloqchin uzilganda pauza, navbat/pozitsiyani tiklash, shuffle/repeat, tezlik, gapless, uyqu taymeri (soʻnish bilan).
- **Sonic Orb:** albom muqovasi + vinil + metall halqalar + **haqiqiy FFT spektri** (ijro etilayotgan PCM'dan, mikrofon ruxsatisiz), bass reaksiyasi, muqovadan olingan aksent rang.
- **Ekvalayzer:** qurilmaning haqiqiy polosalari, 10 preset + shaxsiy presetlar, Bass Boost, Virtualizer, balans, kliplanishga qarshi himoya.
- **Kutubxona:** musiqalar, albomlar, ijrochilar, papkalar, pleylistlar, janrlar, sevimlilar, yaqinda/koʻp tinglangan, yangi qoʻshilgan; saralash, roʻyxat/toʻr, alifbo paneli.
- **Qidiruv:** kirill ↔ lotin farqsiz, oʻzbek apostroflari, tezkor (debounce, fon oqimi).
- **Pleylistlar:** yaratish, nomlash, sudrab tartiblash, M3U import/eksport.
- **Qoʻshiq matni:** LRC sinxron (bosib oʻtish, vaqt tuzatmasi), oddiy matn, faylga joylangan matn, qoʻlda import. Internetdan olinmaydi.
- **Statistika:** faqat haqiqiy tinglashdan (≥30 s); tozalash mumkin.
- **Vidjetlar:** 4×1 va 4×2 (Glance).
- **Zaxira:** pleylist, sevimlilar va tarixni JSON faylga saqlash/tiklash.

## Loyiha tuzilmasi
Repo **tekis** (papkasiz) — telefondan GitHub'ga yuklash qulay boʻlishi uchun. `assemble.sh` uni standart
Android Studio loyihasiga yigʻadi:

```
*.kt                  -> app/src/main/java/<package>/
test__X.kt            -> app/src/test/java/<package>/X.kt
androidTest__X.kt     -> app/src/androidTest/java/<package>/X.kt
res__<papka>__<fayl>  -> app/src/main/res/<papka>/<fayl>
schema__N.json        -> app/schemas/.../N.json (Room)
```

Arxitektura qatlamlari (paketlar):

| Paket | Vazifa |
|---|---|
| `ui` | Compose ekranlari, dizayn tizimi, lokalizatsiya (`Strings*.kt`) |
| `playback` | `PlaybackService` (Media3), `PlayerConnection` (MediaController), PCM protsessor + FFT, effektlar, uyqu taymeri |
| `data` | Room (`Entities`, `Daos`, `AuralisDatabase`), `MediaScanner`, repozitoriyalar, DataStore sozlamalar, muqova yuklovchi, zaxira |
| `domain` | Sof mantiq: normallashtirish, saralash/qidiruv/dublikat, LRC, M3U, tavsiyalar |
| `widget` | Glance vidjetlari |

## Yigʻish
```bash
bash assemble.sh build-project
cd build-project
gradle assembleRelease        # yoki: gradle wrapper && ./gradlew assembleRelease
```
Talablar: JDK 17, Android SDK (compileSdk 35), Gradle 8.11+. Versiyalar: AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28,
Compose BOM 2024.12.01, Media3 1.5.1, Room 2.6.1, Glance 1.1.1, Coil 2.7.0.

## Testlar va CI (GitHub Actions)
| Workflow | Nima qiladi | Natija |
|---|---|---|
| `Build APK` | debug + release (R8, resurs qisqartirish), imzo, `latest` Release | `ci-build` |
| `Unit tests` | JVM testlar | `ci-unit` |
| `Android Lint` | `lintRelease` | `ci-lint` |
| `Instrumentation tests` | emulator (API 34): Room, migratsiya, MediaStore, Media3 ijro, audio fokus, navigatsiya, tillar | `ci-instrumented` |
| `Emulator smoke test` | release APK + generatsiya qilingan audio (MP3/FLAC/OGG/OPUS/M4A/WAV), fon/ekran-oʻchiq ijro, media tugmalar, skrinshotlar | `ci-smoke` |

Har workflow'da `timeout-minutes` bor; testlar yiqilsa ham hisobotlar saqlanadi. Test audio fayllari kod bilan generatsiya qilinadi (mualliflik huquqi muammosi yoʻq).

## Imzolash
`SIGNING.md` — release kalitini GitHub Secrets orqali ulash. Kalit repoga commit qilinmaydi.

## Maxfiylik
`PRIVACY.md` — ilovada INTERNET ruxsati yoʻq; maʼlumotlar qurilmadan chiqmaydi.

## Cheklovlar
`LIMITATIONS.md` — ochiq yozilgan cheklovlar (masalan, crossfade qoʻshilmagan va boshqaruv elementi ham yoʻq).

## Litsenziyalar
Shriftlar: Manrope, Unbounded — SIL OFL 1.1 (`OFL-*.txt`). Kutubxonalar: Apache 2.0.
Logo: rasmiy AURALIS logotipi (`auralis_logo_original.png`).
