package fr.candelaresi.serelina.app.auth

import io.ktor.server.application.ApplicationCall

/**
 * L'adresse IP du client, pour la limitation des tentatives (repris de `clientIp` de la 0.20).
 *
 * Derrière Cloudflare Tunnel, toute requête arrive du connecteur `cloudflared`, et la vraie adresse est
 * dans `CF-Connecting-IP` (posé par Cloudflare, qui écrase toute valeur envoyée par un client). Cet
 * en-tête n'est cru que si la requête vient d'un relais de confiance ([trustedProxies]) : une requête
 * venue d'ailleurs est comptée sous sa propre adresse, et ne peut pas tricher avec un faux en-tête.
 *
 * [trustedProxies] : des débuts d'adresse (`172.18.`, `10.42.`). Vide : la boucle locale et les réseaux
 * privés de Docker (172.16.0.0/12), comme la 0.20.
 */
class ClientAddress(private val trustedProxies: List<String> = emptyList()) {
    fun of(call: ApplicationCall): String {
        val socket = call.request.local.remoteAddress.removePrefix("::ffff:")
        if (!isTrusted(socket)) return socket
        val forwarded = call.request.headers["CF-Connecting-IP"]
        return if (forwarded != null && IP.matches(forwarded)) forwarded else socket
    }

    private fun isTrusted(ip: String): Boolean {
        if (trustedProxies.isNotEmpty()) return trustedProxies.any { ip.startsWith(it) }
        if (ip in LOOPBACK) return true
        val second = DOCKER.find(ip)?.groupValues?.get(1)?.toIntOrNull() ?: return false
        return second in 16..31
    }

    private companion object {
        val IP = Regex("[0-9a-fA-F:.]{2,45}")
        val DOCKER = Regex("^172\\.(\\d{1,3})\\.")
        val LOOPBACK = setOf("127.0.0.1", "::1", "0:0:0:0:0:0:0:1", "localhost")
    }
}
