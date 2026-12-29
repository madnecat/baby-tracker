"""La famille inventée : ses enfants et leurs saisies, calculées à partir de l'heure qu'il est. Aucun appel à l'API.

Les mêmes prénoms que les images de l'App Store (StoreFamily, SampleFamily) ; Léa y a un mois de moins. Tout est fictif.
"""
import random
from collections import namedtuple
from datetime import datetime, time, timedelta, timezone

TIMEZONE = "America/Los_Angeles"
NIGHT = {"nightStart": "19:00", "nightEnd": "07:00"}

# `by_reviewer` : notée par le compte du relecteur, sinon par l'autre parent.
Entry = namedtuple("Entry", "type start end details by_reviewer")
Child = namedtuple("Child", "name sex age_days features_on features_off growth")
Medicine = namedtuple("Medicine", "sheet doses")

BAGS_ML = (90, 120, 100, 150, 120, 110, 130)

LEA = Child(
    "Léa", "female", age_days=106,
    features_on=("growth", "tummy_time", "outings"), features_off=(),
    # Âge en jours, poids en g, taille et tour de tête en mm.
    growth=((0, 3300, 495, 340), (28, 4250, 538, 366), (61, 5200, 574, 384), (92, 5900, 601, 396)),
)
TOM = Child(
    "Tom", "male", age_days=1033,
    features_on=("growth", "outings", "night_and_naps"), features_off=("breastfeeding", "bottle"),
    growth=((0, 3450, 502, 346), (365, 9700, 760, 461), (730, 12300, 880, 483), (1000, 13900, 942, 492)),
)
CHILDREN = (LEA, TOM)


def entries(child, now):
    """Les saisies de l'enfant, dans l'ordre. `now` porte le fuseau du foyer ; rien ne le dépasse."""
    # Même hasard à chaque fois : deux passages à la même heure donnent la même famille.
    chance = random.Random(child.name)
    if child is LEA:
        return _finish(_baby(now, chance), now)
    return _finish(_toddler(now, chance), now)


def medicines(child, now):
    """Les fiches telles qu'un parent les aurait tapées (l'app ne propose jamais de dose), et les heures des prises."""
    if child is not LEA:
        return []
    feeds = [entry for entry in entries(LEA, now) if entry.type in ("breastfeeding", "bottle")]
    # La vitamine D du jour reste à donner, comme sur les images.
    daily = [_after_feed(feeds, _at(now, days, time(8, 0))) for days in range(1, 31)]
    fever = _at(now, 3, time(16, 0))
    return [
        Medicine({"presetKey": "vitamin_d", "doseAmount": 3, "doseUnit": "drop", "daily": True}, daily),
        Medicine({"presetKey": "paracetamol", "doseAmount": 2.5, "doseUnit": "ml", "intervalMinutes": 360, "maxDosesPer24h": 4},
                 [_after_feed(feeds, fever), _after_feed(feeds, fever + timedelta(hours=7))]),
    ]


def _baby(now, chance):
    """Un mois de Léa : elle mange, reste éveillée, dort, et recommence ; la nuit, elle se rendort aussitôt."""
    found, moment, side = [], _at(now, 30, time(7, 10)), "left"
    while moment < now:
        hour = _hour(moment, now)
        night = hour >= 19 or hour < 6
        # Un biberon entre 17 h et 19 h, noté par le relecteur ; sinon le sein, un côté puis l'autre.
        if hour in (17, 18):
            volume = 10 * chance.randint(10, 14)
            found.append(Entry("bottle", moment, None, {"volumeMl": volume, "contents": "breast_milk"}, by_reviewer=True))
            moment += timedelta(minutes=15)
        else:
            first, second = chance.randint(7, 12), 0 if night else chance.randint(3, 7)
            other = "right" if side == "left" else "left"
            sides = {side: first * 60, other: second * 60}
            end = moment + timedelta(minutes=first + second)
            found.append(Entry("breastfeeding", moment, end, {"firstSide": side, "sides": sides}, by_reviewer=False))
            moment, side = end, other
        if chance.random() < (0.5 if night else 0.85):
            dirty = not night and chance.random() < 0.4
            found.append(Entry("diaper", moment + timedelta(minutes=4), None, {"wet": True, "dirty": dirty}, by_reviewer=chance.random() < 0.5))
        moment += timedelta(minutes=chance.randint(8, 14))
        if not night:
            awake, hour = chance.randint(50, 70), _hour(moment, now)
            if hour in (9, 10):
                found.append(Entry("tummy_time", moment, moment + timedelta(minutes=chance.randint(5, 12)), {}, by_reviewer=chance.random() < 0.5))
            elif hour in (14, 15) and chance.random() < 0.6:
                found.append(Entry("outing", moment, moment + timedelta(minutes=awake - 8), {"location": "Park"}, by_reviewer=True))
            moment += timedelta(minutes=awake)
        # Après 5 h, elle ne fait plus que des sommes courts.
        hour = _hour(moment, now)
        slept = chance.randint(150, 215) if hour >= 19 or hour < 5 else chance.randint(45, 95)
        found.append(Entry("sleep", moment, moment + timedelta(minutes=slept), {}, by_reviewer=chance.random() < 0.5))
        moment += timedelta(minutes=slept + chance.randint(2, 6))
    feeds = [entry for entry in found if entry.type in ("breastfeeding", "bottle")]
    for hours, tenths in ((0, 383), (3, 378), (7, 381), (16, 372)):
        taken = _after_feed(feeds, _at(now, 3, time(16, 0)) + timedelta(hours=hours)) - timedelta(minutes=1)
        found.append(Entry("temperature", taken, None, {"tenthsC": tenths}, by_reviewer=False))
    return found


def _toddler(now, chance):
    """Deux semaines de Tom : une nuit, une sieste, trois couches, une sortie certains jours."""
    found = []
    for days in range(14, -1, -1):
        def at(hour, minute, days=days):
            return _at(now, days, time(hour, minute)) + timedelta(minutes=chance.randint(-12, 12))
        nap = at(13, 0)
        found += [
            Entry("diaper", at(7, 5), None, {"wet": True, "dirty": False}, by_reviewer=False),
            Entry("diaper", at(12, 30), None, {"wet": True, "dirty": chance.random() < 0.7}, by_reviewer=True),
            Entry("sleep", nap, nap + timedelta(minutes=chance.randint(75, 115)), {}, by_reviewer=False),
            Entry("diaper", at(19, 15), None, {"wet": True, "dirty": False}, by_reviewer=True),
        ]
        night = at(19, 50)
        found.append(Entry("sleep", night, night + timedelta(minutes=chance.randint(630, 665)), {}, by_reviewer=True))
        if chance.random() < 0.6:
            out = at(16, 0)
            found.append(Entry("outing", out, out + timedelta(minutes=chance.randint(50, 90)), {"location": "Playground"}, by_reviewer=False))
    return found


def _finish(found, now):
    """Retire ce qui n'a pas eu lieu. Un sommeil coupé par l'heure qu'il est finit dix minutes plus tôt : aucun minuteur ne tourne."""
    kept, limit = [], now - timedelta(minutes=10)
    for entry in sorted(found, key=lambda e: e.start):
        if (entry.end or entry.start) <= now:
            kept.append(entry)
        elif entry.type == "sleep" and limit - entry.start >= timedelta(minutes=20):
            kept.append(entry._replace(end=limit))
    return kept


def _after_feed(feeds, moment):
    """Juste après le premier repas qui suit : elle est réveillée, on ne soigne pas un bébé qui dort."""
    return next(end for end in (feed.end or feed.start for feed in feeds) if end >= moment) + timedelta(minutes=2)


def _at(now, days_ago, time_of_day):
    """Cette heure-là, à l'heure du foyer, mais rendue en UTC : une durée ajoutée reste juste la nuit du changement d'heure."""
    return datetime.combine(now.date() - timedelta(days=days_ago), time_of_day, now.tzinfo).astimezone(timezone.utc)


def _hour(moment, now):
    return moment.astimezone(now.tzinfo).hour
