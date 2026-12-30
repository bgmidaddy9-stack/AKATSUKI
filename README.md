# AKATSUKI — License API, Admin Panel & Android Client

AKATSUKI currently contains a FastAPI license-management backend, a web admin panel, and a starter Android license client. **This is not the AKATSUKI game**; no game engine project, gameplay, assets, or game APK is included.

## Live service

- API: https://akatsuki-rn53.onrender.com
- Admin panel: https://akatsuki-rn53.onrender.com/panel
- Health check: https://akatsuki-rn53.onrender.com/healthz
- API documentation: https://akatsuki-rn53.onrender.com/docs

## Repository contents

- `main.py` — FastAPI registration, license activation, and admin API.
- `panel.html` — responsive admin dashboard.
- `android-client/` — Kotlin Android app for referral registration and license activation.
- `.github/workflows/android-apk.yml` — builds a debug APK and uploads it as a GitHub Actions artifact.
- `Dockerfile`, `requirements.txt` — backend container and Python dependencies.

## Admin panel

Open the Admin panel URL and sign in using the `AKATSUKI_ADMIN_TOKEN` environment variable configured on Render. The token is not stored in this repository and must never be committed to source control.

The panel supports:
- View user, license, and referral-code totals.
- View registered usernames, referral codes used, and registration times.
- Generate license keys with a label and validity period.
- View license status and device binding.
- Revoke a license by entering its original key.
- Create referral codes and enable or disable them.

## Android client

The Android client connects to the live API at `https://akatsuki-rn53.onrender.com`. It provides:
- Registration using a username and an active referral code.
- License activation using a license key.
- First-device binding using Android's device ID.

### Build and get the APK

1. Open the [GitHub Actions page](https://github.com/bgmidaddy9-stack/AKATSUKI/actions).
2. Select **Build AKATSUKI Android APK** and open the latest successful run.
3. Download the **AKATSUKI-debug-apk** artifact. GitHub may require you to be signed in.
4. Extract the ZIP and install `app-debug.apk` on an Android device. Because this is a debug build, Android may show an installation warning.

The APK is a test/debug build, not a Play Store release. A signed release build, privacy policy, and production testing are still required before public distribution.

## API endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/` | Basic service status |
| GET | `/healthz` | Health check |
| GET | `/panel` | Admin dashboard |
| POST | `/register` | Register a username using an active referral code |
| POST | `/activate` | Activate a license and bind it to the first device |
| GET | `/admin/summary` | Admin counts |
| GET | `/admin/users` | List registered users |
| GET/POST | `/admin/licenses` | List and generate licenses |
| POST | `/admin/licenses/revoke` | Revoke a license |
| GET/POST | `/admin/referrals` | List and create referral codes |
| POST | `/admin/referrals/toggle` | Enable or disable a referral code |

Admin endpoints require the `X-Admin-Token` request header.

## Deployment and data persistence

The Render service uses the repository root as its Docker context. Configure `AKATSUKI_ADMIN_TOKEN` in Render Environment settings.

**Important:** the current Render service is on the Free plan and has no persistent disk attached. SQLite data stored in the container filesystem can be lost when the service is redeployed or its instance is replaced. Do not use this deployment for important production user/license records until persistent storage or a managed database has been configured.

For persistent SQLite storage, attach a supported persistent disk mounted at `/data` and set `AKATSUKI_DB=/data/akatsuki.db`. Persistent disks may require a paid Render plan. Alternatively, migrate to managed PostgreSQL.

## Production checklist

- Keep `AKATSUKI_ADMIN_TOKEN` private; rotate it if exposed.
- Add rate limiting and stricter CORS rules before public onboarding.
- Configure persistent database storage and backups.
- Add monitoring and a privacy notice.
- Test registration, activation, expiry, device binding, referral disablement, and revocation.
- Build and test a signed Android release before distribution.
