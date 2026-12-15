package fr.candelaresi.serelina.app.auth

import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Le HMAC des clés de `login_attempts` (base-de-donnees.md, « Sécurité du modèle », point 7) :
 * jamais une adresse IP ni un e-mail en clair, ni un simple hachage qu'on retrouverait par essais.
 * La clé vient des options (`attemptsKey`), jamais du dépôt.
 */
class AttemptKeys(secret: ByteArray) {
    init {
        require(secret.size >= 32) { "attemptsKey must be at least 32 bytes" }
    }

    private val key = SecretKeySpec(secret, "HmacSHA256")

    /** [kind] sépare les compteurs : la même valeur ne donne pas la même clé pour l'IP et pour l'adresse e-mail. */
    fun of(kind: String, value: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
        return HexFormat.of().formatHex(mac.doFinal("$kind:$value".toByteArray(Charsets.UTF_8)))
    }
}
