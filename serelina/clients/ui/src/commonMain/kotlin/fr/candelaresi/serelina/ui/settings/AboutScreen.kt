package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.account.LegalPage
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.opening.SymbolColors
import fr.candelaresi.serelina.ui.opening.Turning
import fr.candelaresi.serelina.ui.opening.TurningSymbol
import fr.candelaresi.serelina.ui.platform.APP_VERSION
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.about_frozen_milk
import fr.candelaresi.serelina.ui.resources.about_growth
import fr.candelaresi.serelina.ui.resources.about_growth_detail
import fr.candelaresi.serelina.ui.resources.about_legal
import fr.candelaresi.serelina.ui.resources.about_licences
import fr.candelaresi.serelina.ui.resources.about_source
import fr.candelaresi.serelina.ui.resources.about_source_licence
import fr.candelaresi.serelina.ui.resources.about_version_api
import fr.candelaresi.serelina.ui.resources.about_version_app
import fr.candelaresi.serelina.ui.resources.about_warning
import fr.candelaresi.serelina.ui.resources.about_warning_text
import fr.candelaresi.serelina.ui.resources.app_name
import fr.candelaresi.serelina.ui.resources.ic_chart_line
import fr.candelaresi.serelina.ui.resources.ic_code
import fr.candelaresi.serelina.ui.resources.ic_file_text
import fr.candelaresi.serelina.ui.resources.ic_package
import fr.candelaresi.serelina.ui.resources.wordmark_cream
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SOURCE_CODE = "github.com/madnecat/baby-tracker"
private const val GROWTH_STANDARDS = "https://www.who.int/tools/child-growth-standards"

/** « À propos » (planche H6.10). Les versions sont tout en bas ; celle du serveur, seulement s'il répond. */
@Composable
internal fun AboutScreen(place: SettingsPlace, serverVersion: String?) = SettingScreen(place, SettingKind.About) {
    Brand()
    Card(Modifier.fillMaxWidth()) {
        CardTitle(stringResource(Res.string.about_warning))
        Text(stringResource(Res.string.about_warning_text), style = Serelina.type.body)
        Text(stringResource(Res.string.about_frozen_milk), style = Serelina.type.body)
    }
    ListCard {
        LinkRow(
            stringResource(Res.string.about_source),
            Res.drawable.ic_code,
            "https://$SOURCE_CODE",
            detail = stringResource(Res.string.about_source_licence, SOURCE_CODE),
            divider = true,
        )
        LinkRow(stringResource(Res.string.about_growth), Res.drawable.ic_chart_line, GROWTH_STANDARDS, detail = stringResource(Res.string.about_growth_detail), divider = true)
        ListRow(stringResource(Res.string.about_licences), icon = Res.drawable.ic_package, divider = true) { place.navigator.open(Screen.Setting(SettingKind.Licences)) }
        LinkRow(stringResource(Res.string.about_legal), Res.drawable.ic_file_text, LegalPage.Notice.url())
    }
    Versions(serverVersion)
}

@Composable
private fun Brand() = Column(Modifier.fillMaxWidth().padding(vertical = Space.m), Arrangement.spacedBy(Space.m), Alignment.CenterHorizontally) {
    TurningSymbol(if (Serelina.colors.isDark) SymbolColors.OnDark else SymbolColors.OnLight, Turning.Still, turning = false, Modifier.size(72.dp))
    MaterialIcon(painterResource(Res.drawable.wordmark_cream), stringResource(Res.string.app_name), Modifier.height(12.dp), tint = Serelina.colors.text)
}

@Composable
private fun Versions(server: String?) = Column(Modifier.fillMaxWidth().padding(top = Space.s), Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally) {
    CardLabel(stringResource(Res.string.about_version_app, APP_VERSION))
    Appearing(server) { CardLabel(stringResource(Res.string.about_version_api, it)) }
}
