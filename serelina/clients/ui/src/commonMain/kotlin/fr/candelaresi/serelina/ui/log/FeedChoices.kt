package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.child.agreed
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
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
import fr.candelaresi.serelina.ui.resources.feed_searching
import fr.candelaresi.serelina.ui.resources.feed_still_hungry
import org.jetbrains.compose.resources.stringResource

/** Comment une tétée s'est passée : à sa fin (planche H2.6), ou depuis le Journal (H3.5). Toucher la pastille choisie la retire. */
@Composable
internal fun FeedChoices(quality: FeedQuality?, onQuality: (FeedQuality?) -> Unit, after: AfterFeed?, onAfter: (AfterFeed?) -> Unit) {
    GroupName(stringResource(Res.string.feed_quality))
    SingleChoiceChips(FeedQuality.entries.map { qualityText(it) }, quality?.ordinal, { index -> onQuality(FeedQuality.entries[index].takeIf { it != quality }) })
    GroupName(stringResource(Res.string.feed_after))
    SingleChoiceChips(AfterFeed.entries.map { afterText(it) }, after?.ordinal, { index -> onAfter(AfterFeed.entries[index].takeIf { it != after }) })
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
