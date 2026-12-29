"""Les deux comptes de démonstration : les créer une fois, les retrouver ensuite, et s'assurer qu'on ouvre le bon foyer.

Le fichier des comptes (adresses, mots de passe, identifiant du foyer) vit dans le dossier personnel, lisible par son
propriétaire seul. Jamais dans le dépôt. Un compte n'y entre qu'une fois son adresse confirmée.
"""
import json
import os
import re
import secrets
from collections import namedtuple

from api import ApiError
from family import TIMEZONE

# Le parent « Camille » fait marcher ce script ; le compte « Alex » est celui du relecteur d'Apple.
# Si le relecteur essaie « Supprimer mon compte », le foyer reste, et le script lui rouvre un compte.
KEEPER, REVIEWER = "keeper", "reviewer"
NAMES = {KEEPER: "Camille", REVIEWER: "Alex"}
OWNERS = {KEEPER: "du second parent, que vous gardez", REVIEWER: "du relecteur d'Apple"}

# La version des textes acceptés, comme l'app (LEGAL_VERSION, clients/ui/.../account/LegalLinks.kt).
CONSENT_VERSION = "2027-01-01"

# Un compte connecté : ses appels, son identifiant et le foyer où il est.
Session = namedtuple("Session", "api account_id household")


class Accounts:
    def __init__(self, api, path):
        self.api, self.path = api, path
        self.saved = {"api": api.base, "household": None}
        if os.path.exists(path):
            with open(path, encoding="utf-8") as file:
                self.saved = json.load(file)
            if self.saved["api"] != api.base:
                raise SystemExit(f"{path} contient les comptes d'une autre API ({self.saved['api']}).")

    @property
    def household(self):
        return self.saved["household"]

    def open_household(self):
        """Rend les deux comptes connectés, dans le foyer de démonstration et aucun autre."""
        keeper = self._login(KEEPER) or self._create(KEEPER)
        reviewer = self._login(REVIEWER)
        if keeper.household != self.household:
            if reviewer and reviewer.household == self.household:
                # Le relecteur a retiré l'autre parent du foyer.
                keeper = self._bring_in(keeper, reviewer)
            else:
                self._adopt(keeper)
        if not reviewer:
            self._check_reviewer_left(keeper)
            reviewer = self._create(REVIEWER)
        if reviewer.household != self.household:
            reviewer = self._bring_in(reviewer, keeper)
        return keeper, reviewer

    def _adopt(self, keeper):
        """La garde : le foyer retenu est vide au moment où on le retient, et le script n'en ouvre aucun autre ensuite."""
        content = keeper.api.call("GET", f"/households/{keeper.household}/export?format=json")
        children = [person for person in content["persons"] if person["kind"] == "child"]
        entries = [content[key] for key in ("events", "medications", "growthMeasurements", "freezerBags")]
        if children or len(content["members"]) > 1 or any(entries):
            raise SystemExit("Ce foyer contient déjà des données et n'est pas celui de la démonstration. Rien n'a été changé.")
        self.saved["household"] = keeper.household
        self._save()

    def _bring_in(self, guest, host):
        """Fait rejoindre le foyer de `host`. L'API refuse si `guest` a déjà des données ailleurs : rien ne peut se perdre."""
        url = host.api.call("POST", f"/households/{self.household}/invitations", {"role": "parent"})["url"]
        try:
            me = guest.api.call("POST", "/invitations/accept", {"token": _token_in(url)})
        except ApiError as error:
            if error.code == "ALREADY_IN_HOUSEHOLD":
                raise SystemExit("Un des deux comptes a des données dans un autre foyer : ce n'est pas un compte de démonstration.")
            raise
        return _session(guest.api, me)

    def _check_reviewer_left(self, keeper):
        """Un compte qui ne s'ouvre plus mais reste membre n'est pas supprimé : c'est son mot de passe qui a changé."""
        known = self.saved.get(REVIEWER, {}).get("id")
        members = keeper.api.call("GET", f"/households/{self.household}")["members"]
        if any(member["accountId"] == known for member in members):
            raise SystemExit(f"Le mot de passe du relecteur a changé. Dans l'app, « Mot de passe oublié », remettre celui de {self.path}, "
                             "puis relancer. Rien n'a été changé.")

    def _login(self, role):
        """`None` si le compte n'a pas encore été créé, ou ne s'ouvre plus (supprimé, ou mot de passe changé)."""
        if role not in self.saved:
            return None
        try:
            return _session(*self.api.login(self.saved[role]["email"], self.saved[role]["password"]))
        except ApiError as error:
            if error.code == "INVALID_CREDENTIALS":
                return None
            raise

    def _create(self, role):
        """Inscrit le compte. L'e-mail de confirmation prouve l'adresse : son lien se colle ici."""
        account = self.saved.get(role) or {"email": self._ask_address(role), "password": secrets.token_urlsafe(12)}
        self.api.call("POST", "/auth/signup", {
            "displayName": NAMES[role], "email": account["email"], "password": account["password"], "language": "en",
            "healthConsent": True, "termsAccepted": True, "consentVersion": CONSENT_VERSION,
        })
        print(f"\nUn e-mail de Serelina vient de partir vers {account['email']}.")
        token = _token_in(input("Copier le lien de son bouton (sans l'ouvrir) et le coller ici : "))
        if not token:
            raise SystemExit("Ce n'est pas le lien de confirmation. Attendre une minute et relancer : un nouvel e-mail partira.\n"
                             "Si l'e-mail dit que le compte existe déjà : « Mot de passe oublié » dans l'app, y remettre le mot de passe "
                             f"de {self.path} (ou prendre une autre adresse, s'il n'y est pas), puis relancer.")
        api, me = self.api.open("/auth/verify-email", {"token": token, "timezone": TIMEZONE, "password": account["password"]})
        self.saved[role] = {**account, "id": me["id"]}
        self._save()
        return _session(api, me)

    def _ask_address(self, role):
        taken = [self.saved[other]["email"].lower() for other in NAMES if other in self.saved]
        while True:
            address = input(f"Adresse e-mail {OWNERS[role]} : ").strip()
            if "@" in address and address.lower() not in taken:
                return address
            print("Il faut une adresse e-mail, différente pour chaque compte.")

    def _save(self):
        """Par un fichier voisin : une écriture interrompue ne perd jamais les mots de passe."""
        draft = self.path + ".tmp"
        if os.path.exists(draft):
            os.remove(draft)
        with os.fdopen(os.open(draft, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w", encoding="utf-8") as file:
            json.dump(self.saved, file, indent=2)
        os.replace(draft, self.path)


def _session(api, me):
    if me["isAdmin"]:
        raise SystemExit("Ce compte est administrateur : ce n'est pas un compte de démonstration. Rien n'a été changé.")
    return Session(api, me["id"], me["household"]["id"])


def _token_in(link):
    found = re.search(r"#token=([\w-]+)", link)
    return found and found[1]
