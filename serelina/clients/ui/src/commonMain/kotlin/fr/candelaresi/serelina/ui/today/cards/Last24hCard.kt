package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.Last24hCard
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLine
import fr.candelaresi.serelina.ui.components.CardLines
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.eventDetail
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.count_sleep
import fr.candelaresi.serelina.ui.resources.last_24h
import fr.candelaresi.serelina.ui.resources.last_24h_empty
import fr.candelaresi.serelina.ui.resources.last_24h_medications
import fr.candelaresi.serelina.ui.resources.last_24h_temperatures
import fr.candelaresi.serelina.ui.resources.today_link_journal
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * « Dernières 24 h » (planches H1.2, H1.14 et H9.2) : la frise, les compteurs, les dernières saisies.
 *
 * [adult] : la fiche d'un parent n'a ni repas ni sommeil ; ses comptes sont dans le titre, et ses saisies ont une icône.
 */
@Composable
internal fun Last24hCard(day: Last24hCard, now: Instant, adult: Boolean, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(
        stringResource(Res.string.last_24h),
        end = if (onOpen == null) null else ({ CardLink(stringResource(Res.string.today_link_journal)) }),
    )
    if (adult) {
        CardTitle(adultHeadline(day))
    } else if (day.segments.isEmpty() && day.latest.isEmpty()) {
        // Un cadre vide plutôt que des zéros (planches H1.7 et H7.7).
        Box(Modifier.fillMaxWidth().height(30.dp).border(Sizes.hairline, Serelina.colors.line, Shapes.field))
        CardHint(stringResource(Res.string.last_24h_empty))
    } else {
        Timeline(day.segments, now)
        Counters(
            feeds(day.feeds),
            diapers(day.diapers),
            Counter(durationText(day.sleepMinutes.minutes), stringResource(Res.string.count_sleep)),
        )
    }
    if (day.latest.isNotEmpty()) {
        CardLines(day.latest.map { latestLine(it, day, withIcon = adult) })
    }
}

/** « 2 médicaments · 1 température ». */
@Composable
private fun adultHeadline(day: Last24hCard): String = listOfNotNull(
    day.medications.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.last_24h_medications, it, it) },
    day.temperatures.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.last_24h_temperatures, it, it) },
).joinToString(SEPARATOR).ifEmpty { stringResource(Res.string.last_24h_empty) }

/** « 13:50 · Paracétamol » et « 2,5 ml ». */
@Composable
private fun latestLine(event: EventResponse, day: Last24hCard, withIcon: Boolean) = CardLine(
    listTime(event.start) + SEPARATOR + eventName(event, day.medicationNames),
    eventDetail(event),
    event.kind?.icon?.takeIf { withIcon },
)
