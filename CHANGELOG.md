# Changelog

## 1.1.0
Added
- Icon-based player controls, Volume and Brightness panels, music wave for audio-only files, Music section
- WebM called out and covered by a unit test
- Automatic discovery of all device videos (MediaStore) with runtime permission
- GitHub Releases update checker, Developer screen with redacted debug log and library statistics
- Recently Added and Favorites rows on Home
- Repeat modes (off / one / all / shuffle), Previous button, episode-aware next/previous
- Error categories with explanation and suggestion; bounded automatic retry that keeps position
- Subtitle position and outline settings
- Connection test for saved network connections; warning for unencrypted http://
- Codec diagnostics: decoder names, resolution class, HDR, Media3 version, recent playback errors
- Unit tests, lint, signed release support and signature verification in CI

Fixed
- Subtitle files of other videos were attached by name prefix
- "Next episode" order (E10 before E2)
- Library showed an empty state before data loaded
- Room: schema version 2 with migration and exported schema

Known limitations: see docs/AUDIT.md
