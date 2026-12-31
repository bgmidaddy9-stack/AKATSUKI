import os, sqlite3, secrets, hashlib, time, hmac
try:
    import psycopg
except ImportError:
    psycopg = None
from contextlib import contextmanager
from pathlib import Path
from datetime import datetime, timezone
from fastapi import FastAPI, Header, HTTPException
from fastapi.responses import FileResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field, field_validator

DATABASE_URL = os.getenv("DATABASE_URL", "").strip()
DB = os.getenv("AKATSUKI_DB", "akatsuki.db")
TOKEN = os.getenv("AKATSUKI_ADMIN_TOKEN", "")
app = FastAPI(title="AKATSUKI License API", version="1.1.0")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["GET", "POST", "OPTIONS"], allow_headers=["Content-Type", "X-Admin-Token", "Authorization"])
DB_INTEGRITY_ERROR = sqlite3.IntegrityError

class HybridRow(dict):
    def __getitem__(self, key):
        if isinstance(key, int):
            return list(self.values())[key]
        return super().__getitem__(key)

def hybrid_row(cursor):
    if cursor.description is None:
        return lambda values: values
    names = [column.name for column in cursor.description]
    def make_row(values):
        return HybridRow(zip(names, values))
    return make_row

class PostgresCompat:
    def __init__(self, raw):
        self.raw = raw
    def execute(self, sql, params=()):
        return self.raw.execute(sql.replace("?", "%s"), params or ())

@contextmanager
def conn():
    if DATABASE_URL:
        if psycopg is None:
            raise RuntimeError("psycopg is required when DATABASE_URL is configured")
        raw = psycopg.connect(DATABASE_URL, row_factory=hybrid_row, connect_timeout=15)
        try:
            yield PostgresCompat(raw)
            raw.commit()
        except Exception:
            raw.rollback()
            raise
        finally:
            raw.close()
    else:
        c = sqlite3.connect(DB, timeout=30)
        c.row_factory = sqlite3.Row
        c.execute("PRAGMA busy_timeout=30000")
        try:
            yield c
            c.commit()
        except Exception:
            c.rollback()
            raise
        finally:
            c.close()


def now():
    return int(time.time())

def digest(value):
    return hashlib.sha256(value.encode()).hexdigest()

def check(token):
    if not TOKEN or not secrets.compare_digest(token or "", TOKEN):
        raise HTTPException(401, "Admin authentication failed")

if DATABASE_URL:
    DB_INTEGRITY_ERROR = psycopg.IntegrityError
    with conn() as c:
        c.execute("""CREATE TABLE IF NOT EXISTS users(
            id BIGSERIAL PRIMARY KEY, username TEXT UNIQUE, referral TEXT, created BIGINT,
            password_hash TEXT, is_active INTEGER NOT NULL DEFAULT 1
        )""")
        c.execute("""CREATE TABLE IF NOT EXISTS referrals(
            code TEXT PRIMARY KEY, active INTEGER DEFAULT 1
        )""")
        c.execute("""CREATE TABLE IF NOT EXISTS licenses(
            key_hash TEXT PRIMARY KEY, label TEXT, days INTEGER, created BIGINT, expires BIGINT,
            device_id TEXT, status TEXT, duration_hours INTEGER NOT NULL DEFAULT 720,
            owner_username TEXT
        )""")
        c.execute("ALTER TABLE users ADD COLUMN IF NOT EXISTS password_hash TEXT")
        c.execute("ALTER TABLE users ADD COLUMN IF NOT EXISTS is_active INTEGER NOT NULL DEFAULT 1")
        c.execute("ALTER TABLE licenses ADD COLUMN IF NOT EXISTS duration_hours INTEGER NOT NULL DEFAULT 720")
        c.execute("ALTER TABLE licenses ADD COLUMN IF NOT EXISTS owner_username TEXT")
        c.execute("INSERT INTO referrals(code, active) VALUES('AKATSUKI-START',1) ON CONFLICT(code) DO NOTHING")
        c.execute("""CREATE TABLE IF NOT EXISTS sessions(
            token_hash TEXT PRIMARY KEY, username TEXT NOT NULL, expires BIGINT NOT NULL
        )""")
else:
    with conn() as c:
        c.executescript("""
        CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY, username TEXT UNIQUE, referral TEXT, created INTEGER);
        CREATE TABLE IF NOT EXISTS referrals(code TEXT PRIMARY KEY, active INTEGER DEFAULT 1);
        CREATE TABLE IF NOT EXISTS licenses(key_hash TEXT PRIMARY KEY, label TEXT, days INTEGER, created INTEGER, expires INTEGER, device_id TEXT, status TEXT);
        """)
        license_columns = {row["name"] for row in c.execute("PRAGMA table_info(licenses)").fetchall()}
        if "duration_hours" not in license_columns:
            c.execute("ALTER TABLE licenses ADD COLUMN duration_hours INTEGER NOT NULL DEFAULT 720")
        c.execute("INSERT OR IGNORE INTO referrals VALUES('AKATSUKI-START',1)")
        user_cols = {row["name"] for row in c.execute("PRAGMA table_info(users)").fetchall()}
        if "password_hash" not in user_cols:
            c.execute("ALTER TABLE users ADD COLUMN password_hash TEXT")
        if "is_active" not in user_cols:
            c.execute("ALTER TABLE users ADD COLUMN is_active INTEGER NOT NULL DEFAULT 1")
        lic_cols = {row["name"] for row in c.execute("PRAGMA table_info(licenses)").fetchall()}
        if "owner_username" not in lic_cols:
            c.execute("ALTER TABLE licenses ADD COLUMN owner_username TEXT")
        c.execute("CREATE TABLE IF NOT EXISTS sessions(token_hash TEXT PRIMARY KEY, username TEXT NOT NULL, expires INTEGER NOT NULL)")
    

class Registration(BaseModel):
    username: str = Field(min_length=3, max_length=40, pattern=r"^[A-Za-z0-9_.-]+$")
    referral_code: str = Field(min_length=4, max_length=80)

    @field_validator("username", "referral_code", mode="before")
    @classmethod
    def trim_values(cls, value):
        return value.strip() if isinstance(value, str) else value

    @field_validator("referral_code")
    @classmethod
    def uppercase_code(cls, value):
        return value.upper()

class Generate(BaseModel):
    label: str = Field(default="30-day license", min_length=1, max_length=80)
    duration_hours: int = Field(default=720, ge=0, le=8760)

    @field_validator("duration_hours")
    @classmethod
    def allowed_duration(cls, value):
        if value not in (0, 5, 12, 24, 168, 720):
            raise ValueError("Choose 5 hours, 12 hours, 1 day, 7 days, 30 days, or lifetime")
        return value

class Activation(BaseModel):
    license_key: str = Field(min_length=10, max_length=100)
    device_id: str = Field(min_length=4, max_length=160)

class ReferralCreate(BaseModel):
    code: str = Field(default="", max_length=80)

class ReferralToggle(BaseModel):
    code: str
    active: bool

class UserToggle(BaseModel):
    username: str
    active: bool

@app.get("/")
def home():
    return FileResponse(str(Path(__file__).with_name("user.html")))


@app.get("/healthz")
def healthz():
    return {"status": "ok", "service": "AKATSUKI"}

@app.get("/panel")
def panel():
    return FileResponse(str(Path(__file__).with_name("panel.html")))

@app.post("/register")
def register(x: Registration):
    with conn() as c:
        referral = c.execute("SELECT active FROM referrals WHERE code=?", (x.referral_code,)).fetchone()
        if not referral or not referral["active"]:
            raise HTTPException(403, "Invalid or disabled referral code")
        try:
            c.execute("INSERT INTO users(username,referral,created) VALUES(?,?,?)", (x.username, x.referral_code, now()))
        except DB_INTEGRITY_ERROR:
            raise HTTPException(409, "Username already exists")
    return {"ok": True, "username": x.username}

@app.post("/activate")
def activate(x: Activation):
    key_hash = digest(x.license_key.strip())
    with conn() as c:
        license_row = c.execute("SELECT * FROM licenses WHERE key_hash=?", (key_hash,)).fetchone()
        if not license_row or license_row["status"] != "active":
            raise HTTPException(403, "Invalid or revoked license")
        if license_row["expires"] and license_row["expires"] < now():
            raise HTTPException(403, "License expired")
        if license_row["device_id"] and license_row["device_id"] != x.device_id:
            raise HTTPException(403, "License is already bound to another device")
        if not license_row["device_id"]:
            c.execute("UPDATE licenses SET device_id=? WHERE key_hash=?", (x.device_id, key_hash))
        return {"ok": True, "lifetime": license_row["expires"] == 0, "expires_at": datetime.fromtimestamp(license_row["expires"], timezone.utc).isoformat() if license_row["expires"] else None}

@app.get("/admin/summary")
def summary(x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        return {
            "users": c.execute("SELECT COUNT(*) FROM users").fetchone()[0],
            "active_licenses": c.execute("SELECT COUNT(*) FROM licenses WHERE status='active' AND (expires=0 OR expires>=?)", (now(),)).fetchone()[0],
            "expired_licenses": c.execute("SELECT COUNT(*) FROM licenses WHERE expires>0 AND expires<?", (now(),)).fetchone()[0],
            "referrals": c.execute("SELECT COUNT(*) FROM referrals").fetchone()[0],
        }

@app.get("/admin/users")
def list_users(x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        rows = c.execute("SELECT username, referral, created, is_active FROM users ORDER BY created DESC LIMIT 500").fetchall()
        return [dict(row) for row in rows]

@app.post("/admin/users/toggle")
def toggle_user(x: UserToggle, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    username = x.username.strip()
    with conn() as c:
        result = c.execute("UPDATE users SET is_active=? WHERE username=?", (1 if x.active else 0, username))
        if not result.rowcount:
            raise HTTPException(404, "User not found")
        if not x.active:
            c.execute("DELETE FROM sessions WHERE username=?", (username,))
    return {"ok": True, "username": username, "active": x.active}

@app.post("/admin/licenses")
def generate(x: Generate, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    raw = "AKT-" + secrets.token_urlsafe(20).replace("-", "").replace("_", "")[:24].upper()
    created = now()
    expires = 0 if x.duration_hours == 0 else created + x.duration_hours * 3600
    days = x.duration_hours // 24
    with conn() as c:
        c.execute("INSERT INTO licenses(key_hash,label,days,created,expires,device_id,status,duration_hours) VALUES(?,?,?,?,?,NULL,'active',?)",
                  (digest(raw), x.label, days, created, expires, x.duration_hours))
    return {"license_key": raw, "duration_hours": x.duration_hours, "lifetime": x.duration_hours == 0,
            "expires_at": datetime.fromtimestamp(expires, timezone.utc).isoformat() if expires else None}

@app.get("/admin/licenses")
def licenses(x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        return [dict(row) for row in c.execute("SELECT label,days,duration_hours,created,expires,device_id,status,owner_username FROM licenses ORDER BY created DESC LIMIT 500")]

@app.post("/admin/licenses/revoke")
def revoke(license_key: str, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        result = c.execute("UPDATE licenses SET status='revoked' WHERE key_hash=?", (digest(license_key.strip()),))
        if not result.rowcount:
            raise HTTPException(404, "License not found")
    return {"ok": True}

@app.get("/admin/referrals")
def list_referrals(x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        return [dict(row) for row in c.execute("SELECT code,active FROM referrals ORDER BY code")]

@app.post("/admin/referrals")
def create_referral(x: ReferralCreate, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    code = x.code.strip().upper() or ("AKATSUKI-" + secrets.token_hex(4).upper())
    if len(code) < 4:
        raise HTTPException(400, "Referral code must be at least 4 characters")
    with conn() as c:
        try:
            c.execute("INSERT INTO referrals(code,active) VALUES(?,1)", (code,))
        except DB_INTEGRITY_ERROR:
            raise HTTPException(409, "Referral code already exists")
    return {"ok": True, "code": code}

@app.post("/admin/referrals/toggle")
def toggle_referral(x: ReferralToggle, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        result = c.execute("UPDATE referrals SET active=? WHERE code=?", (1 if x.active else 0, x.code.strip().upper()))
        if not result.rowcount:
            raise HTTPException(404, "Referral code not found")
    return {"ok": True}

# GANG O user authentication and personal key dashboard
class UserRegister(BaseModel):
    username: str = Field(min_length=3, max_length=40, pattern=r"^[A-Za-z0-9_.-]+$")
    password: str = Field(min_length=8, max_length=128)
    referral_code: str = Field(min_length=4, max_length=80)

class UserLogin(BaseModel):
    username: str
    password: str

class AssignKey(BaseModel):
    license_key: str
    username: str

def password_hash(password, salt=None):
    salt = salt or secrets.token_bytes(16)
    value = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 240000)
    return salt.hex() + "$" + value.hex()

def password_ok(password, stored):
    try:
        salt_hex, expected = stored.split("$", 1)
        actual = hashlib.pbkdf2_hmac("sha256", password.encode(), bytes.fromhex(salt_hex), 240000).hex()
        return hmac.compare_digest(actual, expected)
    except Exception:
        return False

def current_user(token):
    if not token:
        raise HTTPException(401, "Login required")
    with conn() as c:
        row = c.execute("SELECT username FROM sessions WHERE token_hash=? AND expires>?", (digest(token), now())).fetchone()
    if not row:
        raise HTTPException(401, "Session expired; please log in again")
    return row["username"]

@app.post("/auth/register")
def auth_register(x: UserRegister):
    username=x.username.strip()
    code=x.referral_code.strip().upper()
    with conn() as c:
        ref=c.execute("SELECT active FROM referrals WHERE code=?", (code,)).fetchone()
        if not ref or not ref["active"]:
            raise HTTPException(403, "Invalid or disabled referral code")
        try:
            c.execute("INSERT INTO users(username,referral,created,password_hash) VALUES(?,?,?,?)",
                      (username, code, now(), password_hash(x.password)))
        except DB_INTEGRITY_ERROR:
            raise HTTPException(409, "Username already exists")
    return {"ok":True,"username":username}

@app.post("/auth/login")
def auth_login(x: UserLogin):
    with conn() as c:
        row=c.execute("SELECT username,password_hash,is_active FROM users WHERE username=?", (x.username.strip(),)).fetchone()
        if not row or not row["is_active"]:
            raise HTTPException(403, "Account disabled; contact an administrator")
        if not row["password_hash"] or not password_ok(x.password,row["password_hash"]):
            raise HTTPException(401,"Incorrect username or password")
        token=secrets.token_urlsafe(36)
        c.execute("INSERT INTO sessions(token_hash,username,expires) VALUES(?,?,?)",(digest(token),row["username"],now()+86400*14))
    return {"ok":True,"token":token,"username":row["username"],"expires_in":1209600}

@app.get("/user/me")
def user_me(authorization: str = Header(default="")):
    username=current_user(authorization.removeprefix("Bearer ").strip())
    return {"username":username}

@app.get("/user/keys")
def user_keys(authorization: str = Header(default="")):
    username=current_user(authorization.removeprefix("Bearer ").strip())
    with conn() as c:
        rows=c.execute("""SELECT label,days,duration_hours,created,expires,device_id,status
                          FROM licenses WHERE owner_username=? ORDER BY created DESC""",(username,)).fetchall()
    return [dict(r) for r in rows]

@app.post("/user/generate")
def user_generate(x: Generate, authorization: str = Header(default="")):
    username = current_user(authorization.removeprefix("Bearer ").strip())
    raw = "AKT-" + secrets.token_urlsafe(20).replace("-", "").replace("_", "")[:24].upper()
    created = now()
    expires = 0 if x.duration_hours == 0 else created + x.duration_hours * 3600
    days = x.duration_hours // 24
    with conn() as c:
        c.execute(
            "INSERT INTO licenses(key_hash,label,days,created,expires,device_id,status,duration_hours,owner_username) VALUES(?,?,?,?,?,NULL,'active',?,?)",
            (digest(raw), x.label, days, created, expires, x.duration_hours, username)
        )
    return {"license_key": raw, "duration_hours": x.duration_hours, "lifetime": x.duration_hours == 0,
            "expires_at": datetime.fromtimestamp(expires, timezone.utc).isoformat() if expires else None}


@app.post("/user/logout")
def user_logout(authorization: str = Header(default="")):
    token=authorization.removeprefix("Bearer ").strip()
    if token:
        with conn() as c:
            c.execute("DELETE FROM sessions WHERE token_hash=?",(digest(token),))
    return {"ok":True}

@app.post("/admin/licenses/assign")
def assign_license(x: AssignKey, x_admin_token: str = Header(default="")):
    check(x_admin_token)
    with conn() as c:
        user=c.execute("SELECT username FROM users WHERE username=?",(x.username.strip(),)).fetchone()
        if not user:
            raise HTTPException(404,"User not found")
        result=c.execute("UPDATE licenses SET owner_username=? WHERE key_hash=?",(user["username"],digest(x.license_key.strip())))
        if not result.rowcount:
            raise HTTPException(404,"License not found")
    return {"ok":True,"username":x.username}


@app.get("/user")
def user_portal():
    return FileResponse(str(Path(__file__).with_name("user.html")))
