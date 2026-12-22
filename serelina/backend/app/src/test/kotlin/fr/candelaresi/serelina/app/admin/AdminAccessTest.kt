package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.Access
import fr.candelaresi.serelina.app.ROUTE_TABLE
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertEquals

/** L'accès à l'administration (B-114 ; tests.md, « Isolation des foyers et accès ») : toutes ses routes, d'après la table. */
class AdminAccessTest {
    @Test
    fun `chaque route d'administration refuse un compte ordinaire et une requete sans session`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            for (route in ROUTE_TABLE.filterValues { it == Access.ADMIN }.keys) {
                val (verb, path) = route.split(" ")
                suspend fun call(token: String?) = client.request(path.replace("{accountId}", parent.accountId)) {
                    method = HttpMethod.parse(verb)
                    token?.let { withBearer(it) }
                    if (verb != "GET") setBody("{}")
                }.errorCode()
                assertEquals(ErrorCode.FORBIDDEN_ROLE, call(parent.token), route)
                assertEquals(ErrorCode.UNAUTHENTICATED, call(null), route)
            }
        }
    }
}
