# QuickNotes — Project Status & Handover Document
**Last Updated:** June 17, 2026
**App Name:** QuickNotes
**Current Version:** v1.0 (versionCode 1) — BUILD SUCCESSFUL
**APK Location:** `C:\QuickNotes\keystore\QuickNotes-v1.0-release.apk`
**Drive Backup:** `G:\My Drive\QuickNotes\QuickNotes-v1.0-release.apk`
**Package:** `com.quicknotes.app`
**Branch:** N/A (standalone project, not on GitHub yet)

---

## 1. What Is This App?

**QuickNotes** is a minimal Android sticky-note widget app built for zero-friction instant capture.

- Tap the home screen widget → transparent overlay appears instantly with keyboard ready
- No PIN, no lock, no encryption — designed for non-sensitive everyday notes
- The widget always shows the **last non-empty line** of the active note
- Auto-saves every 300ms debounce — **no Save button**
- Notes persist until explicitly swiped away in the Notes List
- Swipe left/right **or tap the trash icon** to delete a note

**Design philosophy:** Fewer taps = less friction = you will actually use it.

---

## 2. Project Structure

```
QuickNotes/
├── build.gradle                        <- root build file (AGP 8.2.2, repositories)
├── settings.gradle                     <- project name "QuickNotes"
├── gradle.properties                   <- org.gradle.jvmargs, AndroidX flags
├── gradlew / gradlew.bat
├── Instructions                        <- dev workflow rules
├── PROJECT_STATUS.md                   <- this file
├── gradle/wrapper/
│   ├── gradle-wrapper.properties       <- Gradle 8.7
│   └── gradle-wrapper.jar
├── keystore/
│   ├── quicknotes-release.jks          <- release keystore (50 years, alias QuickNotes)
│   ├── keystore.properties             <- signing credentials
│   ├── KEY_INFO.txt                    <- cert fingerprint + info (no secrets)
│   └── QuickNotes-v1.0-release.apk    <- latest signed APK (auto-copied on build)
└── app/
    ├── build.gradle                    <- minSdk 23, targetSdk 35, signingConfig release
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/quicknotes/app/
        │   ├── Note.java                    <- data model: id, text, createdAt, updatedAt
        │   ├── NoteStorage.java             <- SharedPreferences CRUD + fast text cache
        │   ├── NoteWidgetProvider.java      <- strip widget: last non-empty line preview
        │   ├── NoteIconWidgetProvider.java  <- 1x1 circular icon widget
        │   ├── BootReceiver.java            <- refreshes widgets after device reboot
        │   ├── QuickNoteActivity.java       <- overlay editor, auto-save, instant keyboard
        │   └── NotesListActivity.java       <- RecyclerView list, swipe+button delete, LAUNCHER
        └── res/
            ├── layout/
            │   ├── widget_note.xml           <- slim 4x1 strip widget layout
            │   ├── widget_icon.xml           <- 1x1 circular icon widget layout
            │   ├── activity_quick_note.xml   <- overlay editor (translucent, card at top)
            │   ├── activity_notes_list.xml   <- full notes list screen
            │   └── item_note.xml             <- single note row (CardView + delete button)
            ├── drawable/
            │   ├── widget_background.xml     <- light yellow rounded rect, border
            │   ├── widget_icon_background.xml<- pastel yellow circle, white ring
            │   ├── note_card_background.xml  <- soft cream, top corners 20dp
            │   ├── ic_launcher.xml           <- pastel yellow bg + dark brown lightning bolt
            │   ├── ic_bolt.xml               <- bolt icon for 1x1 widget center
            │   ├── ic_list.xml               <- list icon
            │   ├── ic_add.xml                <- add/new note icon
            │   ├── ic_close.xml              <- close/dismiss icon
            │   ├── ic_delete.xml             <- trash icon for note card delete button
            │   └── ic_arrow_back.xml         <- back arrow (notes list)
            ├── xml/
            │   ├── note_widget_info.xml      <- strip widget: 4x1, resizable h+v
            │   └── note_icon_widget_info.xml <- icon widget: 1x1, no resize
            └── values/
                ├── strings.xml               <- app_name, widget descriptions
                ├── colors.xml                <- soft warm yellow palette
                └── themes.xml                <- Theme.QuickNotes + .Overlay
```

---

## 3. Architecture & Key Decisions

### Data Layer — NoteStorage.java
- **Storage:** SharedPreferences (plain, no encryption)
- **Format:** JSON array under key "notes" in prefs file "really_quick_notes"
- **Active note:** Tracked by "active_note_id" pref key
- **Fast cache:** "active_note_text" stores active note text — getActiveNote() reads 2 strings (zero JSON parsing) on launch
- **Debounce save:** saveNoteText() updates only the text cache (fast). Full JSON via saveNote() on flush/pause
- **Sort:** getAllNotes() returns newest-first by updatedAt

NOTE: Prefs file name is "really_quick_notes" — intentionally NOT renamed (would wipe user notes on upgrade)

### UI Layer

| Screen | Class | Theme | Entry Point |
|--------|-------|-------|-------------|
| Notes List | NotesListActivity | Theme.QuickNotes | LAUNCHER (app icon) |
| Overlay Editor | QuickNoteActivity | Theme.QuickNotes.Overlay | Widget tap, row tap |
| Strip Widget | NoteWidgetProvider | RemoteViews | Home screen |
| Icon Widget | NoteIconWidgetProvider | RemoteViews | Home screen |

### Overlay Editor — QuickNoteActivity.java
- windowIsTranslucent=true, windowBackground=transparent, windowAnimationStyle=null
- taskAffinity="" + launchMode=singleInstance — isolated task
- excludeFromRecents=true
- Storage read BEFORE setContentView — active note ready on first frame
- Keyboard opens via onWindowFocusChanged — more reliable than post()
- onNewIntent override — reloads note text on every subsequent open (required by singleInstance)
- Single back gesture closes everything: keyboard hide animation fires finish() simultaneously
- Auto-save: TextWatcher 300ms debounce, widget refresh on every flushSave()

### Boot Receiver — BootReceiver.java
- Listens for ACTION_BOOT_COMPLETED
- Calls NoteWidgetProvider.refreshAll() so widget shows last note immediately after reboot

---

## 4. Build & Run

### Build release APK
```powershell
cd C:\QuickNotes
.\gradlew.bat assembleRelease
```
Output: `app\build\outputs\apk\release\QuickNotes-v1.0-release.apk`
Auto-copied to: `keystore\QuickNotes-v1.0-release.apk` and `G:\My Drive\QuickNotes\`

### Install on device
```powershell
adb install -r app\build\outputs\apk\release\QuickNotes-v1.0-release.apk
```

### Signing
- Keystore: keystore\quicknotes-release.jks
- Alias: QuickNotes
- Credentials: keystore\keystore.properties
- minifyEnabled false (R8 disabled — AGP 8.2.2 Windows bug)

---

## 5. Dependencies

| Library | Version | Purpose |
|---------|---------|---------|
| androidx.appcompat:appcompat | 1.6.1 | Base activity compat |
| com.google.android.material:material | 1.11.0 | Theme, CardView |
| androidx.recyclerview:recyclerview | 1.3.2 | Notes list |
| androidx.activity:activity | 1.8.2 | OnBackPressedDispatcher |
| androidx.cardview:cardview | 1.0.0 | item_note.xml card |
| androidx.core:core | 1.12.0 | WindowCompat, WindowInsetsCompat |

minSdk: 23 (Android 6.0) | targetSdk: 35

---

## 6. Color Palette — Soft Warm Yellow

| Token | Value | Used for |
|-------|-------|---------|
| amber | #FFD54F | Header bar, icon widget fill, borders |
| amber_dark | #F9A825 | Status bar, icon tints, delete button |
| note_warm | #FFFDE8 | Note cards |
| app_bg | #FFFFFF | App screen background |
| text_brown | #3A2800 | All text, icon tints |
| text_dark | #222222 | EditText write area |
| text_hint | #BBBBBB | Hint / date text |

---

## 7. Known Issues / Future Ideas

| # | Item | Priority |
|---|------|----------|
| 1 | R8 minification disabled — AGP 8.2.2 Windows bug | Medium — fix by upgrading AGP |
| 2 | No export/backup — notes lost if app uninstalled | Medium — plain-text export future |
| 3 | Dark mode not styled | Low |
| 4 | getAdapterPosition() deprecation warning in adapter | Low — cosmetic, works fine |

---

## 8. Version History

| Version | Date | Notes |
|---------|------|-------|
| v1.0 | June 16, 2026 | Initial build. Widget + overlay editor + notes list. Package: com.reallyquick.app |
| v1.0 | June 17, 2026 | Full rename to QuickNotes. Package: com.quicknotes.app. Two widgets. Soft warm yellow palette. Edge-to-edge. Single-gesture close. Fast text cache. Boot receiver. Delete button on cards. onNewIntent reload fix. Widget refresh on every save. |
