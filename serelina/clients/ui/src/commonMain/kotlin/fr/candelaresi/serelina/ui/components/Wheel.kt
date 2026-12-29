package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.theme.Shapes
import kotlin.math.abs
import kotlin.math.roundToInt

/** De chaque côté d'une roue posée dans une feuille. */
internal val WheelMargin = 30.dp

/** Les lignes visibles au-dessus et en dessous de la valeur choisie. */
private const val NEIGHBOURS = 2

/**
 * La roue : une heure ou une température, sans clavier. Compose n'en fournit pas.
 *
 * La valeur choisie est celle du milieu. [onSelect] est appelé à chaque ligne qui passe au milieu, avec un petit
 * « clic » dans la main. [large] : la grande version des feuilles ; sinon, celle d'une carte.
 *
 * Pour le lecteur d'écran, c'est un seul réglage : balayer vers le haut ou le bas change la valeur, comme sur la roue
 * d'iOS. [label] le nomme.
 */
@Composable
internal fun Wheel(
    values: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    large: Boolean = false,
) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val centered = remember(list) { derivedStateOf { list.centeredIndex() } }
    // La ligne grandit avec la taille de texte du téléphone.
    val rowHeight = with(LocalDensity.current) { 40.sp.toDp() }.coerceAtLeast(40.dp)
    SyncSelection(list, selectedIndex, onSelect) { centered.value }

    Box(modifier.wheelSemantics(label, values, unit, selectedIndex, onSelect), Alignment.Center) {
        Box(
            Modifier.padding(horizontal = if (large) 40.dp else 0.dp).fillMaxWidth()
                .height(rowHeight + if (large) 8.dp else 0.dp).insetSurface(Shapes.field),
        )
        LazyColumn(
            Modifier.fillMaxWidth().height(rowHeight * (2 * NEIGHBOURS + 1)).nestedScroll(KeepScrollInside),
            state = list,
            // Le vide en haut et en bas laisse la première et la dernière valeur venir au milieu.
            contentPadding = PaddingValues(vertical = rowHeight * NEIGHBOURS),
            flingBehavior = rememberWheelFling(list),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(values.size) { index ->
                WheelRow(values[index], unit, large, rowHeight, distance = { abs(index - list.centeredPosition()) }) {
                    // Toucher une valeur voisine l'amène au milieu.
                    list.settleOn(index)
                }
            }
        }
    }
}

private fun LazyListState.centeredIndex(): Int = centeredPosition().roundToInt()

private fun Modifier.wheelSemantics(
    label: String,
    values: List<String>,
    unit: String?,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) = clearAndSetSemantics {
    contentDescription = label
    stateDescription = listOfNotNull(values[selectedIndex], unit).joinToString(" ")
    if (values.size > 1) {
        // `steps` donne un pas d'une valeur à VoiceOver (iOS divise l'étendue par `steps`).
        progressBarRangeInfo = ProgressBarRangeInfo(selectedIndex.toFloat(), 0f..values.lastIndex.toFloat(), values.lastIndex)
        setProgress { target ->
            val index = target.roundToInt().coerceIn(values.indices)
            if (index != selectedIndex) onSelect(index)
            index != selectedIndex
        }
    }
}

/** Arrivée au bout, la roue garde le geste pour elle : sinon, la feuille dessous partirait avec et se fermerait. */
private object KeepScrollInside : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}
