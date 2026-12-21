// Fige les réponses de l'estimation de sommeil de la 0.20 (web/src/lib/sleep.js) pour vérifier le portage
// Kotlin (B-112, domain/sleep) : mêmes saisies, même instant, mêmes réponses. Le portage ne refond rien
// (décision de Thomas du 2026-12-09) ; ce fichier garantit qu'il ne change rien non plus.
//
// Relancer seulement si la 0.20 change (elle ne devrait plus) :
//   cd serelina/tools/sleep-golden && TZ=Europe/Paris node generate.mjs
// Le fuseau compte : la 0.20 calcule en heure locale du navigateur ; le portage, dans le fuseau du foyer.
import { writeFileSync } from 'node:fs';
import { detectPhase, normalizeSleeps, observedWakeWindows, predictNextSleep, sleepStats, ageInWeeksAt } from '../../../web/src/lib/sleep.js';
import { SLEEP_SCENARIOS, scenarioChild } from '../../../web/src/lib/sleepScenarios.js';
import { dobForAgeWeeks, generateSleepLog } from '../../../web/src/lib/sleepFixtures.js';

if (Intl.DateTimeFormat().resolvedOptions().timeZone !== 'Europe/Paris') {
  throw new Error('Lancer avec TZ=Europe/Paris');
}

const HOUR = 3600000;
const iso = (t) => (t == null ? null : new Date(Math.round(t)).toISOString());

function prediction(events, child, now) {
  const p = predictNextSleep(events, child, now);
  return {
    state: p.state,
    kind: p.kind,
    from: iso(p.from),
    to: iso(p.to),
    point: iso(p.point),
    minutes: p.minutes ?? null,
    pastTypical: p.pastTypical ?? null,
    confidence: p.confidence,
    lastWakeAt: iso(p.lastWakeAt),
    asleepSince: iso(p.asleepSince),
    staleHistory: p.staleHistory ?? false,
    suspectRunningSleep: p.suspectRunningSleep ?? false,
    phase: p.phase,
    disturbed: p.disturbed,
    disturbanceReason: p.disturbanceReason,
    napRegime: p.napRegime,
    nightWindow: p.nightWindow,
    lowQuality: p.dataQuality.lowQuality,
    source: p.basis.source,
    samples: p.basis.samples,
    slot: p.basis.slot ?? null,
    adjustments: p.basis.adjustments ?? [],
    flags: p.basis.flags,
  };
}

function caseOf(name, events, child, now) {
  const stats = sleepStats(events, child, now, 7);
  const { intervals } = normalizeSleeps(events, now);
  const windows = observedWakeWindows(intervals, events, ageInWeeksAt(child?.dateOfBirth, now), now);
  return {
    name,
    now: iso(now),
    dateOfBirth: child?.dateOfBirth ?? null,
    // Compact : [type, début, fin] en millisecondes depuis 1970 (fin vide : minuteur en cours).
    events: events.map((e) => [e.type, new Date(e.startedAt).getTime(), e.endedAt ? new Date(e.endedAt).getTime() : null]),
    prediction: prediction(events, child, now),
    phase: detectPhase(intervals, windows, child, now).phase,
    rolling24: stats.rolling24,
    perDay: stats.perDay.map((d) => d.minutes),
    windows: windows.length,
    excludedWindows: windows.filter((w) => w.excluded).length,
  };
}

const cases = [];
const NOW = new Date(2026, 5, 15, 14, 30, 0).getTime();
for (const [name, scenario] of Object.entries(SLEEP_SCENARIOS)) {
  for (const shift of [0, 7]) {
    const now = NOW + shift * HOUR;
    const events = scenario.build(NOW);
    cases.push(caseOf(`${name}+${shift}h`, events, scenarioChild(name, NOW), now));
  }
}
// Profils générés à plusieurs âges, et un changement d'heure (25 octobre 2026, heure d'hiver).
const kinds = [['newborn', 5], ['consolidating', 10], ['naps3', 30], ['naps2to1', 70], ['circadian', 14], ['naps2', 40]];
for (const [kind, weeks] of kinds) {
  for (const endAt of [NOW, new Date(2026, 9, 26, 9, 0, 0).getTime()]) {
    const { events } = generateSleepLog({ kind, days: 21, endAt, dob: dobForAgeWeeks(weeks, endAt), seed: weeks });
    const child = { dateOfBirth: dobForAgeWeeks(weeks, endAt).slice(0, 10) };
    cases.push(caseOf(`${kind}-${weeks}w@${iso(endAt)}`, events, child, endAt + HOUR));
  }
}
cases.push(caseOf('sans date de naissance', SLEEP_SCENARIOS.newborn.build(NOW), null, NOW));

writeFileSync(new URL('../../backend/domain/src/test/resources/sleep/golden-0.20.json', import.meta.url), JSON.stringify(cases) + '\n');
console.log(`${cases.length} cas écrits`);
