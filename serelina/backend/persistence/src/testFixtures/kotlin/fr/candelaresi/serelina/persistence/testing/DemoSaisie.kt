package fr.candelaresi.serelina.persistence.testing

import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.SessionResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Note une couche pipi pour Ilona, au nom de Dany (l'autre parent du foyer de démo), à travers l'API locale.
 * Sert à voir une saisie arriver en direct sur l'app de Camille (C-218). Rien d'autre.
 *
 *     cd serelina && docker compose up -d
 *     ./gradlew :backend:persistence:saisieDemo
 *
 * Seule l'API de la machine est acceptée (localhost ou 127.0.0.1, port 8090 par défaut), jamais une autre adresse.
 * Données fictives : le foyer de démo doit être chargé (`loadDemoHousehold`).
 */
fun main() {
    val api = URI.create(System.getenv("SERELINA_DEMO_API") ?: "http://localhost:8090")
    require(api.scheme == "http" && api.host in setOf("localhost", "127.0.0.1")) {
        "La saisie de démo ne parle qu'à l'API de cette machine (localhost), pas à $api."
    }
    val json = Json { ignoreUnknownKeys = true }
    val http = HttpClient.newHttpClient()

    // Le client se déclare « ios » : la connexion renvoie le jeton dans le corps (docs/v1/api.md, « Sessions »).
    val login = send(http, api, "POST", "/v1/auth/login", json.encodeToString(LoginRequest.serializer(), LoginRequest(DANY_EMAIL, DEMO_PASSWORD)), token = null, client = "ios")
    check(login.statusCode() == 200) { "Connexion de $DANY_EMAIL refusée (${login.statusCode()}) : ${login.body()}" }
    val session = json.decodeFromString(SessionResponse.serializer(), login.body())
    val token = checkNotNull(session.token) { "Pas de jeton dans la réponse de connexion." }
    val household = checkNotNull(session.me.household) { "Le compte de démo n'a pas de foyer : charger le foyer de démo d'abord." }

    val bebe: MePerson = household.persons.firstOrNull { it.kind == "child" && it.displayName == "Ilona" }
        ?: household.persons.firstOrNull { it.kind == "child" }
        ?: error("Aucun enfant dans le foyer de démo : charger le foyer de démo d'abord.")

    val eventId = UUID.randomUUID().toString()
    val body = PutEventRequest(
        personId = bebe.id,
        type = "diaper",
        startedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(),
        details = buildJsonObject {
            put("wet", true)
            put("dirty", false)
        },
    )
    val saved = send(http, api, "PUT", "/v1/households/${household.id}/events/$eventId", json.encodeToString(PutEventRequest.serializer(), body), token, client = "ios")
    check(saved.statusCode() == 201) { "La saisie a été refusée (${saved.statusCode()}) : ${saved.body()}" }

    send(http, api, "POST", "/v1/auth/logout", body = null, token = token, client = "ios")
    println("Couche pipi notée pour ${bebe.displayName ?: "le bébé"}, au nom de $DANY_EMAIL (saisie $eventId).")
}

private const val DANY_EMAIL = "dany.demo@example.test"

private fun send(
    http: HttpClient,
    api: URI,
    method: String,
    path: String,
    body: String?,
    token: String?,
    client: String,
): HttpResponse<String> {
    val request = HttpRequest.newBuilder(api.resolve(path))
        .header("Accept", "application/json")
        // Obligatoire pour toute requête qui modifie quelque chose (docs/v1/api.md, « Protection contre les requêtes forgées »).
        .header("X-Requested-With", "serelina")
        .header("X-Client", client)
    if (token != null) request.header("Authorization", "Bearer $token")
    if (body != null) request.header("Content-Type", "application/json")
    val publisher = if (body != null) HttpRequest.BodyPublishers.ofString(body) else HttpRequest.BodyPublishers.noBody()
    return http.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString())
}
