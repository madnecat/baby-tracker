package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.display.TodayCardsPreference

/**
 * L'ordre des cartes d'Aujourd'hui (H1.1 à H1.10). En tête, toujours, ce qui presse : minuteurs, fièvre, puis les
 * états et rappels (aucun enfant, naissance à venir, premier jour, suggestion). Ensuite, en ordre **automatique**,
 * l'ordre du moment (matin : résumé de la nuit d'abord ; journée ; nuit), ou l'ordre **fixe** choisi dans
 * « Modifier les cartes » (les rappels restent juste après la tête) ; les cartes masquées disparaissent. Une carte absente (rien à montrer) est sautée.
 */
object TodayLayout {
    private val HEAD = listOf(TodayCard.TIMERS, TodayCard.FEVER, TodayCard.NO_CHILD, TodayCard.BIRTH, TodayCard.FIRST_DAY, TodayCard.SUGGESTION)

    private val BY_MOMENT = mapOf(
        DayMoment.MORNING to listOf(
            TodayCard.NIGHT_SUMMARY, TodayCard.NEXT_SLEEP, TodayCard.CONTRACTIONS_LAST_HOUR, TodayCard.MEDICATIONS,
            TodayCard.FREEZER_EXPIRING, TodayCard.LAST_24H, TodayCard.LAST_TIMES, TodayCard.FREEZER, TodayCard.UPCOMING,
        ),
        DayMoment.DAY to listOf(
            TodayCard.NEXT_SLEEP, TodayCard.CONTRACTIONS_LAST_HOUR, TodayCard.MEDICATIONS, TodayCard.FREEZER_EXPIRING,
            TodayCard.LAST_24H, TodayCard.LAST_TIMES, TodayCard.FREEZER, TodayCard.UPCOMING, TodayCard.NIGHT_SUMMARY,
        ),
        DayMoment.NIGHT to listOf(
            TodayCard.CONTRACTIONS_LAST_HOUR, TodayCard.LAST_TIMES, TodayCard.NEXT_SLEEP, TodayCard.MEDICATIONS,
            TodayCard.LAST_24H, TodayCard.UPCOMING, TodayCard.FREEZER, TodayCard.FREEZER_EXPIRING, TodayCard.NIGHT_SUMMARY,
        ),
    )

    /**
     * Les cartes [present] (celles qui ont quelque chose à montrer), dans l'ordre à afficher. Avec le bloc de nuit
     * ([nightBlock], H1.5 : un enfant né, pendant la plage de nuit), l'écran reste sombre et calme : le bloc seul et
     * les minuteurs en cours (décision de Thomas du 21 déc.). Deux exceptions : l'état « premier jour », pour ne pas
     * montrer un écran vide à la première ouverture, et la carte Congélateur, que seul l'aidant a : c'est sa seule
     * entrée, et il décongèle nuit et jour (décision de Thomas du 22 déc.).
     */
    fun order(present: Set<TodayCard>, moment: DayMoment, preference: TodayCardsPreference, nightBlock: Boolean = false): List<TodayCard> {
        if (nightBlock) return listOf(TodayCard.TIMERS, TodayCard.FIRST_DAY, TodayCard.FREEZER).filter { it in present }
        val automatic = BY_MOMENT.getValue(moment)
        val body = if (preference.fixed) {
            // Les rappels (congélateur, contractions, médicaments) gardent leur place en tête du corps ; l'ordre
            // choisi range les cartes de « Modifier les cartes ».
            val chosen = preference.order.filter { it.hideable }
            automatic.filter { !it.hideable } + chosen + automatic.filter { it.hideable && it !in chosen }
        } else {
            automatic
        }
        return (HEAD + body).filter { it in present && it !in preference.hidden }
    }
}
