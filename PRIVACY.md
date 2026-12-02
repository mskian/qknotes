# Privacy Policy for QKnotes

**Last updated:** December 2, 2026

**QKnotes** (`com.santhoshveer.qknotes`) is an open-source Nextcloud WebDAV client designed to keep your quotes, Tamil kavithai, and server credentials private and under your direct control.

## 1. Zero Developer Data Collection
* QKnotes does **not** operate any developer backend, tracking server, analytics service, advertising SDK, or telemetry framework.
* No personal information, usage statistics, device identifiers, or crash reports are ever transmitted to the developer or third parties.

## 2. Direct Nextcloud Storage & Zero Local Quote Caching
* QKnotes connects exclusively via **HTTPS** to the Nextcloud WebDAV server URL that you explicitly configure.
* Your quotes and kavithai are created, read, updated, and deleted directly inside your Nextcloud `/QKnotes` folder.
* QKnotes does **not** store, cache, or index your quotes or kavithai in any local SQLite database or on-device file. Loaded quotes reside solely in active volatile memory (RAM) during your session and are cleared when you disconnect, wipe app data, or close the app.

## 3. On-Device Credential Encryption
* Only your Nextcloud connection settings (HTTPS URL, username, and App Password / API Token) and UI appearance preferences are saved on your device so you do not have to re-enter them on every launch.
* Connection credentials are encrypted on-device using **Android Keystore AES-256-GCM** with Associated Authenticated Data (AAD), preferring StrongBox hardware security where available.
* Android cloud backups and automatic device-to-device transfers are explicitly disabled (`allowBackup="false"`).

## 4. Permissions Explained
* **`INTERNET`:** Required exclusively to communicate over HTTPS with your configured Nextcloud WebDAV server.
* **`ACCESS_NETWORK_STATE`:** Used solely to detect offline/online transitions, display the offline warning banner, and automatically restore Nextcloud synchronization when connectivity returns.

## 5. Deleting Your Data
* You can remove your encrypted credentials and clear all preferences and temporary cache at any time via **About → Clear App Data & Cache** or **Nextcloud → Disconnect**.
* Deleting local app data does **not** delete your remote JSON files stored inside Nextcloud `/QKnotes`.

## 6. Contact & Source Code
The complete source code is publicly auditable at [https://github.com/mskian/qknotes](https://github.com/mskian/qknotes). For privacy inquiries, please open an issue on the GitHub repository.
