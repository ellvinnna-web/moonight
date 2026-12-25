# Moonight: Sleep Tracker & Alarm

Moonight (sebelumnya bernama Moonap) adalah aplikasi Android untuk membantu pengguna memantau pola tidur dan membangun jadwal tidur yang lebih teratur. Proyek mata kuliah Desain UI/UX, Program Studi Sistem Informasi, UNISNU Jepara. Dosen pengampu: Heru Saputro, S.Kom., M.Kom.

## Fitur
| Prioritas | Fitur | Keterangan |
|---|---|---|
| Must | Sleep Tracking | Memantau gerakan, status layar, dan suara selama sesi tidur; bisa dicatat manual |
| Must | Sleep Summary | Durasi tidur, jam tidur, dan jam bangun |
| Must | Smart Alarm & Wake Window | Rentang waktu bangun dan saran jam tidur (AI jika tersedia, cadangan siklus 90 menit) |
| Must | Bedtime Reminder | Notifikasi 30 menit sebelum jam tidur pilihan |
| Should | Sleep Statistics | Rekap 7 dan 30 hari |
| Should | Sleep Goal | Target durasi tidur |
| Should | Sleep Timer | Audio berhenti setelah 15, 20, 30, atau 45 menit |
| Could | Snore Recording | Merekam potongan suara keras saat tidur |
| Could | Nature Sounds | Suara alam, audio dari HP, dan pemutar YouTube |
| Could | Pengaturan | Bahasa Indonesia/Inggris dan izin perangkat |

## Teknologi
- Kotlin dan Jetpack Compose (dibuat dengan bantuan Google AI Studio)
- Room untuk penyimpanan data di perangkat
- Gemini melalui Firebase AI untuk rekomendasi jam tidur
- YouTube Data API v3 untuk pencarian audio
- Minimum Android 7.0 (API 24)

## Cara memasang APK

1. Unduh berkas APK dari [halaman Release](https://github.com/ellvinnna-web/moonight/releases/tag/v1.0.0).].
2. Buka berkas di ponsel Android, lalu izinkan pemasangan dari sumber tersebut.
3. Buka Moonight dan berikan izin notifikasi, alarm tepat waktu, dan mikrofon.

## Menjalankan dari source code

1. Jalankan `git clone https://github.com/ellvinnna-web/moonight`, lalu buka foldernya di Android Studio.
2. Buat berkas `.env` berisi `YOUTUBE_API_KEY=kunci_anda`.
3. Buat debug keystore di folder utama proyek:
   `keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000`
4. Jalankan aplikasi. Fitur AI memerlukan konfigurasi Firebase milik sendiri.


## Keterbatasan

- Rekomendasi AI bergantung pada koneksi dan layanan. Jika tidak tersedia, aplikasi memakai perhitungan siklus 90 menit.
- Perekaman suara menangkap suara keras apa pun, tidak hanya dengkuran.
- Belum ada fitur login.
- Moonight bukan alat medis dan tidak digunakan untuk mendiagnosis gangguan tidur.

## Sumber aset
| Aset | Sumber | Lisensi |
|---|---|---|
| Ikon antarmuka | Material Icons (Jetpack Compose) | Apache 2.0 |
| Font Outfit dan Plus Jakarta Sans | Google Fonts | SIL Open Font License 1.1 |
| Maskot kucing | Gambar vektor di dalam source code, dibuat dengan bantuan Google AI Studio | Aset proyek |
| Gambar langit malam dan ikon aplikasi | AI generatif Google (tercatat di metadata C2PA) | Mengikuti ketentuan layanan Google |
| Nada alarm | Nada bawaan sistem Android | Bawaan perangkat |
| Suara relaksasi bawaan | Dihasilkan langsung oleh kode aplikasi | Aset proyek |
| Video dan audio YouTube | Pemutar resmi YouTube | Milik pengunggah masing-masing |

## Tim (Kelompok 2)
| Nama | NIM |
|---|---|
| Bunga Elgaviyana | 251250000596 |
| Tiara Yuliningtyas | 251250000573 |
| Jessica Widya Mega | 251250000595 |
| Avrelya Evita Sari | 251250000611 |
