# AKATSUKI — Web + Android + License API

Source project for a license service and its admin/client interfaces. Intended only for software you own or are authorized to administer; it does not bypass a third-party activation server.

## Included
- FastAPI + SQLite API: referral registration, key generation, activation, device binding, expiry, revoke, admin stats.
- Responsive web admin panel.
- Android client source for license activation.
- Docker deployment files and Render blueprint.

## Deploy API
1. Push this folder to a private Git repository.
2. Deploy `backend/` as a Docker web service, or use `render.yaml`.
3. Set `AKATSUKI_ADMIN_TOKEN` to a long random secret in the host's environment settings. Never put it in the web page or Android app.
4. Attach persistent disk and set `AKATSUKI_DB=/data/akatsuki.db`.
5. Confirm `https://YOUR-API/` returns `{"service":"AKATSUKI License API","status":"online"}`.

## Web panel
1. Edit `web/config.js` and set `API_BASE` to the deployed HTTPS API URL.
2. Host `web/` as a static site (or test locally with `python -m http.server 5173`).
3. Enter the API admin token and press Connect.

## Android APK
1. Open `android/` in Android Studio with Android SDK 35.
2. In `MainActivity.kt`, replace `BASE_URL` with the deployed HTTPS API URL.
3. Sync Gradle, then Build > Build APK(s).
4. Install the generated debug APK for testing. For public release, create and protect your own signing key in Android Studio.

## Verified status
API behavior was previously tested with an isolated test database: health, admin auth, key generation, first-device activation, cross-device rejection, and referral registration. This environment does not have Android SDK/Gradle installed and cannot publish to an external hosting account, so no signed/installable APK or live public URL is claimed.

Before production: add rate limiting, strict CORS allowlist, backups, privacy notice, monitoring, and secure admin login/session handling.
