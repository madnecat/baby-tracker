package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

// Les morceaux communs aux cartes d'Aujourd'hui (planches H1.1 à H1.14).

/** La première ligne d'une carte : son nom, et [end] à droite (« estimation », « Journal › »). */
@Composable
internal fun CardHeader(label: String, icon: DrawableResource? = null, end: (@Composable () -> Unit)? = null) = SplitRow(
    start = { modifier ->
        Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (icon != null) Icon(icon, label = null, size = Sizes.iconSmall, color = Serelina.colors.text2)
            CardLabel(label)
        }
    },
    end = end,
)

@Composable
internal fun CardLabel(text: String) = Text(text, color = Serelina.colors.text2, style = Serelina.type.label)

/** « Journal › » : où mène la carte. C'est toute la carte qui se touche. */
@Composable
internal fun CardLink(text: String? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    if (text != null) CardLabel(text)
    Icon(Res.drawable.ic_chevron_right, label = null, size = Sizes.iconSmall, color = Serelina.colors.text2)
}

/** Une précision sous le chiffre, ou un texte qui le remplace quand il n'y a encore rien à montrer. */
@Composable
internal fun CardHint(text: String) = Text(text, color = Serelina.colors.text2, style = Serelina.type.body)

/** Un titre plutôt qu'un chiffre : « 3 poches périment cette semaine ». */
@Composable
internal fun CardTitle(text: String) = Text(text, style = Serelina.type.sheetTitle)

/** Un compteur : son chiffre, et ce qu'il compte dessous. */
internal class Counter(val value: String, val label: String)

/** Trois compteurs, un par tiers de la largeur, comme la légende de la frise. [firstWeight] : moins de 1 quand le premier, un nombre seul, laisse de la place aux deux autres. */
@Composable
internal fun Counters(vararg counters: Counter, large: Boolean = false, firstWeight: Float = 1f) =
    Row(Modifier.fillMaxWidth().padding(top = Space.xs), Arrangement.spacedBy(Space.s)) {
        counters.forEachIndexed { index, counter ->
            Column(Modifier.weight(if (index == 0) firstWeight else 1f).semantics(mergeDescendants = true) {}) {
                Text(counter.value, style = if (large) Serelina.type.sheetTitle else Serelina.type.figureSmall)
                Text(counter.label, color = Serelina.colors.text2, style = Serelina.type.caption)
            }
        }
    }

/** Une ligne d'une carte : « Tétée » et « droite · il y a 40 min ». La valeur passe dessous si elle ne tient pas à côté. */
internal class CardLine(val text: String, val value: String?, val icon: DrawableResource? = null)

/** Les lignes d'une carte, un filet entre deux. Elles ne se touchent pas. */
@Composable
internal fun CardLines(lines: List<CardLine>) = Column(Modifier.fillMaxWidth()) {
    lines.forEachIndexed { index, line ->
        if (index > 0) ListDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            if (line.icon != null) Icon(line.icon, label = null, size = 20.dp)
            Box(Modifier.weight(1f)) {
                SplitRow(
                    start = { Text(line.text, it, style = Serelina.type.body) },
                    end = line.value?.let { { Text(it, Modifier.padding(vertical = 2.dp), color = Serelina.colors.text2, style = Serelina.type.label) } },
                )
            }
        }
    }
}
