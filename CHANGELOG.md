# Changelog

All notable changes to **QKnotes** are documented in this file.

## [1.0.0] - 2026-12-02

### Added
* **Live Nextcloud WebDAV Integration (`/QKnotes`):**
  * Full HTTPS WebDAV create, read, update, and delete workflow storing each quote/kavithai as a UTF-8 JSON entry inside Nextcloud `/QKnotes`.
  * Automatic `/QKnotes` folder discovery and creation via `PROPFIND` + `MKCOL`.
  * ETag-aware in-memory delta synchronization (`<d:getetag/>`), GZIP decoding, bounded concurrency (`Semaphore(2)`), polite request pacing, and HTTP `423`/`429`/`503` recovery.
* **Home Feed & Expressive Modal Reader:**
  * Paginated list displaying 10 items per page with compact number formatting, category filter chips, summary metrics bar, and manual refresh control.
  * Smart 140-character preview rule with Tamil/Unicode grapheme-safe boundary slicing (`View` for `<= 140` chars, `View Full` for `> 140` chars).
  * Smooth in-window Material 3 Expressive full-text reading modal with text selection, copy, native Android share, edit shortcut, and 0%-idle-CPU scroll progress bar.
* **Composer & IME-Adapted Editor:**
  * Multiline Tamil and English composer and edit overlay with 1K (1,000-character) validation, Material 3 Expressive category dropdown (17 curated categories), and Material 3 Date Picker.
  * In-window IME-aware Edit overlay with pinned header/footer, keyboard-adapted text field height, and one-tap Hide Keyboard control.
* **Security, Privacy & Network Resilience:**
  * Hardened Android Keystore AES-256-GCM (`v2` AAD, StrongBox/TEE) credential vault with zero local quote caching and thread-safe `ActiveMemoryStore`.
  * Strict HTTPS-only network security config, multi-pass XSS/path-traversal validation, and Privacy Mode toggle in About to mask Nextcloud URL, username, token, and folder path.
  * Real-time `ConnectivityObserver` offline warning banner, 3-second auto-dismissing warnings/errors/snackbars, and automatic reconnection sync.
* **Material 3 Expressive UI & Themes:**
  * Refined System, Light, Obsidian Dark, AMOLED Black, and Android 12+ Wallpaper Dynamic palettes with smooth 260 ms cross-token theme animations.
  * Material 3 Expressive morphing Loading Indicator, Wavy Linear Progress Bars, and high-contrast `ExpressiveLoadingButton`.
  * Targeted Android 16 (SDK 36) with R8 full-mode obfuscation, resource shrinking, and mandatory release signing.
