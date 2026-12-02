# QKnotes

[![QKnotes Android Build Test](https://github.com/mskian/qknotes/actions/workflows/android-build-test.yml/badge.svg)](https://github.com/mskian/qknotes/actions/workflows/android-build-test.yml)  

Write, organize & sync quotes and Tamil kavithai live on Nextcloud via WebDAV.

**QKnotes** (`com.santhoshveer.qknotes`) is a lightweight, privacy-focused native Android application built with Kotlin, Jetpack Compose, and Material 3 Expressive design for writing, browsing, editing, and syncing quotes and Tamil kavithai directly with your own Nextcloud server over HTTPS WebDAV — with zero local quote caching.

**Repository:** [https://github.com/mskian/qknotes](https://github.com/mskian/qknotes)

---

## Screenshots

| Home (Sync List) | Home (Synced List) | Add | Edit |
| :--: | :--: | :--: | :--: |
| <img src="screenshots/1.jpg" width="200" alt="Home (Sync List)"> | <img src="screenshots/2.jpg" width="200" alt="Home (Synced List)"> | <img src="screenshots/3.jpg" width="200" alt="Add"> | <img src="screenshots/4.jpg" width="200" alt="Edit"> |

---

## About the App

Many note-taking apps store personal quotes on third-party clouds, bundle ads or analytics, or keep stale local caches out of sync. **QKnotes** takes a minimalist Nextcloud-first approach:

* Acts as a dedicated Nextcloud WebDAV companion focused exclusively on writing and organizing quotes and Tamil kavithai.
* Stores every entry as a clean UTF-8 JSON file inside your Nextcloud `/QKnotes` folder (`/remote.php/dav/files/<username>/QKnotes/`).
* Holds entries strictly in validated active memory while using the app — **never caching or storing quotes locally on disk**.
* Uses ETag-aware in-memory delta sync, GZIP compression, and bounded concurrency to stay fast while keeping your Nextcloud server light and responsive.

---

## Features

### Home
* Paginated live feed displaying **10 quotes/kavithai per page** with compact number formatting (`1K`, `1.2K`, etc.) for total counts, categories, and page indicators.
* Category filter chips with compact counts and a live summary metrics bar.
* Smart **140-character preview rule**: entries up to 140 characters render completely; longer entries slice safely on Unicode/Tamil grapheme boundaries with `...` and display a **View Full** button.
* Dedicated **View** button opens a smooth, non-hanging Material 3 Expressive reading overlay displaying full uncut multiline text with text selection, copy, native Android share, edit, and a reading scroll progress indicator.
* Manual **Refresh** action with live Material 3 Expressive loading and wavy progress indicators, plus automatic reconnection sync when internet returns after going offline.

### Add & Edit
* Responsive multiline composer supporting Tamil and English Unicode up to **1K (1,000) characters** in both Add and Edit.
* Clean Material 3 Expressive category dropdown featuring 17 curated categories: `Life`, `Motivation`, `Love`, `Kadhal`, `Attitude`, `Sad`, `Funny`, `Reality`, `Thathuvam`, `Wishes`, `Spiritual`, `Personal`, `Nature`, `Philosophy`, `Rain`, `Goals`, and `Inspirational`.
* Material 3 Date Picker and keyboard-adapted Edit overlay with pinned header/footer controls and one-tap Hide Keyboard support.
* Real-time Nextcloud WebDAV create, update, and delete with automatic HTTP `423 Locked` recovery and backoff handling.

### Nextcloud
* Center-fit HTTPS WebDAV configuration supporting base Nextcloud URLs (`https://cloud.example.com`) or full `/remote.php/dav/files/<user>` endpoints.
* Auto-creates the `/QKnotes` folder via `MKCOL` upon verification.
* Dynamic connection status banner (`Connected & Verified`, `Connecting`, `Offline`, `Error`, `Not Connected`) with adaptive action buttons, manual **Sync Now**, and **Disconnect**.
* Optional **Privacy Mode** toggle (in About) to mask the server URL, username, API token, and target folder path on screen.

### About & Themes
* Material 3 Expressive theme switcher with smooth color transitions across **System**, **Light**, **Obsidian Dark**, **AMOLED Black**, and **Android 12+ Wallpaper Dynamic Colors**.
* **Connection Privacy** toggle to hide Nextcloud details on the Nextcloud tab.
* **Clear App Data & Cache** control to wipe encrypted credentials, Android Keystore keys, preferences, and temporary cache in one step.

---

## Setup (Nextcloud WebDAV)

1. Log in to your Nextcloud web interface over **HTTPS**.
2. Go to **Personal Settings → Security → Devices & sessions**.
3. Enter an app name (for example, `QKnotes Android`) and click **Create new app password**.
4. Open **QKnotes** on your Android device and navigate to the **Nextcloud** tab.
5. Enter:
   * **Nextcloud HTTPS URL:** `https://your-nextcloud-domain.com`
   * **Nextcloud Username:** your Nextcloud username
   * **App Password / API Token:** the generated Nextcloud App Password
6. Tap **Connect & Verify Storage**. QKnotes will verify HTTPS WebDAV access, create `/QKnotes` if needed, and load your quotes live.

---

## Usage

1. **Create:** Open the **Add** tab, write your multiline quote or kavithai (up to 1K characters), choose a category from the dropdown, pick a date, and tap **Save & Sync to Nextcloud**.
2. **Browse & Filter:** Use the **Home** tab to filter by category, step through 10-item pages, or tap the top-right **Refresh** icon to sync changes.
3. **Read & Share:** Tap **View** / **View Full** to read the complete text in the modal overlay, copy to clipboard, or share using Android's native share sheet.
4. **Edit & Delete:** Tap the edit or delete icon on any card to update or remove the entry directly on Nextcloud.

---

## Build from Source

### Prerequisites
* **Java:** JDK 21 (Temurin recommended)
* **Gradle:** 9.6.0
* **Android SDK:** Compile SDK 36 / Target SDK 36 / Build Tools 36.0.0

### Compile & Lint (Test Build)
```bash
git clone https://github.com/mskian/qknotes.git
cd qknotes
gradle --no-daemon compileDebugKotlin compileReleaseKotlin lintDebug
```

### Build Signed Release APK / AAB
Release builds require a valid signing keystore and refuse to fall back to debug signing. Provide credentials via environment variables or a local `keystore.properties` file (ignored by Git):

```bash
export ANDROID_KEYSTORE_FILE="/path/to/release.jks"
export ANDROID_KEYSTORE_PASSWORD="your-keystore-password"
export ANDROID_KEY_ALIAS="your-key-alias"
export ANDROID_KEY_PASSWORD="your-key-password"

# Build R8-minified signed Release APK
gradle --no-daemon assembleRelease

# Or build signed Android App Bundle (AAB) for Google Play
gradle --no-daemon bundleRelease
```

---

## Technical Details

| Property | Value |
| :--- | :--- |
| **App Name** | QKnotes |
| **Package Name** | `com.santhoshveer.qknotes` |
| **Version** | `1.0.0` (`versionCode 1`) |
| **Min SDK** | Android 8.0 (API 26) |
| **Compile / Target SDK** | Android 16 (API 36) |
| **Language & UI** | Kotlin 2.4.20, Jetpack Compose (BOM 2026.04.01), Material 3 Expressive |
| **Build System** | AGP 9.5.0, Gradle 9.6.0, R8 Full Mode + Resource Shrinking |
| **Permissions** | `INTERNET`, `ACCESS_NETWORK_STATE` |
| **Local Quote Storage** | None (validated active RAM only) |

---

## Privacy

QKnotes is built with strict privacy defaults:

* **Zero local quote caching:** Quotes and kavithai are streamed live from your Nextcloud `/QKnotes` folder and cleared when the app closes or disconnects.
* **No tracking:** Zero ads, analytics, crash reporters, or third-party servers.
* **Backups disabled:** `allowBackup="false"` with explicit cloud-backup and device-transfer exclusions.

See [PRIVACY.md](PRIVACY.md) for the complete privacy policy.

---

## Security

* **HTTPS-Only Transport:** Cleartext HTTP is blocked at both manifest (`usesCleartextTraffic="false"`) and `network_security_config.xml` levels, with non-HTTPS redirects disabled.
* **Encrypted Credentials:** Nextcloud URL, username, and App Password are encrypted on-device using hardware-backed Android Keystore **AES-256-GCM** with versioned Associated Authenticated Data (`v2` AAD) and StrongBox/TEE support.
* **Input Hardening:** Multi-pass XSS, script, HTML, BiDi override, and filename traversal validation on all inputs and remote payloads.

See [SECURITY.md](SECURITY.md) for full security details and vulnerability reporting instructions.

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for full details.
