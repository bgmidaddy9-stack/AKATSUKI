import os, sqlite3, secrets, hashlib, time
from contextlib import contextmanager
from pathlib import Path
from datetime import datetime, timezone
from fastapi import FastAPI, Header, HTTPException
from fastapi.responses import FileResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
DB=os.getenv("AKATSUKI_DB","akatsuki.db")
TOKEN=os.getenv("AKATSUKI_ADMIN_TOKEN","")
app=FastAPI(title="AKATSUKI License API")
app.add_middleware(CORSMiddleware,allow_origins=["*"],allow_methods=["*"],allow_headers=["*"])
@contextmanager
def conn():
 c=sqlite3.connect(DB, timeout=30)
 c.row_factory=sqlite3.Row
 c.execute("PRAGMA busy_timeout=30000")
 try:
  yield c
  c.commit()
 except Exception:
  c.rollback()
  raise
 finally:
  c.close()
def now(): return int(time.time())
def digest(s): return hashlib.sha256(s.encode()).hexdigest()
def check(t):
 if not TOKEN or not secrets.compare_digest(t or "",TOKEN): raise HTTPException(401,"Admin authentication failed")
with conn() as c:
 c.executescript("""CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,username TEXT UNIQUE,referral TEXT,created INTEGER);
 CREATE TABLE IF NOT EXISTS referrals(code TEXT PRIMARY KEY,active INTEGER DEFAULT 1);
 CREATE TABLE IF NOT EXISTS licenses(key_hash TEXT PRIMARY KEY,label TEXT,days INTEGER,created INTEGER,expires INTEGER,device_id TEXT,status TEXT);""")
 c.execute("INSERT OR IGNORE INTO referrals VALUES('AKATSUKI-START',1)")
class Registration(BaseModel):
 username:str=Field(min_length=3,max_length=40)
 referral_code:str=Field(min_length=4,max_length=80)
class Generate(BaseModel):
 label:str="30-day license"
 days:int=Field(default=30,ge=1,le=365)
class Activation(BaseModel):
 license_key:str
 device_id:str=Field(min_length=4,max_length=160)
@app.get("/")
def health(): return {"service":"AKATSUKI License API","status":"online"}
@app.post("/register")
def register(x:Registration):
 with conn() as c:
  r=c.execute("SELECT active FROM referrals WHERE code=?",(x.referral_code,)).fetchone()
  if not r or not r["active"]: raise HTTPException(403,"Invalid referral code")
  try: c.execute("INSERT INTO users(username,referral,created) VALUES(?,?,?)",(x.username,x.referral_code,now()))
  except sqlite3.IntegrityError: raise HTTPException(409,"Username already exists")
 return {"ok":True}
@app.post("/activate")
def activate(x:Activation):
 with conn() as c:
  r=c.execute("SELECT * FROM licenses WHERE key_hash=?",(digest(x.license_key),)).fetchone()
  if not r or r["status"]!="active": raise HTTPException(403,"Invalid or revoked license")
  if r["expires"]<now(): raise HTTPException(403,"License expired")
  if r["device_id"] and r["device_id"]!=x.device_id: raise HTTPException(403,"Bound to another device")
  if not r["device_id"]: c.execute("UPDATE licenses SET device_id=? WHERE key_hash=?",(x.device_id,digest(x.license_key)))
  return {"ok":True,"expires_at":datetime.fromtimestamp(r["expires"],timezone.utc).isoformat()}
@app.get("/admin/summary")
def summary(x_admin_token:str=Header(default="")):
 check(x_admin_token)
 with conn() as c:
  return {"users":c.execute("SELECT COUNT(*) FROM users").fetchone()[0],"active_licenses":c.execute("SELECT COUNT(*) FROM licenses WHERE status='active' AND expires>=?",(now(),)).fetchone()[0],"expired_licenses":c.execute("SELECT COUNT(*) FROM licenses WHERE expires<?",(now(),)).fetchone()[0]}
@app.post("/admin/licenses")
def generate(x:Generate,x_admin_token:str=Header(default="")):
 check(x_admin_token); raw="AKT-"+secrets.token_urlsafe(20).replace("-","").replace("_","")[:24].upper(); created=now(); exp=created+x.days*86400
 with conn() as c: c.execute("INSERT INTO licenses VALUES(?,?,?,?,?,NULL,'active')",(digest(raw),x.label,x.days,created,exp))
 return {"license_key":raw,"days":x.days,"expires_at":datetime.fromtimestamp(exp,timezone.utc).isoformat()}
@app.get("/admin/licenses")
def licenses(x_admin_token:str=Header(default="")):
 check(x_admin_token)
 with conn() as c: return [dict(r) for r in c.execute("SELECT label,days,created,expires,device_id,status FROM licenses ORDER BY created DESC LIMIT 200")]
@app.post("/admin/licenses/revoke")
def revoke(license_key:str,x_admin_token:str=Header(default="")):
 check(x_admin_token)
 with conn() as c:
  q=c.execute("UPDATE licenses SET status='revoked' WHERE key_hash=?",(digest(license_key),))
  if not q.rowcount: raise HTTPException(404,"License not found")
 return {"ok":True}

class ReferralCreate(BaseModel):
 code:str=Field(default="",max_length=80)
class ReferralToggle(BaseModel):
 code:str
 active:bool
@app.get("/healthz")
def healthz(): return {"status":"ok","service":"AKATSUKI"}
@app.get("/panel")
def panel(): return FileResponse(str(Path(__file__).with_name("panel.html")))
@app.get("/admin/referrals")
def list_referrals(x_admin_token:str=Header(default="")):
 check(x_admin_token)
 with conn() as c:
  return [dict(r) for r in c.execute("SELECT code,active FROM referrals ORDER BY code")]
@app.post("/admin/referrals")
def create_referral(x:ReferralCreate,x_admin_token:str=Header(default="")):
 check(x_admin_token)
 code=x.code.strip().upper() or ("AKATSUKI-"+secrets.token_hex(4).upper())
 if len(code)<4: raise HTTPException(400,"Referral code must be at least 4 characters")
 with conn() as c:
  try: c.execute("INSERT INTO referrals(code,active) VALUES(?,1)",(code,))
  except sqlite3.IntegrityError: raise HTTPException(409,"Referral code already exists")
 return {"ok":True,"code":code}
@app.post("/admin/referrals/toggle")
def toggle_referral(x:ReferralToggle,x_admin_token:str=Header(default="")):
 check(x_admin_token)
 with conn() as c:
  q=c.execute("UPDATE referrals SET active=? WHERE code=?",(1 if x.active else 0,x.code))
  if not q.rowcount: raise HTTPException(404,"Referral code not found")
 return {"ok":True}
