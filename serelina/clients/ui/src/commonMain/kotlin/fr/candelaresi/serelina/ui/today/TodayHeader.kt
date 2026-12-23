package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.components.PersonTag
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.today_caregiver_tag
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.time.spokenTimeWithMinutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * La petite ligne au-dessus du titre : « Mardi 2 déc. · 14 h 05 ». Pour un parent, son nom d'abord ; pour un aidant, le
 * nom de l'enfant, sans l'heure (planches H1.1, H1.14 et H5.8).
 */
@Composable
internal fun todayOverline(reader: CardReader, now: Instant): String {
    val time = LocalHouseholdClock.current.local(now)
    val named = reader.adult || reader.caregiver
    val date = longDate(time.date, short = LocalScreenContext.current.window == WindowClass.Compact, inSentence = named)
    return listOfNotNull(reader.name.takeIf { named }, date, spokenTimeWithMinutes(time.time).takeUnless { reader.caregiver }).joinToString(SEPARATOR)
}

/** « Nounou · aidant » (planche H5.8) : qui est connecté, sur un téléphone qui passe parfois de main en main. */
@Composable
internal fun CaregiverTag(name: String) = PersonTag(name, text = stringResource(Res.string.today_caregiver_tag, name))
