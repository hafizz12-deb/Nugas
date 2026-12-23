# Nugas

Aplikasi Android lokal bernuansa editorial minimal hangat dengan **tema cerah bawaan** (dilengkapi pilihan mode gelap) untuk melacak **kebiasaan harian**, mengelola **tugas ber-deadline**, menjalankan **mode fokus belajar**, menulis **jurnal refleksi**, dan belajar bersama **Asisten AI**.

## Fitur Utama

- **Hari Ini** — Checklist kebiasaan harian, pemilih suasana hati (*mood*), strip 7 hari terakhir, sorotan tugas mendesak, dan akses cepat ke **Jurnal** refleksi harian.
- **Tugas** — Manajemen tugas individu maupun kelompok (dengan daftar nama anggota), pengelompokan & filter **mata pelajaran SMA berwarna** (15 bawaan + bisa tambah sendiri), **lampiran foto tugas opsional** (galeri atau kamera tanpa izin penyimpanan luas), tampilan detail tugas dengan zoom foto, serta pengingat tenggat otomatis.
- **Fokus** — Timer belajar dengan layanan pemantau dan layar jeda untuk memblokir sementara aplikasi pengganggu yang dipilih sendiri.
- **Asisten AI** — Didukung Firebase AI Logic (Gemini) untuk:
  - Mengelola tugas otomatis lewat chat singkat (tambah, ubah, selesaikan, hapus).
  - Membahas dan membantu menyelesaikan tugas dari **foto soal/catatan** secara bertahap.
  - Membuat **Latihan soal** (kuis pilihan ganda interaktif dengan skor & evaluasi singkat per soal), termasuk membaca nomor urut tugas (mis. *"buat kuis berdasarkan tugas 03"*).
- **Ritme** — Ringkasan konsistensi 30 hari, rangkaian terbaik, peta panas 12 minggu, dan rincian per kebiasaan.

## Performa & Privasi

- Seluruh data kebiasaan, tugas, mata pelajaran, foto tugas, dan jurnal tersimpan **lokal di perangkat** (Room & DataStore Preferences) tanpa login.
- Hanya pesan, konteks tugas, dan foto yang dikirim pengguna ke **Asisten AI** yang diproses melalui Firebase AI Logic.
- Dioptimalkan agar tetap ringan dan mulus di perangkat *entry-level* (cache gradien latar & thumbnail foto di memori, perhitungan data di *background thread*, dan pengguliran chat yang halus).

## Teknologi

- Kotlin & Jetpack Compose (Material 3)
- Room Database (v3) & DataStore Preferences
- Navigation Compose & Lifecycle ViewModel
- Firebase AI Logic & App Check
- Unit Test dengan JUnit 4 & Robolectric

## Menjalankan & Menguji

1. Pastikan file `.env.example` tersedia di root proyek (diperlukan oleh Secrets Gradle Plugin).
2. Buka proyek di Android Studio atau jalankan melalui Gradle:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleRelease
```

## Build APK Otomatis (GitHub Actions)

Repositori ini menyertakan workflow `.github/workflows/build-apk.yml` yang otomatis membangun **release APK** (`app-release.apk`) pada setiap push ke branch `main` (maupun secara manual lewat `workflow_dispatch`), menyimpannya sebagai artifact cadangan `app-release-apk`, dan menerbitkannya ke **GitHub Releases** dengan nama aset `app-release.apk`.
