# AURALIS — release imzolash

Imzo kaliti **hech qachon repoga commit qilinmaydi** (`.gitignore` `*.jks`, `*.p12`, `*.keystore` ni bloklaydi).
CI kalitni faqat GitHub **Secrets** orqali oladi.

## Kerakli Secrets (Settings → Secrets and variables → Actions)

| Secret | Qiymat |
|---|---|
| `AURALIS_KEYSTORE_BASE64` | keystore faylining base64 ko'rinishi |
| `AURALIS_KEYSTORE_PASSWORD` | keystore paroli |
| `AURALIS_KEY_ALIAS` | kalit nomi (alias) |
| `AURALIS_KEY_PASSWORD` | kalit paroli |

## Kalit yaratish (kompyuterda, bir marta)

```bash
keytool -genkeypair -storetype PKCS12 -keystore auralis-release.p12 \
  -alias auralis -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=AURALIS, O=DINOV, C=UZ"
base64 -w0 auralis-release.p12 > auralis-release.b64   # macOS: base64 -i auralis-release.p12
```

`auralis-release.b64` ichidagi matnni `AURALIS_KEYSTORE_BASE64` ga joylang. Keystore va parollarni
xavfsiz joyda (parol menejeri + oflayn nusxa) saqlang: kalit yo'qolsa, keyingi versiyalar eski
o'rnatma ustiga o'rnatilmaydi (Android imzo mosligini talab qiladi).

## Secret bo'lmasa

`Build APK` workflow APK'ni har safar yangi yaratiladigan **vaqtinchalik "preview" kalit** bilan imzolaydi
va ogohlantirish chiqaradi. Bunday APK o'rnatiladi va ishlaydi, lekin keyingi preview yig'ma eski
ustiga yangilanmaydi — avval eski ilovani o'chirish kerak bo'ladi. Doimiy foydalanish uchun Secrets'ni sozlang.
