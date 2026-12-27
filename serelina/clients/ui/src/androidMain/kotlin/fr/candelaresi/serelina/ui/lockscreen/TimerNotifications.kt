package fr.candelaresi.serelina.ui.lockscreen

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import fr.candelaresi.serelina.ui.R
import fr.candelaresi.serelina.ui.event.SEPARATOR
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val CHANNEL = "timers"

/** Le même pour toutes : c'est l'étiquette, l'identifiant de la carte, qui les distingue. */
private const val NOTIFICATION = 1

/**
 * Les minuteurs en notifications en cours. Android les garde et fait avancer leur chrono, même l'app fermée : pas de service à faire
 * tourner. Sur l'écran verrouillé, le réglage du téléphone sur le contenu sensible s'applique.
 */
class TimerNotifications(private val context: Context) : LockScreen {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun shown(): List<String> = manager.activeNotifications.filter { it.id == NOTIFICATION }.mapNotNull { it.tag }

    override fun show(card: LockScreenCard): Boolean {
        if (!manager.areNotificationsEnabled()) {
            if (!asked) wanted.value = true
            return false
        }
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.timer_channel), NotificationManager.IMPORTANCE_DEFAULT)
        // Visible sur l'écran verrouillé, mais muette.
        channel.setSound(null, null)
        manager.createNotificationChannel(channel)
        manager.notify(card.id, NOTIFICATION, notification(card))
        return true
    }

    override fun warn(id: String, text: String) {
        val open = manager.activeNotifications.find { it.tag == id } ?: return
        // Le temps d'un minuteur en pause reste à côté du message.
        val paused = open.notification.extras.getString(EXTRA_PAUSED_TIME)
        manager.notify(id, NOTIFICATION, Notification.Builder.recoverBuilder(context, open.notification).setContentText(line(paused, text)).build())
    }

    override fun remove(id: String) = manager.cancel(id, NOTIFICATION)

    private fun notification(card: LockScreenCard): Notification {
        val now = System.currentTimeMillis()
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(card.title)
            .setContentText(line(card.pausedTime, card.note))
            .setSubText(card.person)
            .setUsesChronometer(card.pausedTime == null)
            .setShowWhen(card.pausedTime == null)
            .setWhen(card.zeroAt)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setContentIntent(openApp())
        // Android 16 et plus : en haut de l'écran verrouillé, et dans la barre d'état. Sans effet avant.
        builder.extras.putBoolean("android.requestPromotedOngoing", true)
        builder.extras.putString(EXTRA_PAUSED_TIME, card.pausedTime)
        card.staleAt?.let { builder.setTimeoutAfter((it - now).coerceAtLeast(1)) }
        card.buttons.forEach { builder.addAction(Notification.Action.Builder(null as Icon?, it.label, pressed(it.press)).build()) }
        return builder.build()
    }

    private fun line(vararg parts: String?): String? = parts.filterNotNull().joinToString(SEPARATOR).ifEmpty { null }

    private fun openApp(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }

    /**
     * Une adresse par action, et pas par place : Android confond deux intentions qui ne diffèrent que par leurs `extras`, et un
     * bouton encore à l'écran prendrait le sens de celui qui le remplace.
     */
    private fun pressed(press: String): PendingIntent {
        val intent = Intent(ACTION_PRESS, Uri.fromParts("serelina-timer", press.hashCode().toString(), null))
            .setPackage(context.packageName)
            .putExtra(EXTRA_PRESS, press)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        /** Reçue par `TimerPressReceiver`, dans l'app Android. */
        const val ACTION_PRESS = "fr.candelaresi.serelina.TIMER_PRESS"
        const val EXTRA_PRESS = "press"

        private const val EXTRA_PAUSED_TIME = "serelina.pausedTime"

        /** Une seule question par lancement de l'app : après un refus, ne pas insister. */
        private var asked = false
        private val wanted = MutableStateFlow(false)

        /** Un minuteur tourne, et Android n'autorise pas encore les notifications : c'est le moment de demander. */
        val permissionWanted: StateFlow<Boolean> = wanted.asStateFlow()

        /** La question est posée. Les cartes s'ouvrent au retour dans l'app, si la réponse est oui. */
        fun permissionAsked() {
            asked = true
            wanted.value = false
        }
    }
}
