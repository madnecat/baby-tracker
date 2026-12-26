package fr.candelaresi.serelina.ui.child

import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.feature_bottle
import fr.candelaresi.serelina.ui.resources.feature_breastfeeding
import fr.candelaresi.serelina.ui.resources.feature_breastfeeding_detail
import fr.candelaresi.serelina.ui.resources.feature_contractions
import fr.candelaresi.serelina.ui.resources.feature_diapers
import fr.candelaresi.serelina.ui.resources.feature_growth
import fr.candelaresi.serelina.ui.resources.feature_growth_detail
import fr.candelaresi.serelina.ui.resources.feature_medication
import fr.candelaresi.serelina.ui.resources.feature_night_and_naps
import fr.candelaresi.serelina.ui.resources.feature_night_and_naps_detail
import fr.candelaresi.serelina.ui.resources.feature_outings
import fr.candelaresi.serelina.ui.resources.feature_sleep
import fr.candelaresi.serelina.ui.resources.feature_tummy_time
import org.jetbrains.compose.resources.StringResource

/** Suivie par un parent, et non par un enfant. */
internal const val CONTRACTIONS = "contractions"
private const val SLEEP = "sleep"

/** Une fonction à la carte, avec son code dans l'API. [needs] : sans elle, cette fonction n'a rien à montrer. */
internal enum class PersonFeature(val code: String, val label: StringResource, val detail: StringResource? = null, val needs: String? = null) {
    Breastfeeding("breastfeeding", Res.string.feature_breastfeeding, Res.string.feature_breastfeeding_detail),
    Bottle("bottle", Res.string.feature_bottle),
    Diapers("diapers", Res.string.feature_diapers),
    Sleep(SLEEP, Res.string.feature_sleep),
    NightAndNaps("night_and_naps", Res.string.feature_night_and_naps, Res.string.feature_night_and_naps_detail, needs = SLEEP),
    Outings("outings", Res.string.feature_outings),
    TummyTime("tummy_time", Res.string.feature_tummy_time),
    Medication("medication_temperature", Res.string.feature_medication),
    Growth("growth", Res.string.feature_growth, Res.string.feature_growth_detail),
    Contractions(CONTRACTIONS, Res.string.feature_contractions),
    ;

    companion object {
        fun of(code: String) = entries.first { it.code == code }
    }
}

/** Celles que compte « 7 actives ». */
internal val ShownFeatures: Set<String> = PersonFeature.entries.map { it.code }.toSet()
