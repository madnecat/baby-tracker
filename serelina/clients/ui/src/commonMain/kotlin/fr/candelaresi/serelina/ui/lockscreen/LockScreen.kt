package fr.candelaresi.serelina.ui.lockscreen

/**
 * Les minuteurs de l'écran verrouillé : une activité en direct sur l'iPhone (écrite en Swift, `LockScreenActivities`), une
 * notification en cours sur Android. Rien ne passe par un serveur de notifications : seule cette app les change.
 */
interface LockScreen {
    /** Les cartes ouvertes, par identifiant. Celle que la personne a fermée n'y est plus. */
    fun shown(): List<String>

    /** Ouvre la carte, ou la remplace. Faux : le système ne le permet pas, ou pas encore. */
    fun show(card: LockScreenCard): Boolean

    /** Écrit [text] sur une carte ouverte, jusqu'au prochain [show] : un appui qui n'a pas abouti. */
    fun warn(id: String, text: String)

    fun remove(id: String)
}

/** Le web, et les tests qui n'en parlent pas. */
internal object NoLockScreen : LockScreen {
    override fun shown(): List<String> = emptyList()
    override fun show(card: LockScreenCard) = false
    override fun warn(id: String, text: String) = Unit
    override fun remove(id: String) = Unit
}

/**
 * Une carte, prête à dessiner : ni calcul ni texte à faire du côté de la plateforme.
 *
 * @property id la personne, puis la saisie ([cardId]).
 * @property person son prénom.
 * @property mark le repère de type : `feeding`, `sleep`, `outing`, `contraction` ou `other`.
 * @property title « Tétée · gauche », « Dernière contraction il y a ».
 * @property zeroAt quand le chrono valait zéro, à l'heure de cet appareil, en millisecondes ; 0 en pause. Le système le fait avancer seul.
 * @property pausedTime le chrono arrêté d'un minuteur en pause : « 18:42 ».
 * @property note une ligne de plus : « écart moyen 5 min 30 · 1 min ».
 * @property staleAt après cette heure, la carte est périmée : l'iPhone cache [note], Android la retire.
 */
class LockScreenCard internal constructor(
    val id: String,
    val person: String,
    val mark: String,
    val title: String,
    val zeroAt: Long,
    val pausedTime: String?,
    val note: String?,
    val staleAt: Long?,
    val buttons: List<LockScreenButton>,
)

/** [press] : à rendre tel quel à [LockScreenPresses.press]. [main] : le bouton plein. */
class LockScreenButton internal constructor(val label: String, val main: Boolean, val press: String)
