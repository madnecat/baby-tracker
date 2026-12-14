package fr.candelaresi.serelina.app.config

import fr.candelaresi.serelina.persistence.DatabaseSettings
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/**
 * Les réglages de l'app, lus au démarrage dans un fichier JSON, comme le `options.json` de la 0.20.
 *
 * Le chemin du fichier est donné par la variable d'environnement `SERELINA_OPTIONS`. En prod, le
 * fichier vient d'un Secret Kubernetes (B-116) ; en local, de `serelina/local/options.json`.
 * Les secrets (mot de passe de la base) ne sont jamais dans le dépôt.
 */
@Serializable
data class Options(
    /** Port de l'API, publié par l'ingress. */
    val httpPort: Int = 8080,
    /** Port des sondes de santé, jamais publié (logs.md, « Santé »). */
    val healthPort: Int = 8081,
    /** La seule origine autorisée par CORS : l'adresse exacte de l'app web. */
    val webOrigin: String = "https://serelina.candelaresi.fr",
    /** Niveau des logs de l'app (`INFO` en prod). Les bibliothèques restent à `WARN`. */
    val logLevel: String = "INFO",
    val database: DatabaseOptions,
) {
    init {
        require(httpPort != healthPort) { "httpPort and healthPort must differ" }
        require(logLevel in setOf("ERROR", "WARN", "INFO", "DEBUG")) { "logLevel must be ERROR, WARN, INFO or DEBUG" }
        require(webOrigin.matches(Regex("https?://[a-z0-9.-]+(:[0-9]+)?"))) { "webOrigin must be an origin, like https://serelina.example" }
    }

    /** Affichable sans risque : sans mot de passe. */
    override fun toString(): String =
        "Options(httpPort=$httpPort, healthPort=$healthPort, webOrigin=$webOrigin, logLevel=$logLevel, database=$database)"
}

@Serializable
data class DatabaseOptions(
    val jdbcUrl: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int = 10,
) {
    fun toSettings(): DatabaseSettings = DatabaseSettings(jdbcUrl, user, password, maxPoolSize)

    override fun toString(): String = toSettings().toString()
}

/** Fichier d'options absent ou invalide. Le message ne recopie jamais le contenu du fichier (il contient des secrets). */
class InvalidOptionsException(message: String) : RuntimeException(message)

object OptionsFile {
    const val ENV_VAR = "SERELINA_OPTIONS"

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = false
        allowComments = true
    }

    fun fromEnvironment(env: Map<String, String> = System.getenv()): Options {
        val path = env[ENV_VAR]?.takeIf { it.isNotBlank() }
            ?: throw InvalidOptionsException("$ENV_VAR is not set: give the path of the options file")
        return read(Path.of(path))
    }

    fun read(path: Path): Options {
        val text = try {
            Files.readString(path)
        } catch (_: NoSuchFileException) {
            throw InvalidOptionsException("options file not found: $path")
        }
        return try {
            json.decodeFromString(Options.serializer(), text)
        } catch (_: SerializationException) {
            // Le message de kotlinx.serialization peut citer le contenu : on ne le reprend pas.
            throw InvalidOptionsException("options file is not valid JSON or has unknown or missing fields: $path")
        } catch (e: IllegalArgumentException) {
            throw InvalidOptionsException("invalid option in $path: ${e.message}")
        }
    }
}
