package fr.candelaresi.serelina.persistence

import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * Verrouille [key] jusqu'à la fin de la transaction (`pg_advisory_xact_lock`) : deux transactions sur la même clé
 * passent l'une après l'autre, même entre deux copies de l'app. La clé ne désigne aucune ligne : chaque usage choisit
 * la sienne, distincte des autres.
 *
 * SQL en texte : un verrou « conseillé » est une fonction propre à PostgreSQL, sans table, que le DSL ne décrit pas.
 * La clé reste un paramètre, jamais collée dans le texte.
 */
fun JdbcTransaction.lockUntilCommit(key: String) {
    exec("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", listOf(TextColumnType() to key)) { }
}
