![ReadMate](images/banner-en.svg)

# ReadMate

[Bahasa Indonesia](README.md) | English

[![Release](https://img.shields.io/github/v/release/tangtingtung232/readmate?label=release&color=2f7d4f)](https://github.com/tangtingtung232/readmate/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/tangtingtung232/readmate/total?label=downloads&color=1d4ed8)](https://github.com/tangtingtung232/readmate/releases)
![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?logo=kotlin&logoColor=white)

**ReadMate** keeps reading files on an Android phone tidy. PDFs, Word documents, videos, and other files can be grouped into your own categories and opened again from one place, without moving the original files anywhere.

The app works offline. Original files are not moved or copied, ReadMate only stores a link to each one. Removing a file from the list does not delete the original. If the original goes missing or moves, ReadMate flags it so you can relink it.

Built with **Kotlin + Jetpack Compose + Material 3**, with local data stored in Room.

- `applicationId` / `namespace`: `com.tangtingtung.readmate`
- `minSdk` 26, `compileSdk` 35, `targetSdk` 35
- Current version: 1.3

## Who it is for

ReadMate is for anyone whose reading files are scattered across phone folders: study material, work documents, ebooks, tutorial videos. Instead of moving files one by one, link them into ReadMate and group them your way. The originals stay where they are.

## Main features (v1.3)

### Your own categories

There are no forced built-in categories. You create your own, pick an icon from the 18 category icons provided, and each category shows as a chip with its name and a small icon beside it. Tap a chip to open that category.

### Reading status

Every file can be marked **unread**, **reading**, or **finished**. The summary at the top of Home shows the total, how many are being read, and how many are done.

### Favorites, pins, and notes

Important files can be favorited or pinned so they are easy to find again. Each file can also carry your own note, such as the last page you reached or something to remember.

### Search

Search files by title and note. Results filter the list as you type.

### Smart collections

Besides your own categories, smart collections fill themselves, such as unfinished files and frequently opened files. There is nothing to maintain, the contents follow your usage.

### File details

The detail page shows the file name, category, reading status, note, and the real file size read directly from the file. If the original can no longer be accessed, the size honestly shows as unknown and the file is flagged as missing so you can relink it.

### Opening files

ReadMate has no built-in reader. Tapping a file opens it in the phone's default app for that file type, for example a PDF in your favorite PDF reader and a video in the usual video player.

### Bahasa Indonesia and English

The interface is available in Bahasa Indonesia and English, chosen through a language picker with an OK button. The choice applies right away, with no need to reopen the app.

### Check for updates

In Settings, under About, a **Check for updates** row opens the latest GitHub Release page in the browser. The app itself stays offline, the browser loads the page.

## Download

The signed release APK is on the GitHub Releases page:

- **Latest release page:** https://github.com/tangtingtung232/readmate/releases/latest
- **File:** `ReadMate-v1.3.apk`
- Android 8.0 or newer is required.

### How to install

1. On your Android phone, open the release page above and download `ReadMate-v1.3.apk`.
2. Open the downloaded APK from the Files app.
3. If asked, allow "Install from unknown sources" for the app opening the APK, then continue the installation.

Because this APK is signed with the official release key, later updates install over the previous version and keep the data inside the app. If you previously installed a debug build, uninstall that one first before installing the official release.

## What you need to build

To build this app from source on a Windows computer, prepare:

| Tool | Version | Notes |
| --- | --- | --- |
| **JDK** | 21 (LTS) | Runs Gradle. |
| **Android SDK** | Platform 35 | The stable "Android SDK Platform 15", installed through SDK Manager. |
| **Gradle Wrapper** | 8.9 | Included in `gradle/wrapper/`, run it through `.\gradlew.bat`. |

Note: `local.properties` holds `sdk.dir` and is not committed. If the file does not exist yet, create it with:

```
sdk.dir=C\:\\Users\\<YourUserName>\\AppData\\Local\\Android\\Sdk
```

## Building the APK from PowerShell

Run these from the project root folder. Point `JAVA_HOME` at JDK 21 if it is not on your PATH:

```
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

The debug APK lands in `app\build\outputs\apk\debug\app-debug.apk`.

For a signed release build, signing is read from a local `keystore.properties` file in the project root. See `keystore.properties.example` for the format. The real file and the keystore are never committed.

## Installing the APK on an Android phone

Besides downloading from the Releases page, a self-built APK can be installed two ways:

**Option 1, with adb (USB cable):**

1. Enable Developer options and USB debugging on the phone.
2. Connect the phone to the computer and allow debugging when asked.
3. Run from PowerShell:

```
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**Option 2, copy the file manually:**

1. Copy the APK to the phone over USB, Bluetooth, or a file sharing app.
2. On the phone, open the APK from the Files app.
3. Allow "Install from unknown sources" if asked, then continue the installation.

## Data and backups

ReadMate stores the link catalog, categories, reading status, and notes in a local database on the phone. The reading files themselves are not copied into the app, so backing them up works as usual from their original folders. Removing ReadMate from the phone deletes its catalog, while the original reading files stay safe where they are.

## Project structure

- `app/src/main/kotlin/com/tangtingtung/readmate/ui/` for screens, components, navigation, dialogs, menus, theme, and viewmodels.
- `app/src/main/kotlin/com/tangtingtung/readmate/domain/` for data models.
- `app/src/main/kotlin/com/tangtingtung/readmate/data/` for the local database, preferences, and file access through the Storage Access Framework.
- `app/src/main/res/` for category icons, launcher icons, fonts, and Bahasa Indonesia and English strings.
- `app/src/test/` for unit tests.
- `images/` for the README banners.
- `keystore.properties.example` shows the release signing format with placeholder values only.

## Privacy

ReadMate is fully offline. No account, no ads, no analytics, and the app asks for neither internet permission nor broad storage permission. Files are picked through the Android system file picker, and ReadMate only stores links to files you picked yourself. Data never leaves the phone, except when you tap Check for updates, which opens the GitHub page in the browser.

## Note

ReadMate is made by Tangtingtung while learning to build Android apps. It is still being improved, bit by bit.
