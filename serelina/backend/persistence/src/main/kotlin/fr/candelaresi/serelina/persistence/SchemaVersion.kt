package fr.candelaresi.serelina.persistence

import org.flywaydb.core.Flyway
import javax.sql.DataSource

/**
 * La base est-elle à la version que cette app attend ? (base-de-donnees.md, « Migrations », règle 4)
 *
 * Lu avec le compte applicatif, qui peut lire l'historique de Flyway mais pas l'écrire.
 * « À jour » : aucune migration connue de l'app n'attend d'être jouée. Une base plus récente
 * que l'app est acceptée : pendant une mise à jour, l'ancien pod tourne encore, et chaque
 * migration reste compatible avec la version précédente de l'app (règle 3).
 * Une fois à jour, la réponse est gardée : le schéma ne recule jamais pendant la vie d'un pod.
 */
internal class SchemaVersion(dataSource: DataSource) {
    private val flyway: Flyway = Migrations.configure(dataSource).load()

    @Volatile
    private var current = false

    fun isCurrent(): Boolean {
        if (!current) {
            current = runCatching {
                val info = flyway.info()
                info.current() != null && info.pending().isEmpty()
            }.getOrDefault(false)
        }
        return current
    }
}
