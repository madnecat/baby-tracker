package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.http.routeTemplate
import io.ktor.server.application.Application
import io.ktor.server.routing.HttpMethodRouteSelector
import io.ktor.server.routing.RoutingNode
import io.ktor.server.routing.routingRoot
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * La table des routes et de leur accès ([ROUTE_TABLE]) est complète.
 *
 * Le test lit les routes enregistrées dans Ktor et échoue si une route n'est pas dans la table :
 * une nouvelle route ne peut pas échapper aux tests d'accès et d'isolation (docs/v1/tests.md).
 */
class RouteTableTest {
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
        assertEquals(ROUTE_TABLE.keys.sorted(), registered.sorted(), "Ajouter la route à la table, avec son accès")
    }

    private fun Application.registeredRoutes(): Set<String> =
        allNodes(routingRoot).filter { it.hasHandler() }.mapNotNull { node ->
            // La méthode est sur le nœud de la route, ou plus haut (WebSocket : `GET`, puis les en-têtes `Upgrade`).
            val method = generateSequence(node) { it.parent }.firstNotNullOfOrNull { (it.selector as? HttpMethodRouteSelector)?.method?.value }
                ?: return@mapNotNull null
            "$method ${routeTemplate(node)}"
        }.toSet()

    private fun allNodes(node: RoutingNode): Sequence<RoutingNode> =
        sequenceOf(node) + node.children.asSequence().flatMap { allNodes(it) }
}
