"""Les appels à l'API de Serelina (docs/v1/api.md), comme le fait l'app. Aucune autre voie : ni base, ni serveur."""
import json
import time
import urllib.error
import urllib.request


class ApiError(Exception):
    """Un refus de l'API ; `code` est celui de docs/v1/api.md, « Codes d'erreur »."""

    def __init__(self, status, code, path):
        super().__init__(f"{path} : {status} {code}")
        self.code = code


class Api:
    def __init__(self, base, token=None):
        self.base, self.token = base, token

    def call(self, method, path, body=None):
        headers = {"Content-Type": "application/json", "X-Requested-With": "serelina", "X-Client": "ios",
                   # Cloudflare refuse le nom que Python donne d'office.
                   "User-Agent": "serelina-demo/1"}
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        data = None if body is None else json.dumps(body).encode()
        # Seuls ces appels se renvoient sans risque : ils ne créent jamais deux fois la même chose.
        attempts = 4 if method in ("GET", "PUT", "PATCH") else 1
        for attempt in range(1, attempts + 1):
            request = urllib.request.Request(self.base + path, data, headers, method=method)
            try:
                with urllib.request.urlopen(request, timeout=30) as answer:
                    text = answer.read()
                return json.loads(text) if text else None
            except urllib.error.HTTPError as error:
                if error.code < 500 or attempt == attempts:
                    raise ApiError(error.code, _code(error), path) from None
            except OSError as error:
                if attempt == attempts:
                    raise SystemExit(f"L'API ne répond pas ({self.base}) : {error}")
            time.sleep(attempt)

    def login(self, email, password):
        """Rend une connexion à ce compte, et sa réponse `GET /me`."""
        return self.open("/auth/login", {"email": email, "password": password})

    def open(self, path, body):
        """Un appel qui ouvre une session : la connexion, ou la confirmation d'une adresse."""
        answer = self.call("POST", path, body)
        return Api(self.base, answer["token"]), answer["me"]


def _code(error):
    try:
        return json.loads(error.read())["code"]
    except (ValueError, KeyError, TypeError):
        return "(réponse illisible)"
