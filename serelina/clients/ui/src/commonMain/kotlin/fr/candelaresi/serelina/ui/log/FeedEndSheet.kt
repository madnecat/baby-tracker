package fr.candelaresi.serelina.ui.log

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.feed_saved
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
    FeedChoices(quality, { quality = it }, after, { after = it })
    SaveButton(entries, {
        val details = buildJsonObject {
            quality?.let { put("quality", it.code) }
            after?.let { put("afterFeed", it.code) }
        }
        if (details.isEmpty()) close() else entries.describe(eventId, details)
    })
}
