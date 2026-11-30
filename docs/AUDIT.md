# Alive Play: audit and phase status

Method: full read-through of every source file in the repository. **Nothing was compiled, run, profiled or tested on a device in this environment**, so every finding below comes from code review, and every "fixed" item still needs a real build to confirm. Unit tests were written but not executed here; the GitHub Actions run is the first execution.

## Findings

| File | Problem | Sev | Root cause | Fix | Test required |
|---|---|---|---|---|---|
| data/repo/FolderScanner.kt | Subtitles matched by file-name prefix, so `Movie 2.srt` attached to `Movie.mkv` | P1 | `startsWith(base)` | `SubtitleMatcher` (exact name, or language/tag suffix only). **Fixed** | SubtitleMatcherTest (written) |
| data/repo/FolderScanner.kt | `.xml` treated as TTML subtitle | P2 | Over-broad extension list | Removed. **Fixed** | review |
| data/repo/LibraryRepository.kt | "Next video" used plain title order: `E10` before `E2` | P1 | Lexicographic SQL order | Episode-aware queue + natural order. **Fixed** | EpisodeParserTest, NaturalOrderTest (written) |
| ui/player/PlayerScreen.kt | One generic error text; Retry restarted at 0 | P1 | No error model, no position kept | `ErrorMapper` (12 categories), last good position kept, bounded auto-retry (max 2, growing delay). **Fixed** | ErrorMapperTest (written); needs on-device test |
| data/db/AliveDatabase.kt | Version 1, no schema export, no migration path: any schema change would crash on update | P0 (for future updates) | Missing migration setup | v2 with real `MIGRATION_1_2`, schema export on. **Fixed** | Migration test **not written** (needs instrumented test + exported schema) |
| ui/* | `collectAsState` is not lifecycle-aware | P2 | API choice | `collectAsStateWithLifecycle`. **Fixed** | review |
| ui/library/LibraryScreen.kt | Showed "No videos" before the first DB result | P2 | Initial value was empty list | Loading state + skeleton. **Fixed** | UI test **not written** |
| ui/home/HomeViewModel.kt | Full rescan on every launch | P3 | No throttle | 60 s throttle (manual rescan forces). **Fixed** | review |
| data/net/* | New OkHttp client per request | P3 | No shared client | `NetClient` with shared pool. **Fixed** | review |
| ui/network | Plain `http://` connections gave no warning | P2 | UX gap | Warning in add dialog and list. Cleartext stays allowed because LAN servers need it. **Mitigated** | review |
| build.gradle.kts / CI | No tests, no lint, release unsigned | P2 | Missing setup | Unit-test and lint steps; signing from CI secrets; `apksigner verify` when signed. **Fixed** (needs a first run) | CI run |
| PlayerScreen.kt | Subtitle delay cannot be negative; no audio delay | P2 | Media3 has no subtitle/audio offset API | **Not fixed.** Positive delay only, documented | none possible |
| Library screens | Whole list loaded in memory, no paging | P2 | Simple Flow design | **Not fixed.** Fine for thousands of items, untested beyond that | large-library test |
| data/repo/FolderScanner.kt | Durations read one by one for SAF folders | P2 | MediaMetadataRetriever per file | **Not fixed.** MediaStore path gets durations free | perf test |
| release build | R8/minify off | P2 | Avoids missing-class build failures | **Not fixed**, needs a build-by-build keep-rule pass | release smoke test |
| security | XML parsing | ok | `XmlPullParser` does not resolve external entities | none needed | |
| security | Credentials in logs | ok | Passwords never logged; `AppLog` redacts anyway | AppLogTest (written) | |
| security | Updates | ok | The app only opens the download link; Android's installer checks the APK signature matches the installed app | No in-app installer, so no custom verification code | |

## Phase status (honest)

| Phase | Status |
|---|---|
| 1 Audit | Done (code review only) |
| 2 Build config | Done: tests, lint, signing, schema export. Unverified until first CI run |
| 3 State management | Partial: lifecycle-aware collection, loading state on Library only |
| 4 Player engine | Partial: error categories, bounded recovery, repeat one/all/shuffle, previous/next. Not done: audio delay, "original size" aspect |
| 5 Codecs / FFmpeg | Partial: diagnostics screen with real decoder/resolution/HDR data. **FFmpeg is not integrated** (needs a custom NDK build of the Media3 extension, LGPL obligations, per-ABI testing) |
| 6 Subtitles / audio | Partial: correct matching, position and outline settings. Not done: font family, negative delay, audio delay |
| 7 Scanning | Partial: MediaStore + SAF, throttle. Not done: cancellation UI, duplicate detection, partial-access handling |
| 8 Database | Partial: indices, migration. Not done: pagination, playlists, backup/restore, migration tests |
| 9 Network | Partial: shared client, connection test, WebDAV. Not done: SMB, FTP, SFTP, DLNA, subtitle discovery on servers |
| 10-12 Design / screens | Existing glass system kept. Not done: renamed component set, folder hierarchy, multi-select, series/season grouping, playlists, per-setting descriptions |
| 13 Animations | Existing set kept. Reduced-motion not handled |
| 14 Remote / accessibility | Same code as before, **never tested on a real remote**; no accessibility labels added |
| 15 Tests / CI | Unit tests written (not yet run). No instrumented, UI or performance tests |
