"""Remet le foyer de démonstration à neuf : efface ce que le relecteur y a laissé, puis note des saisies récentes."""
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

from accounts import KEEPER, NAMES, REVIEWER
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
        child_ids = {person["id"] for person in content["persons"] if person["kind"] == "child"}
        parent_ids = {person["id"] for person in content["persons"]} - child_ids
        # Un enfant part avec toutes ses saisies ; les fiches des parents restent, leurs saisies s'effacent une à une.
        paths = [f"{self.path}/persons/{child_id}" for child_id in child_ids]
        paths += [f"{self.path}/events/{event['id']}" for event in content["events"] if event["personId"] in parent_ids]
        paths += [f"{self.path}/medications/{sheet['id']}" for sheet in content["medications"]
                  if sheet["personId"] in parent_ids and not sheet["archived"]]
        paths += [f"{self.path}/invitations/{invitation['id']}" for invitation in household["invitations"]]
        paths += [f"{self.path}/members/{member['accountId']}" for member in household["members"] if member["accountId"] not in member_ids]
        for path in paths:
            self.keeper.call("DELETE", path)
        for parent_id in parent_ids:
            self._features(parent_id, ("medication_temperature",), ("contractions",))

    def settings(self):
        """Après `fill` : l'app s'ouvre sur Léa."""
        persons = self.keeper.call("GET", self.path)["persons"]
        first = next(person["id"] for person in persons if person.get("displayName") == CHILDREN[0].name and person["kind"] == "child")
        self.keeper.call("PATCH", self.path, {"timezone": TIMEZONE, **NIGHT})
        for api, name in ((self.keeper, NAMES[KEEPER]), (self.reviewer, NAMES[REVIEWER])):
            api.call("PATCH", "/me", {"displayName": name, "language": "en", "units": "metric", "theme": "auto"})
            api.call("PATCH", f"{self.path}/display-preferences", {
                "displayedPersonId": first,
                "todayCards": {"mode": "auto", "order": [], "hidden": []},
                "trendCharts": [], "dismissedSuggestions": [],
            })

    def fill(self):
        """Rend le nombre de saisies notées."""
        return sum(self._child(child) for child in CHILDREN)

    def _child(self, child):
        born = self.now.date() - timedelta(days=child.age_days)
        profile = {"displayName": child.name, "birthDate": born.isoformat(), "sex": child.sex}
        person_id = self.keeper.call("POST", f"{self.path}/persons", profile)["id"]
        self._features(person_id, child.features_on, child.features_off)
        for days, weight, length, head in child.growth:
            self.keeper.call("POST", f"{self.path}/persons/{person_id}/growth", {
                "measuredOn": (born + timedelta(days=days)).isoformat(), "weightG": weight, "lengthMm": length, "headCircumferenceMm": head,
            })
        requests = [self._entry(person_id, entry) for entry in entries(child, self.now)]
        for medicine in medicines(child, self.now):
            sheet_id = self.keeper.call("POST", f"{self.path}/persons/{person_id}/medications", medicine.sheet)["id"]
            requests += [self._dose(person_id, sheet_id, dose) for dose in medicine.doses]
        # Quatre envois à la fois : assez pour aller vite, trop peu pour gêner les familles.
        with ThreadPoolExecutor(4) as pool:
            list(pool.map(lambda request: request[0].call("PUT", f"{self.path}/events/{uuid.uuid4()}", request[1]), requests))
        return len(requests)

    def _features(self, person_id, on, off):
        for feature in on + off:
            self.keeper.call("PUT", f"{self.path}/persons/{person_id}/features/{feature}", {"enabled": feature in on})

    def _dose(self, person_id, sheet_id, taken_at):
        return self.keeper, {"personId": person_id, "type": "medication", "startedAt": _utc(taken_at), "medicationId": sheet_id}

    def _entry(self, person_id, entry):
        body = {"personId": person_id, "type": entry.type, "startedAt": _utc(entry.start), "details": entry.details}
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
