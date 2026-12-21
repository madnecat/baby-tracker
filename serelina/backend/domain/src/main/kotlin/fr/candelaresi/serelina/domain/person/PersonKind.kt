package fr.candelaresi.serelina.domain.person

// Les valeurs fermées d'une personne (B-106 ; base-de-donnees.md, table `persons`). Chaque [code] est la
// valeur de l'API et de la base (contraintes CHECK de V002).

/** Un enfant, ou la fiche adulte d'un parent (ses propres contractions, médicaments, températures). */
enum class PersonKind(val code: String) {
    CHILD("child"),
    ADULT("adult"),
    ;

    companion object {
        fun trusted(stored: String): PersonKind = requireNotNull(entries.firstOrNull { it.code == stored }) { "unknown kind in database" }
    }
}

/** Le sexe d'un enfant : il sert aux accords des textes et aux courbes OMS (H7.4). */
enum class Sex(val code: String) {
    FEMALE("female"),
    MALE("male"),
    UNSPECIFIED("unspecified"),
    ;

    companion object {
        fun parse(code: String): Sex? = entries.firstOrNull { it.code == code }

        fun trusted(stored: String): Sex = requireNotNull(parse(stored)) { "unknown sex in database" }
    }
}

/** Les courbes OMS d'un enfant de sexe « non précisé » : filles ou garçons (H4.7, `persons.growth_reference`). */
enum class GrowthReference(val code: String) {
    FEMALE("female"),
    MALE("male"),
    ;

    companion object {
        fun parse(code: String): GrowthReference? = entries.firstOrNull { it.code == code }

        fun trusted(stored: String): GrowthReference = requireNotNull(parse(stored)) { "unknown growth reference in database" }

        /**
         * Les courbes d'un enfant (B-109) : son sexe, ou, s'il est « non précisé », la référence choisie une fois
         * ([chosen], H4.7). `null` : pas encore choisie, l'app la demande avant d'afficher les courbes.
         */
        fun of(sex: Sex?, chosen: GrowthReference?): GrowthReference? = when (sex) {
            Sex.FEMALE -> FEMALE
            Sex.MALE -> MALE
            Sex.UNSPECIFIED, null -> chosen
        }
    }
}
