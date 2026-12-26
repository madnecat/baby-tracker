package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.ui.freezer.stock.BagSheet
import fr.candelaresi.serelina.ui.freezer.stock.DiscardBagSheet
import fr.candelaresi.serelina.ui.freezer.stock.ThawSheet
import fr.candelaresi.serelina.ui.freezer.stock.ThawStart
import fr.candelaresi.serelina.ui.freezer.stock.ThawedSheet
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_discard_title
import fr.candelaresi.serelina.ui.resources.bag_title
import fr.candelaresi.serelina.ui.resources.stock_thaw
import fr.candelaresi.serelina.ui.resources.thawed_title
import fr.candelaresi.serelina.ui.resources.thawed_title_one
import org.jetbrains.compose.resources.stringResource

/** Les feuilles du congélateur : une poche, la jeter, décongeler. */
internal class FreezerPanels(private val navigator: Navigator, private val data: MainData) {
    private val session get() = data.freezer

    /** `null` : [panel] n'est pas à elle. */
    @Composable
    fun title(panel: Panel): String? = when (panel) {
        Panel.Thaw -> stringResource(Res.string.stock_thaw)
        is Panel.Thawed -> stringResource(if (panel.references.size == 1) Res.string.thawed_title_one else Res.string.thawed_title)
        is Panel.Bag -> referenceOf(panel.bagId)?.let { stringResource(Res.string.bag_title, it) }.orEmpty()
        is Panel.DiscardBag -> referenceOf(panel.bagId)?.let { stringResource(Res.string.bag_discard_title, it) }.orEmpty()
        else -> null
    }

    /** Décongelée ou jetée, la poche garde son numéro dans l'historique. */
    @Composable
    private fun referenceOf(bagId: String): Int? {
        val answer by session.reader.freezer.collectAsStateWithLifecycle()
        val freezer = answer.value
        return (freezer?.bags.orEmpty() + freezer?.history.orEmpty()).find { it.id == bagId }?.reference
    }

    @Composable
    fun Content(panel: Panel, close: () -> Unit) = when (panel) {
        Panel.Thaw -> ThawSheet(ThawStart(data.today.today?.quickEntry?.lastBottleMl, nameOf(data.person)), session, ::showThawed)
        is Panel.Thawed -> ThawedSheet(panel.bagIds, panel.references, session.undo, close)
        is Panel.Bag -> BagSheet(panel.bagId, session, canManage = data.hasTabs, ::showThawed, onDiscard = { navigator.openPanel(Panel.DiscardBag(panel.bagId)) }, close)
        is Panel.DiscardBag -> DiscardBagSheet(panel.bagId, session, close)
        else -> Unit
    }

    private fun showThawed(bags: List<FreezerBagResponse>) = bags.sortedBy { it.expiresOn }.let { sorted ->
        navigator.openPanel(Panel.Thawed(sorted.map { it.id }, sorted.map { it.reference }))
    }
}
