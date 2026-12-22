package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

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
    val centered by remember(list) { derivedStateOf { list.centeredIndex() } }
    // La ligne grandit avec la taille de texte du téléphone.
    val rowHeight = with(LocalDensity.current) { 40.sp.toDp() }.coerceAtLeast(40.dp)
    SyncSelection(list, selectedIndex, onSelect) { centered }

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
            flingBehavior = rememberSnapFlingBehavior(list),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(values.size) { index ->
                WheelRow(values[index], unit, abs(index - centered), large, rowHeight, list, index)
            }
        }
    }
}

@Composable
private fun WheelRow(
    value: String,
    unit: String?,
    distance: Int,
    large: Boolean,
    height: Dp,
    list: LazyListState,
    index: Int,
) {
    val scope = rememberCoroutineScope()
    val type = Serelina.type
    val colors = Serelina.colors
    Box(
        // Toucher une valeur voisine l'amène au milieu.
        Modifier.fillMaxWidth().height(height).pointerInput(index) {
            detectTapGestures { scope.launch { list.animateScrollToItem(index) } }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (distance == 0) {
            ValueWithUnit(value, unit, if (large) type.wheelValue else type.figure, if (large) type.title else type.body)
        } else {
            // Plus on s'éloigne du milieu, plus la valeur est petite et pâle.
            val near = distance == 1
            val size = if (large) { if (near) 20 else 17 } else { if (near) 17 else 15 }
            Text(
                value,
                color = if (near) colors.text2 else colors.text3,
                style = type.body.copy(fontSize = size.sp, fontFeatureSettings = "tnum"),
            )
        }
    }
}

/** Garde la roue et [selectedIndex] d'accord, dans les deux sens. */
@Composable
private fun SyncSelection(list: LazyListState, selectedIndex: Int, onSelect: (Int) -> Unit, centered: () -> Int) {
    val haptics = LocalHapticFeedback.current
    // `rememberUpdatedState` : la boucle ci-dessous, lancée une fois, appelle toujours la dernière fonction reçue.
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)
    LaunchedEffect(list) {
        snapshotFlow(centered).drop(1).collect { index ->
            if (index != currentSelected) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                currentOnSelect(index)
            }
        }
    }
    // La valeur a changé ailleurs (une pastille « −10 min », le lecteur d'écran) : la roue la rejoint.
    LaunchedEffect(selectedIndex) {
        if (!list.isScrollInProgress && centered() != selectedIndex) list.scrollToItem(selectedIndex)
    }
}

private fun LazyListState.centeredIndex(): Int {
    val row = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return firstVisibleItemIndex
    return firstVisibleItemIndex + (firstVisibleItemScrollOffset.toFloat() / row).roundToInt()
}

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
