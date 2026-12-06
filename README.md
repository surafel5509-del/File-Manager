# XFile — Modern Android File Manager

**Fast. Modern. Powerful.** XFile is a complete, professional file manager for Android
built with Kotlin and Jetpack Compose (Material 3). Browse everything on your phone,
organise by category, compress archives, recover deleted files and free up space —
all in one beautifully designed app.

> **v1.1.0 “Pro Tools”** — Private Vault with PIN, Duplicate Finder, Apps Manager,
> ZIP browser, largest-folders analyzer, undo-delete, quick-access folders (SAF),
> group-by-date, EXIF/audio metadata in Properties, and cancellable operations.

---

## ✨ Features

### 📂 Browsing
- Internal storage, SD cards and USB drives — all volumes detected automatically
- Grid & list views (remembered), breadcrumb navigation, folders always sorted first
- 7 sort modes: name, date, size, type…
- Show/hide hidden files, pull up file details, thumbnails for photos, videos & PDFs
- Colour-coded icons for 14 file types (images, video, audio, PDF, docs, sheets,
  slides, archives, APKs, text, code, fonts…)

### 🗂️ Smart categories & home
- One-tap collections: Images, Videos, Audio, Documents, Downloads, APK Apps, Archives
- Storage donut chart with per-volume usage bars
- Recent files rail, favorites, quick tools (Trash, Storage Analyzer, Downloads)
- Powerful search across all volumes with instant results

### 🛠️ Tools
- Copy / cut / paste with progress **and cancel**, multi-select batch actions
- Rename, new folder, new file, copy-path action
- **Trash / recycle bin** — deleted items are recoverable, restorable or erasable,
  with an **Undo** action in the snackbar right after deleting
- **ZIP compress & extract** (with zip-slip protection) **plus a ZIP browser** —
  inspect archive contents and extract only the entries you pick
- Share single or multiple files, open with any app, install APKs
- Properties dialog with size, dates, permissions, **MD5 / SHA-256 checksums**,
  **EXIF photo details** (camera, ISO, GPS…) and **audio tags** (title/artist/album/bitrate)
- **Storage analyzer** — biggest files, **largest folders** + usage breakdown by category
- **🔐 Private Vault** — PIN-protected hidden folder (`.XFileVault`, excluded from
  Gallery/media apps) to hide sensitive files; change PIN or wipe the vault anytime
- **👯 Duplicate Finder** — groups files by size then verifies MD5 checksums,
  shows recoverable space and deletes true copies in bulk
- **📱 Apps Manager** — every installed app with icon, version and APK size;
  open, extract APK to `Download/XFileApps`, view app info or uninstall
- **📁 Quick-access folders** — grant any folder with the system picker (SAF) and
  pin it to Home for one-tap access
- **Group by date** in list view (Today / Yesterday / This week / This month / Older)

### 🖼️ Built-in viewers
- Image viewer: swipe pager, pinch zoom & pan, rotate **and save a rotated copy**,
  set wallpaper, share, delete
- Video player (Media3/ExoPlayer) with full controls
- Audio player with playlist, seek bar, previous/next
- Text/code viewer and a native PDF reader (page-by-page rendering)

### 🎨 Design & UX
- Material 3 with **Material You** dynamic colour (Android 12+), light/dark/system themes
- Electric-violet + teal XFile brand palette, rounded cards, haptic feedback
- First-run permission onboarding with limited-access fallback
- Progress overlays for long operations, snackbars, empty states everywhere

---

## 🚀 Get the APK

**Easiest way — GitHub Actions:**
Every push builds the app automatically. Open the
[Actions tab](https://github.com/surafel5509-del/File-Manager/actions),
open the latest run and download **XFile-debug-apk** (`app-debug.apk`).
Copy it to your phone and install (allow “install from unknown sources” when asked).

**Build it yourself:**

Requirements: Android Studio (Ladybug or newer) *or* JDK 17 + Android SDK 35.

```bash
git clone https://github.com/surafel5509-del/File-Manager.git
cd File-Manager
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # signed/unsigned release build
```

Or simply open the project folder in Android Studio and press **Run**.

---

## 🔐 Permissions (and why)

| Permission | Used for |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` | Browsing/copying files anywhere (Android 11+) |
| `READ_MEDIA_IMAGES/VIDEO/AUDIO` | Categories & recents on Android 13+ |
| `REQUEST_INSTALL_PACKAGES` | Installing APKs you tap in XFile |
| `SET_WALLPAPER` | “Set as wallpaper” in the image viewer |

XFile works without them too: media-only or limited mode still shows your
photos, videos and audio via the Android media library.

---

## 🏗️ Architecture

```
app/src/main/java/com/xfile/app/
├── MainActivity.kt            # entry point, edge-to-edge
├── data/
│   ├── Models.kt              # FileItem, categories, volumes, trash…
│   ├── FileRepository.kt      # engine: MediaStore, copy/move, ZIP, trash, search, hashing
│   ├── FileUtils.kt           # formatters, MIME/kind detection, thumbnail loader (LRU)
│   └── AppPreferences.kt      # settings & favorites (SharedPreferences + StateFlow)
├── viewmodel/
│   └── FileViewModel.kt       # single source of truth (MVVM, StateFlow)
└── ui/
    ├── XFileRoot.kt           # scaffold, tabs, overlays, permission gate, back handling
    ├── theme/Theme.kt         # Material 3 brand + dynamic colour
    ├── components/            # file rows/cards, dialogs, donut chart, empty states
    ├── screens/               # Home, Browse, Categories, Trash, Search, Analyzer, Settings
    └── viewers/               # Image, Video, Audio, Text, PDF viewers
```

**Stack:** Kotlin 2.0 · Jetpack Compose (BOM 2024.10) · Material 3 · Media3 ExoPlayer ·
Coroutines · minSdk 26 · targetSdk 35 · AGP 8.7 · Gradle 8.9 · JDK 17.
No backend, no ads, no tracking — everything runs on-device.

---

## 🗺️ Roadmap ideas

- Root / SAF browsing for restricted folders, cloud storage (Drive, Dropbox)
- In-app ZIP browsing without extracting, encrypted vault folder
- Duplicate finder, LAN file transfer, SMB/NAS support
- Widgets & shortcuts, tablet two-pane layout

---

Made with ❤️ for Android. Contributions and issues welcome!
