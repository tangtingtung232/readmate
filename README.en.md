![ReadMate](images/banner-en.svg)

# ReadMate

[Bahasa Indonesia](README.md)

ReadMate keeps reading files on an Android phone tidy. PDFs, Word documents, videos, and other files can be grouped into your own categories and opened again from one place.

The app works offline. Original files are not moved or copied, ReadMate only stores a link to each one. Removing a file from the list does not delete the original. If the original goes missing or moves, ReadMate flags it so you can relink it.

## What it does

- Create your own categories with a choice of icons
- Mark files as unread, reading, or finished
- Keep favorites, pin files, and write notes
- Search titles and notes
- Browse smart collections such as unfinished and frequently opened
- Open files in the phone's default app
- Use Bahasa Indonesia or English

## Download

The latest signed release APK is on the [Releases page](https://github.com/tangtingtung232/readmate/releases/latest). Android 8.0 or newer is required.

## Build from source

You need JDK 21 and Android SDK 35.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The built APK lands in `app/build/outputs/apk/debug/`.

## Note

ReadMate is made by Tangtingtung while learning to build Android apps. It is still being improved, bit by bit.
