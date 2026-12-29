"""Les deux comptes de démonstration : les créer une fois, les retrouver ensuite, et s'assurer qu'on ouvre le bon foyer.

Le fichier des comptes (adresses, mots de passe, identifiant du foyer) vit dans le dossier personnel de l'ordinateur,
lisible par lui seul. Jamais dans le dépôt.
"""
import json
import os
import re
import secrets

from api import Api, ApiError
from family import TIMEZONE

# Le parent « Camille » fait marcher ce script ; le compte « Alex » est celui du relecteur d'Apple.
# Si le relecteur essaie « Supprimer mon compte », le foyer reste, et le script lui rouvre un compte.
KEEPER, REVIEWER = "keeper", "reviewer"
NAMES = {KEEPER: "Camille", REVIEWER: "Alex"}


class Accounts:
    def __init__(self, api_url, path):
        self.api, self.path = Api(api_url), path
        if os.path.exists(path):
            with open(path, encoding="utf-8") as file:
                self.saved = json.load(file)
            if self.saved["api"] != api_url:
                raise SystemExit(f"{path} contient les comptes d'une autre API ({self.saved['api']}).")
        else:
            self.saved = {"api": api_url, "household": None}
            for role, use in ((KEEPER, "du second parent, que vous gardez"), (REVIEWER, "du relecteur d'Apple")):
                self.saved[role] = {"email": input(f"Adresse e-mail {use} : ").strip(), "password": secrets.token_urlsafe(12)}
            self._save()

    def open_household(self):
        """Ouvre les deux comptes, dans le foyer de démonstration et aucun autre. Rend les deux connexions et leurs `me`."""
        keeper, me = self._login(KEEPER) or self._create(KEEPER)
        self._check_household(keeper, me)
        reviewer = self._login(REVIEWER)
        if reviewer and _household_of(reviewer[1]) != self.household:
            raise SystemExit("Le compte du relecteur est dans un autre foyer. Rien n'a été changé.")
        if not reviewer:
            members = keeper.call("GET", f"/households/{self.household}")["members"]
            if any(member["accountId"] == self.saved[REVIEWER].get("id") for member in members):
                raise SystemExit("Le mot de passe du relecteur a changé : le remettre à celui du fichier des comptes par "
                                 "« Mot de passe oublié » dans l'app, puis relancer. Rien n'a été changé.")
            reviewer = self._create(REVIEWER, self._invitation(keeper))
            if _household_of(reviewer[1]) != self.household:
                raise SystemExit("Le compte du relecteur n'a pas rejoint le foyer : l'invitation n'était plus valable.")
        self.saved[REVIEWER]["id"] = reviewer[1]["id"]
        self._save()
        return keeper, me, reviewer[0], reviewer[1]

    @property
    def household(self):
        return self.saved["household"]

    def _check_household(self, keeper, me):
        """La garde : le premier passage n'accepte qu'un foyer vide, et tous les suivants, seulement celui-là."""
        if me["isAdmin"]:
            raise SystemExit("Ce compte est administrateur : ce n'est pas un compte de démonstration. Rien n'a été changé.")
        found = _household_of(me)
        if self.household is None:
            content = keeper.call("GET", f"/households/{found}/export?format=json")
            children = [person for person in content["persons"] if person["kind"] == "child"]
            kept = [content[key] for key in ("events", "medications", "growthMeasurements", "freezerBags")]
            if children or len(content["members"]) > 1 or any(kept):
                raise SystemExit("Ce foyer contient déjà des données : ce n'est pas un nouveau foyer de démonstration. Rien n'a été changé.")
            self.saved["household"] = found
            self._save()
        elif self.household != found:
            raise SystemExit("Ce compte n'ouvre plus le foyer de démonstration retenu au premier passage. Rien n'a été changé.")

    def _login(self, role):
        """`None` si le compte n'existe pas (ou pas encore confirmé). L'API ne distingue pas un compte absent d'un mot de passe faux."""
        try:
            return self.api.login(self.saved[role]["email"], self.saved[role]["password"])
        except ApiError as error:
            if error.code in ("INVALID_CREDENTIALS", "EMAIL_NOT_VERIFIED"):
                return None
            raise

    def _create(self, role, invitation=None):
        """Inscrit le compte. L'e-mail de confirmation prouve l'adresse : son lien se colle ici."""
        if role == KEEPER and self.household:
            raise SystemExit("Le compte du second parent ne s'ouvre plus. Rien n'a été changé.")
        account = self.saved[role]
        self.api.call("POST", "/auth/signup", {
            "displayName": NAMES[role], "email": account["email"], "password": account["password"], "language": "en",
            "healthConsent": True, "termsAccepted": True, "invitationToken": invitation,
        })
        print(f"\nUn e-mail de Serelina vient de partir vers {account['email']}.")
        link = re.search(r"token=([\w-]+)", input("Copier le lien de son bouton (sans l'ouvrir) et le coller ici : "))
        if not link:
            raise SystemExit("Ce n'est pas le lien de l'e-mail. Relancer : un nouvel e-mail partira (un par minute au plus).")
        answer = self.api.call("POST", "/auth/verify-email", {"token": link[1], "timezone": TIMEZONE, "password": account["password"]})
        return Api(self.api.base, answer["token"]), answer["me"]

    def _invitation(self, keeper):
        url = keeper.call("POST", f"/households/{self.household}/invitations", {"role": "parent"})["url"]
        return url.split("token=")[1]

    def _save(self):
        # Lisible par son propriétaire seulement, dès sa création : il contient les mots de passe.
        with os.fdopen(os.open(self.path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w", encoding="utf-8") as file:
            json.dump(self.saved, file, indent=2)


def _household_of(me):
    return (me.get("household") or {}).get("id")
