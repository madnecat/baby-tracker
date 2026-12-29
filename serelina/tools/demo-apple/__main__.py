"""Remet à neuf le foyer de démonstration du relecteur d'Apple (P-32, docs/v1/stores.md). À lancer avant chaque envoi.

    python3 serelina/tools/demo-apple

La première fois, il crée les deux comptes : il demande leurs adresses, puis le lien de chaque e-mail de confirmation.
Ensuite, il ne demande plus rien.

Il passe par l'API, avec un compte de démonstration : l'API ne lui ouvre que le foyer de ce compte. En plus, il retient
ce foyer au premier passage, qui doit être vide, et refuse tous les autres.
"""
import argparse
import os
import urllib.parse

from accounts import REVIEWER, Accounts
from api import ApiError
from refresh import Refresh

ONLINE = "https://api-serelina.candelaresi.fr/v1"


def main():
    parser = argparse.ArgumentParser(description="Remet à neuf le foyer de démonstration du relecteur d'Apple.")
    parser.add_argument("--api", default=ONLINE, help="une API locale, pour un essai (http://localhost:8090/v1)")
    parser.add_argument("--comptes", default=os.path.expanduser("~/.serelina-demo-apple.json"), help="le fichier des comptes")
    options = parser.parse_args()
    address = urllib.parse.urlparse(options.api)
    if options.api != ONLINE and address.hostname not in ("localhost", "127.0.0.1"):
        raise SystemExit("Seulement l'API en ligne de Serelina ou celle de cet ordinateur.")

    accounts = Accounts(options.api, options.comptes)
    try:
        keeper, keeper_me, reviewer, reviewer_me = accounts.open_household()
        refresh = Refresh(accounts.household, keeper, reviewer)
        print("Le foyer se remet à neuf (une minute au plus)…")
        refresh.clear({keeper_me["id"], reviewer_me["id"]})
        refresh.settings()
        count = refresh.fill()
        refresh.freezer()
        for api in (keeper, reviewer):
            api.call("POST", "/auth/logout")
    except ApiError as error:
        raise SystemExit(f"L'API a refusé : {error}. Relancer reprend depuis le début, sans rien compter en double.")

    print(f"C'est prêt : {count} saisies, jusqu'à maintenant, à l'heure de Californie.")
    print(f"App Store Connect, « Sign-in required » : {accounts.saved[REVIEWER]['email']} / {accounts.saved[REVIEWER]['password']}")


if __name__ == "__main__":
    main()
