<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" alt="Sam Note Logo" width="110" height="110" />

# Sam Note

**An open-source Samsung Notes clone & reverse-engineered experience for Android, built with Jetpack Compose.**

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-orange)](https://developer.android.com/about/versions/nougat)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36-blue)](https://developer.android.com)

<br/>

[![Download APK](https://img.shields.io/badge/Download%20APK-v1.0-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/professionalmakbrand/SamNote/releases/download/v1.0/app-release.apk)

</div>

---

## 📥 Download & Install

Don't want to compile from source? Download the ready-to-use universal APK directly:

- 👉 **[Download Sam Note v1.0 APK](https://github.com/professionalmakbrand/SamNote/releases/download/v1.0/app-release.apk)** *(Android 7.0+ / All devices)*
- Open the downloaded `.apk` on your Android phone or tablet and allow **"Install from unknown sources"** if prompted.

---

## ✨ Overview

**Sam Note** is an open-source **Samsung Notes clone** built from the ground up in Kotlin and Jetpack Compose—designed to replicate and reverse-engineer the beloved Samsung Notes experience for any Android device. Whether you are jotting down quick ideas, sketching diagrams, annotating multi-page PDFs, or organizing study notes into color-coded folders, Sam Note brings the familiar Samsung Notes workflow—rich text, expressive stylus-first handwriting tools, Easy Writing Pad, and local persistence—into a clean Material 3 app.

---

## 🚀 Key Features

### 📝 Note-Taking & Organization
- **Custom Color-Coded Folders** — Organize notes into default folders (`Personal`, `Work`, `Study`, `Ideas`) or create, rename, and delete your own custom folders with custom colors.
- **Pin & Search** — Pin important notes to the top and search instantly across note titles and contents.
- **Multi-Page Notes & Paper Themes** — Add multiple pages to a note and choose from paper backgrounds including *White*, *Ivory*, *Soft Yellow*, *Soft Blue*, *Soft Pink*, and *Charcoal*.

### 🎨 Expressive Drawing & Handwriting
- **5 Pen Styles** — Switch between **Pen**, **Pencil**, **Calligraphy Pen**, **Fountain Pen**, and **Highlighter**, each with distinct stroke rendering.
- **Double-Tap Pen Settings** — Quickly adjust fine pen widths and colors right from the docked drawing toolbar.
- **Smart Shape Fitting & Smoothing** — Automatically refine rough hand-drawn shapes and smooth strokes (`Ramer-Douglas-Peucker` shape fitting).
- **Easy Writing Pad** — Dedicated zoomed handwriting pad for comfortable, precise note-taking, plus pen-to-text support.
- **Smooth Zoom & Pan** — Navigate large canvases effortlessly with aligned stroke coordinates.

### 📄 PDF Annotation & Image Attachments
- **PDF Import & Annotation** — Import multi-page PDF documents, render pages natively via Android `PdfRenderer`, and draw or write directly on top of them.
- **Image Backgrounds** — Attach images to note pages for visual reference or markup.

### 📤 Export & Share
- **Export as PDF or PNG** — Share individual pages as crisp PNG images or export entire multi-page notes (including annotations, text, and backgrounds) as size-preserved PDF documents via `FileProvider`.

---

## 🛠️ Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.2.10` |
| **UI Framework** | Jetpack Compose (BOM `2024.09.00`) + Material 3 |
| **Architecture** | MVVM (`AndroidViewModel` + `StateFlow`) |
| **Local Database** | Room (`2.8.4`) with `NoteEntity` & `NoteDao` |
| **Navigation** | Jetpack Navigation Compose (`2.7.3`) |
| **Image Loading** | Coil Compose (`2.4.0`) |
| **PDF Engine** | Android `PdfRenderer` & `PdfDocument` |
| **Build System** | Gradle Kotlin DSL (`AGP 9.2.1`, Java 11) |

---

## 📁 Project Structure

```text
SamNote/
├── app/
│   └── src/main/
│       ├── java/com/samnote/app/
│       │   ├── MainActivity.kt                  # App entry point, Compose UI, canvas & toolbars
│       │   ├── NotesViewModel.kt                # State management, folder & search logic
│       │   ├── DrawingUtils.kt                  # Stroke serialization, page metadata & text blocks
│       │   ├── ShareUtils.kt                    # PNG & multi-page PDF export/sharing
│       │   ├── data/local/entity/dao/db/
│       │   │   ├── NoteEntity.kt                # Room entity for notes, strokes & attachments
│       │   │   ├── NoteDao.kt                   # Database queries & CRUD operations
│       │   │   └── SamNoteDatabase.kt           # Room database singleton
│       │   └── ui/theme/                        # Material 3 colors, typography & theme
│       ├── res/                                 # App icons, strings, themes & FileProvider paths
│       └── AndroidManifest.xml
├── gradle/
│   └── libs.versions.toml                       # Version catalog
├── build.gradle.kts
└── settings.gradle.kts
```

---

## ⚙️ Getting Started

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 11** or higher
- **Android SDK** with API Level 36 (minimum supported device API: 24 / Android 7.0)

### Build & Run
1. **Clone the repository**
   ```bash
   git clone https://github.com/professionalmakbrand/SamNote.git
   cd SamNote
   ```
2. **Open in Android Studio**
   - Open the `SamNote` folder in Android Studio and let Gradle sync automatically.
3. **Or build from the command line**
   ```bash
   # Windows
   .\gradlew.bat assembleDebug

   # macOS / Linux
   ./gradlew assembleDebug
   ```
4. **Run on an emulator or physical device** using Android Studio's **Run** button (`Shift + F10`).

---

## 🤝 Contributing

Contributions, issues, and feature requests are welcome! Feel free to fork the repository and submit a pull request.

1. Fork the project
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m "feat: add amazing feature"`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## 📄 License

This project is open source. Check the repository for license details or add a `LICENSE` file if you plan to distribute it under a specific open-source license (e.g., MIT or Apache 2.0).
