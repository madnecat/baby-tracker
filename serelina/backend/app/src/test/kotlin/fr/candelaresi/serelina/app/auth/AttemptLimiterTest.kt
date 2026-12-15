package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TEST_ATTEMPTS_KEY
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/** La limitation des tentatives tient sous la concurrence, par IP /64 et par heure pour les e-mails (B-103). */
class AttemptLimiterTest {
    @Test
    fun `20 essais simultanes sur la meme cle - exactement 10 passent`() {
        Database(TestPostgres.appSettings.copy(maxPoolSize = 20)).use { db ->
            val clock = Clock.fixed(Instant.parse("2026-05-01T10:00:00Z"), ZoneOffset.UTC)
            val limiter = AttemptLimiter(db, AttemptKeys(TEST_ATTEMPTS_KEY), clock)
            val value = "concurrence-${UUID.randomUUID()}"
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(20)
            val results = (1..20).map {
                pool.submit<Boolean> {
                    start.await()
                    try {
                        limiter.take(AttemptLimit.LOGIN_PER_IP, value)
                        true
                    } catch (e: ApiException) {
                        check(e.code == ErrorCode.TOO_MANY_ATTEMPTS)
                        false
                    }
                }
            }
            start.countDown()
            assertEquals(10, results.count { it.get(20, TimeUnit.SECONDS) })
            pool.shutdown()
        }
    }

    @Test
    fun `IPv6 - les adresses d'un meme 64 comptent ensemble`() =
        serelinaTest(testDeps()) {
            val prefix = "2001:db8:ff${(0..0xff).random().toString(16)}:${(0..0xffff).random().toString(16)}"
            repeat(10) { n ->
                authClient(ip = "$prefix::${n + 1}").post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(uniqueEmail(), "mauvais-mot-de-passe")) }
            }
            val response = authClient(ip = "$prefix:1:2:3:4").post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(uniqueEmail(), "mauvais-mot-de-passe")) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, response.errorCode())
        }

    @Test
    fun `inscriptions - 20 par adresse IP et par heure, toutes adresses e-mail confondues`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            repeat(20) { assertEquals(202, client.signup(signupRequest(uniqueEmail("rafale"))).status.value) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.signup(signupRequest(uniqueEmail("rafale"))).errorCode())
        }

}
