# Jejak (Nugas)

Aplikasi Android lokal untuk mencatat **tugas ber-deadline**, melacak **kebiasaan harian**, **mode fokus belajar**, dan **jurnal refleksi** bernuansa editorial minimal hangat.

## Fitur Utama

- **Hari Ini** — Checklist kebiasaan harian, pemilih suasana hati (*mood*), strip 7 hari terakhir, dan sorotan tugas mendesak.
- **Tugas** — Manajemen tugas individu & kelompok (lengkap dengan daftar anggota), filter cepat, pengingat tenggat otomatis (24 jam, 1 jam, dan 15 menit sebelumnya), serta **Asisten Tugas AI** berbasis Firebase AI Logic (Gemini).
- **Fokus** — Timer belajar (25/45/60/90 menit) dengan layanan pemantau dan layar jeda untuk aplikasi pengganggu yang dipilih sendiri.
- **Jurnal** — Editor refleksi bebas distraksi dengan pemantik tulisan, pencarian, filter *mood*, dan penghitung kata.
- **Ritme** — Ringkasan konsistensi 30 hari, rangkaian terbaik, peta panas 12 minggu yang interaktif, dan rincian per kebiasaan.

## Privasi & Penyimpanan

Semua data kebiasaan, tugas, dan jurnal tersimpan lokal di perangkat menggunakan **Room** dan **DataStore Preferences** tanpa perlu login. Hanya pesan yang dikirim ke **Asisten Tugas AI** yang diproses melalui Firebase AI Logic.

## Teknologi

- Kotlin & Jetpack Compose (Material 3)
- Room Database & DataStore Preferences
- Navigation Compose & Lifecycle ViewModel
- Firebase AI Logic & App Check
- Unit Test dengan JUnit 4 & Robolectric

## Menjalankan & Menguji

1. Pastikan file `.env.example` tersedia di root proyek (diperlukan oleh Secrets Gradle Plugin).
2. Buka proyek di Android Studio atau jalankan melalui Gradle:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
