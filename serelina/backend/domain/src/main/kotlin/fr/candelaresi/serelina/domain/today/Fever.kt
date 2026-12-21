package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import java.time.Duration
import java.time.Instant

/**
 * La carte « Fièvre en cours » (H1.3) : seulement s'il y a une **mesure récente** de température, la plus récente
 * de moins de [RECENT] ; avec la dernière prise de médicament des [DOSE_LOOKBACK] dernières heures (« il y a 2 h ·
 * paracétamol à 13:50 »). **Aucun seuil** de température ni diagnostic (design : « sans seuil ni diagnostic ») :
 * c'est la mesure récente qui fait la carte, pas sa valeur.
 */
data class Fever(val temperature: Event, val lastDose: Event?) {
    companion object {
        /** Une mesure plus ancienne n'est plus « en cours » (une prise de paracétamol tient de 4 à 6 h). */
        val RECENT: Duration = Duration.ofHours(6)

        val DOSE_LOOKBACK: Duration = Duration.ofHours(24)

        /** [latestTemperature] et [latestDose] : les plus récentes de la personne, quelles qu'elles soient. */
        fun of(latestTemperature: Event?, latestDose: Event?, now: Instant): Fever? {
            val temperature = latestTemperature?.takeIf { it.type == EventType.TEMPERATURE } ?: return null
            if (Duration.between(temperature.startedAt, now) > RECENT) return null
            val dose = latestDose?.takeIf { it.type == EventType.MEDICATION && Duration.between(it.startedAt, now) <= DOSE_LOOKBACK }
            return Fever(temperature, dose)
        }
    }
}
