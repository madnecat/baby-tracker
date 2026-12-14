package fr.candelaresi.serelina.app

import io.ktor.server.application.Application
import io.ktor.server.routing.HttpMethodRouteSelector
import io.ktor.server.routing.RoutingNode
import io.ktor.server.routing.routingRoot
import io.ktor.server.testing.testApplication
import fr.candelaresi.serelina.app.http.routeTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * La table des routes et de leur accès (api.md : P, P+A, connecté, sans connexion, admin).
 *
 * Le test lit les routes enregistrées dans Ktor et échoue si une route n'est pas dans la table :
 * une nouvelle route ne peut pas échapper aux tests d'accès et d'isolation (docs/v1/tests.md).
 * Chaque carte qui ajoute une route l'ajoute ici, avec son accès.
 */
class RouteTableTest {
    enum class Access { PUBLIC, HEALTH, DOCS, SIGNED_IN, PARENT, PARENT_OR_CAREGIVER, ADMIN }

    private val table: Map<String, Access> = mapOf(
        "GET /v1/version" to Access.PUBLIC,
        "GET /health/live" to Access.HEALTH,
        "GET /health/ready" to Access.HEALTH,
        "GET /docs" to Access.DOCS,
        "GET /docs/openapi.json" to Access.DOCS,
        "GET /docs/oauth2-redirect.html" to Access.DOCS,
    )

    @Test
    fun `chaque route enregistree est dans la table, et la table n'a pas de route en trop`() {
        var registered: Set<String> = emptySet()
        testApplication {
            application {
                serelina(testDeps())
                registered = registeredRoutes()
            }
            startApplication()
        }
        assertEquals(table.keys.sorted(), registered.sorted(), "Ajouter la route à la table, avec son accès")
    }

    private fun Application.registeredRoutes(): Set<String> =
        allNodes(routingRoot).filter { it.hasHandler() }.mapNotNull { node ->
            val method = (node.selector as? HttpMethodRouteSelector)?.method?.value ?: return@mapNotNull null
            "$method ${routeTemplate(node)}"
        }.toSet()

    private fun allNodes(node: RoutingNode): Sequence<RoutingNode> =
        sequenceOf(node) + node.children.asSequence().flatMap { allNodes(it) }
}
