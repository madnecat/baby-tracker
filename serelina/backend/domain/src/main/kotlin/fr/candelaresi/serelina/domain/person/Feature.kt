package fr.candelaresi.serelina.domain.person

/**
 * Les fonctions à la carte (B-106 ; base-de-donnees.md, « Fonctions » ; design/decisions.md).
 *
 * Elles s'activent **par personne** : chaque enfant a les siennes, et chaque parent les siennes sur sa
 * fiche adulte. Une fonction désactivée cache ses saisies sans les effacer. Le congélateur n'en fait pas
 * partie : il est au foyer, toujours actif (décision de Thomas du 2026-12-22, B-119).
 *
 * [code] est la valeur de l'API et de la base (`person_features.feature`, contrainte CHECK de V002).
 */
enum class Feature(val code: String, val forChild: Boolean, val forAdult: Boolean) {
    BREASTFEEDING("breastfeeding", forChild = true, forAdult = false),
    BOTTLE("bottle", forChild = true, forAdult = false),
    DIAPERS("diapers", forChild = true, forAdult = false),
    SLEEP("sleep", forChild = true, forAdult = false),
    NIGHT_AND_NAPS("night_and_naps", forChild = true, forAdult = false),
    OUTINGS("outings", forChild = true, forAdult = false),
    TUMMY_TIME("tummy_time", forChild = true, forAdult = false),
    MEDICATION_TEMPERATURE("medication_temperature", forChild = true, forAdult = true),
    GROWTH("growth", forChild = true, forAdult = false),

    /** « Grossesse et contractions » : une fonction de la personne enceinte, sur sa fiche adulte (parents non genrés). */
    CONTRACTIONS("contractions", forChild = false, forAdult = true),
    ;

    /** Cette fonction a-t-elle un sens pour cette sorte de personne ? (écrans H6.3 et « Fonctions d'un parent ») */
    fun appliesTo(kind: PersonKind): Boolean = when (kind) {
        PersonKind.CHILD -> forChild
        PersonKind.ADULT -> forAdult
    }

    companion object {
        /**
         * Les essentiels, activés d'office pour un nouvel enfant (api.md, `POST …/persons`) : tétée et
         * biberon, couches, sommeil, médicaments et température. Le reste se propose plus tard (H1.6).
         */
        val ESSENTIALS: List<Feature> = listOf(BREASTFEEDING, BOTTLE, DIAPERS, SLEEP, MEDICATION_TEMPERATURE)

        /**
         * Activées d'office sur la fiche adulte d'un parent (décision de Thomas du 2026-12-20) : « Médicaments et
         * température ». Pas « Grossesse et contractions » : elle ne concerne que la personne enceinte, avant la
         * naissance ; elle se propose quand un enfant à venir est ajouté, et s'active dans Réglages.
         */
        val ADULT_DEFAULTS: List<Feature> = listOf(MEDICATION_TEMPERATURE)

        /** La fonction de ce texte, ou `null` s'il n'en est pas une. */
        fun parse(code: String): Feature? = entries.firstOrNull { it.code == code }

        /** Une fonction déjà en base, donc déjà vérifiée (contrainte CHECK). */
        fun trusted(stored: String): Feature = requireNotNull(parse(stored)) { "unknown feature in database" }
    }
}
