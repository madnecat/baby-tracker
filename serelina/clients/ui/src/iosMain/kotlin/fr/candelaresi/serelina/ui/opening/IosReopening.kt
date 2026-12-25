package fr.candelaresi.serelina.ui.opening

import fr.candelaresi.serelina.ui.platform.ReopeningImage
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSTimer
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskIdentifier
import platform.UIKit.UIBackgroundTaskInvalid
import platform.UIKit.UISceneDidActivateNotification
import platform.UIKit.UISceneDidEnterBackgroundNotification
import platform.UIKit.UIView
import platform.UIKit.UIViewController

/** Un aller-retour vers une autre app garde l'écran tel quel. Au-delà, iOS n'est plus sûr de nous laisser la main (30 s environ). */
private const val AWAY_SECONDS = 20.0

/** De quoi laisser iOS reprendre une image de l'app. */
private const val REFRESH_SECONDS = 3.0

private const val LEAVE_SECONDS = 0.2

/**
 * Pose la fleur immobile sur l'app quand on l'a quittée depuis un moment, et demande à iOS d'en refaire son image. iOS prend
 * la sienne dès qu'on quitte l'app : on ne sait pas encore combien de temps on part.
 *
 * Sans Compose : en arrière-plan, iOS interdit de dessiner avec la carte graphique.
 */
@OptIn(ExperimentalForeignApi::class)
internal class IosReopening(private val image: ReopeningImage, private val screen: UIViewController) {
    private var flower: UIView? = null
    private var timer: NSTimer? = null
    private var borrowedTime: UIBackgroundTaskIdentifier = UIBackgroundTaskInvalid

    private val scene get() = screen.view.window?.windowScene

    fun follow() {
        on(UISceneDidEnterBackgroundNotification, ::left)
        on(UISceneDidActivateNotification, ::back)
    }

    private fun on(event: String?, action: () -> Unit) {
        NSNotificationCenter.defaultCenter.addObserverForName(event, `object` = null, queue = null) {
            if (it?.`object` == scene) action()
        }
    }

    private fun left() {
        // iOS réveille l'app en arrière-plan pour refaire son image : la fleur y est déjà.
        if (flower != null) return
        giveBackTime()
        borrowedTime = UIApplication.sharedApplication.beginBackgroundTaskWithName("reopening-image", ::giveBackTime)
        after(AWAY_SECONDS, ::cover)
    }

    private fun cover() {
        val window = screen.view.window
        val theme = image.theme()
        if (window == null || theme == null) return giveBackTime()
        flower = stillFlower(theme, window.bounds).also(window::addSubview)
        image.shown = true
        window.windowScene?.let { UIApplication.sharedApplication.requestSceneSessionRefresh(it.session) }
        after(REFRESH_SECONDS, ::giveBackTime)
    }

    private fun back() {
        timer?.invalidate()
        giveBackTime()
        val leaving = flower ?: return
        flower = null
        image.shown = false
        UIView.animateWithDuration(LEAVE_SECONDS, animations = { leaving.alpha = 0.0 }) { leaving.removeFromSuperview() }
    }

    private fun after(seconds: Double, action: () -> Unit) {
        timer?.invalidate()
        timer = NSTimer.scheduledTimerWithTimeInterval(seconds, repeats = false) { action() }
    }

    private fun giveBackTime() {
        if (borrowedTime == UIBackgroundTaskInvalid) return
        UIApplication.sharedApplication.endBackgroundTask(borrowedTime)
        borrowedTime = UIBackgroundTaskInvalid
    }
}
