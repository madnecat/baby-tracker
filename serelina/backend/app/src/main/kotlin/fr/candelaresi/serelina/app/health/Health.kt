package fr.candelaresi.serelina.app.health

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.app.http.respondError
import io.ktor.http.ContentType
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.hide
import io.ktor.server.routing.localPort
import io.ktor.server.routing.route
import io.ktor.utils.io.ExperimentalKtorApi
import java.util.concurrent.atomic.AtomicBoolean

/** Ce que `/health/ready` vérifie : la base répond et son schéma est à la version attendue (B-102). */
fun interface ReadinessCheck {
    fun isReady(): Boolean
}

/** Passe à vrai quand l'arrêt commence : le pod ne reçoit plus de nouvelles requêtes. */
class ShutdownState {
    private val stopping = AtomicBoolean(false)
    val isStopping: Boolean get() = stopping.get()
    /** Vrai seulement au premier appel (Ktor peut annoncer l'arrêt deux fois). */
    fun markStopping(): Boolean = stopping.compareAndSet(false, true)
}

/**
 * Les sondes de k3s, sur un port interne que ni l'ingress ni le tunnel ne publient (logs.md, « Santé »).
 *
 * - `/health/live` : le processus répond (sans la base : redémarrer le pod ne la réparerait pas) ;
 * - `/health/ready` : la base répond, son schéma est à jour, et le pod ne s'arrête pas. k3s n'envoie du trafic qu'aux pods prêts.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.healthRoutes(healthPort: Int, readiness: ReadinessCheck, shutdown: ShutdownState) {
    localPort(healthPort) {
        route("/health") {
            get("/live") {
                call.respondText("ok", ContentType.Text.Plain)
            }
            get("/ready") {
                if (!shutdown.isStopping && readiness.isReady()) {
                    call.respondText("ok", ContentType.Text.Plain)
                } else {
                    call.respondError(ErrorCode.SERVICE_UNAVAILABLE, "Not ready")
                }
            }
        }.hide()
    }
}
