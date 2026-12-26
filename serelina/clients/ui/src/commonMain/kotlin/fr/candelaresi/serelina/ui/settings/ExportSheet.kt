package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.Spinner
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.export_csv
import fr.candelaresi.serelina.ui.resources.export_csv_detail
import fr.candelaresi.serelina.ui.resources.export_first
import fr.candelaresi.serelina.ui.resources.export_intro
import fr.candelaresi.serelina.ui.resources.export_json
import fr.candelaresi.serelina.ui.resources.export_json_detail
import fr.candelaresi.serelina.ui.resources.export_no_room
import fr.candelaresi.serelina.ui.resources.export_note
import fr.candelaresi.serelina.ui.resources.export_unreachable
import fr.candelaresi.serelina.ui.resources.export_waiting
import fr.candelaresi.serelina.ui.resources.ic_download
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * « Exporter le foyer » (planche H6.8) : un format, puis la feuille de partage de l'appareil. [after] : la suite, une fois
 * le fichier prêt.
 */
@Composable
internal fun ColumnScope.ExportSheet(export: HouseholdExport, device: Device, after: () -> Unit) {
    OwnsSending(export)
    var noRoom by remember { mutableStateOf(false) }
    OnDone(export) {
        noRoom = !device.shareFile(it)
        if (!noRoom) after()
    }
    Text(stringResource(Res.string.export_intro), style = Serelina.type.body)
    ListCard {
        FormatRow(ExportFormat.Csv, Res.string.export_csv, Res.string.export_csv_detail, export, divider = true)
        FormatRow(ExportFormat.Json, Res.string.export_json, Res.string.export_json_detail, export)
    }
    val problem = export.problem
    when {
        export.sending -> CardLabel(stringResource(Res.string.export_waiting))
        noRoom -> ProblemNote(stringResource(Res.string.export_no_room))
        problem == ApiProblem.Unreachable -> ProblemNote(stringResource(Res.string.export_unreachable))
        else -> RefusedNote(problem)
    }
    InfoNote(stringResource(Res.string.export_note), icon = Res.drawable.ic_info)
}

@Composable
private fun FormatRow(format: ExportFormat, title: StringResource, detail: StringResource, export: HouseholdExport, divider: Boolean = false) = ListRow(
    stringResource(title),
    detail = stringResource(detail),
    icon = Res.drawable.ic_download,
    divider = divider,
    chevron = false,
    end = if (export.sending && export.format == format) ({ Spinner() }) else null,
) { export.export(format) }

/** « Exporter d'abord », avant de supprimer des données : la feuille d'export ramène ensuite à [from]. */
@Composable
internal fun ExportFirstButton(navigator: Navigator, from: Panel) =
    SecondaryButton(stringResource(Res.string.export_first), { navigator.openPanel(Panel.Export(then = from)) }, Modifier.fillMaxWidth())
