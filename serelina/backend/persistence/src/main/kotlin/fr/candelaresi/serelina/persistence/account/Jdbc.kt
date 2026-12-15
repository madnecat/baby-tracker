package fr.candelaresi.serelina.persistence.account

import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant

// Petits outils pour écrire le SQL en clair, avec des paramètres (jamais de valeur collée dans le texte).
// Les requêtes des comptes sont courtes : le SQL visible est plus lisible qu'un DSL (base-de-donnees.md).

/** La connexion JDBC de la transaction Exposed en cours. */
internal val JdbcTransaction.jdbc: Connection
    get() = connection.connection as Connection

/** Prépare [sql], donne ses paramètres dans l'ordre, et exécute [block]. */
internal fun <T> JdbcTransaction.statement(sql: String, vararg params: Any?, block: (PreparedStatement) -> T): T =
    jdbc.prepareStatement(sql).use { st ->
        params.forEachIndexed { i, p ->
            when (p) {
                is Instant -> st.setTimestamp(i + 1, Timestamp.from(p))
                else -> st.setObject(i + 1, p)
            }
        }
        block(st)
    }

internal fun JdbcTransaction.update(sql: String, vararg params: Any?): Int = statement(sql, *params) { it.executeUpdate() }

internal fun <T> JdbcTransaction.queryOne(sql: String, vararg params: Any?, read: (ResultSet) -> T): T? =
    statement(sql, *params) { st -> st.executeQuery().use { rs -> if (rs.next()) read(rs) else null } }

internal fun <T> JdbcTransaction.queryList(sql: String, vararg params: Any?, read: (ResultSet) -> T): List<T> =
    statement(sql, *params) { st ->
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(read(rs)) } }
    }

internal fun ResultSet.instant(column: String): Instant? = getTimestamp(column)?.toInstant()
