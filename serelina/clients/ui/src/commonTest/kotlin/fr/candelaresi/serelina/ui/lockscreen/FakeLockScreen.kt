package fr.candelaresi.serelina.ui.lockscreen

/** L'écran verrouillé, en mémoire. */
internal class FakeLockScreen(var allowed: Boolean = true) : LockScreen {
    val cards = linkedMapOf<String, LockScreenCard>()
    val warnings = mutableMapOf<String, String>()
    override fun shown() = cards.keys.toList()
    override fun show(card: LockScreenCard): Boolean {
        if (allowed) cards[card.id] = card
        return allowed
    }
    override fun warn(id: String, text: String) {
        warnings[id] = text
    }
    override fun remove(id: String) {
        cards.remove(id)
    }
}
