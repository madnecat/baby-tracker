package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.DatabaseSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.util.logging.LogManager
import kotlin.io.path.readText
import kotlin.system.exitProcess

/**
 * `import-0-20 repetition|essai|import <copie du fichier SQLite>` : importe un foyer de la 0.20 (B-117,
 * docs/v1/migration-0.20.md). Lancée par `serelina/deploy/k3s/scripts/migrate-020.sh`, jamais par l'API. Lit la base
 * à joindre dans le même fichier d'options que l'API (`SERELINA_OPTIONS`) ; `essai` et `import` lisent les adresses
 * des parents sur l'entrée standard.
 */
fun main(args: Array<String>) {
    // Le compte rendu est la seule sortie : sans cela, Flyway y mêle ses propres lignes.
    LogManager.getLogManager().reset()
    val mode = ImportMode.entries.firstOrNull { it.word == args.getOrNull(0) }
    val file = args.getOrNull(1)?.let(Path::of)
    if (mode == null || file == null || args.size != 2 || !Files.isRegularFile(file)) usage()
    val settings = runCatching { databaseSettings(Path.of(System.getenv("SERELINA_OPTIONS"))) }.getOrNull() ?: usage()
    val code = Database(settings).use { database ->
        ImportCommand(database, LegacyImport(database, Clock.systemUTC()), ::println).run(mode, file) { System.`in`.readBytes().decodeToString() }
    }
    exitProcess(code)
}

private fun usage(): Nothing {
    System.err.println("usage : SERELINA_OPTIONS=<options.json> import-0-20 repetition|essai|import <copie du fichier SQLite>")
    exitProcess(ImportCommand.INVALID_INPUT)
}

/** Comme l'API, qui accepte des commentaires dans ce fichier. */
private val OPTIONS_JSON = Json { allowComments = true }

/** La partie `database` des options de l'API : le compte applicatif, soumis à la règle par ligne. */
private fun databaseSettings(options: Path): DatabaseSettings {
    val database = OPTIONS_JSON.parseToJsonElement(options.readText()).jsonObject.getValue("database").jsonObject
    fun text(key: String) = database.getValue(key).jsonPrimitive.content
    return DatabaseSettings(jdbcUrl = text("jdbcUrl"), user = text("user"), password = text("password"), maxPoolSize = 2)
}
