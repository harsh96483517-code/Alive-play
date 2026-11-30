# Alive Play

Android TV / Google TV video player. Kotlin, Jetpack Compose, AndroidX Media3 ExoPlayer, Room, DataStore, Hilt (MVVM).

**Status:** the code is written to the plan in `docs/AUDIT.md`, but nothing has been verified on a real TV. Read that file for what is done, partial, or not done.

## Features
- Home with Continue Watching, Recently Played, Recently Added, Favorites, All Videos; sidebar to Movies, TV Shows, Folders, Favorites, Network, Settings
- All device videos found automatically (MediaStore, needs the videos permission) plus folders you pick (SAF: USB, HDD, SD)
- Player: skip, speed 0.25-2x, resume, repeat off/one/all/shuffle, previous/next (episode-aware), Fit/Fill/Zoom, rotate, audio and subtitle tracks, external subtitles, subtitle size/colour/background/position/outline, positive subtitle delay, info panel
- Errors are classified (storage, permission, codec, decoder, network, login, corrupted, file missing, audio) with a plain explanation; transient errors retry automatically at most twice, keeping position
- Network: direct HTTP/HTTPS links and WebDAV with login (password encrypted with Android Keystore), connection test
- Settings: player, decoder, subtitles, audio, network, theme, storage, updates (GitHub Releases), developer, about

## Player controls
Controls are icons (with screen-reader descriptions). Volume and Brightness have their own panels. On phones/tablets brightness changes the real screen brightness; TVs ignore app brightness, so there the picture is dimmed with an overlay (use the TV's own settings for the backlight). Music and audio-only files show a wave that follows the real loudness. Music is found in folders you add with "Add folder"; the automatic device scan covers videos only.

## WebM
WebM (VP8, VP9, AV1 video; Opus, Vorbis audio; WebVTT subtitles) is read by the built-in Matroska extractor and is scanned from device storage, picked folders and WebDAV. Playback still depends on this device having a decoder for the codec inside: check Settings > Developer > Codec diagnostics (AV1 in particular is missing on many boxes).

## Not supported
FTP, SMB, SFTP, DLNA; AVI/WMV/OGV (no FFmpeg bundled); negative subtitle delay; audio delay; playlists; folder tree; multi-select. See `docs/AUDIT.md`.

## Permissions
- Videos (`READ_MEDIA_VIDEO` on Android 13+, `READ_EXTERNAL_STORAGE` up to 12): find your videos automatically. Optional; you can add folders by hand instead.
- Internet: network playback and the update check. No analytics.

## Build
- Needs JDK 17, Gradle 8.9. `gradle :app:assembleDebug`, tests: `gradle :app:testDebugUnitTest`
- GitHub Actions builds debug and release APKs, runs unit tests and lint, uploads artifacts
- minSdk 23 (Android 6)

## Release and updates
1. Create a keystore; add repository secrets `KEYSTORE_BASE64` (base64 of the .jks), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release APK is unsigned and not installable.
2. Raise `versionName` / `versionCode` in `app/build.gradle.kts`.
3. Push a tag such as `v1.1.1`. The workflow publishes a GitHub Release with the APK; when signing secrets exist it also verifies and attaches the signed release APK.
4. In the app: Settings > Updates > GitHub repository (`owner/repo`), then "Check for updates". The app opens the download link; Android's installer verifies the signature.

## Room schema
Schema JSON files are exported to `app/schemas/` on build. Commit them; migration tests need them.

## Layout
`data/` (db, repo, net, prefs), `domain/` (models, media parsing, errors), `player/`, `ui/`, `util/`, `di/`.
