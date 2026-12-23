package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.components.PersonTag
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.today_caregiver_tag
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.longDate
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * La petite ligne au-dessus du titre : « Mardi 2 déc. ». Sur la fiche d'un parent, son nom d'abord ; pour un aidant, le
 * nom de l'enfant (planches H1.1, H1.14 et H5.8). Pas d'heure : le téléphone l'affiche juste au-dessus.
 */
@Composable
internal fun todayOverline(reader: CardReader, now: Instant): String {
    val named = reader.adult || reader.caregiver
    val date = longDate(LocalHouseholdClock.current.local(now).date, short = LocalScreenContext.current.window == WindowClass.Compact, inSentence = named)
    return listOfNotNull(reader.name.takeIf { named }, date).joinToString(SEPARATOR)
}

/** « Nounou · aidant » (planche H5.8) : qui est connecté, sur un téléphone qui passe parfois de main en main. */
@Composable
internal fun CaregiverTag(name: String) = PersonTag(ShownPerson(name), text = stringResource(Res.string.today_caregiver_tag, name))
