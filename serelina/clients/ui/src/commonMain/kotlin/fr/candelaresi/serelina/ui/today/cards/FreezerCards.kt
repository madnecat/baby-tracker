package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerSummary
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.freezer
import fr.candelaresi.serelina.ui.resources.freezer_bag
import fr.candelaresi.serelina.ui.resources.freezer_bag_first
import fr.candelaresi.serelina.ui.resources.freezer_empty
import fr.candelaresi.serelina.ui.resources.freezer_expiring
import fr.candelaresi.serelina.ui.resources.freezer_more
import fr.candelaresi.serelina.ui.resources.freezer_stock
import fr.candelaresi.serelina.ui.resources.freezer_thaw
import fr.candelaresi.serelina.ui.resources.freezer_today
import fr.candelaresi.serelina.ui.resources.freezer_tomorrow
import fr.candelaresi.serelina.ui.resources.freezer_undo
import fr.candelaresi.serelina.ui.resources.ic_snowflake
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.weekday
import fr.candelaresi.serelina.ui.units.volumeText
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Au-delà, « et 4 autres » : la carte est un rappel, la liste est dans le Foyer. */
private const val BAGS_SHOWN = 3

/** « 3 poches périment cette semaine » (planche H1.13), pour un parent. */
@Composable
internal fun FreezerExpiringCard(bags: List<FreezerBagResponse>, now: Instant, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    FreezerHeader(onOpen)
    CardTitle(pluralStringResource(Res.plurals.freezer_expiring, bags.size, bags.size))
    val shown = bags.take(BAGS_SHOWN).mapIndexed { index, bag ->
        val day = expiryDay(LocalDate.parse(bag.expiresOn), now)
        // La quantité, pour la première seulement : c'est elle qu'on sort.
        if (index == 0) stringResource(Res.string.freezer_bag_first, bag.reference, volumeText(bag.quantityMl), day)
        else stringResource(Res.string.freezer_bag, bag.reference, day)
    }
    val others = bags.size - BAGS_SHOWN
    val more = if (others > 0) pluralStringResource(Res.plurals.freezer_more, others, others) else null
    CardLabel(shown.plus(more).filterNotNull().joinToString(SEPARATOR))
}

/** « aujourd'hui », « demain », « jeudi » : dans sept jours au plus, le jour suffit. */
@Composable
private fun expiryDay(day: LocalDate, now: Instant): String = when (LocalHouseholdClock.current.local(now).date.daysUntil(day)) {
    0 -> stringResource(Res.string.freezer_today)
    1 -> stringResource(Res.string.freezer_tomorrow)
    7 -> dayAndMonth(day)
    else -> weekday(day)
}

/**
 * Le congélateur d'un aidant (planches H5.8 et H1.21) : sa seule entrée vers les poches. Sans poche, la carte reste tant
 * qu'il peut annuler sa dernière décongélation.
 */
@Composable
internal fun FreezerStockCard(freezer: FreezerSummary, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    FreezerHeader(onOpen)
    val empty = freezer.bagCount == 0
    Text(
        if (empty) stringResource(Res.string.freezer_empty)
        else pluralStringResource(Res.plurals.freezer_stock, freezer.bagCount, freezer.bagCount, volumeText(freezer.totalMl)),
        style = Serelina.type.figure,
    )
    CardLabel(stringResource(if (empty) Res.string.freezer_undo else Res.string.freezer_thaw))
}

@Composable
private fun FreezerHeader(onOpen: (() -> Unit)?) =
    CardHeader(stringResource(Res.string.freezer), Res.drawable.ic_snowflake, end = if (onOpen == null) null else ({ CardLink() }))
