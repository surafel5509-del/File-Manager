# Nova File Manager

A professional, modern, full-featured Android File Manager built with **Kotlin** and **Jetpack Compose**.

## Highlights

- **Modern UI / UX** — Material 3 (Material You) with dynamic color, light/dark/system themes, smooth animations, and a polished visual design.
- **Fast & Powerful** — Built with Kotlin coroutines, Flow-based MVVM, Repository pattern, and lazy Compose lists/grids for buttery-smooth scrolling even with thousands of files.
- **Full Toolset** — Browse internal storage & shared folders (Downloads, Documents, Images, Videos, Audio, APKs, Archives), search, recent files, favorites, multi-select, copy/move/delete/rename, new folder, file details, share, and storage usage breakdown.
- **Professional Architecture** — MVVM + Repository + Use-case style separation, ViewModel StateFlow UI state, clean dependency construction, Hilt-ready.
- **Android Best Practices** — Storage permissions, FileProvider for secure sharing, dataExtractionRules for backup, adaptive launcher icons, vector drawables, targetSdk 34 / minSdk 24.

## Project Structure

```
app/src/main/java/com/novafilemanager/
├── model/              # FileItem, FileType, StorageInfo, FileSizeFormatter
├── repository/         # FileRepository (all file-system operations)
├── viewmodel/          # FileViewModel, FileViewModelFactory, BrowserUiState, BrowserEvent
└── ui/
    ├── MainActivity.kt
    ├── NovaApp.kt                  # Compose Navigation host
    ├── NovaTheme.kt                # Material 3 theme
    └── screens/                    # Home, Browser, Recent, Search, Favorites, Settings, Details
app/src/main/res/
├── values/           # themes, colors, dimens, strings
├── drawable/         # launcher icons, splash
├── navigation/       # nav graph
└── xml/              # file provider paths, data extraction rules
```

## Build Requirements

- Android Studio (Hedgehog 2023.1.1 or newer recommended)
- Gradle 8.2
- Android Gradle Plugin 8.2.0
- Kotlin 1.9.22
- compileSdk / targetSdk 34, minSdk 24

## Build & Run

1. Open the project folder in **Android Studio**.
2. Wait for Gradle sync to complete.
3. Connect an Android device or start an emulator (API 24+).
4. Click **Run** (or `./gradlew installDebug`).

The app will request storage permission on first launch. Grant it to browse shared storage.

## Features at a Glance

| Area | Features |
|------|----------|
| Home | Storage overview (used/free/total), quick-access chips, recent files |
| Browser | Grid & List views, folders first sorting, pull-to-refresh style reload |
| Selection | Multi-select, select-all, copy / move / delete selected |
| Actions | New folder, rename, delete, share, file details |
| Search | Real-time search across files and folders |
| Settings | Theme (Light / Dark / System), sort by, show hidden files, about |
| Details | Name, path, size, type, dates, permissions |

## Tech Stack

- **Language:** Kotlin 1.9.22
- **UI:** Jetpack Compose + Material 3
- **Navigation:** Navigation Compose
- **Async:** Kotlin Coroutines + Flow
- **DI:** Constructor injection (Hilt-ready)
- **Min SDK:** 24 | **Target SDK:** 34

## License

MIT — build something awesome.
