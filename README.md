# Alive Play

Android TV / Google TV video player. Kotlin, Jetpack Compose, AndroidX Media3 ExoPlayer, Room, DataStore, Hilt (MVVM).

## Status
All 10 steps are written. **Not yet compiled or run on a device**: the first GitHub Actions run is the first real compile check, and nothing in this list has been tested on a TV yet.

## Features
- Home with Continue Watching, Recently Played, All Videos; Movies / TV Shows (guessed from file names), Folders, Favorites, Network, Settings
- D-pad navigation everywhere, OK = select, long-press OK = context menu, media keys (play/pause, FF, rewind, next), volume keys
- Library from folders you pick with the Storage Access Framework (internal, USB, HDD, SD); background scanning; sort, search, grid/list; hide folders; favorites; thumbnails with disk cache
- Player: custom controls, 10 s (configurable 5-60 s) skip, speed 0.25-2.0x, resume, auto next, Fit/Fill/Zoom, rotate, audio track and subtitle selection, external subtitle loading, subtitle size/color/background, subtitle delay (later only, 0-10 s), info panel
- Subtitles: SRT, ASS/SSA, VTT, TTML, embedded tracks, automatic same-name sidecar detection
- Network: direct HTTP/HTTPS links and WebDAV browsing with basic auth (passwords encrypted with Android Keystore)
- Errors: unsupported codec, corrupted file, missing file / unplugged storage, network loss, audio-only failure, with Retry / Next / Back

## Not included (be aware)
- FTP and SMB: not implemented.
- AVI, WMV, OGV (Theora): Media3 has no built-in extractor; they need an FFmpeg extension that is not bundled.
- No software-decoder bundle: unsupported codecs (e.g. DTS/TrueHD, HEVC on old boxes) are reported, not forced.
- Subtitle delay cannot go negative (earlier).
- Seek preview is a time label, not a thumbnail.
- Folders are scanned recursively but shown flat (no sub-folder tree).
- minSdk 23 (Android 6): very old Fire TV sticks are not supported.

## Build
Push to GitHub: Actions builds debug and unsigned release APKs (see run artifacts).
Local: `gradle :app:assembleDebug` (Gradle 8.9, JDK 17).

## Release APK
Add a keystore and a `signingConfigs` block to `app/build.gradle.kts`, then `gradle :app:assembleRelease`. Unsigned release APKs cannot be installed.

## Layout
`app/src/main/java/com/aliveplay/tv/`: `data/` (db, repo, net, prefs), `domain/`, `player/` (ExoPlayer engine), `ui/` (home, library, folders, network, settings, player, components, theme, navigation), `di/`.
