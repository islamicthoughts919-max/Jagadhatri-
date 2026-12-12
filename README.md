# Telugu Serials (Android)

An Android companion app focused on official **ZEE5 Telugu TV serials and full episodes** (opening directly on *Jagadhatri*), featuring live episode filtering and a built-in **Brave-style Ad & Tracker Blocker (Shields)**.

## Features

- **Official ZEE5 Playback**: Streams directly from `https://www.zee5.com` with full login, cookie, DRM protected-media, and fullscreen video support—nothing official is broken or modified.
- **Brave-Style Shields (Ad & Tracker Blocker)**:
  - Network-level interception blocks third-party banner ads, popups, and analytics/tracking beacons while allowlisting official ZEE5 video streams and authentication.
  - **Standard** and **Aggressive** blocking modes plus cosmetic ad-slot hiding.
  - Live blocked request counter and per-page blocked domains panel right in the top bar.
- **Telugu Serials & Episodes Filter**:
  - Live read-only **Episodes** drawer filters full episodes from promos, teasers, clips, and non-Telugu serials.
  - Curated **Serials** hub for popular Zee Telugu serials with Telugu-focused ZEE5 search.
- **Saved & Resume**: Local preferences, filter controls, and episode bookmarks persisted via Jetpack DataStore.

---

## Automatic Android App Builds on GitHub

This repository is pre-configured with **GitHub Actions** (`.github/workflows/android-build.yml`).

### How to get your Android APK after syncing to GitHub
1. Push or sync this project to your GitHub repository (`main` or `master` branch).
2. GitHub Actions automatically runs **Build Android App (APK & AAB)**.
3. Once the workflow finishes (~2–3 minutes), download **`TeluguSerials-debug.apk`** from either:
   - **Releases** tab → `Telugu Serials — Latest Auto Build`, or
   - **Actions** tab → latest run → **Artifacts** → `TeluguSerials-Android-Build`.

### Optional: Signed Release APK & Google Play AAB
To also build signed release binaries automatically on GitHub, add these repository secrets under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded contents of your `.jks` upload keystore (with key alias `upload`).
- `STORE_PASSWORD`: Your keystore password.
- `KEY_PASSWORD`: Your key password.
