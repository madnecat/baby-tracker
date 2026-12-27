package fr.candelaresi.serelina.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.candelaresi.serelina.ui.lockscreen.TimerNotifications
import fr.candelaresi.serelina.ui.lockscreen.pressTimer

/** Les boutons de la notification d'un minuteur : ils agissent sans ouvrir l'app. */
class TimerPressReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val press = intent.getStringExtra(TimerNotifications.EXTRA_PRESS) ?: return
        // Garde l'app en vie jusqu'à la réponse du serveur.
        val pending = goAsync()
        pressTimer(context, BuildConfig.TEST_API_URL, press, onDone = pending::finish)
    }
}
