"""Les saisies inventées tiennent debout à toute heure et toute l'année, changements d'heure compris.

    python3 -m unittest discover serelina/tools/demo-apple
"""
import unittest
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

from family import CHILDREN, LEA, TIMEZONE, entries, medicines


class FamilyTest(unittest.TestCase):
    def test_every_hour_of_a_year(self):
        start = datetime(2027, 1, 1, tzinfo=timezone.utc)
        for hours in range(0, 24 * 366, 7):
            now = (start + timedelta(hours=hours)).astimezone(ZoneInfo(TIMEZONE))
            for child in CHILDREN:
                found, last = entries(child, now), {}
                with self.subTest(now=now, child=child.name):
                    for entry in found:
                        self.assertLessEqual(entry.end or entry.start, now)
                        if entry.end:
                            self.assertGreater(entry.end, entry.start)
                            # Jamais deux sommeils ou deux tétées en même temps.
                            self.assertGreaterEqual(entry.start, last.get(entry.type, entry.start))
                            last[entry.type] = entry.end
                    if child is LEA:
                        self.assertLess(now - max(e.end or e.start for e in found), timedelta(hours=1, minutes=45))
                    self.assertTrue(all(dose < now for medicine in medicines(child, now) for dose in medicine.doses))


if __name__ == "__main__":
    unittest.main()
