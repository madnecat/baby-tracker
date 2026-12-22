package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.AlertButton
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.Checkbox
import fr.candelaresi.serelina.ui.components.ChoiceChip
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.GiantButton
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_settings
import fr.candelaresi.serelina.ui.theme.Space

@Composable
internal fun ButtonsSection() = Section("Boutons") {
    EqualRow {
        PrimaryButton("Enregistrer", {})
        SecondaryButton("Annuler", {})
    }
    Card {
        EqualRow {
            SecondaryButton("Pause", {}, size = ButtonSize.Card)
            SecondaryButton("Changer", {}, size = ButtonSize.Card)
            PrimaryButton("Arrêter", {}, size = ButtonSize.Card)
        }
    }
    PrimaryButton("Continuer", {}, Modifier.fillMaxWidth(), enabled = false)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
        TextAction("Plus tard", {})
        IconAction(Res.drawable.ic_settings, "Réglages", {})
    }
    AlertButton("Supprimer le compte", {}, Modifier.fillMaxWidth())
    GiantButton("Contraction", "un appui au début", {}, Modifier.fillMaxWidth())
    PrimaryButton("Réveil", {}, Modifier.fillMaxWidth(), ButtonSize.Night)
}

@Composable
internal fun ChoicesSection() = Section("Pastilles et sélecteurs") {
    var time by remember { mutableIntStateOf(1) }
    var quality by remember { mutableStateOf(setOf("Efficace")) }
    var zoom by remember { mutableIntStateOf(0) }
    var period by remember { mutableIntStateOf(1) }
    GroupLabel("Quand (un seul choix)")
    SingleChoiceChips(listOf("Maintenant", "−10 min", "−30 min", "Autre…"), time, { time = it })
    GroupLabel("Facultatif, un nouvel appui retire")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        listOf("Efficace", "Rassasiée").forEach {
            ChoiceChip(it, it in quality, { quality = if (it in quality) quality - it else quality + it })
        }
        ChoiceChip("Indisponible", selected = false, onClick = {}, enabled = false)
    }
    SegmentedControl(listOf("Jour", "Semaine", "Mois"), zoom, { zoom = it })
    SegmentedControl(listOf("7 jours", "30 jours", "3 mois"), period, { period = it }, Modifier.fillMaxWidth(), fill = true)
}

@Composable
internal fun FieldsSection() = Section("Champs, case et interrupteur") {
    val email = rememberTextFieldState()
    val password = rememberTextFieldState("secret")
    var consent by remember { mutableStateOf(false) }
    var night by remember { mutableStateOf(true) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
        TextField(email, "E-mail", placeholder = "thomas@exemple.fr")
        TextField(
            password,
            "Mot de passe",
            password = true,
            error = "12 caractères minimum".takeIf { password.text.length < 12 },
        )
    }
    Checkbox(consent, { consent = it }, "J’accepte que Serelina enregistre des données de santé.")
    SwitchRow("Plage de nuit", night, { night = it }, detail = "19:00 → 07:00")
    SwitchRow("Réglage indisponible", checked = false, onCheckedChange = {}, enabled = false)
}
