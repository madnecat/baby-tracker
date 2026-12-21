package fr.candelaresi.serelina.app.history

import java.time.Duration

// Les fenêtres de lecture des saisies partagées par Aujourd'hui, les Tendances et le Journal (B-112).

/** L'estimation du sommeil rejoue 22 jours (phases) ; un jour de plus pour une nuit à cheval. */
internal val SLEEP_HISTORY: Duration = Duration.ofDays(23)

/** Une saisie peut être datée jusqu'à 5 minutes dans le futur (horloges décalées, api.md). */
internal val ENTRY_AHEAD: Duration = Duration.ofMinutes(5)
