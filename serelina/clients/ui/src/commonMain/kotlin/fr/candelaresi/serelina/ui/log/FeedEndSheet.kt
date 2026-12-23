package fr.candelaresi.serelina.ui.log

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.child.agreed
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.feed_after
import fr.candelaresi.serelina.ui.resources.feed_dozed
import fr.candelaresi.serelina.ui.resources.feed_dozed_f
import fr.candelaresi.serelina.ui.resources.feed_dozed_m
import fr.candelaresi.serelina.ui.resources.feed_efficient
import fr.candelaresi.serelina.ui.resources.feed_hard_latch
import fr.candelaresi.serelina.ui.resources.feed_quality
import fr.candelaresi.serelina.ui.resources.feed_satisfied
import fr.candelaresi.serelina.ui.resources.feed_satisfied_f
import fr.candelaresi.serelina.ui.resources.feed_satisfied_m
import fr.candelaresi.serelina.ui.resources.feed_saved
import fr.candelaresi.serelina.ui.resources.feed_searching
import fr.candelaresi.serelina.ui.resources.feed_still_hungry
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.durationText
import kotlin.time.Duration
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource

/** « Tétée enregistrée » (planche H2.6). La tétée l'est déjà : fermer sans rien choisir ne perd rien. */
@Composable
internal fun FeedEndSheet(eventId: String, left: Duration, right: Duration, entries: EntryForm, close: () -> Unit) {
    var quality by rememberSaveable { mutableStateOf<FeedQuality?>(null) }
    var after by rememberSaveable { mutableStateOf<AfterFeed?>(null) }
    OwnsSending(entries)
    ClosesOnSaved(entries, eventId, close)

    Text(
        stringResource(Res.string.feed_saved, durationText(left + right), left.inWholeMinutes, right.inWholeMinutes),
        color = Serelina.colors.text2,
        style = Serelina.type.body,
    )
    GroupName(stringResource(Res.string.feed_quality))
    SingleChoiceChips(FeedQuality.entries.map { qualityText(it) }, quality?.ordinal, { index -> quality = FeedQuality.entries[index].takeIf { it != quality } })
    GroupName(stringResource(Res.string.feed_after))
    SingleChoiceChips(AfterFeed.entries.map { afterText(it) }, after?.ordinal, { index -> after = AfterFeed.entries[index].takeIf { it != after } })
    SaveButton(entries, {
        val details = buildJsonObject {
            quality?.let { put("quality", it.code) }
            after?.let { put("afterFeed", it.code) }
        }
        if (details.isEmpty()) close() else entries.describe(eventId, details)
    })
}

@Composable
private fun qualityText(quality: FeedQuality) = when (quality) {
    FeedQuality.Efficient -> stringResource(Res.string.feed_efficient)
    FeedQuality.Searching -> stringResource(Res.string.feed_searching)
    FeedQuality.Dozed -> agreed(Res.string.feed_dozed_f, Res.string.feed_dozed_m, Res.string.feed_dozed)
    FeedQuality.HardLatch -> stringResource(Res.string.feed_hard_latch)
}

@Composable
private fun afterText(after: AfterFeed) = when (after) {
    AfterFeed.Satisfied -> agreed(Res.string.feed_satisfied_f, Res.string.feed_satisfied_m, Res.string.feed_satisfied)
    AfterFeed.StillHungry -> stringResource(Res.string.feed_still_hungry)
}
