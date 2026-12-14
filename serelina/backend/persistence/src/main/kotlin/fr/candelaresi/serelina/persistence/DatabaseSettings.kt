package fr.candelaresi.serelina.persistence

/**
 * Connexion de l'app à PostgreSQL, avec le compte applicatif (jamais le propriétaire des tables).
 *
 * [toString] ne montre jamais le mot de passe.
 */
data class DatabaseSettings(
    val jdbcUrl: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int = 10,
) {
    override fun toString(): String = "DatabaseSettings(jdbcUrl=$jdbcUrl, user=$user, maxPoolSize=$maxPoolSize)"
}
