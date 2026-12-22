package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.contract.AdminAccountActionRequest
import fr.candelaresi.serelina.contract.AdminAction
import fr.candelaresi.serelina.contract.AdminActionsResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.SearchAccountRequest
import fr.candelaresi.serelina.contract.UnblockAccountRequest
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import java.util.UUID

// Outils des tests de l'administration (B-114).

/** Un compte administrateur : inscrit comme les autres, puis ajouté à `admins` par le propriétaire, comme en prod. */
suspend fun HttpClient.administrator(mailbox: InMemoryEmailSender): Someone = someone(mailbox, "Dany").also { who ->
    TestPostgres.connect(TestPostgres.ownerSettings).use { conn ->
        conn.prepareStatement("INSERT INTO admins (account_id) VALUES (?)").use { it.setObject(1, UUID.fromString(who.accountId)); it.executeUpdate() }
    }
}

suspend fun HttpClient.adminGet(who: Someone, path: String): HttpResponse = get(path) { withBearer(who.token) }

suspend fun HttpClient.adminSearch(who: Someone, email: String): HttpResponse =
    post(ApiPaths.ADMIN_ACCOUNTS_SEARCH) { withBearer(who.token); setBody(SearchAccountRequest(email)) }

suspend fun HttpClient.adminBlock(who: Someone, target: String, password: String = PASSWORD, reason: String = "abus"): HttpResponse =
    post(accountPath(ApiPaths.ADMIN_ACCOUNT_BLOCK, target)) { withBearer(who.token); setBody(AdminAccountActionRequest(password, reason)) }

suspend fun HttpClient.adminUnblock(who: Someone, target: String, password: String = PASSWORD): HttpResponse =
    post(accountPath(ApiPaths.ADMIN_ACCOUNT_UNBLOCK, target)) { withBearer(who.token); setBody(UnblockAccountRequest(password)) }

suspend fun HttpClient.adminDelete(who: Someone, target: String, password: String = PASSWORD, reason: String = "demande_rgpd"): HttpResponse =
    post(accountPath(ApiPaths.ADMIN_ACCOUNT_DELETE, target)) { withBearer(who.token); setBody(AdminAccountActionRequest(password, reason)) }

/** Le journal, réduit aux actions sur [target] (la base des tests est partagée), la plus récente d'abord. */
suspend fun HttpClient.actionsOn(who: Someone, target: String): List<AdminAction> =
    adminGet(who, ApiPaths.ADMIN_ACTIONS).body<AdminActionsResponse>().actions.filter { it.targetAccountId == target }

private fun accountPath(path: String, target: String) = path.replace("{accountId}", target)
