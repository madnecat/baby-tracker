package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.units.tenthsText
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.stringResource

/** Rien à compter. */
internal const val NOTHING = "—"

/** « 13 h 20 » pour le sommeil, un nombre sinon : « 8 », ou « 7,5 » pour une moyenne. */
@Composable
internal fun measureText(group: JournalGroup, value: Double): String =
    if (group == JournalGroup.Sleep) durationText(value.roundToLong().minutes)
    else tenthsText((value * 10).roundToInt(), stringResource(Res.string.decimal_separator), trimZero = true)

@Composable
internal fun measureText(group: JournalGroup, value: Long?): String = value?.let { measureText(group, it.toDouble()) } ?: NOTHING
