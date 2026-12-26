package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.EmptyMessage
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.RowMark
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.DETAIL_WEIGHT
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.nochild.FullHeight
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.freezer
import fr.candelaresi.serelina.ui.resources.freezer_stock
import fr.candelaresi.serelina.ui.resources.ic_snowflake
import fr.candelaresi.serelina.ui.resources.stock_bags
import fr.candelaresi.serelina.ui.resources.stock_empty_caregiver
import fr.candelaresi.serelina.ui.resources.stock_empty_text
import fr.candelaresi.serelina.ui.resources.stock_empty_title
import fr.candelaresi.serelina.ui.resources.stock_freeze
import fr.candelaresi.serelina.ui.resources.stock_frozen_on
import fr.candelaresi.serelina.ui.resources.stock_last_day
import fr.candelaresi.serelina.ui.resources.stock_thaw
import fr.candelaresi.serelina.ui.resources.stock_until
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.resources.thaw_reference
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.tabular
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.dayText
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** À partir de cette largeur, l'historique passe à droite des poches. */
private val SideBySide = 560.dp

/** Le congélateur d'un aidant, ouvert depuis sa carte d'Aujourd'hui (planche H5.22). */
@Composable
internal fun FreezerScreen(navigator: Navigator, session: FreezerSession) =
    AppScreen(stringResource(Res.string.freezer), back = BackLink(stringResource(Res.string.tab_today)) { navigator.back(Screen.Freezer) }) {
        StockView(navigator, session, canManage = false)
    }

/**
 * Les poches du foyer et leur historique (planches H5.9, H5.20, H5.21 et H10.7). [canManage] : faux pour un aidant, qui ne
 * fait que décongeler. [top] : ce qui reste en tête, au-dessus du résumé.
 */
@Composable
internal fun StockView(navigator: Navigator, session: FreezerSession, canManage: Boolean, top: @Composable () -> Unit = {}) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val answer by session.reader.freezer.collectAsStateWithLifecycle()
    val freezer = answer.value
    val wide = maxWidth >= SideBySide
    val beside = wide && !freezer?.history.isNullOrEmpty()
    val onFreeze = { navigator.openPanel(Panel.FreezeBag) }.takeIf { canManage }
    // Sur téléphone, une feuille cache la liste : rien à y marquer.
    val open = (navigator.panel as? Panel.Bag)?.bagId.takeIf { LocalScreenContext.current.window != WindowClass.Compact }
    if (freezer != null && freezer.bags.isEmpty() && freezer.history.isEmpty()) return@BoxWithConstraints FullHeight { visible ->
        Column(Modifier.heightIn(min = visible.height), Arrangement.SpaceBetween) {
            top()
            EmptyStock(onFreeze)
            // Le message reste au milieu de ce que le sélecteur laisse.
            Spacer(Modifier)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
        ScrollingColumn(Modifier.weight(1f)) {
            top()
            if (freezer == null) return@ScrollingColumn NothingYet(answer.problem, session.reader::retry)
            RefusedNote(answer.problem, session.reader::retry)
            if (freezer.bags.isEmpty()) EmptyStock(onFreeze) else {
                StockSummary(freezer) { navigator.openPanel(Panel.Thaw) }
                BagsCard(freezer, session.highlighted.value, open) { navigator.openPanel(Panel.Bag(it.id)) }
            }
            if (!beside) HistoryCard(freezer, session.historyUndo)
        }
        // La même colonne que la fiche d'une personne : le sélecteur au-dessus de la liste ne bouge pas d'une vue à l'autre.
        if (beside) ScrollingColumn(Modifier.weight(DETAIL_WEIGHT)) { HistoryCard(freezer, session.historyUndo) }
    }
}

/** « 7 poches · 820 ml », la prochaine à sortir, et « Décongeler du lait ». */
@Composable
private fun StockSummary(freezer: FreezerResponse, onThaw: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    val summary = freezer.summary
    val first = freezer.bags.first()
    Text(pluralStringResource(Res.plurals.freezer_stock, summary.bagCount, summary.bagCount, volumeText(summary.totalMl)), style = Serelina.type.figure)
    CardLabel(
        if (first.expiresOn == freezer.today) stringResource(Res.string.stock_last_day, first.reference)
        else stringResource(Res.string.stock_until, first.reference, dayAndMonth(first.expiry)),
    )
    PrimaryButton(stringResource(Res.string.stock_thaw), onThaw, Modifier.fillMaxWidth().padding(top = Space.s))
}

/** Les poches, de la plus urgente à la moins. [chosen] : celles de l'option choisie dans « Décongeler du lait », ouvert à côté ; [open] : celle dont la fiche l'est. */
@Composable
private fun BagsCard(freezer: FreezerResponse, chosen: Set<String>, open: String?, onOpen: (FreezerBagResponse) -> Unit) {
    val today = LocalDate.parse(freezer.today)
    GroupName(stringResource(Res.string.stock_bags), Modifier.padding(start = Space.xs, top = Space.s))
    ListCard {
        freezer.bags.forEachIndexed { index, bag ->
            val last = bag.expiresOn == freezer.today
            ListRow(
                volumeText(bag.quantityMl),
                detail = stringResource(Res.string.stock_frozen_on, dayText(LocalDate.parse(bag.frozenOn), today)),
                mark = { ReferenceMark(bag.reference, filled = bag.id in chosen) },
                divider = index < freezer.bags.lastIndex,
                selected = bag.id == open,
                end = {
                    Text(
                        leftText(bag, today),
                        color = if (last) Serelina.colors.text else Serelina.colors.text2,
                        style = if (last) Serelina.type.button else Serelina.type.label,
                    )
                },
            ) { onOpen(bag) }
        }
    }
}

/** Le numéro écrit sur la poche. */
@Composable
internal fun ReferenceMark(reference: Int, filled: Boolean = false, pale: Boolean = false) = RowMark(filled) {
    val color = if (filled) Serelina.colors.onPrimary else if (pale) Serelina.colors.text3 else Serelina.colors.text
    val spoken = stringResource(Res.string.thaw_reference, reference)
    Text("$reference", Modifier.semantics { contentDescription = spoken }, color = color, style = Serelina.type.button.tabular())
}

/** Aucune poche (planche H5.20). [onFreeze] : `null` pour un aidant. */
@Composable
private fun EmptyStock(onFreeze: (() -> Unit)?) = Column(Modifier.fillMaxWidth().padding(vertical = Space.xxxl), horizontalAlignment = Alignment.CenterHorizontally) {
    EmptyMessage(
        Res.drawable.ic_snowflake,
        stringResource(Res.string.stock_empty_title),
        stringResource(if (onFreeze == null) Res.string.stock_empty_caregiver else Res.string.stock_empty_text),
    ) { if (onFreeze != null) PrimaryButton(stringResource(Res.string.stock_freeze), onFreeze, Modifier.fillMaxWidth()) }
}
