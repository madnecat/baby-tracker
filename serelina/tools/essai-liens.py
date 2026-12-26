#!/usr/bin/env python3
"""Essaie les liens d'e-mail et d'invitation sur un vrai iPhone, avec l'API et la base locales (données fictives).

Sert une page à ouvrir dans Safari sur l'iPhone. Chaque ligne crée un lien neuf dans l'API locale, puis ouvre la vraie
page de secours du dépôt, dont le bouton vise l'app de test (serelina-dev://).

    python3 serelina/tools/essai-liens.py        puis, sur l'iPhone : http://<nom-du-mac>.local:8093

Il faut docker compose lancé avec SERELINA_LISTEN=0.0.0.0 et le foyer de démo (serelina/README.md).
"""
import html, json, random, re, time, urllib.error, urllib.parse, urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

API, MAILPIT, PORT = "http://localhost:8090/v1", "http://localhost:8025/api/v1", 8093
SITE = Path(__file__).resolve().parents[1] / "deploy/k3s/base/site"
PASSWORD = "serelina-demo-2026"
PAGES = {"/verify-email", "/reset-password", "/forgot-password", "/invitation"}
TYPES = {".js": "text/javascript", ".css": "text/css", ".svg": "image/svg+xml", ".woff2": "font/woff2", ".jpg": "image/jpeg"}


def call(url, body=None, token=None):
    headers = {"Content-Type": "application/json", "X-Requested-With": "serelina", "X-Client": "ios",
               # Une adresse fictive par appel : l'essai ne doit pas buter sur la limite de tentatives.
               "CF-Connecting-IP": f"203.0.113.{random.randint(1, 254)}"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(url, json.dumps(body).encode() if body is not None else None, headers)
    with urllib.request.urlopen(request, timeout=10) as answer:
        text = answer.read()
    return json.loads(text) if text else None


def mailed_token(address, since):
    """Le jeton du dernier e-mail envoyé à cette adresse depuis [since] (les identifiants déjà vus)."""
    for _ in range(40):
        for mail in inbox(address):
            if mail["ID"] not in since:
                text = call(f"{MAILPIT}/message/{mail['ID']}")["Text"]
                return re.search(r"#token=([\w-]+)", text)[1]
        time.sleep(0.25)
    raise RuntimeError("L'e-mail n'est pas arrivé. Un seul par minute et par adresse : attendre un peu, puis recommencer.")


def inbox(address):
    return call(f"{MAILPIT}/search?query=" + urllib.parse.quote(f'to:"{address}"'))["messages"]


def reset():
    address = "gaby.demo@example.test"
    seen = {m["ID"] for m in inbox(address)}
    call(f"{API}/auth/password-reset", {"email": address})
    return "/reset-password#token=" + mailed_token(address, seen)


def verify():
    address = f"nouveau-{time.strftime('%H%M%S')}@example.test"
    call(f"{API}/auth/signup", {"displayName": "Alix", "email": address, "password": PASSWORD, "language": "fr",
                                "healthConsent": True, "termsAccepted": True})
    return "/verify-email#token=" + mailed_token(address, set())


def invitation():
    session = call(f"{API}/auth/login", {"email": "camille.demo@example.test", "password": PASSWORD})
    household = session["me"]["household"]["id"]
    created = call(f"{API}/households/{household}/invitations", {"role": "caregiver"}, session["token"])
    return "/invitation#token=" + created["url"].split("#token=")[1]


STEPS = [
    ("mot-de-passe", reset, "1. Mot de passe oublié", "Compte : Gaby. L'app ouvre « Nouveau mot de passe », pour gaby.demo@example.test. En choisir un (12 caractères) : connecté."),
    ("confirmation", verify, "2. Confirmer l'adresse", "Un compte neuf, Alix. L'app le confirme toute seule et ouvre « Et maintenant ? » : choisir « Plus tard »."),
    ("invitation", invitation, "3. Invitation", "Juste après le 2, connecté avec Alix. L'app montre l'invitation de Camille, comme aidant : « Rejoindre le foyer » ouvre celui d'Ilona."),
    ("expire", lambda: "/reset-password#token=" + "A" * 43, "4. Lien qui ne vaut plus", "L'app ouvre « Lien expiré »."),
    ("oublie", lambda: "/forgot-password", "5. « Vous avez déjà un compte »", "L'app ouvre « Mot de passe oublié », champ vide."),
]


def menu():
    rows = "".join(f'<li><a href="/essai/{key}">{html.escape(title)}</a><p>{html.escape(seen)}</p></li>' for key, _, title, seen in STEPS)
    return page(f"<h1>Essai des liens</h1><p>Toucher une ligne : la page de secours s'ouvre. Puis « Ouvrir dans l'app ».</p><ul>{rows}</ul>")


def page(content):
    return ('<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Essai des liens</title>'
            '<style>body{font:17px/1.45 system-ui;margin:24px 16px;background:#F7F3EC;color:#1A1D3A}ul{padding:0;list-style:none}'
            'a{display:block;padding:14px;border-radius:26px;background:#1A1D3A;color:#F7F3EC;text-align:center;font-weight:600;text-decoration:none}'
            'li p{margin:8px 0 24px;font-size:15px;color:#3B5A7A}</style>' + content).encode()


class Handler(BaseHTTPRequestHandler):
    def send(self, status, kind, body, **headers):
        self.send_response(status)
        for name, value in {"Content-Type": kind, "Content-Length": len(body), "Cache-Control": "no-store", **headers}.items():
            self.send_header(name, str(value))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        path = self.path.split("?")[0]
        step = next((s for s in STEPS if path == f"/essai/{s[0]}"), None)
        file = SITE / path[1:]
        if path == "/":
            return self.send(200, "text/html; charset=utf-8", menu())
        if step:
            try:
                return self.send(302, "text/plain", b"", Location=step[1]())
            except Exception as failure:  # l'essai doit dire ce qui coince, sur l'iPhone
                detail = failure.read().decode() if isinstance(failure, urllib.error.HTTPError) else str(failure)
                return self.send(500, "text/html; charset=utf-8", page(f'<p>{html.escape(detail)}</p><a href="/">Retour</a>'))
        if path in PAGES:
            return self.send(200, "text/html; charset=utf-8", (SITE / "index.html").read_bytes())
        if "/" not in path[1:] and file.suffix in TYPES and file.is_file():
            body = file.read_bytes()
            if path == "/page.js":  # l'app de test a sa propre adresse (Serelina.xcconfig)
                body = body.replace(b"serelina://", b"serelina-dev://")
            return self.send(200, TYPES[file.suffix], body)
        self.send(404, "text/plain", b"")

    def log_message(self, *_):
        pass


ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
