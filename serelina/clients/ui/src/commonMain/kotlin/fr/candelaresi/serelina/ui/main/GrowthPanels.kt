package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.growth.ReferenceSheet
import fr.candelaresi.serelina.ui.growth.date
import fr.candelaresi.serelina.ui.growth.measure.MeasureSheet
import fr.candelaresi.serelina.ui.growth.measure.RemoveMeasureSheet
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.measure_new
import fr.candelaresi.serelina.ui.resources.measure_of
import fr.candelaresi.serelina.ui.resources.measure_remove_title
import fr.candelaresi.serelina.ui.resources.reference_title
import org.jetbrains.compose.resources.stringResource

/** Les feuilles de la croissance : une mesure, sa suppression, et la référence des courbes. */
internal class GrowthPanels(private val navigator: Navigator, private val session: GrowthSession) {
    /** `null` : [panel] n'est pas à elle. */
    @Composable
    fun title(panel: Panel): String? = when (panel) {
        is Panel.Measure -> {
            val growth by session.reader.growth.collectAsState()
            val date = panel.measurementId?.let { id -> growth.value?.measurements?.find { it.id == id } }?.date
            if (date == null) stringResource(Res.string.measure_new) else stringResource(Res.string.measure_of, measureDay(date))
        }
        is Panel.RemoveMeasure -> stringResource(Res.string.measure_remove_title)
        is Panel.GrowthReference -> stringResource(Res.string.reference_title)
        else -> null
    }

    @Composable
    fun Content(panel: Panel, close: () -> Unit) = when (panel) {
        is Panel.Measure -> MeasureSheet(panel.measurementId, session, onRemove = { navigator.openPanel(Panel.RemoveMeasure(session.person.id, it)) }, close)
        is Panel.RemoveMeasure -> RemoveMeasureSheet(panel.measurementId, session, close)
        is Panel.GrowthReference -> ReferenceSheet(session, close)
        else -> Unit
    }
}
