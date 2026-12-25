package fr.candelaresi.serelina.ui.opening

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/** En dessous, on revient finir un geste : une animation gênerait. */
private val LONG_ABSENCE = 30.minutes

/** La même chose dans une version de test, pour l'essayer sans attendre. */
private val LONG_ABSENCE_IN_TESTS = 1.minutes

/** Une fleur qui repart aussitôt ferait un clignotement. */
internal val COVERED_AT_LEAST = 800.milliseconds

/** Au-delà, mieux vaut l'ancien écran, en disant qu'il se met à jour. */
internal val COVERED_AT_MOST = 2500.milliseconds

/**
 * L'animation d'ouverture : la fleur qui couvre l'app pendant que l'écran se met à jour derrière. Règles :
 * design/decisions.md, « Ouverture ».
 *
 * [starting] : l'app vient d'être lancée, la marque reste jusqu'à [screenReady].
 */
@Stable
internal class Opening(starting: Boolean, private val longAbsence: Duration = LONG_ABSENCE) {
    /** Au lancement : rien à montrer derrière la marque, elle attend le premier écran. */
    var starting by mutableStateOf(starting)
        private set

    /** Au retour dans l'app : la fleur, dans les couleurs de ce thème. `null` : pas de fleur. */
    var cover by mutableStateOf<ThemeMode?>(null)
        private set

    /** La fleur est partie avant la réponse : l'ancien écran le dit. */
    var updating by mutableStateOf(false)
        private set

    /** Les couleurs qu'aurait la fleur si on revenait maintenant d'une longue absence. `null` : pas de fleur ici. */
    var themeOnReturn: () -> ThemeMode? = { null }

    val covered get() = starting || cover != null

    private var skipped = CompletableDeferred<Unit>()

    fun screenReady() {
        starting = false
    }

    fun isLong(absence: Duration) = absence >= longAbsence

    /** Un appui sur la fleur : elle s'en va tout de suite. */
    fun skip() {
        skipped.complete(Unit)
    }

    /** Couvre l'app avec la fleur, dans [theme], le temps de [refresh]. */
    suspend fun coverWhile(theme: ThemeMode, refresh: suspend () -> Unit) = coroutineScope {
        val skip = CompletableDeferred<Unit>()
        skipped = skip
        updating = false
        cover = theme
        try {
            val refreshed = async { refresh() }
            val seenLongEnough = async {
                delay(COVERED_AT_LEAST)
                refreshed.await()
            }
            withTimeoutOrNull(COVERED_AT_MOST) {
                select {
                    seenLongEnough.onAwait {}
                    skip.onAwait {}
                }
            }
            uncover(skip, updating = refreshed.isActive)
            refreshed.await()
            seenLongEnough.cancel()
        } finally {
            uncover(skip, updating = false)
        }
    }

    /** Un nouveau retour a pu remettre la fleur avant la fin du précédent ([skip] n'est plus le sien) : c'est la sienne. */
    private fun uncover(skip: CompletableDeferred<Unit>, updating: Boolean) {
        if (skipped !== skip) return
        cover = null
        this.updating = updating
    }

    companion object {
        fun of(starting: Boolean, testBuild: Boolean) = Opening(starting, if (testBuild) LONG_ABSENCE_IN_TESTS else LONG_ABSENCE)
    }
}
