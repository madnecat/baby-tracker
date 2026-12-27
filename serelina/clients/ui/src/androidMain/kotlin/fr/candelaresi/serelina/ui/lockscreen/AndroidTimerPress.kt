package fr.candelaresi.serelina.ui.lockscreen

import android.content.Context
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.platform.androidPlatform
import java.util.Locale

/** Un bouton de la notification. L'app peut avoir été relancée rien que pour lui : elle ne connaît alors que la langue du téléphone. */
fun pressTimer(context: Context, testApiUrl: String?, press: String, onDone: () -> Unit) {
    val platform = androidPlatform(context, testApiUrl)
    platform.settings.read(SettingKeys.LANGUAGE)?.let { Locale.setDefault(Locale.forLanguageTag(it)) }
    LockScreenPresses(platform).press(press, onDone)
}

fun timerNotifications(context: Context) = TimerNotifications(context.applicationContext)
