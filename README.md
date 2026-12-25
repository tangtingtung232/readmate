![ReadMate](images/banner.png)

# ReadMate

[English](README.en.md) | Bahasa Indonesia

[![Rilis](https://img.shields.io/github/v/release/tangtingtung232/readmate?label=rilis&color=2f7d4f)](https://github.com/tangtingtung232/readmate/releases/latest)
[![Unduhan](https://img.shields.io/github/downloads/tangtingtung232/readmate/total?label=unduhan&color=1d4ed8)](https://github.com/tangtingtung232/readmate/releases)
![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?logo=kotlin&logoColor=white)

**ReadMate** membantu merapikan file bacaan di HP Android. PDF, Word, video, dan file lain bisa dikelompokkan ke kategori buatan sendiri, lalu dibuka lagi dari satu tempat, tanpa menggeser file aslinya ke mana-mana.

App ini offline. File asli tidak dipindah dan tidak disalin, ReadMate hanya menyimpan tautannya. Menghapus file dari daftar tidak menghapus file aslinya. Kalau file asli hilang atau berpindah, ReadMate menandainya dan kamu bisa menghubungkannya lagi.

Dibangun dengan **Kotlin + Jetpack Compose + Material 3**, data lokal disimpan dengan Room.

- `applicationId` / `namespace`: `com.tangtingtung.readmate`
- `minSdk` 26, `compileSdk` 35, `targetSdk` 35
- Versi saat ini: 1.3

## Untuk siapa

ReadMate untuk siapa pun yang file bacaannya tersebar di banyak folder HP: materi belajar, dokumen kerja, ebook, video tutorial. Daripada memindah file satu per satu, cukup tautkan ke ReadMate dan kelompokkan sesukamu. File aslinya tetap di tempat semula.

## Fitur utama (v1.3)

### Kategori buatan sendiri

Tidak ada kategori bawaan yang dipaksakan. Kamu membuat kategori sendiri, memilih ikonnya dari 18 ikon kategori yang tersedia, dan kategori tampil sebagai chip berisi nama dengan ikon kecil di sampingnya. Ketuk chip untuk membuka isi kategori itu.

### Status baca

Setiap file bisa ditandai **belum dibaca**, **sedang dibaca**, atau **selesai**. Ringkasan di bagian atas Beranda menunjukkan jumlah total, yang sedang dibaca, dan yang sudah selesai.

### Favorit, semat, dan catatan

File penting bisa dijadikan favorit atau disematkan supaya mudah ditemukan lagi. Setiap file juga bisa diberi catatan sendiri, misalnya halaman terakhir atau hal yang perlu diingat.

### Pencarian

Cari file dari judul dan catatan. Hasilnya langsung menyaring daftar yang tampil.

### Koleksi pintar

Selain kategori buatan sendiri, ada koleksi pintar yang terisi otomatis, misalnya file yang belum selesai dibaca dan file yang sering dibuka. Kamu tidak perlu merawatnya, isinya mengikuti pemakaianmu.

### Detail file

Halaman Detail menunjukkan nama file, kategori, status baca, catatan, dan ukuran file asli yang dibaca langsung dari file-nya. Kalau file asli sudah tidak bisa diakses, ukurannya tampil "Tidak diketahui" apa adanya, dan file ditandai hilang supaya bisa dihubungkan lagi.

### Membuka file

ReadMate tidak punya pembaca bawaan. Mengetuk file membukanya di app bawaan HP untuk jenis file itu, misalnya PDF dibuka di pembaca PDF favoritmu dan video di pemutar video biasa.

### Bahasa Indonesia dan English

Antarmuka tersedia dalam Bahasa Indonesia dan English, dipilih lewat pemilih bahasa dengan tombol OK. Pilihan berlaku langsung tanpa membuka ulang app.

### Periksa pembaruan

Di Pengaturan bagian Tentang ada baris **Periksa pembaruan** yang membuka halaman Release terbaru di GitHub lewat browser. App-nya sendiri tetap offline, browser yang mengambil halamannya.

## Unduh

APK rilis resmi yang sudah ditandatangani ada di halaman GitHub Releases:

- **Halaman rilis terbaru:** https://github.com/tangtingtung232/readmate/releases/latest
- **Berkas:** `ReadMate-v1.3.apk`
- Butuh Android 8.0 atau lebih baru.

### Cara memasang

1. Dari HP Android, buka halaman rilis di atas dan unduh `ReadMate-v1.3.apk`.
2. Buka berkas APK yang terunduh lewat aplikasi Berkas.
3. Bila diminta, izinkan "Pasang dari sumber tidak dikenal" untuk aplikasi yang membuka APK, lalu lanjutkan pemasangan.

Karena APK ini ditandatangani dengan kunci rilis resmi, pembaruan berikutnya bisa dipasang menimpa versi sebelumnya dan data di dalam app tetap terjaga. Kalau sebelumnya kamu memasang versi debug, uninstall dulu versi itu sebelum memasang yang resmi.

## Peralatan yang dibutuhkan

Untuk membangun app ini dari source di komputer Windows, siapkan:

| Peralatan | Versi | Keterangan |
| --- | --- | --- |
| **JDK** | 21 (LTS) | Untuk menjalankan Gradle. |
| **Android SDK** | Platform 35 | "Android SDK Platform 15" versi stabil, dipasang lewat SDK Manager. |
| **Gradle Wrapper** | 8.9 | Sudah disertakan di `gradle/wrapper/`, jalankan lewat `.\gradlew.bat`. |

Catatan: `local.properties` berisi `sdk.dir` dan tidak di-commit. Kalau berkas ini belum ada, buat dengan isi:

```
sdk.dir=C\:\\Users\\<NamaPengguna>\\AppData\\Local\\Android\\Sdk
```

## Cara membangun APK dari PowerShell

Jalankan perintah dari folder root proyek. Arahkan `JAVA_HOME` ke JDK 21 bila belum ada di PATH:

```
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

APK debug hasil build ada di `app\build\outputs\apk\debug\app-debug.apk`.

Untuk build rilis bertanda tangan, signing dibaca dari `keystore.properties` lokal di root proyek. Contoh formatnya ada di `keystore.properties.example`. File aslinya dan file keystore tidak pernah ikut ter-commit.

## Cara memasang APK ke HP Android

Selain mengunduh dari halaman Releases, APK hasil build sendiri bisa dipasang dengan dua cara:

**Cara 1, lewat adb (kabel USB):**

1. Aktifkan Opsi Pengembang dan USB Debugging di HP.
2. Hubungkan HP ke komputer dan izinkan debugging saat diminta.
3. Jalankan dari PowerShell:

```
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**Cara 2, salin berkas manual:**

1. Salin berkas APK ke HP lewat kabel USB, Bluetooth, atau aplikasi berbagi berkas.
2. Di HP, buka berkas APK lewat aplikasi Berkas.
3. Izinkan "Pasang dari sumber tidak dikenal" bila diminta, lalu lanjutkan pemasangan.

## Data dan cadangan

ReadMate menyimpan katalog tautan, kategori, status baca, dan catatan di basis data lokal HP. File bacaan aslinya tidak disalin ke dalam app, jadi mencadangkan file bacaan cukup dilakukan seperti biasa dari folder asalnya. Menghapus ReadMate dari HP menghapus katalognya, tetapi file bacaan asli tetap aman di tempatnya.

## Struktur proyek

- `app/src/main/kotlin/com/tangtingtung/readmate/ui/` untuk layar, komponen, navigasi, dialog, menu, tema, dan viewmodel.
- `app/src/main/kotlin/com/tangtingtung/readmate/domain/` untuk model data.
- `app/src/main/kotlin/com/tangtingtung/readmate/data/` untuk basis data lokal, preferensi, dan akses file lewat Storage Access Framework.
- `app/src/main/res/` untuk ikon kategori, ikon launcher, font, dan teks Bahasa Indonesia serta English.
- `app/src/test/` untuk unit test.
- `images/` untuk banner README.
- `keystore.properties.example` contoh format signing rilis, isinya placeholder saja.

## Privasi

ReadMate offline sepenuhnya. Tidak ada akun, tidak ada iklan, tidak ada analytics, dan app tidak meminta izin internet maupun izin penyimpanan luas. File dipilih lewat pemilih berkas bawaan Android, dan ReadMate hanya menyimpan tautan ke file yang kamu pilih sendiri. Data tidak pernah keluar dari HP, kecuali saat kamu mengetuk Periksa pembaruan yang membuka halaman GitHub di browser.

## Catatan

ReadMate dibuat oleh Tangtingtung untuk belajar membuat app Android. Masih terus diperbaiki pelan-pelan.
