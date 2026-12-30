# AKATSUKI — License API & Admin Panel

AKATSUKI is a FastAPI service with a mobile-friendly web admin panel for managing referral codes and software licenses.

## Live service

- API: https://akatsuki-rn53.onrender.com
- Admin panel: https://akatsuki-rn53.onrender.com/panel
- Health check: https://akatsuki-rn53.onrender.com/healthz
- API documentation: https://akatsuki-rn53.onrender.com/docs

## Current repository contents

- `main.py` — FastAPI API, SQLite database setup, registration, activation, and admin endpoints.
- `panel.html` — responsive AKATSUKI admin dashboard.
- `Dockerfile` — container build and Uvicorn startup.
- `requirements.txt` — Python dependencies.
- `render.yaml` — an infrastructure Blueprint template; review its settings and any disk/plan costs before applying it.

There is currently no Android APK or Android project in this repository. The deployed work is the web API and admin panel only.

## Admin panel

Open the Admin panel URL and sign in with the `AKATSUKI_ADMIN_TOKEN` environment variable configured on the Render service. The token is not stored in this repository and must never be committed to source control.

The panel supports:
- View user, license, and referral-code totals.\n- View registered usernames, the referral code used, and registration time.
- Generate license keys with a label and validity period.
- View license status and device binding.
- Revoke a license by entering its original key.
- Create referral codes and enable/disable them.

## API endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/` | Basic service status |
| GET | `/healthz` | Health check |
| GET | `/panel` | Admin dashboard |
| POST | `/register` | Register a username using an active referral code |
| POST | `/activate` | Activate a license and bind it to the first device |
| GET | `/admin/summary` | Admin counts |
| GET | `/admin/users` | List registered users in the admin panel |\n| GET/POST | `/admin/licenses` | List and generate licenses |
| POST | `/admin/licenses/revoke` | Revoke a license |
| GET/POST | `/admin/referrals` | List and create referral codes |
| POST | `/admin/referrals/toggle` | Enable or disable a referral code |

Admin endpoints require the `X-Admin-Token` request header.

## Deployment and data persistence

The current Render service uses the repository root as its Docker context. Configure `AKATSUKI_ADMIN_TOKEN` in Render Environment settings.

**Important:** the currently deployed Render service is on the Free plan and has no persistent disk attached. SQLite data stored in the container filesystem can be lost when the service is redeployed or its instance is replaced. Do not use this deployment for important production user/license records until persistent storage or a managed database has been configured.

For a persistent SQLite deployment, attach a supported persistent disk mounted at `/data` and set `AKATSUKI_DB=/data/akatsuki.db`. Persistent disks may require a paid Render plan. Alternatively, migrate the database to a managed PostgreSQL service.

## Security and production checklist

- Keep `AKATSUKI_ADMIN_TOKEN` private; rotate it if it is exposed.
- Add rate limiting and stricter CORS rules before exposing registration/activation publicly.
- Configure persistent database storage and backups.
- Add monitoring and a privacy notice before real users are onboarded.
- Test registration, activation, expiry, device binding, referral disablement, and revocation before production use.
