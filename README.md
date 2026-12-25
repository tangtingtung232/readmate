![ReadMate](images/banner.png)

# ReadMate

[English](README.en.md)

ReadMate membantu merapikan file bacaan di HP Android. PDF, Word, video, dan file lain bisa dikelompokkan ke kategori buatan sendiri, lalu dibuka lagi dari satu tempat.

App ini offline. File asli tidak dipindah dan tidak disalin, ReadMate hanya menyimpan tautannya. Menghapus file dari daftar tidak menghapus file aslinya. Kalau file asli hilang atau berpindah, ReadMate menandainya dan kamu bisa menghubungkannya lagi.

## Yang bisa dilakukan

- Membuat kategori sendiri, lengkap dengan ikon pilihan
- Menandai file sebagai belum dibaca, sedang dibaca, atau selesai
- Menyimpan favorit, menyematkan file, dan menulis catatan
- Mencari judul dan catatan
- Melihat koleksi pintar seperti belum selesai dan sering dibuka
- Membuka file di app bawaan HP
- Memakai Bahasa Indonesia atau English

## Download

APK resmi bertanda tangan terbaru ada di [halaman Releases](https://github.com/tangtingtung232/readmate/releases/latest). Butuh Android 8.0 atau lebih baru.

## Membangun dari source

Butuh JDK 21 dan Android SDK 35.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

APK hasil build ada di `app/build/outputs/apk/debug/`.

## Catatan

ReadMate dibuat oleh Tangtingtung untuk belajar membuat app Android. Masih terus diperbaiki pelan-pelan.
