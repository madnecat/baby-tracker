package fr.candelaresi.serelina.ui.log

import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bottle_breast_milk
import fr.candelaresi.serelina.ui.resources.bottle_formula
import fr.candelaresi.serelina.ui.resources.bottle_mixed
import fr.candelaresi.serelina.ui.resources.consistency_hard
import fr.candelaresi.serelina.ui.resources.consistency_normal
import fr.candelaresi.serelina.ui.resources.consistency_soft
import fr.candelaresi.serelina.ui.resources.consistency_watery
import fr.candelaresi.serelina.ui.resources.diaper_both_tile
import fr.candelaresi.serelina.ui.resources.diaper_dirty_tile
import fr.candelaresi.serelina.ui.resources.diaper_wet_tile
import org.jetbrains.compose.resources.StringResource

// Ce qui se choisit dans les feuilles. [code] : la valeur de l'API (docs/v1/base-de-donnees.md, « Saisies »).

/** Ce que contient un biberon. */
internal enum class BottleContents(val code: String, val label: StringResource) {
    Breast("breast_milk", Res.string.bottle_breast_milk),
    Formula("formula", Res.string.bottle_formula),
    Mixed("mixed", Res.string.bottle_mixed),
    ;

    companion object {
        fun of(code: String?) = entries.find { it.code == code }
    }
}

/** Ce qu'il y a dans une couche. */
internal enum class Diaper(val wet: Boolean, val dirty: Boolean, val label: StringResource) {
    Wet(true, false, Res.string.diaper_wet_tile),
    Dirty(false, true, Res.string.diaper_dirty_tile),
    Both(true, true, Res.string.diaper_both_tile),
}

internal enum class Consistency(val code: String, val label: StringResource) {
    Watery("watery", Res.string.consistency_watery),
    Soft("soft", Res.string.consistency_soft),
    Normal("normal", Res.string.consistency_normal),
    Hard("hard", Res.string.consistency_hard),
}

/** Comment s'est passée une tétée. */
internal enum class FeedQuality(val code: String) { Efficient("efficient"), Searching("searching"), Dozed("dozed"), HardLatch("hard_latch") }

internal enum class AfterFeed(val code: String) { Satisfied("satisfied"), StillHungry("still_hungry") }
