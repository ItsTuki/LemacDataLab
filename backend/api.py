"""API REST de prueba (mock) del MVP académico Lemac DataLab. Python 3.10+, únicamente biblioteca estándar.

Endpoints (detalle y ejemplos JSON en docs/API.md):
  GET  /health                  estado del servicio
  POST /auth/login              inicio de sesión → token simulado (24 h)
  POST /auth/register           registro de usuario ficticio (opcional)
  GET  /consentimiento          texto y versión vigente del consentimiento informado
  POST /consentimiento          registra la aceptación (versión + fecha) de la cuenta    [token]
  GET  /catalogo                catálogo de los cuatro ámbitos (lo consume Retrofit)
  GET  /registros?desde=<ms>    cambios de registros desde una fecha (para sincronizar)   [token]
  POST /sync                    crea / actualiza / elimina (lógico) registros en lote     [token]

Regla de conflictos (contraparte 1.1): «última modificación gana, por registro».
La versión descartada no se pierde: queda en la tabla item_versions.
"""
from __future__ import annotations

import argparse
import hashlib
import hmac
import json
import re
import secrets
import sqlite3
import time
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

SCOPES = {"NEURODESARROLLO", "DBT", "ANIMO", "ADICCIONES"}
TYPES = {"TEXTO", "EJERCICIO", "HABILIDAD", "ESTRATEGIA", "ACCION", "PARAMETRO"}
CONSENT_VERSION = "1.0"
CONSENT_TEXT = [
    "MVP académico de autorregistro: no entrega diagnósticos, no indica tratamientos y no es un servicio de urgencias.",
    "Nadie revisa los registros en tiempo real. En riesgo: *4141, Salud Responde 600 360 7777 o SAMU 131.",
    "Usa solamente datos ficticios o sintéticos.",
    "Los registros se guardan cifrados en el dispositivo y se sincronizan con este servidor de prueba.",
    "Puedes corregir o eliminar tus registros; cada corrección conserva la versión anterior.",
    "La sesión se cierra sola después de 5 minutos sin uso.",
]
SEED_RESOURCES = json.loads(Path(__file__).with_name("catalogo.json").read_text(encoding="utf-8"))
SEED_IDS = {resource["id"] for resource in SEED_RESOURCES}


class ApiError(Exception):
    def __init__(self, status, message):
        self.status, self.message = status, message


def now_ms():
    return int(time.time() * 1000)


def password_hash(password, salt):
    return hashlib.pbkdf2_hmac("sha256", password.encode(), bytes.fromhex(salt), 120_000).hex()


def validate_credentials(body):
    alias, password = body.get("alias"), body.get("password")
    if not isinstance(alias, str) or not re.fullmatch(r"[a-zA-Z0-9_]{3,24}", alias):
        raise ApiError(400, "Alias de prueba no válido.")
    if not isinstance(password, str) or not 8 <= len(password) <= 128:
        raise ApiError(400, "La contraseña debe tener entre 8 y 128 caracteres.")
    return alias.lower(), password


def text(item, key, minimum=0, maximum=200):
    value = item.get(key, "")
    if not isinstance(value, str) or not minimum <= len(value.strip()) <= maximum:
        raise ApiError(400, f"Campo {key} no válido.")
    return value.strip()


def integer(item, key, minimum, maximum, default=None):
    value = item.get(key, default)
    if type(value) is not int or not minimum <= value <= maximum:
        raise ApiError(400, f"Campo {key} fuera de rango.")
    return value


def boolean(item, key):
    value = item.get(key, False)
    if type(value) is not bool:
        raise ApiError(400, f"Campo {key} no válido.")
    return value


def goal_for(alias):
    """Objetivo personal predefinido de cada cuenta (mismo id que usa la app)."""
    return {"id": f"objetivo-{alias.lower()}", "descripcion": "Objetivo de prueba: sostener la acción protectora acordada cada día (dato ficticio).",
            "meta": 7, "estado": "En curso", "fecha": now_ms(), "eliminado": False}


def validate_item(kind, item):
    if not isinstance(item, dict):
        raise ApiError(400, "Cada elemento debe ser un objeto.")
    item_id = text(item, "id", 1, 100)
    mutation_id = text(item, "mutationId", 1, 250)
    clean = {"id": item_id, "eliminado": boolean(item, "eliminado")}
    if kind == "objetivos":
        clean.update(descripcion=text(item, "descripcion", 3), meta=integer(item, "meta", 1, 100),
                     fecha=integer(item, "fecha", 0, now_ms() + 60_000))
        if item.get("estado") not in {"En curso", "Cumplido", "No cumplido"}:
            raise ApiError(400, "Estado de objetivo no válido.")
        clean["estado"] = item["estado"]
        return clean, mutation_id
    if item.get("ambito") not in SCOPES:
        raise ApiError(400, "Ámbito no válido.")
    clean["ambito"] = item["ambito"]
    if kind == "recursos":
        if item.get("tipo") not in TYPES:
            raise ApiError(400, "Tipo de recurso no válido.")
        required = {"HABILIDAD": "DBT", "ESTRATEGIA": "NEURODESARROLLO", "ACCION": "ADICCIONES"}
        if item["tipo"] in required and required[item["tipo"]] != item["ambito"]:
            raise ApiError(400, "El tipo no corresponde al ámbito.")
        if item_id in SEED_IDS:
            raise ApiError(403, "El catálogo base no se edita ni se elimina.")
        parameter = item["tipo"] == "PARAMETRO"
        clean.update(tipo=item["tipo"], titulo=text(item, "titulo", 3, 100),
                     contenido=text(item, "contenido", 1 if parameter else 10, 1000 if parameter else 5000))
        return clean, mutation_id

    # Registros de autorreporte: escala común 0 a 4 (contraparte 3.2).
    animo = clean["ambito"] == "ANIMO"
    clean.update(fecha=integer(item, "fecha", 0, now_ms() + 60_000),
                 intensidad=integer(item, "intensidad", 0, 4),
                 elevacion=integer(item, "elevacion", 0, 4) if animo else -1,
                 altoRiesgo=boolean(item, "altoRiesgo") if animo else False,
                 categoria=text(item, "categoria", 1), contexto=text(item, "contexto", 1),
                 estrategia=text(item, "estrategia"), nota=text(item, "nota", maximum=1000),
                 editado=boolean(item, "editado"))
    clean["modificado"] = integer(item, "modificado", 0, now_ms() + 60_000, default=clean["fecha"])
    sleep = item.get("horasSueno")
    if sleep is not None and (type(sleep) is not int or not 0 <= sleep <= 24):
        raise ApiError(400, "Horas de sueño fuera de rango.")
    clean["horasSueno"] = sleep if animo else None
    if not animo and not clean["estrategia"]:
        raise ApiError(400, "Falta la habilidad, estrategia o acción protectora.")
    low, high = (1, 3) if clean["ambito"] == "ADICCIONES" else (1, 5) if clean["ambito"] in {"DBT", "NEURODESARROLLO"} else (0, 5)
    clean["resultado"] = integer(item, "resultado", low, high)
    goal = item.get("objetivoId")
    if goal is not None and (not isinstance(goal, str) or not 1 <= len(goal) <= 100):
        raise ApiError(400, "Identificador de objetivo no válido.")
    if goal and clean["ambito"] != "ADICCIONES":
        raise ApiError(400, "El objetivo solo puede asociarse a Adicciones.")
    clean["objetivoId"] = goal
    return clean, mutation_id


class Store:
    def __init__(self, path):
        self.path = str(path)
        with self.connect() as conn:
            conn.executescript("""
                CREATE TABLE IF NOT EXISTS users(alias TEXT PRIMARY KEY, salt TEXT NOT NULL, hash TEXT NOT NULL, admin INTEGER NOT NULL);
                CREATE TABLE IF NOT EXISTS sessions(token_hash TEXT PRIMARY KEY, owner TEXT NOT NULL, expires REAL NOT NULL);
                CREATE TABLE IF NOT EXISTS items(kind TEXT NOT NULL, id TEXT NOT NULL, owner TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(kind,id));
                CREATE TABLE IF NOT EXISTS item_versions(kind TEXT NOT NULL, id TEXT NOT NULL, owner TEXT NOT NULL, payload TEXT NOT NULL, saved INTEGER NOT NULL, reason TEXT NOT NULL);
                CREATE TABLE IF NOT EXISTS mutations(owner TEXT NOT NULL, id TEXT NOT NULL, PRIMARY KEY(owner,id));
                CREATE TABLE IF NOT EXISTS consents(owner TEXT PRIMARY KEY, version TEXT NOT NULL, fecha INTEGER NOT NULL);
            """)
            for alias, admin in [("demo", 0), ("contenidos_demo", 1)]:
                if not conn.execute("SELECT 1 FROM users WHERE alias=?", (alias,)).fetchone():
                    self.create_user(conn, alias, "Demo12345!", admin)
            for resource in SEED_RESOURCES:
                conn.execute("INSERT OR IGNORE INTO items VALUES('recursos', ?, 'catalogo', ?)",
                             (resource["id"], json.dumps(resource, ensure_ascii=False)))

    @contextmanager
    def connect(self):
        conn = sqlite3.connect(self.path, timeout=15)
        conn.row_factory = sqlite3.Row
        try:
            with conn:
                yield conn
        finally:
            conn.close()

    def create_user(self, conn, alias, password, admin=0):
        salt = secrets.token_hex(16)
        conn.execute("INSERT INTO users VALUES(?,?,?,?)", (alias, salt, password_hash(password, salt), admin))
        goal = goal_for(alias)
        conn.execute("INSERT OR IGNORE INTO items VALUES('objetivos', ?, ?, ?)", (goal["id"], alias, json.dumps(goal, ensure_ascii=False)))

    def user_for(self, conn, token):
        if not token:
            raise ApiError(401, "Se requiere una sesión de prueba.")
        user = conn.execute("SELECT users.* FROM sessions JOIN users ON sessions.owner=users.alias WHERE token_hash=? AND expires>?",
                            (hashlib.sha256(token.encode()).hexdigest(), time.time())).fetchone()
        if not user:
            raise ApiError(401, "La sesión de la API venció. Vuelve a vincularla.")
        return user

    def auth(self, body, registering=False):
        alias, password = validate_credentials(body)
        with self.connect() as conn:
            user = conn.execute("SELECT * FROM users WHERE alias=?", (alias,)).fetchone()
            if registering:
                if user:
                    raise ApiError(409, "Ese alias ya está registrado en la API.")
                self.create_user(conn, alias, password)
                user = conn.execute("SELECT * FROM users WHERE alias=?", (alias,)).fetchone()
            elif not user:
                raise ApiError(404, "Cuenta de prueba no registrada en la API.")
            if not hmac.compare_digest(user["hash"], password_hash(password, user["salt"])):
                raise ApiError(401, "Alias o contraseña incorrectos.")
            token = secrets.token_urlsafe(32)
            conn.execute("DELETE FROM sessions WHERE expires<?", (time.time(),))
            conn.execute("INSERT INTO sessions VALUES(?,?,?)", (hashlib.sha256(token.encode()).hexdigest(), alias, time.time() + 86400))
            return {"token": token, "alias": alias, "admin": bool(user["admin"])}

    # ---- Consentimiento informado ----
    @staticmethod
    def consent_text():
        return {"version": CONSENT_VERSION, "texto": CONSENT_TEXT}

    def accept_consent(self, token, body):
        version = body.get("version")
        fecha = body.get("fecha", now_ms())
        if version != CONSENT_VERSION:
            raise ApiError(400, "Versión de consentimiento no vigente.")
        if type(fecha) is not int or not 0 <= fecha <= now_ms() + 60_000:
            raise ApiError(400, "Fecha de aceptación no válida.")
        with self.connect() as conn:
            alias = self.user_for(conn, token)["alias"]
            conn.execute("INSERT INTO consents VALUES(?,?,?) ON CONFLICT(owner) DO UPDATE SET version=excluded.version, fecha=excluded.fecha",
                         (alias, version, fecha))
            return {"version": version, "fecha": fecha}

    # ---- Catálogo y consulta de cambios ----
    def catalog(self):
        with self.connect() as conn:
            rows = conn.execute("SELECT payload FROM items WHERE kind='recursos' ORDER BY id").fetchall()
            return [json.loads(row["payload"]) for row in rows if not json.loads(row["payload"]).get("eliminado")]

    def changes_since(self, token, since):
        with self.connect() as conn:
            alias = self.user_for(conn, token)["alias"]
            rows = conn.execute("SELECT payload FROM items WHERE kind='registros' AND owner=? ORDER BY id", (alias,)).fetchall()
            records = [json.loads(row["payload"]) for row in rows]
            return {"desde": since, "registros": [r for r in records if r.get("modificado", r["fecha"]) >= since]}

    # ---- Sincronización (CRUD en lote) ----
    def sync(self, token, body):
        with self.connect() as conn:
            # Una transacción de escritura serializa comprobaciones de propiedad e idempotencia.
            conn.execute("BEGIN IMMEDIATE")
            user = self.user_for(conn, token)
            alias = user["alias"]
            for kind in ("objetivos", "registros", "recursos"):
                items = body.get(kind, [])
                if not isinstance(items, list) or len(items) > 500:
                    raise ApiError(400, "Lote no válido: máximo 500 elementos por tipo.")
                if kind == "recursos" and items and not user["admin"]:
                    raise ApiError(403, "Solo el responsable de contenidos puede editar catálogos.")
                for item in items:
                    clean, mutation = validate_item(kind, item)
                    existing = conn.execute("SELECT owner, payload FROM items WHERE kind=? AND id=?", (kind, clean["id"])).fetchone()
                    owner = "catalogo" if kind == "recursos" else alias
                    if existing and existing["owner"] != owner:
                        raise ApiError(403, "Solo puedes modificar tus propios registros y objetivos.")
                    if conn.execute("SELECT 1 FROM mutations WHERE owner=? AND id=?", (alias, mutation)).fetchone():
                        continue
                    if kind == "objetivos" and not existing:
                        raise ApiError(403, "El objetivo viene definido en el perfil; no se crean objetivos nuevos.")
                    if kind == "registros" and clean.get("objetivoId"):
                        goal = conn.execute("SELECT owner FROM items WHERE kind='objetivos' AND id=?", (clean["objetivoId"],)).fetchone()
                        if not goal or goal["owner"] != alias:
                            raise ApiError(403, "El objetivo no pertenece a esta cuenta.")
                    conn.execute("INSERT INTO mutations VALUES(?,?)", (alias, mutation))
                    if kind == "registros" and existing:
                        current = json.loads(existing["payload"])
                        # Última modificación gana (contraparte 1.1). La versión que pierde se guarda en item_versions.
                        if current.get("modificado", current["fecha"]) > clean["modificado"]:
                            self.keep_version(conn, kind, clean, owner, "descartada por conflicto")
                            continue
                        self.keep_version(conn, kind, current, owner, "versión anterior")
                    conn.execute("INSERT INTO items VALUES(?,?,?,?) ON CONFLICT(kind,id) DO UPDATE SET payload=excluded.payload",
                                 (kind, clean["id"], owner, json.dumps(clean, ensure_ascii=False)))
            return {kind: [json.loads(row["payload"]) for row in conn.execute("SELECT payload FROM items WHERE kind=? AND owner=? ORDER BY id",
                       (kind, "catalogo" if kind == "recursos" else alias))] for kind in ("registros", "objetivos", "recursos")}

    @staticmethod
    def keep_version(conn, kind, payload, owner, reason):
        conn.execute("INSERT INTO item_versions VALUES(?,?,?,?,?,?)",
                     (kind, payload["id"], owner, json.dumps(payload, ensure_ascii=False), now_ms(), reason))

    def versions(self, record_id):
        with self.connect() as conn:
            return [dict(row) for row in conn.execute("SELECT payload, reason FROM item_versions WHERE id=? ORDER BY rowid", (record_id,))]


def create_server(path, host="127.0.0.1", port=8080):
    store = Store(path)

    class Handler(BaseHTTPRequestHandler):
        def reply(self, status, body):
            raw = json.dumps(body, ensure_ascii=False).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(raw)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(raw)

        def token(self):
            header = self.headers.get("Authorization", "")
            return header[7:] if header.startswith("Bearer ") else ""

        def handle_errors(self, action):
            try:
                self.reply(200, action())
            except ApiError as exc:
                self.reply(exc.status, {"error": exc.message})
            except (ValueError, UnicodeError):
                self.reply(400, {"error": "JSON o parámetros no válidos."})
            except sqlite3.IntegrityError:
                self.reply(409, {"error": "El alias o identificador ya existe."})
            except sqlite3.OperationalError:
                self.reply(503, {"error": "La base de prueba está ocupada. Reintenta."})

        def do_GET(self):
            url = urlparse(self.path)

            def action():
                if url.path == "/health":
                    return {"status": "ok", "servicio": "LemacDataLab API de prueba"}
                if url.path == "/catalogo":
                    return store.catalog()
                if url.path == "/consentimiento":
                    return store.consent_text()
                if url.path == "/registros":
                    since = int(parse_qs(url.query).get("desde", ["0"])[0])
                    return store.changes_since(self.token(), since)
                raise ApiError(404, "Ruta no encontrada.")

            self.handle_errors(action)

        def do_POST(self):
            def action():
                size = int(self.headers.get("Content-Length", "0"))
                if not 0 < size <= 4_000_000:
                    raise ApiError(413, "Cuerpo ausente o demasiado grande.")
                body = json.loads(self.rfile.read(size))
                if not isinstance(body, dict):
                    raise ApiError(400, "Se requiere un objeto JSON.")
                if self.path in {"/auth/login", "/auth/register"}:
                    return store.auth(body, self.path == "/auth/register")
                if self.path == "/sync":
                    return store.sync(self.token(), body)
                if self.path == "/consentimiento":
                    return store.accept_consent(self.token(), body)
                raise ApiError(404, "Ruta no encontrada.")

            self.handle_errors(action)

    return ThreadingHTTPServer((host, port), Handler)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8080)
    parser.add_argument("--db", type=Path, default=Path(__file__).with_name("lemac-demo.sqlite3"))
    args = parser.parse_args()
    server = create_server(args.db, args.host, args.port)
    print(f"API de prueba: http://{args.host}:{args.port} | solo datos sintéticos", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
