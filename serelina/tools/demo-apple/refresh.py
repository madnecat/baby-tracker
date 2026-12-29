"""Remet le foyer de démonstration à neuf : efface ce que le relecteur y a laissé, puis note des saisies récentes."""
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

from family import BAGS_ML, CHILDREN, NIGHT, TIMEZONE, entries, medicines


class Refresh:
    """`keeper` et `reviewer` sont les connexions des deux parents, déjà vérifiées (accounts.py)."""

    def __init__(self, household, keeper, reviewer):
        self.path, self.keeper, self.reviewer = f"/households/{household}", keeper, reviewer
        self.now = datetime.now(ZoneInfo(TIMEZONE)).replace(second=0, microsecond=0)

    def clear(self, member_ids):
        """`member_ids` : les deux comptes de démonstration, les seuls membres à garder."""
        content = self.keeper.call("GET", f"{self.path}/export?format=json")
        household = self.keeper.call("GET", self.path)
        children = {person["id"] for person in content["persons"] if person["kind"] == "child"}
        # Un enfant part avec toutes ses saisies ; les fiches des parents restent, leurs saisies s'effacent une à une.
        paths = [f"{self.path}/persons/{child}" for child in children]
        paths += [f"{self.path}/events/{event['id']}" for event in content["events"] if event["personId"] not in children]
        paths += [f"{self.path}/medications/{sheet['id']}" for sheet in content["medications"]
                  if sheet["personId"] not in children and not sheet["archived"]]
        paths += [f"{self.path}/invitations/{invitation['id']}" for invitation in household["invitations"]]
        paths += [f"{self.path}/members/{member['accountId']}" for member in household["members"] if member["accountId"] not in member_ids]
        for path in paths:
            self.keeper.call("DELETE", path)
        for parent in {person["id"] for person in content["persons"]} - children:
            self.keeper.call("PUT", f"{self.path}/persons/{parent}/features/contractions", {"enabled": False})

    def settings(self):
        self.keeper.call("PATCH", self.path, {"timezone": TIMEZONE, **NIGHT})
        for api, name in ((self.keeper, "Camille"), (self.reviewer, "Alex")):
            api.call("PATCH", "/me", {"displayName": name, "language": "en", "units": "metric", "theme": "auto"})
            api.call("PATCH", f"{self.path}/display-preferences", {
                "todayCards": {"mode": "auto", "order": [], "hidden": []}, "trendCharts": [], "dismissedSuggestions": [],
            })

    def fill(self):
        """Rend le nombre de saisies notées."""
        return sum(self._child(child) for child in CHILDREN)

    def _child(self, child):
        born = self.now.date() - timedelta(days=child.age_days)
        person = self.keeper.call("POST", f"{self.path}/persons", {"displayName": child.name, "birthDate": born.isoformat(), "sex": child.sex})["id"]
        for features, enabled in ((child.features_on, True), (child.features_off, False)):
            for feature in features:
                self.keeper.call("PUT", f"{self.path}/persons/{person}/features/{feature}", {"enabled": enabled})
        for days, weight, length, head in child.growth:
            self.keeper.call("POST", f"{self.path}/persons/{person}/growth", {
                "measuredOn": (born + timedelta(days=days)).isoformat(), "weightG": weight, "lengthMm": length, "headCircumferenceMm": head,
            })
        requests = [self._entry(person, entry) for entry in entries(child, self.now)]
        for medicine in medicines(child, self.now):
            sheet = self.keeper.call("POST", f"{self.path}/persons/{person}/medications", medicine.sheet)["id"]
            requests += [(self.keeper, {"personId": person, "type": "medication", "startedAt": _utc(dose), "medicationId": sheet}) for dose in medicine.doses]
        # Quatre envois à la fois : assez pour aller vite, trop peu pour gêner les familles.
        with ThreadPoolExecutor(4) as pool:
            list(pool.map(lambda request: request[0].call("PUT", f"{self.path}/events/{uuid.uuid4()}", request[1]), requests))
        return len(requests)

    def _entry(self, person, entry):
        body = {"personId": person, "type": entry.type, "startedAt": _utc(entry.start), "details": entry.details}
        if entry.end:
            body["endedAt"] = _utc(entry.end)
        return (self.reviewer if entry.by_reviewer else self.keeper), body

    def freezer(self):
        """Un numéro de poche ne sert qu'une fois : les poches encore là sont remises à jour plutôt que remplacées."""
        bags = self.keeper.call("GET", f"{self.path}/freezer")["bags"]
        bags.sort(key=lambda bag: bag["reference"])
        for rank, quantity in enumerate(BAGS_ML):
            content = {"quantityMl": quantity, "frozenOn": (self.now.date() - timedelta(days=60 - 8 * rank)).isoformat(), "notes": ""}
            if rank < len(bags):
                self.keeper.call("PATCH", f"{self.path}/freezer/bags/{bags[rank]['id']}", content)
            else:
                self.keeper.call("POST", f"{self.path}/freezer/bags", content)
        for bag in bags[len(BAGS_ML):]:
            self.keeper.call("POST", f"{self.path}/freezer/bags/{bag['id']}/discard")


def _utc(moment):
    return moment.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
