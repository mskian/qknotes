# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `1.0.x` | Yes |

## Security Architecture

**QKnotes** applies defense-in-depth engineering practices for Android WebDAV communication and local credential protection:

* **Strict HTTPS-Only Transport:**
  * `android:usesCleartextTraffic="false"` in `AndroidManifest.xml` and `cleartextTrafficPermitted="false"` in `network_security_config.xml` block all unencrypted HTTP traffic and trust system root CAs only.
  * `NextcloudWebDavClient` validates the `https` scheme before opening `HttpsURLConnection` and sets `instanceFollowRedirects = false` to prevent downgrade redirects or credential leakage.
* **Hardened Android Keystore AES-256-GCM Vault:**
  * Nextcloud server URL, username, and App Password / API Token are encrypted on-device using `AES/GCM/NoPadding` (256-bit key, 96-bit random IV, 128-bit authentication tag).
  * Versioned `v2` envelopes bind Associated Authenticated Data (`v2:<packageName>:<alias>`) to prevent payload tampering or cross-context replay.
  * Prefers hardware StrongBox KeyMint on API 28+ with graceful fallback to TEE Android Keystore, zeroes temporary plaintext byte buffers in `finally` blocks, and self-heals cleanly on `AEADBadTagException` or invalidated keys.
  * Android Auto Backup and Device Transfer are disabled via `allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml`.
* **Zero Local Quote Persistence & Bounded RAM:**
  * `ActiveMemoryStore` holds active-session quotes exclusively in volatile RAM protected by a `ReentrantReadWriteLock`, enforcing strict entry count (`500`) and character (`1.5M`) limits and clearing memory on disconnect, wipe, and lifecycle teardown.
* **Input, XSS & Path-Traversal Validation:**
  * Two-pass sanitization and rejection of HTML tags, `<script>`/`<iframe>`/`<svg>` blocks, dangerous URI schemes (`javascript:`, `vbscript:`, `data:text/html`), inline event handlers, CSS expressions, Unicode BiDi override characters, and null/control characters.
  * Strict remote filename validation (`^[a-zA-Z0-9._-]{1,120}\.json$`) blocks directory traversal (`..`, `/`, `\`).
* **Server Protection & Lock Resilience:**
  * ETag-aware in-memory delta sync, bounded `Semaphore(2)` concurrency, polite request pacing, GZIP decoding, `1.5s` manual refresh debounce, and automatic backoff recovery for HTTP `423 Locked`, `429 Too Many Requests`, and `503 Service Unavailable`.
* **Release Build Hardening:**
  * R8 full mode (`android.enableR8.fullMode=true`), resource shrinking, aggressive ProGuard obfuscation, stripped `android.util.Log` calls, and mandatory release keystore enforcement on release builds.

## Reporting a Vulnerability

If you discover a security issue in **QKnotes**, please avoid disclosing it publicly before a fix is ready:

1. Report it privately using GitHub Security Advisories at [https://github.com/mskian/qknotes/security/advisories](https://github.com/mskian/qknotes/security/advisories).
2. Include clear reproduction steps, affected app version, Android version, and impact details.
