# Camelot

## LightningOS: Material 3 Expressive

![Camelot screenshots](screenshots/camelot_screenshots.jpg)

This fork of the LineageOS PDF viewer has a Material 3 Expressive redesign and a home screen.

**Look**
- Material You colours that follow your wallpaper
- A slim floating pill bar at the top: back, document title, search and Open with
- A floating toolbar at the bottom: Share, Download, Go to page, Print and Reading mode
- Both bars slide away when you tap the page for full-screen reading

**Reading**
- Go to page: type a page number and jump straight there, even to pages you haven't scrolled to yet
- Reading modes: Day, Night (dark pages, light text) and Sepia (warm paper). Your choice is remembered

**Home screen**
- Camelot now has a launcher icon that opens to a home screen
- A large Open a PDF button
- Recent files with first-page thumbnails, page counts and when you last opened them
- Recent and Pinned tabs. Long-press a file to pin it or remove it from the list
- Files opened with Open a PDF stay available. PDFs opened from other apps (such as Chrome) may show greyed out later, because those apps only grant temporary access

**What's new**
- A changelog screen, opened from the button next to the title on the home screen
- It opens by itself once after each update
- To add a release, add a string array to `res/values/changelog.xml` and list it at the top of `RELEASES` in `ChangelogActivity.kt`

**Frosted glass**
- The glass button next to What's new on the home screen turns on a blurred, slowly drifting backdrop in your wallpaper colours behind frosted, translucent cards and buttons. In the viewer, the top and bottom bars turn to glass over the page. Remembered

**Crash reports**
- If Camelot crashes, the error is shown the next time it opens, with a Copy button, so it can be reported without adb

**Building**
- In the ROM tree: `m Camelot`
- For quick testing: `./gradlew :app:assembleDebug`. This builds a separate `org.lineageos.camelot.dev` app that installs alongside the system one

**Notes**
- Go to page and reading modes use internals of the bundled `androidx.pdf` 1.0.0-alpha08 library (see `app/src/main/java/androidx/pdf`). Keep rules for them are in `app/proguard-rules.pro`. Check these if the library is updated.
