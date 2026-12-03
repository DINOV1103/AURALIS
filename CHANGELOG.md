# AURALIS — oʻzgarishlar tarixi

## 1.0.0 — 2026-12-03 (birinchi reliz)

### Brend
- Rasmiy AURALIS logotipi (asl PNG, oʻzgartirilmagan): adaptive launcher (5 zichlik mipmap, maskalarda kesilmaydi),
  splash ekran (core-splashscreen), bosh sahifa, About, vidjet koʻrinishi.
- Dizayn tizimi: Obsidian fon, aurora yorugʻligi, glassmorphism kartalar, palitra #080B14 / #00D9FF / #387BFF / #8155FF / #D946EF.
- Shriftlar: Manrope (interfeys, kirill + oʻzbek ʻ belgilari bilan), Unbounded (raqamli/displey) — OFL 1.1.
- Albom muqovasidan olinadigan nozik dinamik aksent (brend ranglari bilan aralashtirilgan).

### Musiqa kashfiyoti
- MediaStore + ContentResolver: ichki xotira, Music, Download, SD karta, boshqa ilovalar yuklagan audio.
- Storage Access Framework orqali qoʻlda papka tanlash (doimiy ruxsat).
- Ruxsatlar: Android 13+ `READ_MEDIA_AUDIO`, 8–12 `READ_EXTERNAL_STORAGE`. `MANAGE_EXTERNAL_STORAGE` yoʻq.
- Metamaʼlumot: nom, ijrochi, albom, davomiylik, trek/disk raqami, janr (API 30+ ustun yoki Genres jadvali), muqova,
  hajm, MIME, qoʻshilgan sana, URI, bitreyt; boʻsh maydonlar uchun xavfsiz qiymatlar.
- Avtomatik birinchi skanerlash (jarayon koʻrsatkichi bilan), qoʻlda qayta skanerlash, MediaStore kuzatuvchisi,
  inkremental yangilash (faqat oʻzgargan qatorlar), dublikatlarni aniqlash, oʻchirilgan fayllarni olib tashlash,
  papkalarni kiritish/chiqarish, qisqa yozuv va tizim ovozlarini filtrlash.

### Ijro
- AndroidX Media3 ExoPlayer + MediaSessionService: fon, qulf ekrani, bildirishnoma, Bluetooth/simli tugmalar,
  audio fokus, quloqchin uzilganda pauza, navbat va pozitsiyani saqlash/tiklash, Bluetooth "play" orqali tiklash.
- Shuffle, Repeat Off/All/One, navbat (sudrab tartiblash, oʻchirish), seek, tezlik 0.5–2×, gapless.
- Uyqu taymeri (5–60 daq, ixtiyoriy, qoʻshiq oxirida) — ovozni asta pasaytirib toʻxtatadi.
- ReplayGain (faqat pasaytirish), oʻqib boʻlmaydigan faylni oʻtkazib yuborish va xabar berish.

### Sonic Orb va vizualizatsiya
- Haqiqiy audio spektri: ExoPlayer audio zanjiridagi PCM protsessor + FFT (2048, Hann), 64 log-polosa, bass energiyasi.
  Mikrofon ruxsati kerak emas. Ekran koʻrinmasa hisoblanmaydi. Pauzada aylanish toʻxtaydi, spektr tabiiy soʻnadi.

### Ekvalayzer
- Qurilmaning haqiqiy polosalari (soni va chastotasi qurilmadan), 10 preset (log-chastota interpolyatsiyasi),
  shaxsiy presetlarni saqlash, Bass Boost, Virtualizer, balans (PCM darajasida, faqat susaytirish),
  kliplanishga qarshi avtomatik oldindan pasaytirish, qoʻllab-quvvatlanmasa boshqaruv oʻchadi.

### Kutubxona, qidiruv, pleylistlar, matn, statistika
- Musiqalar/Albomlar/Ijrochilar/Papkalar/Pleylistlar/Janrlar, saralash (5 maydon, oʻsish/kamayish), roʻyxat/toʻr,
  alifbo paneli, kontekst menyu (ijro, keyingi, navbat, pleylist, sevimli, maʼlumot, ulashish, yashirish, oʻchirish).
- Faylni oʻchirish: ilova tasdigʻi + Android tizim ruxsati (11+: createDeleteRequest, 10: RecoverableSecurityException).
- Oflayn qidiruv: kirill ↔ lotin, oʻzbek apostroflari, diakritikasiz; debounce, fon oqimi.
- Pleylistlar (Room): yaratish, nomlash, oʻchirish, sudrab tartiblash, M3U import/eksport (SAF).
- Qoʻshiq matni: LRC (bir nechta vaqt belgisi, [offset], soʻz teglari), oddiy matn, joylangan matn, qoʻlda import,
  vaqt tuzatmasi, qatorni bosib oʻtish, avtomatik aylantirish.
- Statistika: jami/bugun/7 kun, eng koʻp tinglangan, ijrochilar, janrlar, tarix — faqat haqiqiy tinglashdan; tozalash.
- Tavsiyalar faqat mahalliy kutubxona va tarixdan.

### Boshqa
- Glance vidjetlari: 4×1 ixcham, 4×2 premium (muqova, nom, ijrochi, oldingi/play/keyingi).
- Til: oʻzbek (standart), ingliz, rus — barcha interfeys matnlari; ilova ichida darhol almashtirish.
- Zaxira/tiklash (JSON, SAF), yashirilgan treklarni qaytarish, maxfiylik siyosati, About.
- Oflayn maxfiylik: INTERNET ruxsati yoʻq, `allowBackup=false`, reklama/analitika yoʻq.
- Testlar: JVM unit (normallashtirish, LRC, M3U, dublikat, saralash, qidiruv, FFT, EQ, ReplayGain/USLT, tinglash hisoblagich,
  tavsiyalar, lokalizatsiya), instrumentation (Room, migratsiya, MediaStore kashfiyoti/oʻchirish, Media3 xizmati orqali ijro,
  audio fokus, Compose navigatsiya va til), emulator smoke (release APK, fon/ekran-oʻchiq ijro, media tugmalar, skrinshotlar).
- CI: alohida workflow'lar — APK, unit, lint, instrumentation, smoke; hisobotlar `ci-*` branch'larida.
