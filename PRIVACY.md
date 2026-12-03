# AURALIS — maxfiylik siyosati

AURALIS to'liq oflayn ishlaydi. Ilova manifestida **INTERNET ruxsati yo'q** — ilova texnik jihatdan
ham tarmoqqa ulana olmaydi.

- Audio fayllar faqat qurilmada o'qiladi (Android MediaStore yoki siz tanlagan papka, SAF). Hech qayerga yuklanmaydi.
- Tinglash tarixi, statistika, pleylistlar, sevimlilar, import qilingan qo'shiq matnlari faqat ilovaning
  shaxsiy xotirasida (Room/DataStore) saqlanadi. `allowBackup=false` — Android bulutli zaxirasiga ham tushmaydi.
- Zaxira nusxa (JSON) faqat siz tanlagan joyga va faqat siz bosganda yoziladi.
- Reklama, analitika, crash-reporting, kuzatuv kutubxonalari yo'q. Akkaunt va ro'yxatdan o'tish yo'q.
- Ruxsatlar: `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 8–12), fon ijro uchun
  `FOREGROUND_SERVICE(_MEDIA_PLAYBACK)` va `WAKE_LOCK`, effektlar uchun `MODIFY_AUDIO_SETTINGS`,
  faylni o'chirish uchun faqat Android 8–9 da va faqat o'chirish paytida `WRITE_EXTERNAL_STORAGE`.
  `MANAGE_EXTERNAL_STORAGE`, mikrofon (`RECORD_AUDIO`) va batareya optimallashtirishdan ozod qilish so'ralmaydi.
- Tarixni istalgan vaqtda: Sozlamalar → Maʼlumotlar → Tarixni tozalash.
