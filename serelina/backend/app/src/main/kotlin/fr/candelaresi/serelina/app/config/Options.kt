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
    /**
     * Le serveur SMTP des e-mails de confirmation et de mot de passe oublié (B-115). Obligatoire pour
     * l'API ; la commande `migrate` n'envoie rien et s'en passe.
     */
    val mail: MailOptions? = null,
    /**
     * La clé secrète des compteurs de tentatives (B-103) : base64, 32 octets au moins. Les compteurs ne
     * gardent qu'un HMAC de l'adresse IP ou de l'e-mail avec cette clé (base-de-donnees.md, point 7).
     * Obligatoire pour l'API ; la commande `migrate` s'en passe. Générer avec `openssl rand -base64 32`.
     */
    val attemptsKey: String? = null,
    /**
     * Les relais dont on croit l'en-tête `CF-Connecting-IP` (début d'adresse, ex. `172.18.`). Vide :
     * la boucle locale et les réseaux privés de Docker (172.16.0.0/12), comme la 0.20.
     */
    val trustedProxies: List<String> = emptyList(),
    /**
     * La page `/docs` et sa description OpenAPI. En local seulement : elle charge son JavaScript depuis un autre site, qui
     * n'a rien à faire à l'adresse de l'API en ligne.
     */
    val apiDocs: Boolean = false,
) {
    init {
        require(httpPort != healthPort) { "httpPort and healthPort must differ" }
        require(logLevel in setOf("ERROR", "WARN", "INFO", "DEBUG")) { "logLevel must be ERROR, WARN, INFO or DEBUG" }
        require(webOrigin.matches(Regex("https?://[a-z0-9.-]+(:[0-9]+)?"))) { "webOrigin must be an origin, like https://serelina.example" }
        require(attemptsKey == null || attemptsKeyBytes().size >= 32) { "attemptsKey must be base64, at least 32 bytes" }
        require(trustedProxies.all { it.matches(Regex("[0-9a-fA-F:.]{2,45}")) }) { "trustedProxies must be address prefixes, like 172.18." }
    }

    /** La clé des compteurs de tentatives, décodée. Vide si elle manque ou n'est pas du base64. */
    fun attemptsKeyBytes(): ByteArray =
        attemptsKey?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() } ?: ByteArray(0)

    /** Affichable sans risque : sans mot de passe. */
    override fun toString(): String =
        "Options(httpPort=$httpPort, healthPort=$healthPort, webOrigin=$webOrigin, logLevel=$logLevel, database=$database, mail=$mail, attemptsKey=${if (attemptsKey == null) "absent" else "set"}, trustedProxies=$trustedProxies, apiDocs=$apiDocs)"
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

/**
 * Comment parler au serveur SMTP. Même idée que les options `smtp_*` de la 0.20 (`server/src/mailer.js`),
 * mais le chiffrement est écrit en clair au lieu d'être deviné d'après le port.
 */
@Serializable
data class MailOptions(
    val host: String,
    /** 465 avec `TLS`, 587 avec `STARTTLS`, 1025 pour Mailpit en local. */
    val port: Int,
    val security: SmtpSecurity,
    /** Vides seulement pour un serveur sans connexion, comme Mailpit en local. */
    val username: String? = null,
    val password: String? = null,
    /** L'adresse d'expédition, ex. `serelina@candelaresi.fr`. Le nom affiché est toujours « Serelina ». */
    val fromAddress: String,
) {
    init {
        require(host.isNotBlank()) { "mail.host must not be empty" }
        require(port in 1..65535) { "mail.port must be between 1 and 65535" }
        require(fromAddress.matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) { "mail.fromAddress must be an e-mail address" }
        require((username == null) == (password == null)) { "mail.username and mail.password go together" }
        // Jamais un mot de passe en clair sur le réseau : sans chiffrement, pas de connexion.
        require(security != SmtpSecurity.NONE || username == null) { "mail.security NONE is only for a local server without login" }
    }

    /** Affichable sans risque : sans identifiant ni mot de passe. */
    override fun toString(): String =
        "MailOptions(host=$host, port=$port, security=$security, login=${username != null})"
}

/** Le chiffrement de la connexion SMTP. */
@Serializable
enum class SmtpSecurity {
    /** Chiffré dès la connexion (port 465). */
    TLS,

    /** Connexion en clair, puis passage au chiffré obligatoire avant tout identifiant (port 587). */
    STARTTLS,

    /** Aucun chiffrement : seulement Mailpit en local, sans identifiant. */
    NONE,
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
